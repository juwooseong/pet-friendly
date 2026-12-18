package com.petspot.infrastructure.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.petspot.application.walk.WalkCache;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Station;
import com.petspot.infrastructure.publicdata.walk.KmaForecastClient.HourForecast;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 산책 캐시를 실제 Redis로 (로컬·서버는 개발용 Redis, CI는 Redis 컨테이너 — REDIS_PORT, 기본 6379).
 * 키는 테스트마다 다른 접두사라 다른 데이터와 섞이지 않고, 끝나면 지운다.
 */
class RedisWalkCacheTest {

    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6379"));

    private LettuceConnectionFactory factory;
    private StringRedisTemplate redis;
    private String prefix;
    private RedisWalkCache cache;

    @BeforeEach
    void setUp() {
        factory = connect(PORT);
        redis = new StringRedisTemplate(factory);
        prefix = "test:walk:" + UUID.randomUUID() + ":";
        cache = new RedisWalkCache(redis, prefix);
    }

    @AfterEach
    void tearDown() {
        redis.delete(redis.keys(prefix + "*"));
        factory.destroy();
    }

    private static LettuceConnectionFactory connect(int port) {
        LettuceConnectionFactory f = new LettuceConnectionFactory(new RedisStandaloneConfiguration("localhost", port),
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofMillis(500)).build());
        f.afterPropertiesSet();
        return f;
    }

    @Test
    @DisplayName("날짜를 키로 쓰는 예보와 측정소 목록을 그대로 되돌려 받고, 만료 시간이 걸린다")
    void roundTripsWithTtl() {
        LocalDateTime t = LocalDateTime.of(2026, 12, 18, 9, 0);
        Map<LocalDateTime, HourForecast> forecast = Map.of(t, new HourForecast(-1.5, 0, 20, 0.0, 2.1, 1));
        List<Station> stations = List.of(new Station("중구", 37.56, 126.97, "서울"), new Station("독도", 37.24, 131.86));
        Map<LocalDate, Map<String, Integer>> air = Map.of(t.toLocalDate(), Map.of("서울", 2));

        cache.put("forecast", forecast, Duration.ofHours(3));
        cache.put("stations", stations, Duration.ofDays(1));
        cache.put("air", air, Duration.ofHours(1));

        assertThat(cache.get("forecast", new TypeReference<Map<LocalDateTime, HourForecast>>() {
        }).value()).isEqualTo(forecast);
        assertThat(cache.get("stations", new TypeReference<List<Station>>() {
        }).value()).isEqualTo(stations);
        assertThat(cache.get("air", new TypeReference<Map<LocalDate, Map<String, Integer>>>() {
        }).value()).isEqualTo(air);
        assertThat(redis.getExpire(prefix + "forecast")).isBetween(3 * 3600L - 5, 3 * 3600L);
    }

    @Test
    @DisplayName("실패(null)를 담으면 값이 null인 Hit, 담긴 것이 없으면 null")
    void storesFailureAndMiss() {
        cache.put("failed", null, Duration.ofMinutes(5));

        WalkCache.Hit<List<Station>> failed = cache.get("failed", new TypeReference<>() {
        });
        assertThat(failed).isNotNull();
        assertThat(failed.value()).isNull();
        assertThat(cache.get("nothing", new TypeReference<List<Station>>() {
        })).isNull();
    }

    @Test
    @DisplayName("Redis에 닿지 못하면 오류 없이 담긴 것이 없는 것으로 본다")
    void redisDownIsAMiss() {
        LocalDateTime start = LocalDateTime.now();
        LettuceConnectionFactory down = connect(1);
        try {
            RedisWalkCache downCache = new RedisWalkCache(new StringRedisTemplate(down), prefix);
            downCache.put("x", List.of(), Duration.ofMinutes(1));
            assertThat(downCache.get("x", new TypeReference<List<Station>>() {
            })).isNull();
        } finally {
            down.destroy();
        }
        assertThat(Duration.between(start, LocalDateTime.now())).isLessThan(Duration.ofSeconds(5));
    }
}
