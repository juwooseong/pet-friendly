package com.petspot.application.seo;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.application.area.AreaService;
import com.petspot.domain.area.AreaAddress;
import com.petspot.domain.area.AreaType;
import com.petspot.domain.place.dto.PlaceSitemapEntry;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.place.repository.PlaceRepositoryImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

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

    /**
     * 다음 웹마스터도구 사이트 소유 확인 (petspot.kr, 2026-12-18 발급). 지우면 확인이 풀린다.
     * 도메인을 바꾸면 다음 웹마스터도구에서 새로 발급받아 바꾼다.
     */
    static final String DAUM_WEBMASTER_TOOL =
            "#DaumWebMasterTool:fc2756379cbec0142b9af02820cc427f6fc7347f787ebeefb0a5af406e20b184:51hRLgTJBLVdxbR1mhmmuw==";

    /** 장소 외에 사이트맵에 넣는 공개 화면 */
    static final List<String> STATIC_PATHS = List.of("/", "/search", "/map", "/walk");

    /** 장소 사이트맵 한 파일의 장소 수 (sitemaps.org 상한 5만, 10MB 넘지 않게 여유) */
    static final int PLACES_PER_FILE = 40_000;

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    /** index.html 기본 제목·설명과 같다. 장소를 찾지 못하면 이것을 쓴다 */
    static final String DEFAULT_TITLE = "PetSpot 펫스팟 - 애견동반 카페·숙소·공원 찾기";
    static final String DEFAULT_DESCRIPTION = "강아지와 함께 갈 수 있는 애견동반 카페·숙소·공원을 지역별로 찾아보세요. 소형견·대형견 동반 조건과 실내 동반, 마지막 확인일까지 한눈에.";

    /** 공유 미리보기 기본 그림 (index.html 기본값과 같다) */
    static final String DEFAULT_IMAGE_PATH = "/images/og-image.png";
    static final String DEFAULT_IMAGE_ALT = "웰시코기 콩이와 치즈 고양이 나비가 배낭을 메고 함께 여행하는 그림";

    /** 검색 결과에 잘리지 않을 만큼 (네이버·구글 모두 대략 이 길이까지 보여 준다) */
    static final int DESCRIPTION_MAX = 155;

    private static final Map<String, String> SIZE_LABELS = Map.of("SMALL", "소형견", "MEDIUM", "중형견", "LARGE", "대형견");

    private final PlaceRepository placeRepository;
    private final AreaService areaService;
    private final String baseUrl;

    String baseUrl() {
        return baseUrl;
    }

    public SeoService(PlaceRepository placeRepository, AreaService areaService,
                      @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.placeRepository = placeRepository;
        this.areaService = areaService;
        this.baseUrl = frontendBaseUrl.replaceAll("/+$", "");
    }

    public String robotsTxt() {
        StringBuilder sb = new StringBuilder(DAUM_WEBMASTER_TOOL).append("\n\n").append("User-agent: *\n");
        DISALLOWED_PATHS.forEach(path -> sb.append("Disallow: ").append(path).append('\n'));
        sb.append('\n').append("Sitemap: ").append(baseUrl).append("/sitemap.xml\n");
        return sb.toString();
    }

    /**
     * 사이트맵 색인 (TSK-BE-053): 공개 화면·지역 파일 하나 + 장소 파일(4만 곳씩). 장소가 5만 곳을 넘어도 된다.
     * 서치콘솔·서치어드바이저에 낸 주소(/sitemap.xml)는 그대로 이 색인이 된다.
     */
    public String sitemapIndex() {
        int placeFiles = placeFileCount(placeRepository.findSitemapEntries().size());
        StringBuilder sb = new StringBuilder()
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<sitemapindex xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        appendSitemap(sb, "/sitemap-pages.xml");
        for (int i = 1; i <= placeFiles; i++) {
            appendSitemap(sb, "/sitemap-places-" + i + ".xml");
        }
        return sb.append("</sitemapindex>\n").toString();
    }

    static int placeFileCount(int places) {
        return Math.max(1, (places + PLACES_PER_FILE - 1) / PLACES_PER_FILE);
    }

    /** 공개 화면과 지역 화면: 전국·시도·시군구 둘러보기와 장소 3곳 이상인 모음만 (ADR-022) */
    public String pagesSitemap() {
        StringBuilder sb = urlsetStart();
        STATIC_PATHS.forEach(path -> appendUrl(sb, path, null));
        appendUrl(sb, "/area", null);
        for (AreaListResponse.SidoItem sido : areaService.listAreas().sidos()) {
            String sidoPath = "/area/" + sido.slug();
            appendUrl(sb, sidoPath, null);
            sido.types().forEach(t -> appendUrl(sb, sidoPath + "/" + t.type(), null));
            for (AreaListResponse.SigunguItem sigungu : sido.sigungus()) {
                String sigunguPath = sidoPath + "/" + sigungu.slug();
                appendUrl(sb, sigunguPath, null);
                sigungu.types().forEach(t -> appendUrl(sb, sigunguPath + "/" + t.type(), null));
            }
        }
        return sb.append("</urlset>\n").toString();
    }

    /**
     * 장소 상세 사이트맵 n번째(1부터) 파일. 없는 번호면 빈 목록.
     */
    public String placesSitemap(int file) {
        StringBuilder sb = urlsetStart();
        if (file >= 1) {
            placeRepository.findSitemapEntries().stream()
                    .skip((long) (file - 1) * PLACES_PER_FILE)
                    .limit(PLACES_PER_FILE)
                    .forEach(place -> appendUrl(sb, "/place/" + place.id(),
                            place.updatedAt() == null ? null : place.updatedAt().withZoneSameInstant(SEOUL).toLocalDate().toString()));
        }
        return sb.append("</urlset>\n").toString();
    }

    private static StringBuilder urlsetStart() {
        return new StringBuilder(1 << 20)
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
    }

    private void appendSitemap(StringBuilder sb, String path) {
        sb.append("  <sitemap><loc>").append(escapeXml(baseUrl + path)).append("</loc></sitemap>\n");
    }

    /**
     * 장소 상세 화면(/place/{id})의 &lt;head&gt; 조각: 제목·설명·대표 주소·공유 미리보기 제목.
     * 프런트 nginx가 SSI로 index.html에 끼워 넣어, 자바스크립트를 실행하지 않는 검색 로봇(네이버 등)도 장소마다 다른 제목을 본다.
     * 없는 장소는 기본 제목에 noindex, 숨긴 장소는 장소 제목에 noindex.
     */
    public String placeHead(String placeId) {
        Optional<Place> found = parseUuid(placeId).flatMap(placeRepository::findById);
        if (found.isEmpty()) {
            return head(DEFAULT_TITLE, DEFAULT_DESCRIPTION, null, true);
        }
        Place place = found.get();
        boolean hidden = place.getHiddenAt() != null || place.getAdminHiddenAt() != null;
        String image = place.getImageUrl() != null && place.getImageUrl().startsWith("http") ? place.getImageUrl() : null;
        return head(placeTitle(place), placeDescription(place), baseUrl + "/place/" + place.getId(),
                hidden ? "noindex" : null, image, place.getName());
    }

    /**
     * 장소 제목 (TSK-FE-052): "콩이카페 - 서울 강남구 애견동반 카페 | PetSpot 펫스팟", 병원·미용은 "… 서울 마포구 동물병원 | …".
     * 지역 모음과 같은 지역 이름·유형 이름을 쓴다. 동반 불가로 확인된 곳([])이나 주소를 읽을 수 없으면 업종 이름으로.
     */
    static String placeTitle(Place place) {
        return place.getName() + " - " + placeKind(place) + " | PetSpot 펫스팟";
    }

    /** "서울 강남구 애견동반 카페" */
    static String placeKind(Place place) {
        Optional<AreaAddress> area = AreaAddress.parse(place.getAddress());
        Optional<AreaType> type = AreaType.fromCategory(place.getCategory());
        boolean noPets = place.getAllowedSizes() != null && place.getAllowedSizes().isEmpty();
        if (area.isPresent() && type.isPresent()) {
            String region = AreaAddress.label(area.get().sido(), area.get().sigungu());
            String kind = type.get().companion() && !noPets ? "애견동반 " + type.get().label() : type.get().label();
            return region + " " + kind;
        }
        return legacyKind(place);
    }

    private static String legacyKind(Place place) {
        String region = region(place.getAddress());
        boolean noPets = place.getAllowedSizes() != null && place.getAllowedSizes().isEmpty();
        String kind = PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(place.getCategory()) || noPets
                ? place.getCategoryName()
                : "애견동반 " + place.getCategoryName();
        return (region.isEmpty() ? "" : region + " ") + kind;
    }

    static String placeDescription(Place place) {
        List<String> parts = new ArrayList<>();
        parts.add(placeKind(place));
        if (!PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(place.getCategory())) {
            parts.add(petCondition(place));
        }
        if (place.getAddress() != null && !place.getAddress().isBlank()) {
            parts.add(place.getAddress().trim());
        }
        String text = String.join(". ", parts) + ".";
        String about = plainText(place.getDescription());
        if (!about.isEmpty()) {
            text += " " + about;
        }
        return truncate(text, DESCRIPTION_MAX);
    }

    /** 동반 조건 한 줄. 화면과 같이 미확인(null)과 "허용 크기 없음"([])을 구분한다 */
    private static String petCondition(Place place) {
        return petCondition(place.getAllowedSizes(), place.getMaxWeightLimitKg(), place.getIsIndoorAllowed());
    }

    static String petCondition(List<String> sizes, BigDecimal maxKg, Boolean indoorAllowed) {
        String condition;
        if (sizes == null) {
            condition = "반려동물 동반 조건 확인 중";
        } else if (sizes.isEmpty()) {
            condition = "반려견 동반 불가";
        } else {
            condition = sizes.stream().map(size -> SIZE_LABELS.getOrDefault(size, size))
                    .collect(Collectors.joining("·")) + " 동반 가능";
            if (maxKg != null) {
                condition += "(" + maxKg.stripTrailingZeros().toPlainString() + "kg 이하)";
            }
        }
        if (Boolean.TRUE.equals(indoorAllowed)) {
            condition += ", 실내 동반 가능";
        }
        return condition;
    }

    String head(String title, String description, String canonicalUrl, boolean noindex) {
        return head(title, description, canonicalUrl, noindex ? "noindex" : null);
    }

    String head(String title, String description, String canonicalUrl, String robots) {
        return head(title, description, canonicalUrl, robots, null, null);
    }

    /**
     * @param robots   null이면 robots 메타를 넣지 않는다
     * @param imageUrl 공유 미리보기 그림(절대 주소). null이면 사이트 기본 그림
     */
    String head(String title, String description, String canonicalUrl, String robots, String imageUrl, String imageAlt) {
        StringBuilder sb = new StringBuilder()
                .append("<title>").append(escapeXml(title)).append("</title>\n")
                .append("    <meta name=\"description\" content=\"").append(escapeXml(description)).append("\" />\n")
                .append("    <meta property=\"og:title\" content=\"").append(escapeXml(title)).append("\" />\n")
                .append("    <meta property=\"og:description\" content=\"").append(escapeXml(description)).append("\" />\n");
        String url = canonicalUrl != null ? canonicalUrl : baseUrl + "/";
        sb.append("    <meta property=\"og:url\" content=\"").append(escapeXml(url)).append("\" />\n");
        if (canonicalUrl != null) {
            sb.append("    <link rel=\"canonical\" href=\"").append(escapeXml(canonicalUrl)).append("\" />\n");
        }
        if (robots != null) {
            sb.append("    <meta name=\"robots\" content=\"").append(robots).append("\" />\n");
        }
        // 공유 미리보기 그림 (TSK-FE-052): 장소 사진이 있으면 그것, 없으면 사이트 그림 (크기를 아는 것은 사이트 그림뿐)
        if (imageUrl != null) {
            sb.append("    <meta property=\"og:image\" content=\"").append(escapeXml(imageUrl)).append("\" />\n");
            if (imageAlt != null) {
                sb.append("    <meta property=\"og:image:alt\" content=\"").append(escapeXml(imageAlt)).append("\" />\n");
            }
        } else {
            sb.append("    <meta property=\"og:image\" content=\"").append(escapeXml(baseUrl + DEFAULT_IMAGE_PATH)).append("\" />\n")
                    .append("    <meta property=\"og:image:width\" content=\"1200\" />\n")
                    .append("    <meta property=\"og:image:height\" content=\"630\" />\n")
                    .append("    <meta property=\"og:image:alt\" content=\"").append(escapeXml(DEFAULT_IMAGE_ALT)).append("\" />\n");
        }
        return sb.toString();
    }

    /** 주소 앞 두 마디 (예: "부산광역시 해운대구 ..." → "부산광역시 해운대구") */
    private static String region(String address) {
        if (address == null || address.isBlank()) {
            return "";
        }
        String[] words = address.trim().split("\\s+");
        return words.length >= 2 ? words[0] + " " + words[1] : words[0];
    }

    /** 공공데이터 소개 글의 태그(&lt;br&gt; 등)·엔티티를 지우고 공백을 한 칸으로 */
    static String plainText(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("<[^>]*>", " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replaceAll("&#?\\w+;", " ")
                .replaceAll("\\s+", " ").trim();
    }

    static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1).trim() + "…";
    }

    static Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    private void appendUrl(StringBuilder sb, String path, String lastmod) {
        sb.append("  <url><loc>").append(escapeXml(baseUrl + path)).append("</loc>");
        if (lastmod != null) {
            sb.append("<lastmod>").append(lastmod).append("</lastmod>");
        }
        sb.append("</url>\n");
    }

    static String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
