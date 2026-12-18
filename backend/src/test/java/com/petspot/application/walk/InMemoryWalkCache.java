package com.petspot.application.walk;

import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** 테스트용 {@link WalkCache}: 테스트 시계로 만료를 따진다 (Redis 없이 캐시 동작 확인) */
class InMemoryWalkCache implements WalkCache {

    private final Clock clock;
    private final Map<String, Entry> entries = new HashMap<>();

    InMemoryWalkCache(Clock clock) {
        this.clock = clock;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Hit<T> get(String key, TypeReference<T> type) {
        Entry entry = entries.get(key);
        if (entry == null || !clock.instant().isBefore(entry.expiresAt())) {
            return null;
        }
        return new Hit<>((T) entry.value());
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        entries.put(key, new Entry(value, clock.instant().plus(ttl)));
    }

    private record Entry(Object value, Instant expiresAt) {
    }
}
