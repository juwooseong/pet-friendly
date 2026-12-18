package com.petspot.application.walk;

import com.petspot.api.walk.dto.WalkForecastResponse;
import com.petspot.domain.walk.AirGrade;
import com.petspot.domain.walk.WalkForecastCalculator;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Station;
import com.petspot.infrastructure.publicdata.walk.KmaForecastClient;
import com.petspot.infrastructure.publicdata.walk.KmaForecastClient.HourForecast;
import com.petspot.infrastructure.publicdata.walk.KmaGrid;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 산책 예보: 오늘·내일·모레 (TSK-BE-043). 기상청 단기예보(격자)와 에어코리아 미세먼지 예보(권역)로 계산한다.
 *
 * <p>{@link WalkCache}(Redis)에 담아 둔다 (산책 지수 {@link WalkIndexService}와 같은 방식, 측정소 목록은 함께 씀).
 * 배포·재시작 뒤에도 남는다.
 * <ul>
 *   <li>날씨: 가장 최근 발표(02·05·…·23시, 10분 뒤부터)를 격자·발표 시각별로 3시간. 최근 발표에는 지난 시간이 빠지므로
 *       오늘 02시 발표로 오늘 앞 시간을 채운다(하루 한 번 부름).</li>
 *   <li>미세먼지 예보: 전국 한 번에, 1시간. 오늘 발표가 아직 없으면(05시 전) 어제 발표를 쓴다. 측정소 목록(권역 찾기)은 하루.</li>
 *   <li>실패는 5분 동안 다시 부르지 않는다. 미세먼지 예보만 실패하면 날씨로만 계산하고, 날씨를 못 받으면 503.</li>
 * </ul>
 */
@Slf4j
@Service
public class WalkForecastService {

    static final Duration PUBLISH_DELAY = Duration.ofMinutes(10);
    static final Duration AIR_PUBLISH_DELAY = Duration.ofMinutes(15);
    static final Duration FORECAST_TTL = Duration.ofHours(3);
    static final int DAYS = 3;
    static final Duration AIR_FORECAST_TTL = Duration.ofHours(1);
    private static final int[] BASE_HOURS = {2, 5, 8, 11, 14, 17, 20, 23};

    private static final TypeReference<Map<LocalDateTime, HourForecast>> FORECAST_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Map<LocalDate, Map<String, Integer>>> AIR_FORECAST_TYPE = new TypeReference<>() {
    };

    private final KmaForecastClient kmaClient;
    private final AirKoreaClient airClient;
    private final WalkCache cache;
    private final Clock clock;

    @Autowired
    public WalkForecastService(KmaForecastClient kmaClient, AirKoreaClient airClient, WalkCache cache) {
        this(kmaClient, airClient, cache, Clock.system(WalkIndexService.KST));
    }

    WalkForecastService(KmaForecastClient kmaClient, AirKoreaClient airClient, WalkCache cache, Clock clock) {
        this.kmaClient = kmaClient;
        this.airClient = airClient;
        this.cache = cache;
        this.clock = clock;
    }

