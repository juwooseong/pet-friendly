package com.petspot.domain.area;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** 지역 모음 주소 규칙 (TSK-BE-051): 시군구 영문 slug, 주소 → 시도·시군구, 화면 이름 */
class AreaRulesTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "강남구, gangnam-gu", "종로구, jongno-gu", "관악구, gwanak-gu", "중랑구, jungnang-gu", "중구, jung-gu",
            "강릉시, gangneung-si", "울릉군, ulleung-gun", "철원군, cheorwon-gun", "천안시, cheonan-si", "남원시, namwon-si",
            "의정부시, uijeongbu-si", "해운대구, haeundae-gu", "서귀포시, seogwipo-si", "정읍시, jeongeup-si",
            "밀양시, miryang-si", "광명시, gwangmyeong-si", "동래구, dongnae-gu", "익산시, iksan-si", "곡성군, gokseong-gun",
            "신안군, sinan-gun", "영등포구, yeongdeungpo-gu", "횡성군, hoengseong-gun", "담양군, damyang-gun"
    })
    @DisplayName("시군구 이름을 로마자 slug로 (받침 넘어감·ㄹ/ㄴ 앞 소리 바뀜, 시·군·구는 -si·-gun·-gu)")
    void sigunguSlug(String name, String slug) {
        assertThat(Romanizer.sigunguSlug(name)).isEqualTo(slug);
    }

    @Test
    @DisplayName("주소의 옛 이름·줄임말은 지금 시도로, 둘째 낱말이 시군구가 아니거나 세종이면 시도만")
    void parseAddress() {
        assertThat(AreaAddress.parse("서울특별시 강남구 테헤란로 1")).contains(new AreaAddress(Sido.SEOUL, "강남구"));
        assertThat(AreaAddress.parse("경기도 수원시 영통구 광교로 1")).contains(new AreaAddress(Sido.GYEONGGI, "수원시"));
        assertThat(AreaAddress.parse("강원도 춘천시 중앙로 1")).contains(new AreaAddress(Sido.GANGWON, "춘천시"));
        assertThat(AreaAddress.parse("전라북도 전주시 완산구")).contains(new AreaAddress(Sido.JEONBUK, "전주시"));
        assertThat(AreaAddress.parse("광주광역시 서구 상무대로 1")).contains(new AreaAddress(Sido.JEONNAM_GWANGJU, "서구"));
        assertThat(AreaAddress.parse("전라남도 순천시 1")).contains(new AreaAddress(Sido.JEONNAM_GWANGJU, "순천시"));
        assertThat(AreaAddress.parse("세종특별자치시 조치원읍 1")).contains(new AreaAddress(Sido.SEJONG, null));
        assertThat(AreaAddress.parse("부산 해운대구")).contains(new AreaAddress(Sido.BUSAN, "해운대구"));
        assertThat(AreaAddress.parse("서울특별시 세종대로 110")).contains(new AreaAddress(Sido.SEOUL, null));
        assertThat(AreaAddress.parse("테스트 주소")).isEmpty();
        assertThat(AreaAddress.parse(null)).isEmpty();
    }

    @Test
    @DisplayName("화면 이름은 \"시도 줄임 + 시군구\", 합쳐진 전남광주의 옛 광주 구는 \"광주 서구\"")
    void label() {
        assertThat(AreaAddress.label(Sido.SEOUL, "강남구")).isEqualTo("서울 강남구");
        assertThat(AreaAddress.label(Sido.JEONNAM_GWANGJU, "서구")).isEqualTo("광주 서구");
        assertThat(AreaAddress.label(Sido.JEONNAM_GWANGJU, "순천시")).isEqualTo("전남광주 순천시");
        assertThat(AreaAddress.label(Sido.SEJONG, null)).isEqualTo("세종");
    }
}
