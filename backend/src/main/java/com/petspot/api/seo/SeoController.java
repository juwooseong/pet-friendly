package com.petspot.api.seo;

import com.petspot.application.seo.SeoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 검색엔진용 robots.txt·sitemap.xml. 프런트 nginx가 /robots.txt, /sitemap.xml을 이 주소로 넘긴다.
 */
@Tag(name = "SEO API", description = "검색엔진용 robots.txt·sitemap.xml")
@RestController
@RequestMapping("/api/v1/seo")
@RequiredArgsConstructor
public class SeoController {

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final SeoService seoService;

    @Operation(summary = "robots.txt")
    @GetMapping("/robots.txt")
    public ResponseEntity<String> robotsTxt() {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.TEXT_PLAIN, java.nio.charset.StandardCharsets.UTF_8))
                .body(seoService.robotsTxt());
    }

    @Operation(summary = "sitemap.xml", description = "공개 화면과 숨기지 않은 동반 장소 상세 주소 (동물병원·미용 제외)")
    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemapXml() {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.APPLICATION_XML, java.nio.charset.StandardCharsets.UTF_8))
                .body(seoService.sitemapXml());
    }
}
