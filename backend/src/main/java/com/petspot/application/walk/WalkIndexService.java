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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 산책 지수 (TSK-BE-042, ADR-017). 기상청 초단기실황(격자)과 에어코리아(가장 가까운 측정소)로 계산한다.
 *
 * <p>호출 한도를 지키도록 서버 메모리에 담아 둔다(Redis는 v2.0.0).
 * <ul>
 *   <li>날씨: 격자·발표 시각별. 매시 정각 자료가 40분쯤 나오므로 "지금 - 40분"의 정각을 쓰고, 아직 없으면 한 시간 전 자료.
 *       같은 격자는 다음 발표까지 다시 부르지 않는다(1시간).</li>
 *   <li>미세먼지: 전국 측정값을 한 번에 받아 "지금 - 20분"의 정각 단위로 담는다(1시간). 측정소 목록은 하루.</li>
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
    static final Duration FAILURE_TTL = Duration.ofMinutes(5);
    /** 이보다 먼 측정소 값은 쓰지 않는다 */
    static final double MAX_STATION_KM = 30.0;
    /** 가까운 측정소가 점검 중("-")이면 다음 측정소를 본다 */
    static final int STATION_CANDIDATES = 3;
    private static final int WEATHER_CACHE_LIMIT = 5_000;

    private final KmaNowcastClient kmaClient;
    private final AirKoreaClient airClient;
    private final Clock clock;

    private final Map<WeatherKey, Cached<Nowcast>> weatherCache = new ConcurrentHashMap<>();
    private volatile Cached<Map<String, Measurement>> airCache;
    private volatile Cached<List<Station>> stationCache;

    @Autowired
    public WalkIndexService(KmaNowcastClient kmaClient, AirKoreaClient airClient) {
        this(kmaClient, airClient, Clock.system(KST));
    }

    WalkIndexService(KmaNowcastClient kmaClient, AirKoreaClient airClient, Clock clock) {
        this.kmaClient = kmaClient;
        this.airClient = airClient;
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
        WeatherKey key = new WeatherKey(grid, baseTime);
        Cached<Nowcast> cached = weatherCache.get(key);
        if (cached != null && cached.isFresh(now())) {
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
            ttl = value == null ? FAILURE_TTL : Duration.ofHours(1);
        } catch (Exception e) {
            log.warn("[WALK INDEX] 기상청 실황을 받지 못함 grid={}: {}", grid, e.getMessage());
            value = null;
            ttl = FAILURE_TTL;
        }
        if (weatherCache.size() > WEATHER_CACHE_LIMIT) {
            Instant now = now();
            weatherCache.entrySet().removeIf(entry -> !entry.getValue().isFresh(now));
        }
        weatherCache.put(key, new Cached<>(value, now().plus(ttl), null));
        return value;
    }

    // ===== 미세먼지 =====

    private NearestAir nearestAir(double latitude, double longitude) {
        List<Station> stations = stations();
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

    private synchronized List<Station> stations() {
        Instant now = now();
        if (stationCache != null && stationCache.isFresh(now)) {
            return stationCache.value();
        }
        try {
            List<Station> stations = airClient.fetchStations();
            stationCache = new Cached<>(stations, now.plus(STATION_TTL), null);
        } catch (Exception e) {
            log.warn("[WALK INDEX] 에어코리아 측정소 목록을 받지 못함: {}", e.getMessage());
            // 예전 목록이 있으면 계속 쓴다 (측정소는 거의 바뀌지 않는다)
            List<Station> previous = stationCache == null ? null : stationCache.value();
            stationCache = new Cached<>(previous, now.plus(FAILURE_TTL), null);
        }
        return stationCache.value();
    }

    private synchronized Map<String, Measurement> measurements() {
        Instant now = now();
        LocalDateTime hour = LocalDateTime.now(clock).minus(AIR_PUBLISH_DELAY).truncatedTo(ChronoUnit.HOURS);
        if (airCache != null && airCache.isFresh(now) && hour.equals(airCache.hour())) {
            return airCache.value();
        }
        try {
            Map<String, Measurement> value = airClient.fetchNationwide();
            airCache = new Cached<>(value, now.plus(Duration.ofHours(1)), hour);
        } catch (Exception e) {
            log.warn("[WALK INDEX] 에어코리아 측정값을 받지 못함: {}", e.getMessage());
            airCache = new Cached<>(null, now.plus(FAILURE_TTL), hour);
        }
        return airCache.value();
    }

    // ===== 도움 =====

    private Instant now() {
        return clock.instant();
    }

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

    private record WeatherKey(KmaGrid grid, LocalDateTime baseTime) {
    }

    /** value가 null이면 실패를 담아 둔 것 (FAILURE_TTL 동안 다시 부르지 않음) */
    private record Cached<T>(T value, Instant expiresAt, LocalDateTime hour) {
        boolean isFresh(Instant now) {
            return now.isBefore(expiresAt);
        }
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
