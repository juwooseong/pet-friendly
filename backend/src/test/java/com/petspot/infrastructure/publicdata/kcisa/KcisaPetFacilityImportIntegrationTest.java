package com.petspot.infrastructure.publicdata.kcisa;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.infrastructure.publicdata.kcisa.KcisaPetFacilityImportService.ImportResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.petspot.infrastructure.publicdata.kcisa.KcisaPetFacilityMapperTest.row;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * TSK-DATA-016: 문화정보원 행을 실제 PostGIS 테스트 DB에 들여온다 (ADR-016).
 * 다른 테스트 장소와 섞이지 않게 서해 바다 위 좌표(34.00N, 124.52E 부근)를 쓴다.
 */
@SpringBootTest
@Transactional
class KcisaPetFacilityImportIntegrationTest {

    private static final double LAT = 34.0067;
    private static final double LON = 124.5236;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private KcisaPetFacilityImportService importService;
    @Autowired
    private PlaceRepository placeRepository;

    @Test
    @DisplayName("TourAPI 장소와 겹치면 빈 정책 칸만 채우고, 아니면 KCISA 장소로 만들며, 다시 들여와도 늘지 않는다")
    void import_MatchFillCreateReimport() {
        // given: TourAPI 장소(정책 미확인, 대표 사진 없음) 하나
        Place tourApi = placeRepository.save(Place.builder()
                .publicDataId("tour-kcisa-test-1").dataSource(Place.DATA_SOURCE_TOURAPI)
                .name("바다향 애견카페").category("CAFE").categoryName("음식점·카페").address("테스트")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(LON, LAT))).latitude(LAT).longitude(LON)
                .build());

        // 100m쯤 떨어진 같은 이름(괄호 차이) 행 + 1km 떨어진 새 시설 행 + 같은 시설이 한 번 더 + 동반 불가 행
        List<Map<String, String>> rows = List.of(
                row(Map.of("시설명", "바다향 애견카페(본점)", "카테고리2", "반려동물식당카페", "카테고리3", "카페",
                        "위도", String.valueOf(LAT + 0.0009), "경도", String.valueOf(LON), "입장 가능 동물 크기", "소형/중형")),
                row(Map.of("시설명", "등대 펜션 테스트", "위도", String.valueOf(LAT + 0.009), "경도", String.valueOf(LON))),
                row(Map.of("시설명", "등대 펜션 테스트", "위도", String.valueOf(LAT + 0.009), "경도", String.valueOf(LON))),
                row(Map.of("시설명", "동반불가 박물관", "카테고리3", "박물관", "반려동물 동반 가능정보", "N",
                        "위도", String.valueOf(LAT), "경도", String.valueOf(LON))));

        ImportResult first = importService.importRows(rows, false);
        placeRepository.flush();

        assertThat(first.targets()).isEqualTo(3);
        assertThat(first.duplicates()).isEqualTo(1);
        assertThat(first.matchedTourApi()).isEqualTo(1);
        assertThat(first.policyFilled()).isEqualTo(1);
        assertThat(first.created()).isEqualTo(1);

        // TourAPI 장소: 크기만 채워지고 출처는 TourAPI 그대로
        Place filled = placeRepository.findById(tourApi.getId()).orElseThrow();
        assertThat(filled.getAllowedSizes()).containsExactly("SMALL", "MEDIUM");
        assertThat(filled.getDataSource()).isEqualTo(Place.DATA_SOURCE_TOURAPI);
        assertThat(filled.getPetPolicySource()).isEqualTo(Place.POLICY_SOURCE_KCISA);
        assertThat(filled.needsTourApiDetail()).isTrue();

        // 새 장소: KCISA 출처, TourAPI 상세·정책 조회 대상이 아님
        Place created = placeRepository.findAll().stream()
                .filter(p -> "등대 펜션 테스트".equals(p.getName())).findFirst().orElseThrow();
        assertThat(created.getPublicDataId()).startsWith("kcisa:");
        assertThat(created.getDataSource()).isEqualTo(Place.DATA_SOURCE_KCISA);
        assertThat(created.getCategory()).isEqualTo("HOTEL");
        assertThat(created.getAllowedSizes()).containsExactly("SMALL");
        assertThat(created.getPublicDataModifiedAt().toLocalDate()).hasToString("2022-11-30");
        assertThat(created.isTourApiPlace()).isFalse();
        assertThat(created.needsTourApiDetail()).isFalse();
        assertThat(placeRepository.findPendingPetPolicySync(PageRequest.of(0, 100000)))
                .extracting(Place::getId).doesNotContain(created.getId());
        assertThat(placeRepository.findMissingImagePendingDetail(PageRequest.of(0, 100000)))
                .extracting(Place::getId).doesNotContain(created.getId());

        // 다시 들여오면 새로 만들지 않고 반영만
        ImportResult second = importService.importRows(rows, false);
        assertThat(second.created()).isZero();
        assertThat(second.updated()).isEqualTo(1);
        assertThat(second.policyFilled()).isZero(); // 이미 채운 칸은 그대로
    }

    @Test
    @DisplayName("이름 비교: 괄호·띄어쓰기·(주)를 빼고 포함 관계면 같은 장소, 한 글자 이름은 같을 때만")
    void sameName_Rules() {
        assertThat(KcisaPetFacilityImportService.isSameName("바다향애견카페본점", "바다향애견카페")).isTrue();
        assertThat(KcisaPetFacilityImportService.isSameName("숲", "숲속카페")).isFalse();
        assertThat(KcisaPetFacilityImportService.normalizeName("(주)생각하는 정원[면세점]")).isEqualTo("생각하는정원면세점");
    }
}
