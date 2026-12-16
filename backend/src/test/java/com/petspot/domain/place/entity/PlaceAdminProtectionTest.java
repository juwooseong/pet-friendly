package com.petspot.domain.place.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 관리자가 승인해 반영한 값은 공공데이터 동기화가 덮어쓰지 않는다 (TSK-BE-046, ADR-018).
 * 동기화가 장소를 고치는 메서드마다 확인한다 (TourAPI·행정안전부·문화정보원).
 */
class PlaceAdminProtectionTest {

    private final ZonedDateTime now = ZonedDateTime.now();

    private Place place() {
        return Place.builder().name("장소").category("CAFE").phone("02-000-0000").operatingHours("10~20시").build();
    }

    @Test
    @DisplayName("동반 조건 승인: 준 칸만 바꾸고 출처 ADMIN, 이전·새 값을 돌려주며 TourAPI·문화정보원 정책이 덮어쓰지 않는다")
    void admin_policy_survives_policy_sync() {
        Place place = place();
        place.applyTourApiPetPolicy(new BigDecimal("10"), List.of("SMALL"), false, null, now);

        Map<String, Map<String, Object>> changes = place.applyAdminPolicy(Map.of("allowedSizes", List.of("SMALL", "MEDIUM"), "indoorAllowed", true));

        assertThat(changes.get("allowedSizes")).containsEntry("before", List.of("SMALL")).containsEntry("after", List.of("SMALL", "MEDIUM"));
        assertThat(changes.get("indoorAllowed")).containsEntry("before", false).containsEntry("after", true);
        assertThat(changes).doesNotContainKey("maxWeightKg");
        assertThat(place.getMaxWeightLimitKg()).isEqualByComparingTo("10");
        assertThat(place.getPetPolicySource()).isEqualTo(Place.POLICY_SOURCE_ADMIN);

        place.applyTourApiPetPolicy(null, List.of("SMALL"), false, null, now);
        place.markTourApiPetPolicyNotProvided(now);
        place.applyKcisaInfo("장소", "CAFE", "카페", "주소", null, 0.0, 0.0, null, null, null, null,
                null, List.of("LARGE"), false, null, null, now, now);

        assertThat(place.getAllowedSizes()).containsExactly("SMALL", "MEDIUM");
        assertThat(place.getIsIndoorAllowed()).isTrue();
    }

    @Test
    @DisplayName("전화·운영시간 승인: 그 칸만 잠가 TourAPI·행정안전부·문화정보원이 덮어쓰지 않고, 잠그지 않은 칸은 그대로 갱신된다")
    void admin_info_survives_info_sync() {
        Place place = place();
        place.applyAdminInfo(Map.of(Place.FIELD_PHONE, "031-111-2222"));

        place.updateDetails("장소", "주소", null, 0.0, 0.0, null, "02-999-9999", null);
        place.applyMoisInfo("HOSPITAL", "동물병원", "장소", "주소", null, 0.0, 0.0, "02-888-8888", now, now);
        place.applyKcisaInfo("장소", "CAFE", "카페", "주소", null, 0.0, 0.0, "02-777-7777", "9~18시", null, null,
                null, null, null, null, null, now, now);
        assertThat(place.getPhone()).isEqualTo("031-111-2222");
        assertThat(place.getOperatingHours()).isEqualTo("9~18시"); // 잠그지 않은 칸

        place.applyAdminInfo(Map.of(Place.FIELD_OPERATING_HOURS, "매일 11~21시"));
        place.applyTourApiDetail(null, "10~20시", null, null, now);
        place.applyKcisaHospitalHours("평일 9~18시", null);
        assertThat(place.getOperatingHours()).isEqualTo("매일 11~21시");
        assertThat(place.getAdminLockedFields()).containsExactly(Place.FIELD_PHONE, Place.FIELD_OPERATING_HOURS);
    }

    @Test
    @DisplayName("폐업 승인: 숨기고, 공공데이터가 다시 영업·노출로 알려도 되살리지 않는다. 공공데이터 숨김만 있던 장소는 되살아난다")
    void admin_hidden_survives_unhide() {
        Place closed = place();
        closed.hideByAdmin(now);

        closed.unhide();
        closed.applyPublicDataModified(now.plusDays(1));
        closed.applyMoisInfo("HOSPITAL", "동물병원", "장소", "주소", null, 0.0, 0.0, null, now, now);
        assertThat(closed.getHiddenAt()).isNotNull();
        assertThat(closed.getAdminHiddenAt()).isNotNull();

        Place hiddenBySync = place();
        hiddenBySync.hideFromPublicData(now);
        hiddenBySync.unhide();
        assertThat(hiddenBySync.getHiddenAt()).isNull();
    }
}
