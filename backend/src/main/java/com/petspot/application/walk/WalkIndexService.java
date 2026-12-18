package com.petspot.application.walk;

import com.petspot.api.walk.dto.WalkIndexResponse;
import com.petspot.domain.walk.AirGrade;
import com.petspot.domain.walk.WalkIndexCalculator;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Measurement;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Station;
import com.petspot.infrastructure.publicdata.walk.KmaGrid;
import com.petspot.infrastructure.publicdata.walk.KmaNowcastClient;
import com.petspot.infrastructure.publicdata.walk.KmaNowcastClient.Nowcast;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 산책 지수 (TSK-BE-042, ADR-017). 기상청 초단기실황(격자)과 에어코리아(가장 가까운 측정소)로 계산한다.
 *
 * <p>호출 한도를 지키도록 {@link WalkCache}(Redis)에 담아 둔다. 배포·재시작 뒤에도 남는다.
 * <ul>
 *   <li>날씨: 격자·발표 시각별. 매시 정각 자료가 40분쯤 나오므로 "지금 - 40분"의 정각을 쓰고, 아직 없으면 한 시간 전 자료.
 *       같은 격자는 다음 발표까지 다시 부르지 않는다(1시간).</li>
 *   <li>미세먼지: 전국 측정값을 한 번에 받아 "지금 - 20분"의 정각 단위로 담는다(1시간). 측정소 목록은 하루(받지 못하면 일주일 안의 예전 목록, 산책 예보와 함께 씀).</li>
 *   <li>실패하면 5분 동안 다시 부르지 않는다(사용자가 몰려도 한도를 넘지 않게). 한쪽만 실패하면 있는 정보로만 계산하고,
 *       둘 다 실패하면 {@link WalkIndexUnavailableException}.</li>
 * </ul>
 */
@Slf4j
@Service
public class WalkIndexService {

    static final ZoneId KST = ZoneId.of("Asia/Seoul");
    static final Duration WEATHER_PUBLISH_DELAY = Duration.ofMinutes(40);
    static final Duration AIR_PUBLISH_DELAY = Duration.ofMinutes(20);
    static final Duration STATION_TTL = Duration.ofDays(1);
    /** 측정소 목록을 받지 못할 때 쓸 예전 목록을 이만큼 둔다 (측정소는 거의 바뀌지 않는다) */
    static final Duration STATION_FALLBACK_TTL = Duration.ofDays(7);
    static final Duration WEATHER_TTL = Duration.ofHours(1);
    static final Duration AIR_TTL = Duration.ofHours(1);
    static final Duration FAILURE_TTL = Duration.ofMinutes(5);
    /** 새 측정값을 받지 못할 때 쓸 직전 측정값을 이만큼 둔다 (화면에 측정 시각이 함께 나간다) */
    static final Duration AIR_FALLBACK_TTL = Duration.ofHours(3);
    static final String AIR_LAST_KEY = "air-now:last";
    /** 이보다 먼 측정소 값은 쓰지 않는다 */
    static final double MAX_STATION_KM = 30.0;
    /** 가까운 측정소가 점검 중("-")이면 다음 측정소를 본다 */
    static final int STATION_CANDIDATES = 3;

    private static final TypeReference<Nowcast> NOWCAST_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, Measurement>> MEASUREMENTS_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<Station>> STATIONS_TYPE = new TypeReference<>() {
    };

    private final KmaNowcastClient kmaClient;
    private final AirKoreaClient airClient;
    private final WalkCache cache;
    private final Clock clock;

    @Autowired
    public WalkIndexService(KmaNowcastClient kmaClient, AirKoreaClient airClient, WalkCache cache) {
        this(kmaClient, airClient, cache, Clock.system(KST));
    }

    WalkIndexService(KmaNowcastClient kmaClient, AirKoreaClient airClient, WalkCache cache, Clock clock) {
        this.kmaClient = kmaClient;
        this.airClient = airClient;
        this.cache = cache;
        this.clock = clock;
    }