    public WalkForecastResponse getForecast(double latitude, double longitude) {
        LocalDateTime now = LocalDateTime.now(clock);
        KmaGrid grid = KmaGrid.from(latitude, longitude);

        LocalDateTime latestBase = latestBaseTime(now);
        Map<LocalDateTime, HourForecast> latest = forecast(grid, latestBase);
        if (latest == null) {
            // 발표 직후 아직 안 올라왔으면 그 앞 발표
            latestBase = latestBase.minusHours(3);
            latest = forecast(grid, latestBase);
        }
        if (latest == null) {
            throw new WalkIndexUnavailableException();
        }
        Map<LocalDateTime, HourForecast> hours = new TreeMap<>();
        LocalDateTime morningBase = now.toLocalDate().atTime(2, 0);
        if (latestBase.isAfter(morningBase)) {
            Map<LocalDateTime, HourForecast> morning = forecast(grid, morningBase);
            if (morning != null) {
                hours.putAll(morning);
            }
        }
        hours.putAll(latest);

        String region = airRegion(latitude, longitude);
        Map<LocalDate, Map<String, Integer>> airForecast = region == null ? null : airForecast(now);

        List<WalkForecastResponse.Day> days = new ArrayList<>();
        boolean partial = false;
        LocalDate today = now.toLocalDate();
        for (int i = 0; i < DAYS; i++) {
            LocalDate date = today.plusDays(i);
            List<Map.Entry<LocalDateTime, HourForecast>> dayHours = hours.entrySet().stream()
                    .filter(e -> e.getKey().toLocalDate().equals(date))
                    .toList();
            if (dayHours.isEmpty()) {
                continue;
            }
            Integer airGrade = airForecast == null ? null
                    : airForecast.getOrDefault(date, Map.of()).get(region);
            partial |= airGrade == null;
            days.add(day(date, dayHours, airGrade, i == 0 ? now.getHour() : 0));
        }
        return new WalkForecastResponse(days, region, latestBase, partial);
    }

