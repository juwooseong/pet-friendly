package com.petspot.application.seo;

import com.petspot.domain.place.dto.PlaceSitemapEntry;
import com.petspot.domain.place.repository.PlaceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class SeoServiceTest {

    private final PlaceRepository placeRepository = mock(PlaceRepository.class);
    private final SeoService seoService = new SeoService(placeRepository, "https://petspot.example/");

    @Test
    @DisplayName("robots.txt는 계정 화면만 막고 사이트맵 주소를 알린다 (끝의 / 는 한 번만)")
    void robotsTxt() {
        String robots = seoService.robotsTxt();

        assertThat(robots).startsWith("User-agent: *\n")
                .contains("Disallow: /mypage\n", "Disallow: /login\n", "Disallow: /embed/\n")
                .doesNotContain("Disallow: /api", "Disallow: /place")
                .endsWith("Sitemap: https://petspot.example/sitemap.xml\n");
    }

    @Test
    @DisplayName("sitemap.xml에 공개 화면과 장소 상세가 들어가고, 수정 시각은 서울 날짜로 쓴다")
    void sitemapXml() {
        UUID updated = UUID.randomUUID();
        UUID neverUpdated = UUID.randomUUID();
        given(placeRepository.findSitemapEntries()).willReturn(List.of(
                // UTC 12-15 16:00 = 서울 12-16 01:00
                new PlaceSitemapEntry(updated, ZonedDateTime.of(2026, 12, 15, 16, 0, 0, 0, ZoneOffset.UTC)),
                new PlaceSitemapEntry(neverUpdated, null)));

        String xml = seoService.sitemapXml();

        assertThat(xml).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .contains("<loc>https://petspot.example/</loc>", "<loc>https://petspot.example/walk</loc>")
                .contains("<url><loc>https://petspot.example/place/" + updated + "</loc><lastmod>2026-12-16</lastmod></url>")
                .contains("<url><loc>https://petspot.example/place/" + neverUpdated + "</loc></url>")
                .endsWith("</urlset>\n");
        assertThat(xml.split("<url>", -1)).hasSize(SeoService.STATIC_PATHS.size() + 2 + 1);
    }
}
