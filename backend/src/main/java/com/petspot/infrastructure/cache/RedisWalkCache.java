package com.petspot.infrastructure.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.petspot.application.walk.WalkCache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * {@link WalkCache}를 Redis 문자열(JSON)로. 키는 {@code petspot:walk:...}, 만료는 Redis TTL.
 * 실패는 JSON {@code null}로 담는다. Redis 오류는 경고만 남기고 "담긴 것 없음"으로 본다.
 * JSON 모양은 웹 응답 설정과 상관없게 따로 정한다(날짜는 ISO 글자).
 */
@Slf4j
@Component
public class RedisWalkCache implements WalkCache {

    static final String PREFIX = "petspot:walk:";

    private static final ObjectMapper JSON = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final StringRedisTemplate redis;
    private final String prefix;

    @Autowired
    public RedisWalkCache(StringRedisTemplate redis) {
        this(redis, PREFIX);
    }

    RedisWalkCache(StringRedisTemplate redis, String prefix) {
        this.redis = redis;
        this.prefix = prefix;
    }

    @Override
    public <T> Hit<T> get(String key, TypeReference<T> type) {
        String json;
        try {
            json = redis.opsForValue().get(prefix + key);
        } catch (RuntimeException e) {
            log.warn("[WALK CACHE] Redis에서 읽지 못함 key={}: {}", key, e.getMessage());
            return null;
        }
        if (json == null) {
            return null;
        }
        try {
            return new Hit<>(JSON.readValue(json, type));
        } catch (Exception e) {
            // 모양이 바뀐 옛 값 - 없는 것으로 보고 새로 받는다
            log.warn("[WALK CACHE] 담긴 값을 읽지 못함 key={}: {}", key, e.getMessage());
            return null;
        }
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        try {
            redis.opsForValue().set(prefix + key, JSON.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("[WALK CACHE] Redis에 담지 못함 key={}: {}", key, e.getMessage());
        }
    }
}
