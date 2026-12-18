package com.petspot.application.seo;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.application.area.AreaService;
import com.petspot.domain.place.dto.PlaceSitemapEntry;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class SeoServiceTest {

    private final PlaceRepository placeRepository = mock(PlaceRepository.class);
    private final AreaService areaService = mock(AreaService.class);
    private final SeoService seoService = new SeoService(placeRepository, areaService, "https://petspot.example/");

    @Test
    @DisplayName("robots.txt는 다음 소유 확인 줄로 시작하고, 계정 화면만 막고 사이트맵 주소를 알린다 (끝의 / 는 한 번만)")
    void robotsTxt() {
        String robots = seoService.robotsTxt();

        assertThat(robots).startsWith(SeoService.DAUM_WEBMASTER_TOOL + "\n\nUser-agent: *\n")
                .contains("Disallow: /mypage\n", "Disallow: /login\n", "Disallow: /embed/\n")
                .doesNotContain("Disallow: /api", "Disallow: /place")
                .endsWith("Sitemap: https://petspot.example/sitemap.xml\n");
    }

    @Test
    @DisplayName("사이트맵 색인: 공개 화면·지역 파일 + 장소 4만 곳씩 파일 (장소가 없어도 장소 파일 하나)")
    void sitemapIndex() {
        given(placeRepository.findSitemapEntries()).willReturn(List.of(new PlaceSitemapEntry(UUID.randomUUID(), null)));

        assertThat(seoService.sitemapIndex())
                .startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<sitemapindex")
                .contains("<sitemap><loc>https://petspot.example/sitemap-pages.xml</loc></sitemap>")
                .contains("<sitemap><loc>https://petspot.example/sitemap-places-1.xml</loc></sitemap>")
                .doesNotContain("sitemap-places-2")
                .endsWith("</sitemapindex>\n");
        assertThat(SeoService.placeFileCount(0)).isEqualTo(1);
        assertThat(SeoService.placeFileCount(40_000)).isEqualTo(1);
        assertThat(SeoService.placeFileCount(40_001)).isEqualTo(2);
    }

    @Test
    @DisplayName("공개 화면·지역 사이트맵: 공개 화면, 전국·시도·시군구 둘러보기, 3곳 이상 모음")
    void pagesSitemap() {
        AreaListResponse.TypeCount cafe = new AreaListResponse.TypeCount("cafe", "CAFE", "카페", 24);
        given(areaService.listAreas()).willReturn(new AreaListResponse(3, List.of(new AreaListResponse.SidoItem(
                "seoul", "서울특별시", "서울", List.of(cafe),
                List.of(new AreaListResponse.SigunguItem("gangnam-gu", "강남구", "서울 강남구", List.of(cafe)))))));

        String xml = seoService.pagesSitemap();

        assertThat(xml).contains("<loc>https://petspot.example/</loc>", "<loc>https://petspot.example/walk</loc>",
                "<loc>https://petspot.example/area</loc>", "<loc>https://petspot.example/area/seoul</loc>",
                "<loc>https://petspot.example/area/seoul/cafe</loc>", "<loc>https://petspot.example/area/seoul/gangnam-gu</loc>",
                "<loc>https://petspot.example/area/seoul/gangnam-gu/cafe</loc>");
        assertThat(xml.split("<url>", -1)).hasSize(SeoService.STATIC_PATHS.size() + 5 + 1);
    }

    @Test
    @DisplayName("장소 사이트맵: 수정 시각은 서울 날짜, 없는 파일 번호는 빈 목록")
    void placesSitemap() {
        UUID updated = UUID.randomUUID();
        UUID neverUpdated = UUID.randomUUID();
        given(placeRepository.findSitemapEntries()).willReturn(List.of(
                // UTC 12-15 16:00 = 서울 12-16 01:00
                new PlaceSitemapEntry(updated, ZonedDateTime.of(2026, 12, 15, 16, 0, 0, 0, ZoneOffset.UTC)),
                new PlaceSitemapEntry(neverUpdated, null)));

        assertThat(seoService.placesSitemap(1))
                .contains("<url><loc>https://petspot.example/place/" + updated + "</loc><lastmod>2026-12-16</lastmod></url>")
                .contains("<url><loc>https://petspot.example/place/" + neverUpdated + "</loc></url>")
                .endsWith("</urlset>\n");
        assertThat(seoService.placesSitemap(2)).doesNotContain("<url>");
        assertThat(seoService.placesSitemap(0)).doesNotContain("<url>");
    }

    @Test
    @DisplayName("장소 head: 장소 이름·지역·업종 제목, 동반 조건·주소·소개(태그 제거) 설명, 대표 주소. 따옴표·꺾쇠는 이스케이프")
    void placeHead() {
        UUID id = UUID.randomUUID();
        given(placeRepository.findById(id)).willReturn(Optional.of(Place.builder()
                .id(id).name("콩이네 \"카페\"").category("CAFE").categoryName("카페")
                .address("부산광역시 해운대구 우동 1").allowedSizes(List.of("SMALL", "MEDIUM"))
                .maxWeightLimitKg(new BigDecimal("15.0")).isIndoorAllowed(true)
                .description("<p>바다가 보이는&nbsp;카페<br>입니다 &lt;3</p>").build()));

        String head = seoService.placeHead(id.toString());

        assertThat(head)
                .contains("<title>콩이네 &quot;카페&quot; - 부산 해운대구 애견동반 카페 | PetSpot 펫스팟</title>")
                .contains("<meta name=\"description\" content=\"부산 해운대구 애견동반 카페. 소형견·중형견 동반 가능(15kg 이하), 실내 동반 가능. 부산광역시 해운대구 우동 1. 바다가 보이는 카페 입니다 &lt;3\" />")
                // 사진이 없으면 사이트 그림
                .contains("<meta property=\"og:image\" content=\"https://petspot.example/images/og-image.png\" />", "og:image:width")
                .contains("<link rel=\"canonical\" href=\"https://petspot.example/place/" + id + "\" />")
                .contains("<meta property=\"og:url\" content=\"https://petspot.example/place/" + id + "\" />")
                .doesNotContain("noindex");
    }

    @Test
    @DisplayName("장소 head: 동물병원은 동반 조건 없이, 조건 미확인 장소는 '확인 중', 긴 설명은 잘라 낸다")
    void placeHeadConditions() {
        Place hospital = Place.builder().name("해피 동물병원").category("HOSPITAL").categoryName("동물병원")
                .address("서울특별시 마포구 1").allowedSizes(List.of("SMALL")).build();
        Place unknown = Place.builder().name("공원").category("PARK").categoryName("공원")
                .address("서울특별시 종로구 1").description("가".repeat(300)).build();

        Place noPets = Place.builder().name("금지 카페").category("CAFE").categoryName("카페")
                .address("서울특별시 마포구 2").allowedSizes(List.of()).imageUrl("https://img.example/a.jpg").build();
        Place oddAddress = Place.builder().name("어딘가").category("PARK").categoryName("공원").address("Unknown 주소 1").build();

        assertThat(SeoService.placeTitle(hospital)).isEqualTo("해피 동물병원 - 서울 마포구 동물병원 | PetSpot 펫스팟");
        assertThat(SeoService.placeTitle(noPets)).isEqualTo("금지 카페 - 서울 마포구 카페 | PetSpot 펫스팟");
        assertThat(SeoService.placeTitle(oddAddress)).isEqualTo("어딘가 - Unknown 주소 애견동반 공원 | PetSpot 펫스팟");
        assertThat(SeoService.placeDescription(hospital)).isEqualTo("서울 마포구 동물병원. 서울특별시 마포구 1.");
        assertThat(SeoService.placeDescription(unknown))
                .startsWith("서울 종로구 애견동반 공원. 반려동물 동반 조건 확인 중. 서울특별시 종로구 1. 가")
                .endsWith("…")
                .hasSize(SeoService.DESCRIPTION_MAX);
    }

    @Test
    @DisplayName("장소 head: 숨긴 장소는 noindex, 없는 장소·잘못된 id는 기본 제목 + noindex (대표 주소 없음)")
    void placeHeadHiddenOrMissing() {
        UUID hiddenId = UUID.randomUUID();
        Place hidden = Place.builder().id(hiddenId).name("문 닫은 곳").category("CAFE").categoryName("카페").address("서울 중구").build();
        hidden.hideFromPublicData(ZonedDateTime.now());
        given(placeRepository.findById(hiddenId)).willReturn(Optional.of(hidden));
        UUID photoId = UUID.randomUUID();
        given(placeRepository.findById(photoId)).willReturn(Optional.of(Place.builder().id(photoId).name("사진 카페").category("CAFE")
                .categoryName("카페").address("서울 중구 1").imageUrl("http://tong.visitkorea.or.kr/a.jpg").build()));

        // 장소 사진이 있으면 공유 미리보기 그림으로 (TSK-FE-052)
        assertThat(seoService.placeHead(photoId.toString()))
                .contains("<meta property=\"og:image\" content=\"http://tong.visitkorea.or.kr/a.jpg\" />",
                        "<meta property=\"og:image:alt\" content=\"사진 카페\" />")
                .doesNotContain("og:image:width");

        assertThat(seoService.placeHead(hiddenId.toString())).contains("<title>문 닫은 곳", "noindex");
        for (String missing : List.of(UUID.randomUUID().toString(), "not-a-uuid")) {
            assertThat(seoService.placeHead(missing))
                    .contains("<title>" + SeoService.DEFAULT_TITLE + "</title>", "<meta name=\"robots\" content=\"noindex\" />")
                    .doesNotContain("canonical");
        }
    }
}
