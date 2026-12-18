package com.petspot.integration;

import com.petspot.application.area.AreaService;
import com.petspot.application.seo.SeoPageService;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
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

/**
 * 로봇용 head·본문 조각 (TSK-BE-052), 실DB. 실제 장소와 섞이지 않게 없는 시군구(테스트구)를 쓴다.
 */
@SpringBootTest
@Transactional
class SeoPageIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private SeoPageService seoPageService;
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
    @DisplayName("지역 모음: 제목·설명·대표 주소 head, 본문에 경로·제목·요약·장소 링크·다른 유형·질문. 글은 이스케이프")
    void collection() {
        Place large = save("서울특별시 테스트구 가로 1", "CAFE", "<b>큰개&카페</b>", List.of("SMALL", "LARGE"), true);
        save("서울특별시 테스트구 나로 2", "CAFE", "작은카페", List.of("SMALL"), null);
        save("서울특별시 테스트구 다로 3", "CAFE", "모름카페", null, null);
        for (int i = 0; i < 3; i++) {
            save("서울특별시 테스트구 공원로 " + i, "PARK", "공원" + i, null, null);
        }

        String head = seoPageService.areaHead("/seoul/teseuteu-gu/cafe");
        assertThat(head)
                .contains("<title>서울 테스트구 애견동반 카페 3곳 | PetSpot 펫스팟</title>")
                .contains("서울 테스트구에서 반려견과 함께 갈 수 있는 카페 3곳: 대형견 가능 1곳, 소형견만 1곳, 실내 가능 1곳, 크기 정보 없음 1곳.")
                .contains("<link rel=\"canonical\" href=\"" + baseUrl() + "/area/seoul/teseuteu-gu/cafe\" />")
                .doesNotContain("robots")
                // 구조화 데이터: 지역 경로 + 장소 목록
                .contains("<script type=\"application/ld+json\">")
                .contains("\"@type\":\"BreadcrumbList\"")
                .contains("{\"@type\":\"ListItem\",\"position\":4,\"name\":\"테스트구\",\"item\":\"" + baseUrl() + "/area/seoul/teseuteu-gu\"}")
                .contains("{\"@type\":\"ListItem\",\"position\":5,\"name\":\"서울 테스트구 애견동반 카페 3곳\"}")
                .contains("\"@type\":\"ItemList\"", "\"numberOfItems\":3")
                .contains("\"item\":\"" + baseUrl() + "/place/" + large.getId() + "\"")
                .contains("<\\/b>")
                .doesNotContain("</b>");

        String body = seoPageService.areaBody("/seoul/teseuteu-gu/cafe/");
        assertThat(body)
                .startsWith("<main data-seo-body")
                .contains("<a href=\"/area/seoul\">서울</a> › <a href=\"/area/seoul/teseuteu-gu\">테스트구</a> › 카페</nav>")
                .contains("<h1>서울 테스트구 애견동반 카페 3곳</h1>")
                .contains("<li>대형견 가능 1곳</li>")
                .contains("<a href=\"/place/" + large.getId() + "\">&lt;b&gt;큰개&amp;카페&lt;/b&gt;</a> — 카페 · 소형·대형견 가능 · 서울특별시 테스트구 가로 1")
                .contains("크기 정보 없음")
                .contains("<a href=\"/area/seoul/teseuteu-gu/park\">공원 3곳</a>")
                .contains("<dt>서울 테스트구에서 대형견과 갈 수 있는 카페가 있나요?</dt>")
                .doesNotContain("<b>");
    }

    @Test
    @DisplayName("3곳 미만 모음은 noindex, follow. 없는 지역·틀린 주소는 기본 제목 noindex와 빈 본문")
    void thinAndMissing() {
        save("부산광역시 테스트구 1", "HOTEL", "숙소1", List.of("LARGE"), null);

        assertThat(seoPageService.areaHead("/busan/teseuteu-gu/hotel"))
                .contains("부산 테스트구 애견동반 숙소 1곳").contains("<meta name=\"robots\" content=\"noindex, follow\" />");
        assertThat(seoPageService.areaHead("/busan/no-such-gu/hotel")).contains("PetSpot 펫스팟 - 애견동반 카페·숙소·공원 찾기", "noindex, follow");
        assertThat(seoPageService.areaBody("/busan/no-such-gu/hotel")).isEmpty();
        assertThat(seoPageService.areaBody("/../etc")).isEmpty();
        assertThat(seoPageService.areaBody("/a/b/c/d")).isEmpty();
        // 시군구 둘러보기: 3곳 이상 모음이 없는 시군구는 목록에 없음
        assertThat(seoPageService.areaHead("/busan/teseuteu-gu")).contains("noindex, follow");
    }

    @Test
    @DisplayName("둘러보기: 전국은 시도 링크, 시도는 유형·시군구 링크, 시군구는 유형 링크")
    void hubs() {
        for (int i = 0; i < 3; i++) {
            save("서울특별시 테스트구 " + i, "CAFE", "카페" + i, null, null);
        }

        assertThat(seoPageService.areaHead("")).contains("<title>지역별 애견동반 장소 | PetSpot 펫스팟</title>");
        assertThat(seoPageService.areaBody("")).contains("<a href=\"/area/seoul\">서울 애견동반 장소</a>");
        assertThat(seoPageService.areaBody("/seoul"))
                .contains("<h1>서울 애견동반 장소</h1>")
                .contains("<a href=\"/area/seoul/teseuteu-gu\">테스트구</a> · <a href=\"/area/seoul/teseuteu-gu/cafe\">카페 3</a>");
        assertThat(seoPageService.areaHead("/seoul/teseuteu-gu"))
                .contains("<title>서울 테스트구 애견동반 장소 | PetSpot 펫스팟</title>").doesNotContain("robots");
        assertThat(seoPageService.areaBody("/seoul/teseuteu-gu")).contains("<a href=\"/area/seoul/teseuteu-gu/cafe\">카페 3곳</a>");
    }

    @Test
    @DisplayName("장소 본문: 지역 경로·이름·동반 조건·주소·마지막 확인·모음 링크. 숨긴·없는 장소는 빈 본문")
    void placeBody() {
        Place cafe = save("서울특별시 테스트구 가로 1", "CAFE", "콩이카페", List.of("SMALL"), true);
        save("서울특별시 테스트구 가로 2", "CAFE", "나비카페", null, null);
        ReflectionTestUtils.setField(cafe, "phone", "02-123-4567");
        ReflectionTestUtils.setField(cafe, "lastConfirmedAt", ZonedDateTime.parse("2026-12-01T10:00:00+09:00"));
        Place hidden = save("서울특별시 테스트구 가로 3", "CAFE", "숨김카페", null, null);
        ReflectionTestUtils.setField(hidden, "hiddenAt", ZonedDateTime.now());
        placeRepository.flush();

        String body = seoPageService.placeBody(cafe.getId().toString());
        assertThat(body)
                .contains("<a href=\"/area/seoul\">서울</a> › <a href=\"/area/seoul/teseuteu-gu\">테스트구</a> › <a href=\"/area/seoul/teseuteu-gu/cafe\">카페</a>")
                .contains("<h1>콩이카페</h1>")
                .contains("<dd>소형견 동반 가능, 실내 동반 가능</dd>")
                .contains("<dd>서울특별시 테스트구 가로 1</dd>")
                .contains("<dd>02-123-4567</dd>")
                .contains("<dd>2026-12-01 · 방문자 확인</dd>")
                .contains("<a href=\"/area/seoul/teseuteu-gu/cafe\">서울 테스트구 애견동반 카페 2곳 더 보기</a>");
        assertThat(seoPageService.placeBody(hidden.getId().toString())).isEmpty();

        // 구조화 데이터 (TSK-BE-053): 장소 형식·주소·좌표·전화, 리뷰가 없으면 평점 없음, 지역 경로
        String head = seoPageService.placeHead(cafe.getId().toString());
        assertThat(head)
                .contains("<title>콩이카페 - 서울 테스트구 애견동반 카페 | PetSpot 펫스팟</title>")
                .contains("\"@type\":\"FoodEstablishment\"", "\"name\":\"콩이카페\"", "\"telephone\":\"02-123-4567\"")
                .contains("\"address\":{\"@type\":\"PostalAddress\",\"streetAddress\":\"서울특별시 테스트구 가로 1\",\"addressRegion\":\"서울특별시\",\"addressLocality\":\"테스트구\",\"addressCountry\":\"KR\"}", "\"latitude\":33.2")
                .contains("{\"@type\":\"ListItem\",\"position\":5,\"name\":\"콩이카페\"}")
                .doesNotContain("aggregateRating");
        ReflectionTestUtils.setField(cafe, "reviewCount", 2);
        ReflectionTestUtils.setField(cafe, "rating", new BigDecimal("4.50"));
        placeRepository.flush();
        assertThat(seoPageService.placeHead(cafe.getId().toString()))
                .contains("\"aggregateRating\":{\"@type\":\"AggregateRating\",\"ratingValue\":\"4.5\",\"reviewCount\":2,\"bestRating\":5}");
        assertThat(seoPageService.placeHead(hidden.getId().toString())).contains("noindex").doesNotContain("ld+json");
        assertThat(seoPageService.placeBody(UUID.randomUUID().toString())).isEmpty();
        assertThat(seoPageService.placeBody("not-a-uuid")).isEmpty();
    }

    private String baseUrl() {
        String head = seoPageService.areaHead("");
        int start = head.indexOf("og:url\" content=\"") + "og:url\" content=\"".length();
        return head.substring(start, head.indexOf("/area", start));
    }

    private Place save(String address, String category, String name, List<String> sizes, Boolean indoor) {
        return placeRepository.saveAndFlush(Place.builder()
                .name(name)
                .category(category)
                .categoryName(category.equals("CAFE") ? "카페" : category)
                .address(address)
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(124.2, 33.2)))
                .latitude(33.2)
                .longitude(124.2)
                .rating(BigDecimal.ZERO)
                .reviewCount(0)
                .allowedSizes(sizes)
                .isIndoorAllowed(indoor)
                .build());
    }
}
