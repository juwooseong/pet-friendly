package com.petspot.infrastructure.publicdata.kcisa;

import com.petspot.infrastructure.publicdata.kcisa.KcisaPetFacilityMapper.KcisaPlace;
import com.petspot.infrastructure.publicdata.mapper.TourApiPetPolicyParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TSK-DATA-016: 문화정보원 CSV 행 → 장소 값. 값 표기는 2026-12-08 조사한 실제 파일(20250324)에서 가져왔다.
 */
class KcisaPetFacilityMapperTest {

    private final KcisaPetFacilityMapper mapper = new KcisaPetFacilityMapper(new TourApiPetPolicyParser());

    /** 실제 파일의 애견 펜션 행과 같은 형태 */
    static Map<String, String> row(Map<String, String> overrides) {
        Map<String, String> row = new HashMap<>();
        row.put("시설명", "멍멍 펜션");
        row.put("카테고리1", "반려동물업");
        row.put("카테고리2", "반려동반여행");
        row.put("카테고리3", "펜션");
        row.put("위도", "37.75");
        row.put("경도", "128.87");
        row.put("도로명주소", "강원특별자치도 강릉시 해안로 1");
        row.put("지번주소", "강원특별자치도 강릉시 견소동 1");
        row.put("전화번호", "033-123-4567");
        row.put("홈페이지", "www.example.com");
        row.put("휴무일", "연중무휴");
        row.put("운영시간", "매일 15:00~11:00");
        row.put("주차 가능여부", "Y");
        row.put("입장(이용료)가격 정보", "변동");
        row.put("반려동물 동반 가능정보", "Y");
        row.put("반려동물 전용 정보", "해당없음");
        row.put("입장 가능 동물 크기", "10kg 이하");
        row.put("반려동물 제한사항", "객실당 최대 2마리, 애견용품 개별준비");
        row.put("장소(실내) 여부", "Y");
        row.put("장소(실외)여부", "Y");
        row.put("기본 정보_장소설명", "애견 동반 펜션, 사전문의 필수");
        row.put("애견 동반 추가 요금", "10,000원");
        row.put("최종작성일", "2022-11-30");
        row.putAll(overrides);
        return row;
    }

    @Test
    @DisplayName("펜션 행: 숙박으로, 크기·마릿수·실내외·부가 정보·정보 기준일을 옮긴다")
    void map_Pension() {
        KcisaPlace p = mapper.map(row(Map.of())).orElseThrow();

        assertThat(p.publicDataId()).startsWith("kcisa:").hasSize(26);
        assertThat(p.category()).isEqualTo("HOTEL");
        assertThat(p.categoryName()).isEqualTo("숙박");
        assertThat(p.address()).isEqualTo("강원특별자치도 강릉시 해안로 1");
        assertThat(p.maxWeightLimitKg()).isEqualByComparingTo(new BigDecimal("10"));
        assertThat(p.allowedSizes()).containsExactly("SMALL");
        assertThat(p.indoorAllowed()).isTrue();
        assertThat(p.outdoorAllowed()).isTrue();
        assertThat(p.operatingHours()).isEqualTo("입실~퇴실: 매일 15:00~11:00\n쉬는 날: 연중무휴");
        assertThat(p.description()).isEqualTo("애견 동반 펜션, 사전문의 필수");
        assertThat(p.detailInfo()).containsEntry("homepage", "https://www.example.com")
                .containsEntry("parking", "주차 가능")
                .doesNotContainKey("useFee"); // "변동"은 값 없음
        assertThat(p.policyDetail()).containsEntry("maxPetCount", 2)
                .containsEntry("allowedPetsText", "입장 가능 크기: 10kg 이하")
                .containsEntry("etcText", "제한 사항: 객실당 최대 2마리, 애견용품 개별준비\n반려동물 동반 추가 요금: 10,000원");
        assertThat(p.writtenAt().toLocalDate()).hasToString("2022-11-30");
    }

