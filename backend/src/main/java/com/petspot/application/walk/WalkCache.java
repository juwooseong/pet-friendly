package com.petspot.application.walk;

import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Duration;

/**
 * 산책 예보·지수가 공공 API 응답을 담아 두는 곳 (Redis — {@code RedisWalkCache}).
 * 배포·재시작 뒤에도 남아 기상청·에어코리아 하루 호출 한도를 아낀다.
 *
 * <p>값 대신 null을 담으면 "실패"를 담은 것이다: 그 시간 동안 다시 부르지 않는다.
 * 저장소에 문제가 있으면 담긴 것이 없는 것처럼 동작한다(산책 기능은 멈추지 않고 API를 직접 부른다).
 */
public interface WalkCache {

    /** 담긴 것이 없거나 만료됐으면 null. 실패를 담아 둔 것이면 value가 null인 Hit */
    <T> Hit<T> get(String key, TypeReference<T> type);

    /** value가 null이면 실패를 담는다 */
    void put(String key, Object value, Duration ttl);

    record Hit<T>(T value) {
    }
}