    public WalkIndexResponse getWalkIndex(double latitude, double longitude) {
        Nowcast weather = weather(KmaGrid.from(latitude, longitude));
        NearestAir air = nearestAir(latitude, longitude);
        if (weather == null && air == null) {
            throw new WalkIndexUnavailableException();
        }

        Integer airGrade = air == null ? null : air.grade();
        WalkIndexCalculator.Result result = WalkIndexCalculator.calculate(new WalkIndexCalculator.Conditions(
                weather == null ? null : weather.temperature(),
                weather == null ? null : weather.precipitationType(),
                weather == null ? null : weather.rainfallMm(),
                weather == null ? null : weather.windSpeed(),
                airGrade));

        return new WalkIndexResponse(
                result.score(),
                result.grade().name(),
                result.grade().getLabel(),
                result.grade().getMessage(),
                result.reasons(),
                weather == null || air == null,
                weather == null ? null : new WalkIndexResponse.Weather(weather.temperature(), weather.rainfallMm(),
                        precipitationLabel(weather.precipitationType()), weather.windSpeed(), weather.humidity(),
                        weather.baseTime()),
                air == null ? null : new WalkIndexResponse.Air(air.measurement().stationName(),
                        Math.round(air.distanceKm() * 10) / 10.0, air.measurement().pm10(), air.measurement().pm25(),
                        airGrade, AirGrade.label(airGrade), air.measurement().dataTime()));
    }

    // ===== 날씨 =====

    private Nowcast weather(KmaGrid grid) {
        LocalDateTime baseTime = LocalDateTime.now(clock).minus(WEATHER_PUBLISH_DELAY).truncatedTo(ChronoUnit.HOURS);
        String key = "nowcast:" + grid.nx() + ":" + grid.ny() + ":" + baseTime;
        WalkCache.Hit<Nowcast> cached = cache.get(key, NOWCAST_TYPE);
        if (cached != null) {
            return cached.value();
        }
        Nowcast value;
        Duration ttl;
        try {
            value = kmaClient.fetch(grid, baseTime);
            if (value == null) {
                value = kmaClient.fetch(grid, baseTime.minusHours(1));
            }
            // 다음 정각 자료가 나올 때까지 (최대 1시간)
            ttl = value == null ? FAILURE_TTL : WEATHER_TTL;
        } catch (Exception e) {
            log.warn("[WALK INDEX] 기상청 실황을 받지 못함 grid={}: {}", grid, e.getMessage());
            value = null;
            ttl = FAILURE_TTL;
        }
        cache.put(key, value, ttl);
        return value;
    }

    // ===== 미세먼지 =====