    @ParameterizedTest(name = "[{index}] 크기 \"{0}\", 제한 \"{1}\" → {2}")
    @CsvSource(delimiter = '|', value = {
            "모두 가능|제한사항 없음|SMALL,MEDIUM,LARGE",
            "소형/중형|목줄|SMALL,MEDIUM",
            "소형|목줄|SMALL",
            "5kg 미만 소형|목줄|SMALL",
            "15kg 이하|목줄|SMALL,MEDIUM",
            "대형|목줄|SMALL,MEDIUM,LARGE",
            "모두 가능|목줄 필수, 대형견 입장 불가|SMALL,MEDIUM",
            "해당없음|목줄|",
    })
    @DisplayName("입장 가능 크기 표기 → 동반 가능 크기 (근거 없으면 null)")
    void map_Sizes(String size, String restriction, String expected) {
        KcisaPlace p = mapper.map(row(Map.of("입장 가능 동물 크기", size, "반려동물 제한사항", restriction))).orElseThrow();
        if (expected == null) {
            assertThat(p.allowedSizes()).isNull();
        } else {
            assertThat(p.allowedSizes()).containsExactly(expected.split(","));
        }
    }

    @Test
    @DisplayName("실내 동반: 야외만 가능이면 false, 실내가 없는 시설이면 null, 목줄 문구는 목줄 필수로")
    void map_IndoorAndLeash() {
        KcisaPlace outdoorOnly = mapper.map(row(Map.of("카테고리3", "박물관", "반려동물 제한사항", "야외만 반려동물 동반 가능, 목줄"))).orElseThrow();
        assertThat(outdoorOnly.category()).isEqualTo("CULTURE");
        assertThat(outdoorOnly.indoorAllowed()).isFalse();
        assertThat(outdoorOnly.policyDetail()).containsEntry("leashRequired", true);

        KcisaPlace park = mapper.map(row(Map.of("카테고리3", "여행지", "장소(실내) 여부", "N", "반려동물 제한사항", "목줄, 배변봉투"))).orElseThrow();
        assertThat(park.category()).isEqualTo("PARK");
        assertThat(park.indoorAllowed()).isNull();
    }

    @Test
    @DisplayName("동반 불가·병원·좌표 없는 행은 들여오지 않는다. 도로명주소가 없으면 지번주소")
    void map_Skips() {
        assertThat(mapper.map(row(Map.of("반려동물 동반 가능정보", "N")))).isEmpty();
        assertThat(mapper.map(row(Map.of("카테고리2", "반려의료", "카테고리3", "동물병원")))).isEmpty();
        assertThat(mapper.map(row(Map.of("위도", "")))).isEmpty();
        assertThat(mapper.map(row(Map.of("도로명주소", ""))).orElseThrow().address()).isEqualTo("강원특별자치도 강릉시 견소동 1");
    }

    @Test
    @DisplayName("ID는 이름·주소로 만들어 다시 들여와도 같다 (띄어쓰기 차이 무시)")
    void publicDataId_Stable() {
        assertThat(KcisaPetFacilityMapper.publicDataId("멍멍 펜션", "강릉시 해안로 1"))
                .isEqualTo(KcisaPetFacilityMapper.publicDataId("멍멍펜션", "강릉시  해안로 1"))
                .isNotEqualTo(KcisaPetFacilityMapper.publicDataId("멍멍 펜션", "강릉시 해안로 2"));
    }

    @Test
    @DisplayName("CSV: BOM 헤더, 따옴표 안의 쉼표·줄바꿈·이스케이프를 읽는다")
    void csvReader_Quoted() throws IOException {
        String csv = "﻿시설명,반려동물 제한사항\r\n\"멍멍, 카페\",\"목줄, 배변봉투\"\r\n\"줄\n바꿈\",\"\"\"따옴표\"\"\"\r\n";
        List<Map<String, String>> rows = KcisaCsvReader.read(new StringReader(csv));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("시설명", "멍멍, 카페").containsEntry("반려동물 제한사항", "목줄, 배변봉투");
        assertThat(rows.get(1)).containsEntry("시설명", "줄\n바꿈").containsEntry("반려동물 제한사항", "\"따옴표\"");
    }
}
