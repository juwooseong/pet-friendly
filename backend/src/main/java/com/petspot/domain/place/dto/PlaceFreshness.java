package com.petspot.domain.place.dto;

import java.time.ZonedDateTime;

/**
 * 정보 최신성 규칙 (TSK-BE-049, ROADMAP v2.1.0).
 * <ul>
 *   <li>마지막 확인일 = 공식 정보 기준일과 방문자 확인일(승인된 제보 반영·같이 다녀왔어요 기록·"아직 그대로예요") 중 늦은 때</li>
 *   <li>1년보다 전이면 오래된 정보. 확인일이 없으면(기준일을 모르는 공식 정보) 오래된 정보로 치지 않는다</li>
 * </ul>
 */
public final class PlaceFreshness {

    public static final String OFFICIAL = "OFFICIAL";
    public static final String VISITOR = "VISITOR";
    public static final int STALE_AFTER_YEARS = 1;

    private PlaceFreshness() {
    }

    public static ZonedDateTime lastCheckedAt(ZonedDateTime officialAt, ZonedDateTime visitorAt) {
        if (officialAt == null) {
            return visitorAt;
        }
        if (visitorAt == null) {
            return officialAt;
        }
        return visitorAt.isAfter(officialAt) ? visitorAt : officialAt;
    }

    public static String lastCheckedBy(ZonedDateTime officialAt, ZonedDateTime visitorAt) {
        if (visitorAt != null && (officialAt == null || visitorAt.isAfter(officialAt))) {
            return VISITOR;
        }
        return officialAt != null ? OFFICIAL : null;
    }

    public static boolean isStale(ZonedDateTime lastCheckedAt, ZonedDateTime now) {
        return lastCheckedAt != null && lastCheckedAt.isBefore(now.minusYears(STALE_AFTER_YEARS));
    }
}
