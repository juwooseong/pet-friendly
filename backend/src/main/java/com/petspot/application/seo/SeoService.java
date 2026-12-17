package com.petspot.application.seo;

import com.petspot.domain.place.dto.PlaceSitemapEntry;
import com.petspot.domain.place.repository.PlaceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;

/**
 * 검색엔진용 robots.txt와 sitemap.xml을 만든다.
 * 주소는 app.frontend-base-url(운영은 https://SITE_DOMAIN)을 쓰므로 도메인을 바꾸면 .env만 고치면 된다.
 */
@Service
@Transactional(readOnly = true)
public class SeoService {

    /** 로그인해야 쓰는 화면과 계정 화면 - 검색 결과에 나올 필요가 없다. /api는 막지 않는다 (검색엔진이 장소 화면을 그릴 때 API를 부른다) */
    static final List<String> DISALLOWED_PATHS = List.of(
            "/login", "/signup", "/find-id", "/find-password", "/reset-password",
            "/mypage", "/pets", "/favorites",
            // 앱 WebView 전용 화면 (TSK-FE-046) - 웹 사용자에게는 링크하지 않는다
            "/embed/");

    /** 장소 외에 사이트맵에 넣는 공개 화면 */
    static final List<String> STATIC_PATHS = List.of("/", "/search", "/map", "/walk");

    /** 사이트맵 한 파일의 URL 상한 (sitemaps.org) */
    static final int SITEMAP_URL_LIMIT = 50_000;

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final PlaceRepository placeRepository;
    private final String baseUrl;

    public SeoService(PlaceRepository placeRepository,
                      @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.placeRepository = placeRepository;
        this.baseUrl = frontendBaseUrl.replaceAll("/+$", "");
    }

    public String robotsTxt() {
        StringBuilder sb = new StringBuilder("User-agent: *\n");
        DISALLOWED_PATHS.forEach(path -> sb.append("Disallow: ").append(path).append('\n'));
        sb.append('\n').append("Sitemap: ").append(baseUrl).append("/sitemap.xml\n");
        return sb.toString();
    }

    public String sitemapXml() {
        StringBuilder sb = new StringBuilder(1 << 20)
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        STATIC_PATHS.forEach(path -> appendUrl(sb, path, null));

        List<PlaceSitemapEntry> places = placeRepository.findSitemapEntries();
        places.stream()
                .limit(SITEMAP_URL_LIMIT - STATIC_PATHS.size())
                .forEach(place -> appendUrl(sb, "/place/" + place.id(),
                        place.updatedAt() == null ? null : place.updatedAt().withZoneSameInstant(SEOUL).toLocalDate().toString()));

        return sb.append("</urlset>\n").toString();
    }

    private void appendUrl(StringBuilder sb, String path, String lastmod) {
        sb.append("  <url><loc>").append(escapeXml(baseUrl + path)).append("</loc>");
        if (lastmod != null) {
            sb.append("<lastmod>").append(lastmod).append("</lastmod>");
        }
        sb.append("</url>\n");
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