    private WalkForecastResponse.Day day(LocalDate date, List<Map.Entry<LocalDateTime, HourForecast>> entries,
                                         Integer airGrade, int firstPickable) {
        List<WalkForecastCalculator.Hour> hours = entries.stream()
                .map(e -> new WalkForecastCalculator.Hour(e.getKey().getHour(), e.getValue().temperature(),
                        e.getValue().precipitationType(), e.getValue().precipitationProbability(),
                        e.getValue().rainfallMm(), e.getValue().windSpeed()))
                .toList();
        WalkForecastCalculator.Day day = WalkForecastCalculator.calculate(hours, airGrade, firstPickable);

        List<HourForecast> values = entries.stream().map(Map.Entry::getValue).toList();
        Double min = values.stream().map(HourForecast::temperature).filter(Objects::nonNull).min(Double::compare).orElse(null);
        Double max = values.stream().map(HourForecast::temperature).filter(Objects::nonNull).max(Double::compare).orElse(null);
        Integer pop = values.stream().map(HourForecast::precipitationProbability).filter(Objects::nonNull)
                .max(Integer::compare).orElse(null);
        // 산책하는 시간에 오는 것 중 가장 무거운 것 (눈 > 비/눈 > 비 > 소나기)
        String precipitation = entries.stream()
                .filter(e -> e.getKey().getHour() >= WalkForecastCalculator.WALK_START_HOUR
                        && e.getKey().getHour() <= WalkForecastCalculator.WALK_END_HOUR)
                .map(e -> e.getValue().precipitationType())
                .filter(t -> t != null && t >= 1 && t <= 4)
                .max(Comparator.comparingInt(WalkForecastService::precipitationWeight))
                .map(WalkForecastService::precipitationLabel)
                .orElse(null);

        List<WalkForecastResponse.Hour> hourDtos = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            HourForecast f = entries.get(i).getValue();
            WalkForecastCalculator.HourScore s = day.hours().get(i);
            hourDtos.add(new WalkForecastResponse.Hour(s.hour(), s.score(), s.grade().name(), f.temperature(),
                    f.precipitationProbability(), precipitationLabel(f.precipitationType()), f.rainfallMm(),
                    skyLabel(f.sky())));
        }
        return new WalkForecastResponse.Day(
                date, day.score(), day.grade().name(), day.grade().getLabel(), day.grade().getForecastMessage(), day.reasons(),
                min, max, pop, precipitation,
                airGrade == null ? null : new WalkForecastResponse.Air(airGrade, AirGrade.label(airGrade)),
                day.best() == null ? null
                        : new WalkForecastResponse.BestTime(day.best().start(), day.best().end(), day.best().grade().name()),
                day.prep(), hourDtos);
    }

    // ===== 날씨 =====

    /** 지금 조회할 수 있는 가장 최근 발표 시각 */
    static LocalDateTime latestBaseTime(LocalDateTime now) {
        LocalDateTime t = now.minus(PUBLISH_DELAY);
        int hour = -1;
        for (int h : BASE_HOURS) {
            if (h <= t.getHour()) {
                hour = h;
            }
        }
        if (hour < 0) {
            return t.toLocalDate().minusDays(1).atTime(23, 0);
        }
        return t.toLocalDate().atTime(hour, 0);
    }

    private Map<LocalDateTime, HourForecast> forecast(KmaGrid grid, LocalDateTime baseTime) {
        String key = "forecast:" + grid.nx() + ":" + grid.ny() + ":" + baseTime;
        WalkCache.Hit<Map<LocalDateTime, HourForecast>> cached = cache.get(key, FORECAST_TYPE);
        if (cached != null) {
            return cached.value();
        }
        Map<LocalDateTime, HourForecast> value;
        try {
            value = kmaClient.fetch(grid, baseTime);
        } catch (Exception e) {
            log.warn("[WALK FORECAST] 기상청 단기예보를 받지 못함 grid={} base={}: {}", grid, baseTime, e.getMessage());
            value = null;
        }
        if (value != null && value.isEmpty()) {
            value = null;
        }
        // 지난 발표(오늘 02시)는 바뀌지 않으므로 하루 내내 써도 되지만, 캐시 크기를 위해 3시간마다 다시 받는다
        cache.put(key, value, value == null ? WalkIndexService.FAILURE_TTL : FORECAST_TTL);
        return value;
    }

    // ===== 미세먼지 예보 =====

    private String airRegion(double latitude, double longitude) {
        List<Station> stations = WalkIndexService.stations(cache, airClient, log);
        if (stations == null) {
            return null;
        }
        return stations.stream()
                .filter(s -> s.forecastRegion() != null)
                .map(s -> Map.entry(s, WalkIndexService.distanceKm(latitude, longitude, s.latitude(), s.longitude())))
                .filter(e -> e.getValue() <= WalkIndexService.MAX_STATION_KM)
                .min(Map.Entry.comparingByValue())
                .map(e -> e.getKey().forecastRegion())
                .orElse(null);
    }

    private synchronized Map<LocalDate, Map<String, Integer>> airForecast(LocalDateTime nowTime) {
        // 발표 시각(정각 단위)마다 다른 키 - 새 발표가 나오면 새로 받는다
        LocalDateTime hour = nowTime.minus(AIR_PUBLISH_DELAY).truncatedTo(ChronoUnit.HOURS);
        String key = "air-forecast:" + hour;
        WalkCache.Hit<Map<LocalDate, Map<String, Integer>>> cached = cache.get(key, AIR_FORECAST_TYPE);
        if (cached != null) {
            return cached.value();
        }
        Map<LocalDate, Map<String, Integer>> value;
        try {
            LocalDate today = nowTime.toLocalDate();
            value = new TreeMap<>(airClient.fetchDustForecast(today));
            if (!value.containsKey(today)) {
                // 05시 발표 전에는 어제 23시 발표가 오늘·내일 예보를 갖고 있다
                airClient.fetchDustForecast(today.minusDays(1)).forEach(value::putIfAbsent);
            }
        } catch (Exception e) {
            log.warn("[WALK FORECAST] 에어코리아 미세먼지 예보를 받지 못함: {}", e.getMessage());
            value = null;
        }
        cache.put(key, value, value == null ? WalkIndexService.FAILURE_TTL : AIR_FORECAST_TTL);
        return value;
    }

    // ===== 도움 =====

    private static int precipitationWeight(Integer type) {
        return switch (type) {
            case 3 -> 4;
            case 2 -> 3;
            case 1 -> 2;
            default -> 1;
        };
    }

    static String precipitationLabel(Integer type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case 0 -> "없음";
            case 1 -> "비";
            case 2 -> "비/눈";
            case 3 -> "눈";
            case 4 -> "소나기";
            default -> null;
        };
    }

    static String skyLabel(Integer sky) {
        if (sky == null) {
            return null;
        }
        return switch (sky) {
            case 1 -> "맑음";
            case 3 -> "구름많음";
            case 4 -> "흐림";
            default -> null;
        };
    }

}
