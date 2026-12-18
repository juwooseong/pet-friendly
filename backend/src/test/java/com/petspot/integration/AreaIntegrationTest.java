package com.petspot.integration;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.api.area.dto.AreaPageResponse;
import com.petspot.api.area.dto.PlaceAreaResponse;
import com.petspot.application.area.AreaService;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.global.error.exception.AreaNotFoundException;
import com.petspot.global.error.exception.PlaceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 지역×유형 모음 (TSK-BE-051), 실DB: 주소로 모으기, 3곳 이상만 목록, 요약·정렬, 숨김·[] 제외, 다른 유형·옆 지역.
 * 실제 장소와 섞이지 않게 없는 시군구 이름(테스트구·시험구)을 쓴다.
 */
@SpringBootTest
@Transactional
class AreaIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private AreaService areaService;
    @Autowired
    private PlaceRepository placeRepository;

    @BeforeEach
    @AfterEach
    void resetIndex() {
        areaService.invalidate();
    }

    @Test
    @DisplayName("같은 시군구·유형을 모아 동반 조건을 요약하고, 크기 정보가 있는 곳 → 평점 순으로 보여 준다. 숨김·[]는 뺀다")
    void areaPage() {
        Place small = save("서울특별시 테스트구 가로 1", "CAFE", List.of("SMALL"), true, new BigDecimal("4.0"));
        Place all = save("서울 테스트구 나로 2", "CAFE", List.of("SMALL", "MEDIUM", "LARGE"), null, new BigDecimal("4.5"));
        Place unknown = save("서울특별시 테스트구 다로 3", "CAFE", null, null, new BigDecimal("5.0"));
        save("서울특별시 테스트구 라로 4", "CAFE", List.of(), null, BigDecimal.ZERO); // 들어갈 수 없음 확인
        Place hidden = save("서울특별시 테스트구 마로 5", "CAFE", List.of("SMALL"), null, BigDecimal.ZERO);
        ReflectionTestUtils.setField(hidden, "hiddenAt", ZonedDateTime.now());
        ReflectionTestUtils.setField(small, "lastConfirmedAt", ZonedDateTime.now().minusDays(3));
        placeRepository.flush();
        for (int i = 0; i < 3; i++) {
            save("서울특별시 시험구 바로 " + i, "CAFE", null, null, BigDecimal.ZERO);
            save("서울특별시 테스트구 공원로 " + i, "PARK", null, null, BigDecimal.ZERO);
        }

        AreaPageResponse page = areaService.getArea("seoul", "teseuteu-gu", "cafe", 0, 30);

        assertThat(page.label()).isEqualTo("서울 테스트구");
        assertThat(page.sigungu().name()).isEqualTo("테스트구");
        assertThat(page.type().label()).isEqualTo("카페");
        assertThat(page.indexable()).isTrue();
        assertThat(page.summary()).isEqualTo(new AreaPageResponse.Summary(3, 1, 1, 1, 1, 1));
        assertThat(page.places().getContent()).extracting(PlaceSearchResponseDto::getId)
                .containsExactly(all.getId(), small.getId(), unknown.getId());
        assertThat(page.otherTypes()).extracting(AreaListResponse.TypeCount::type).containsExactly("park");
        assertThat(page.nearby()).anySatisfy(link -> {
            assertThat(link.sigungu()).isEqualTo("siheom-gu");
            assertThat(link.label()).isEqualTo("서울 시험구");
            assertThat(link.count()).isEqualTo(3);
        });

        // 페이지 나누기
        AreaPageResponse second = areaService.getArea("seoul", "teseuteu-gu", "cafe", 1, 2);
        assertThat(second.places().getContent()).extracting(PlaceSearchResponseDto::getId).containsExactly(unknown.getId());
        assertThat(second.places().getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("목록에는 3곳 이상인 지역×유형만, 3곳 미만 모음은 열리지만 indexable=false, 없는 주소는 404")
    void listAndThreshold() {
        Place hotel = null;
        for (int i = 0; i < 3; i++) {
            hotel = save("부산광역시 테스트구 " + i, "HOTEL", List.of("LARGE"), null, BigDecimal.ZERO);
        }
        Place onePark = save("부산광역시 테스트구 9", "PARK", null, null, BigDecimal.ZERO);
        Place sejong = save("세종특별자치시 한누리대로 1", "CAFE", null, null, BigDecimal.ZERO);
        Place noAddress = save("주소 없음", "CAFE", null, null, BigDecimal.ZERO);

        AreaListResponse list = areaService.listAreas();
        AreaListResponse.SigunguItem gu = list.sidos().stream().filter(s -> s.slug().equals("busan")).findFirst().orElseThrow()
                .sigungus().stream().filter(s -> s.slug().equals("teseuteu-gu")).findFirst().orElseThrow();
        assertThat(gu.label()).isEqualTo("부산 테스트구");
        assertThat(gu.types()).extracting(AreaListResponse.TypeCount::type).containsExactly("hotel");

        AreaPageResponse park = areaService.getArea("busan", "teseuteu-gu", "park", 0, 30);
        assertThat(park.indexable()).isFalse();
        assertThat(park.summary().total()).isEqualTo(1);

        assertThatThrownBy(() -> areaService.getArea("busan", "teseuteu-gu", "salon", 0, 30)).isInstanceOf(AreaNotFoundException.class);
        assertThatThrownBy(() -> areaService.getArea("busan", "no-such-gu", "hotel", 0, 30)).isInstanceOf(AreaNotFoundException.class);
        assertThatThrownBy(() -> areaService.getArea("mars", null, "hotel", 0, 30)).isInstanceOf(AreaNotFoundException.class);
        assertThatThrownBy(() -> areaService.getArea("busan", null, "pizza", 0, 30)).isInstanceOf(AreaNotFoundException.class);

        // 상세 화면 지역 경로 (TSK-FE-051)
        PlaceAreaResponse hotelArea = areaService.placeArea(hotel.getId()).orElseThrow();
        assertThat(hotelArea.sido().slug()).isEqualTo("busan");
        assertThat(hotelArea.sigungu().slug()).isEqualTo("teseuteu-gu");
        assertThat(hotelArea.sigungu().label()).isEqualTo("부산 테스트구");
        assertThat(hotelArea.type().slug()).isEqualTo("hotel");
        assertThat(hotelArea.count()).isEqualTo(3);
        assertThat(hotelArea.indexable()).isTrue();
        assertThat(areaService.placeArea(onePark.getId()).orElseThrow().indexable()).isFalse();
        PlaceAreaResponse sejongArea = areaService.placeArea(sejong.getId()).orElseThrow();
        assertThat(sejongArea.sido().slug()).isEqualTo("sejong");
        assertThat(sejongArea.sigungu()).isNull();
        assertThat(areaService.placeArea(noAddress.getId())).isEmpty();
        assertThatThrownBy(() -> areaService.placeArea(UUID.randomUUID())).isInstanceOf(PlaceNotFoundException.class);
    }

    private Place save(String address, String category, List<String> sizes, Boolean indoor, BigDecimal rating) {
        return placeRepository.saveAndFlush(Place.builder()
                .name("지역-" + category + "-" + UUID.randomUUID())
                .category(category)
                .categoryName(category)
                .address(address)
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(124.2, 33.2)))
                .latitude(33.2)
                .longitude(124.2)
                .rating(rating)
                .reviewCount(0)
                .allowedSizes(sizes)
                .isIndoorAllowed(indoor)
                .build());
    }
}
