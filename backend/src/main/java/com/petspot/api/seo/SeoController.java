package com.petspot.api.seo;

import com.petspot.application.seo.SeoPageService;
import com.petspot.application.seo.SeoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 검색엔진용 robots.txt·sitemap.xml·장소 화면 &lt;head&gt;. 프런트 nginx가 /robots.txt, /sitemap.xml을 이 주소로 넘기고,
 * /place/{id} 화면의 index.html에 place-head를 SSI로 끼워 넣는다.
 */
@Tag(name = "SEO API", description = "검색엔진용 robots.txt·sitemap.xml·장소 화면 head")
@RestController
@RequestMapping("/api/v1/seo")
@RequiredArgsConstructor
public class SeoController {

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final SeoService seoService;
    private final SeoPageService seoPageService;

    @Operation(summary = "robots.txt")
    @GetMapping("/robots.txt")
    public ResponseEntity<String> robotsTxt() {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.TEXT_PLAIN, java.nio.charset.StandardCharsets.UTF_8))
                .body(seoService.robotsTxt());
    }

    @Operation(summary = "sitemap.xml (색인)", description = "sitemap-pages.xml + sitemap-places-N.xml (TSK-BE-053)")
    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemapIndex() {
        return xml(seoService.sitemapIndex());
    }

    @Operation(summary = "공개 화면·지역 사이트맵", description = "공개 화면, 지역 둘러보기, 장소 3곳 이상인 지역 모음")
    @GetMapping("/sitemap-pages.xml")
    public ResponseEntity<String> pagesSitemap() {
        return xml(seoService.pagesSitemap());
    }

    @Operation(summary = "장소 사이트맵 N번째", description = "숨기지 않은 동반 장소 상세(동물병원·미용 제외), 4만 곳씩")
    @GetMapping("/sitemap-places-{file}.xml")
    public ResponseEntity<String> placesSitemap(@PathVariable int file) {
        return xml(seoService.placesSitemap(file));
    }

    private static ResponseEntity<String> xml(String body) {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.APPLICATION_XML, java.nio.charset.StandardCharsets.UTF_8))
                .body(body);
    }

    @Operation(summary = "장소 화면 head 조각", description = "제목·설명·대표 주소(canonical)·공유 미리보기. 없는 장소도 200(기본 제목 + noindex)")
    @GetMapping("/place-head/{placeId}")
    public ResponseEntity<String> placeHead(@PathVariable String placeId) {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .body(seoPageService.placeHead(placeId));
    }

    @Operation(summary = "장소 화면 본문 조각 (TSK-BE-052)",
            description = "로봇용 본문: 지역 경로·이름·동반 조건·주소·전화·운영 시간·마지막 확인·방문자 기록·지역 모음 링크. 숨긴·없는 장소는 빈 본문")
    @GetMapping("/place-body/{placeId}")
    public ResponseEntity<String> placeBody(@PathVariable String placeId) {
        return html(seoPageService.placeBody(placeId));
    }

    @Operation(summary = "지역 모음 head 조각 (TSK-BE-052)",
            description = "path는 /area 뒤 (예: /seoul/gangnam-gu/cafe, 비면 전국). 3곳 미만 모음·없는 지역은 noindex, follow")
    @GetMapping("/area-head")
    public ResponseEntity<String> areaHead(@RequestParam(defaultValue = "") String path) {
        return html(seoPageService.areaHead(path));
    }

    @Operation(summary = "지역 모음 본문 조각 (TSK-BE-052)", description = "모음: 제목·조건 요약·장소 100곳·다른 유형·근처·자주 묻는 질문, 둘러보기: 링크. 없는 지역은 빈 본문")
    @GetMapping("/area-body")
    public ResponseEntity<String> areaBody(@RequestParam(defaultValue = "") String path) {
        return html(seoPageService.areaBody(path));
    }

    private static ResponseEntity<String> html(String body) {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .body(body);
    }
}