    private NearestAir nearestAir(double latitude, double longitude) {
        List<Station> stations = stations(cache, airClient, log);
        Map<String, Measurement> measurements = measurements();
        if (stations == null || stations.isEmpty() || measurements == null || measurements.isEmpty()) {
            return null;
        }
        return stations.stream()
                .map(station -> new StationDistance(station,
                        distanceKm(latitude, longitude, station.latitude(), station.longitude())))
                .filter(sd -> sd.distanceKm() <= MAX_STATION_KM)
                .sorted(Comparator.comparingDouble(StationDistance::distanceKm))
                .limit(STATION_CANDIDATES)
                .map(sd -> {
                    Measurement m = measurements.get(sd.station().name());
                    return m != null && m.hasValue() ? new NearestAir(m, sd.distanceKm()) : null;
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    /**
     * 에어코리아 측정소 목록 (산책 지수·예보가 함께 씀). 하루 담아 두고, 받지 못하면 일주일 안의 예전 목록을 5분 동안 쓴다.
     */
    static List<Station> stations(WalkCache cache, AirKoreaClient airClient, Logger log) {
        WalkCache.Hit<List<Station>> cached = cache.get("stations", STATIONS_TYPE);
        if (cached != null) {
            return cached.value();
        }
        try {
            List<Station> stations = airClient.fetchStations();
            cache.put("stations", stations, STATION_TTL);
            cache.put("stations:last", stations, STATION_FALLBACK_TTL);
            return stations;
        } catch (Exception e) {
            log.warn("[WALK] 에어코리아 측정소 목록을 받지 못함: {}", e.getMessage());
            WalkCache.Hit<List<Station>> previous = cache.get("stations:last", STATIONS_TYPE);
            List<Station> value = previous == null ? null : previous.value();
            cache.put("stations", value, FAILURE_TTL);
            return value;
        }
    }

    /**
     * 사용자 요청에서는 에어코리아를 기다리지 않는다: 이번 정각 측정값이 아직 없으면 직전 측정값(3시간 안)을 쓰고,
     * 그것도 없을 때(서버를 처음 띄웠을 때 등)만 직접 받는다. 새 측정값은 {@link #refreshMeasurements()}가 받는다.
     */
    private Map<String, Measurement> measurements() {
        String key = airKey();
        WalkCache.Hit<Map<String, Measurement>> cached = cache.get(key, MEASUREMENTS_TYPE);
        if (cached != null) {
            return cached.value();
        }
        WalkCache.Hit<Map<String, Measurement>> last = cache.get(AIR_LAST_KEY, MEASUREMENTS_TYPE);
        if (last != null && last.value() != null) {
            return last.value();
        }
        return fetchMeasurements(key);
    }

    /**
     * 전국 측정값을 미리 받아 둔다. 에어코리아는 매시 15분쯤 정각 값을 올리고 응답이 30초까지 걸릴 수 있어,
     * 25분부터 10분마다 이번 정각 값이 아직 없으면 다시 받는다.
     */
    @Scheduled(cron = "${walk.air-refresh-cron:0 25/10 * * * *}", zone = "Asia/Seoul")
    public void refreshMeasurements() {
        String key = airKey();
        WalkCache.Hit<Map<String, Measurement>> cached = cache.get(key, MEASUREMENTS_TYPE);
        if (cached == null || cached.value() == null) {
            fetchMeasurements(key);
        }
    }

    private synchronized Map<String, Measurement> fetchMeasurements(String key) {
        WalkCache.Hit<Map<String, Measurement>> cached = cache.get(key, MEASUREMENTS_TYPE);
        if (cached != null && cached.value() != null) {
            return cached.value();
        }
        try {
            Map<String, Measurement> value = airClient.fetchNationwide();
            cache.put(key, value, AIR_TTL);
            cache.put(AIR_LAST_KEY, value, AIR_FALLBACK_TTL);
            return value;
        } catch (Exception e) {
            log.warn("[WALK INDEX] 에어코리아 측정값을 받지 못함: {}", e.getMessage());
            WalkCache.Hit<Map<String, Measurement>> last = cache.get(AIR_LAST_KEY, MEASUREMENTS_TYPE);
            if (last != null && last.value() != null) {
                return last.value();
            }
            // 직전 값도 없으면 5분 동안은 사용자 요청마다 다시 부르지 않는다
            cache.put(key, null, FAILURE_TTL);
            return null;
        }
    }

    /** 측정 시각(정각 단위)마다 다른 키 */
    private String airKey() {
        return "air-now:" + LocalDateTime.now(clock).minus(AIR_PUBLISH_DELAY).truncatedTo(ChronoUnit.HOURS);
    }

    // ===== 도움 =====

    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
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
            case 5 -> "빗방울";
            case 6 -> "빗방울눈날림";
            case 7 -> "눈날림";
            default -> null;
        };
    }

    private record StationDistance(Station station, double distanceKm) {
    }

    private record NearestAir(Measurement measurement, double distanceKm) {
        Integer grade() {
            return AirGrade.worse(AirGrade.pm10(measurement.pm10Grade(), measurement.pm10()),
                    AirGrade.pm25(measurement.pm25Grade(), measurement.pm25()));
        }
    }
}
