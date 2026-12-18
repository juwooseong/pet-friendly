package com.petspot.application.seo;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.api.area.dto.AreaListResponse.TypeCount;
import com.petspot.api.area.dto.AreaPageResponse;
import com.petspot.api.area.dto.PlaceAreaResponse;
import com.petspot.application.area.AreaService;
import com.petspot.application.place.PlaceQueryService;
import com.petspot.domain.area.AreaAddress;
import com.petspot.domain.area.AreaType;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.dto.PlaceVisitSummaryDto;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.place.repository.PlaceRepositoryImpl;
import com.petspot.global.error.exception.AreaNotFoundException;
import com.petspot.global.error.exception.PlaceNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.petspot.domain.place.entity.Place;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.petspot.application.seo.SeoService.escapeXml;

/**
 * 검색 로봇이 받는 HTML (TSK-BE-052, ADR-022). 프런트 nginx가 SSI로 index.html에 끼운다:
 * 지역 모음(/area/...)의 &lt;head&gt;, 장소 상세·지역 모음의 본문(&lt;div id="app"&gt; 안 — Vue가 뜨면 화면으로 바뀐다).
 * 본문은 사람이 보는 화면과 같은 내용(제목·동반 조건·목록·링크)만 담는다 — 로봇에게만 다른 글을 보여 주지 않는다.
 */
@Service
@RequiredArgsConstructor
public class SeoPageService {

    /** 로봇용 목록에 넣는 장소 수 (모음 API 한 페이지 최대) */
    static final int BODY_PLACES = 100;
    static final String SITE = "PetSpot 펫스팟";
    static final String NOINDEX_FOLLOW = "noindex, follow";

    private static final Pattern SLUG = Pattern.compile("[a-z0-9-]{1,40}");
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Map<String, String> SIZE_SHORT = Map.of("SMALL", "소형", "MEDIUM", "중형", "LARGE", "대형");
    private static final List<String> SIZE_ORDER = List.of("SMALL", "MEDIUM", "LARGE");
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 장소 유형 → schema.org 형식 (CAFE는 음식점도 들어 있어 FoodEstablishment) */
    private static final Map<String, String> SCHEMA_TYPES = Map.of(
            "CAFE", "FoodEstablishment", "HOTEL", "LodgingBusiness", "PARK", "Park", "CULTURE", "TouristAttraction",
            "SHOPPING", "Store", "HOSPITAL", "VeterinaryCare", "SALON", "LocalBusiness");

    private final SeoService seoService;
    private final AreaService areaService;
    private final PlaceQueryService placeQueryService;
    private final PlaceRepository placeRepository;

    /** /area 뒤 주소 조각: 없음(전국) · 시도 · 시도/유형 · 시도/시군구 · 시도/시군구/유형 */
    record AreaPath(String sido, String sigungu, String type) {

        static Optional<AreaPath> parse(String path) {
            String trimmed = path == null ? "" : path.replaceAll("^/+|/+$", "");
            String[] parts = trimmed.isEmpty() ? new String[0] : trimmed.split("/");
            if (parts.length > 3) {
                return Optional.empty();
            }
            for (String part : parts) {
                if (!SLUG.matcher(part).matches()) {
                    return Optional.empty();
                }
            }
            return Optional.of(switch (parts.length) {
                case 0 -> new AreaPath(null, null, null);
                case 1 -> new AreaPath(parts[0], null, null);
                case 2 -> AreaType.fromSlug(parts[1]).isPresent()
                        ? new AreaPath(parts[0], null, parts[1])
                        : new AreaPath(parts[0], parts[1], null);
                default -> new AreaPath(parts[0], parts[1], parts[2]);
            });
        }

        boolean collection() {
            return type != null;
        }

        String url() {
            StringBuilder sb = new StringBuilder("/area");
            for (String part : new String[]{sido, sigungu, type}) {
                if (part != null) {
                    sb.append('/').append(part);
                }
            }
            return sb.toString();
        }
    }

    // ---------------------------------------------------------------- 지역 모음 head

    public String areaHead(String path) {
        Optional<AreaPath> parsed = AreaPath.parse(path);
        if (parsed.isEmpty()) {
            return notFoundHead();
        }
        AreaPath area = parsed.get();
        String canonical = seoService.baseUrl() + area.url();
        if (area.collection()) {
            Optional<AreaPageResponse> page = findPage(area, BODY_PLACES);
            if (page.isEmpty()) {
                return notFoundHead();
            }
            AreaPageResponse p = page.get();
            return seoService.head(heading(p) + " | " + SITE, collectionDescription(p), canonical,
                    p.indexable() ? null : NOINDEX_FOLLOW)
                    + jsonLd(List.of(breadcrumbJson(collectionCrumbs(p), heading(p)), itemListJson(p, canonical)));
        }
        Optional<Hub> hub = findHub(area);
        if (hub.isEmpty()) {
            return notFoundHead();
        }
        Hub h = hub.get();
        return seoService.head(h.heading() + " | " + SITE, hubDescription(h), canonical, null)
                + jsonLd(List.of(breadcrumbJson(hubCrumbs(h), h.heading())));
    }

    private String notFoundHead() {
        return seoService.head(SeoService.DEFAULT_TITLE, SeoService.DEFAULT_DESCRIPTION, null, NOINDEX_FOLLOW);
    }

    // ---------------------------------------------------------------- 지역 모음 본문

    public String areaBody(String path) {
        Optional<AreaPath> parsed = AreaPath.parse(path);
        if (parsed.isEmpty()) {
            return "";
        }
        AreaPath area = parsed.get();
        if (area.collection()) {
            return findPage(area, BODY_PLACES).map(this::collectionBody).orElse("");
        }
        return findHub(area).map(this::hubBody).orElse("");
    }

    private Optional<AreaPageResponse> findPage(AreaPath area, int size) {
        try {
            return Optional.of(areaService.getArea(area.sido(), area.sigungu(), area.type(), 0, size));
        } catch (AreaNotFoundException e) {
            return Optional.empty();
        }
    }

    private String collectionBody(AreaPageResponse page) {
        Html html = new Html();
        html.crumbs(collectionCrumbs(page));
        html.tag("h1", heading(page));
        return collectionRest(html, page);
    }

    private static List<String[]> collectionCrumbs(AreaPageResponse page) {
        List<String[]> crumbs = new ArrayList<>();
        crumbs.add(new String[]{"홈", "/"});
        crumbs.add(new String[]{"지역", "/area"});
        crumbs.add(new String[]{page.sido().label(), "/area/" + page.sido().slug()});
        if (page.sigungu() != null) {
            crumbs.add(new String[]{sigunguShort(page.sido().label(), page.sigungu()), "/area/" + page.sido().slug() + "/" + page.sigungu().slug()});
        }
        crumbs.add(new String[]{page.type().label(), null});
        return crumbs;
    }

    private String collectionRest(Html html, AreaPageResponse page) {
        List<String> chips = summaryTexts(page);
        if (!chips.isEmpty()) {
            html.open("ul");
            chips.forEach(chip -> html.tag("li", chip));
            html.close("ul");
        }

        html.open("ol");
        for (PlaceSearchResponseDto place : page.places().getContent()) {
            List<String> parts = new ArrayList<>();
            parts.add(place.getCategoryName());
            Optional.ofNullable(sizeText(place.getAllowedSizes(), page.type().companion())).ifPresent(parts::add);
            if (place.getAddress() != null) {
                parts.add(place.getAddress().trim());
            }
            parts.add(lastChecked(place));
            html.raw("<li>").link("/place/" + place.getId(), place.getName())
                    .raw(" — ").text(String.join(" · ", parts)).raw("</li>\n");
        }
        html.close("ol");
        long rest = page.places().getTotalElements() - page.places().getContent().size();
        if (rest > 0) {
            html.tag("p", "외 " + rest + "곳은 화면에서 더 볼 수 있어요.");
        }

        String regionPath = "/area/" + page.sido().slug() + (page.sigungu() == null ? "" : "/" + page.sigungu().slug());
        if (!page.otherTypes().isEmpty()) {
            html.tag("h2", page.label() + "의 다른 장소");
            html.open("ul");
            page.otherTypes().forEach(t -> html.raw("<li>").link(regionPath + "/" + t.type(), t.label() + " " + t.count() + "곳").raw("</li>\n"));
            html.close("ul");
        }
        if (!page.nearby().isEmpty()) {
            html.tag("h2", (page.sigungu() == null ? page.sido().label() : "근처") + " " + typePhrase(page.type()));
            html.open("ul");
            page.nearby().forEach(link -> html.raw("<li>")
                    .link("/area/" + link.sido() + "/" + link.sigungu() + "/" + page.type().slug(), link.label() + " " + link.count() + "곳")
                    .raw("</li>\n"));
            html.close("ul");
        }
        List<String[]> faq = faq(page);
        if (!faq.isEmpty()) {
            html.tag("h2", "자주 묻는 질문");
            html.open("dl");
            faq.forEach(item -> html.tag("dt", item[0]).tag("dd", item[1]));
            html.close("dl");
        }
        html.tag("p", "동반 조건은 바뀔 수 있어요. 가기 전에 한 번 더 확인해요.");
        return html.wrap();
    }

    // ---------------------------------------------------------------- 둘러보기 (전국·시도·시군구)

    /** sigungu가 있으면 그 시군구, sido만 있으면 시도, 둘 다 없으면 전국 */
    record Hub(AreaListResponse list, AreaListResponse.SidoItem sido, AreaListResponse.SigunguItem sigungu) {

        String heading() {
            if (sigungu != null) {
                return sigungu.label() + " 애견동반 장소";
            }
            if (sido != null) {
                return sido.label() + " 애견동반 장소";
            }
            return "지역별 애견동반 장소";
        }

        List<TypeCount> types() {
            return sigungu != null ? sigungu.types() : sido != null ? sido.types() : List.of();
        }
    }

    private Optional<Hub> findHub(AreaPath area) {
        AreaListResponse list = areaService.listAreas();
        if (area.sido() == null) {
            return Optional.of(new Hub(list, null, null));
        }
        Optional<AreaListResponse.SidoItem> sido = list.sidos().stream().filter(s -> s.slug().equals(area.sido())).findFirst();
        if (sido.isEmpty()) {
            return Optional.empty();
        }
        if (area.sigungu() == null) {
            return Optional.of(new Hub(list, sido.get(), null));
        }
        return sido.get().sigungus().stream().filter(s -> s.slug().equals(area.sigungu())).findFirst()
                .map(sigungu -> new Hub(list, sido.get(), sigungu));
    }

    private String hubDescription(Hub hub) {
        if (hub.sido() == null) {
            return "시도·시군구별로 반려견과 함께 갈 수 있는 카페·숙소·공원·문화시설과 동물병원·애견미용을 모았어요. 동반 조건과 마지막 확인일을 한눈에.";
        }
        String where = hub.sigungu() != null ? hub.sigungu().label() : hub.sido().label();
        String kinds = hub.types().stream().map(t -> t.label() + " " + t.count() + "곳").collect(Collectors.joining(", "));
        return SeoService.truncate(where + "에서 반려견과 함께 갈 수 있는 곳: " + kinds + ". 동반 조건과 마지막 확인일을 한눈에.",
                SeoService.DESCRIPTION_MAX);
    }

    private String hubBody(Hub hub) {
        Html html = new Html();
        html.crumbs(hubCrumbs(hub));
        html.tag("h1", hub.heading());
        return hubRest(html, hub);
    }

    private static List<String[]> hubCrumbs(Hub hub) {
        List<String[]> crumbs = new ArrayList<>();
        crumbs.add(new String[]{"홈", "/"});
        if (hub.sido() == null) {
            crumbs.add(new String[]{"지역", null});
        } else {
            crumbs.add(new String[]{"지역", "/area"});
            if (hub.sigungu() == null) {
                crumbs.add(new String[]{hub.sido().label(), null});
            } else {
                crumbs.add(new String[]{hub.sido().label(), "/area/" + hub.sido().slug()});
                crumbs.add(new String[]{sigunguShort(hub.sido().label(), hub.sigungu().name(), hub.sigungu().label()), null});
            }
        }
        return crumbs;
    }

    private String hubRest(Html html, Hub hub) {

        if (hub.sido() == null) {
            html.open("ul");
            hub.list().sidos().forEach(s -> html.raw("<li>").link("/area/" + s.slug(), s.label() + " 애견동반 장소").raw("</li>\n"));
            html.close("ul");
            return html.wrap();
        }
        String regionPath = "/area/" + hub.sido().slug() + (hub.sigungu() == null ? "" : "/" + hub.sigungu().slug());
        String where = hub.sigungu() != null ? hub.sigungu().label() : hub.sido().label() + " 전체";
        html.tag("h2", where);
        html.open("ul");
        hub.types().forEach(t -> html.raw("<li>").link(regionPath + "/" + t.type(), t.label() + " " + t.count() + "곳").raw("</li>\n"));
        html.close("ul");
        if (hub.sigungu() == null && !hub.sido().sigungus().isEmpty()) {
            html.tag("h2", "시·군·구별로 보기");
            html.open("ul");
            for (AreaListResponse.SigunguItem s : hub.sido().sigungus()) {
                String base = "/area/" + hub.sido().slug() + "/" + s.slug();
                html.raw("<li>").link(base, sigunguShort(hub.sido().label(), s.name(), s.label()));
                s.types().forEach(t -> html.raw(" · ").link(base + "/" + t.type(), t.label() + " " + t.count()));
                html.raw("</li>\n");
            }
            html.close("ul");
        }
        return html.wrap();
    }

    // ---------------------------------------------------------------- 장소 상세 head (구조화 데이터)

    /** 기존 head(SeoService) + 구조화 데이터(장소·지역 경로). 숨긴·없는 장소는 구조화 데이터 없이 */
    public String placeHead(String placeId) {
        String head = seoService.placeHead(placeId);
        Optional<Place> place = SeoService.parseUuid(placeId).flatMap(placeRepository::findById)
                .filter(p -> p.getHiddenAt() == null && p.getAdminHiddenAt() == null);
        if (place.isEmpty()) {
            return head;
        }
        List<Map<String, Object>> graph = new ArrayList<>();
        graph.add(placeJson(place.get()));
        areaService.placeArea(place.get().getId())
                .ifPresent(area -> graph.add(breadcrumbJson(placeCrumbs(area), place.get().getName())));
        return head + jsonLd(graph);
    }

    private Map<String, Object> placeJson(Place place) {
        String url = seoService.baseUrl() + "/place/" + place.getId();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("@type", SCHEMA_TYPES.getOrDefault(place.getCategory(), "Place"));
        json.put("@id", url + "#place");
        json.put("name", place.getName());
        json.put("url", url);
        if (place.getAddress() != null && !place.getAddress().isBlank()) {
            json.put("address", postalAddress(place.getAddress().trim()));
        }
        if (place.getLatitude() != null && place.getLongitude() != null) {
            json.put("geo", Map.of("@type", "GeoCoordinates", "latitude", place.getLatitude(), "longitude", place.getLongitude()));
        }
        if (place.getPhone() != null && !place.getPhone().isBlank()) {
            json.put("telephone", place.getPhone().trim());
        }
        if (place.getImageUrl() != null && place.getImageUrl().startsWith("http")) {
            json.put("image", place.getImageUrl());
        }
        // 평점은 리뷰가 있을 때만 (ADR-022)
        if (place.getReviewCount() != null && place.getReviewCount() > 0 && place.getRating() != null) {
            Map<String, Object> rating = new LinkedHashMap<>();
            rating.put("@type", "AggregateRating");
            rating.put("ratingValue", place.getRating().stripTrailingZeros().toPlainString());
            rating.put("reviewCount", place.getReviewCount());
            rating.put("bestRating", 5);
            json.put("aggregateRating", rating);
        }
        if ("HOTEL".equals(place.getCategory()) && place.getAllowedSizes() != null) {
            json.put("petsAllowed", !place.getAllowedSizes().isEmpty());
        }
        return json;
    }

    /**
     * 주소를 칸으로 나눈다 (리치 결과 테스트 권장 칸): 시도는 주소에 적힌 그대로("광주광역시"), 시군구는 지역 모음과 같은 규칙.
     * 주소를 읽을 수 없으면 한 줄 주소만.
     */
    static Map<String, Object> postalAddress(String address) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("@type", "PostalAddress");
        json.put("streetAddress", address);
        AreaAddress.parse(address).ifPresent(area -> {
            json.put("addressRegion", address.split("\\s+")[0]);
            if (area.sigungu() != null) {
                json.put("addressLocality", area.sigungu());
            }
        });
        json.put("addressCountry", "KR");
        return json;
    }

    /** 경로의 마지막 칸(링크 없음)은 이 화면 자신 */
    private Map<String, Object> breadcrumbJson(List<String[]> crumbs, String currentName) {
        List<Map<String, Object>> items = new ArrayList<>();
        int position = 1;
        for (String[] crumb : crumbs) {
            if (crumb[1] == null) {
                continue;
            }
            items.add(listItem(position++, crumb[0], seoService.baseUrl() + crumb[1]));
        }
        Map<String, Object> current = new LinkedHashMap<>();
        current.put("@type", "ListItem");
        current.put("position", position);
        current.put("name", currentName);
        items.add(current);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("@type", "BreadcrumbList");
        json.put("itemListElement", items);
        return json;
    }

    private Map<String, Object> itemListJson(AreaPageResponse page, String canonical) {
        List<Map<String, Object>> items = new ArrayList<>();
        int position = 1;
        for (PlaceSearchResponseDto place : page.places().getContent()) {
            items.add(listItem(position++, place.getName(), seoService.baseUrl() + "/place/" + place.getId()));
        }
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("@type", "ItemList");
        json.put("@id", canonical + "#list");
        json.put("name", heading(page));
        json.put("numberOfItems", page.summary().total());
        json.put("itemListElement", items);
        return json;
    }

    private static Map<String, Object> listItem(int position, String name, String url) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("@type", "ListItem");
        item.put("position", position);
        item.put("name", name);
        item.put("item", url);
        return item;
    }

    /** &lt;script&gt; 안이라 "&lt;/"를 끊어 쓴다 (이름에 &lt;/script&gt;가 들어와도 깨지지 않게) */
    static String jsonLd(List<Map<String, Object>> graph) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("@context", "https://schema.org");
        root.put("@graph", graph);
        try {
            return "    <script type=\"application/ld+json\">" + JSON.writeValueAsString(root).replace("</", "<\\/") + "</script>\n";
        } catch (JsonProcessingException e) {
            return "";
        }
    }

    // ---------------------------------------------------------------- 장소 상세 본문

    /** 숨긴 장소·없는 장소는 빈 본문(head는 noindex) */
    public String placeBody(String placeId) {
        Optional<UUID> id = SeoService.parseUuid(placeId);
        boolean visible = id.flatMap(placeRepository::findById)
                .filter(p -> p.getHiddenAt() == null && p.getAdminHiddenAt() == null).isPresent();
        if (!visible) {
            return "";
        }
        PlaceSearchResponseDto place;
        Optional<PlaceAreaResponse> area;
        try {
            place = placeQueryService.getPlaceDetail(id.get());
            area = areaService.placeArea(id.get());
        } catch (PlaceNotFoundException e) {
            return "";
        }
        Html html = new Html();
        area.ifPresent(a -> html.crumbs(placeCrumbs(a)));
        html.tag("h1", place.getName());
        html.tag("p", place.getCategoryName());

        boolean service = PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(place.getCategory());
        html.open("dl");
        if (!service) {
            html.tag("dt", "반려동물 동반 조건")
                    .tag("dd", SeoService.petCondition(place.getAllowedSizes(), place.getMaxWeightLimitKg(), place.getIsIndoorAllowed()));
        }
        if (place.getAddress() != null && !place.getAddress().isBlank()) {
            html.tag("dt", "주소").tag("dd", place.getAddress().trim());
        }
        if (place.getPhone() != null && !place.getPhone().isBlank()) {
            html.tag("dt", "전화").tag("dd", place.getPhone().trim());
        }
        if (place.getOperatingHours() != null && !place.getOperatingHours().isBlank()) {
            html.tag("dt", "운영 시간").tag("dd", SeoService.truncate(SeoService.plainText(place.getOperatingHours()), 300));
        }
        html.tag("dt", "마지막 확인").tag("dd", lastChecked(place).replaceFirst("^마지막 확인 ", "") + (place.isStale() ? " (1년 넘게 확인되지 않은 정보예요)" : ""));
        visitText(place.getVisitSummary()).ifPresent(text -> html.tag("dt", "방문자 기록").tag("dd", text));
        html.close("dl");

        area.filter(a -> a.count() > 0).ifPresent(a -> {
            String where = a.sigungu() != null ? a.sigungu().label() : a.sido().label();
            String path = "/area/" + a.sido().slug() + (a.sigungu() == null ? "" : "/" + a.sigungu().slug()) + "/" + a.type().slug();
            html.raw("<p>").link(path, where + " " + typePhrase(a.type()) + " " + a.count() + "곳 더 보기").raw("</p>\n");
        });
        html.tag("p", "동반 조건은 바뀔 수 있어요. 가기 전에 한 번 더 확인해요.");
        return html.wrap();
    }

    private static List<String[]> placeCrumbs(PlaceAreaResponse area) {
        List<String[]> crumbs = new ArrayList<>();
        crumbs.add(new String[]{"홈", "/"});
        crumbs.add(new String[]{area.sido().label(), "/area/" + area.sido().slug()});
        String typeBase = "/area/" + area.sido().slug();
        if (area.sigungu() != null) {
            typeBase += "/" + area.sigungu().slug();
            crumbs.add(new String[]{sigunguShort(area.sido().label(), area.sigungu()), typeBase});
        }
        crumbs.add(new String[]{area.type().label(), typeBase + "/" + area.type().slug()});
        return crumbs;
    }

    // ---------------------------------------------------------------- 글 (프런트 utils/area.ts와 같은 규칙)

    static String typePhrase(AreaPageResponse.TypeInfo type) {
        return type.companion() ? "애견동반 " + type.label() : type.label();
    }

    static String heading(AreaPageResponse page) {
        return page.label() + " " + typePhrase(page.type()) + " " + page.summary().total() + "곳";
    }

    static String sigunguShort(String sidoLabel, AreaPageResponse.Region sigungu) {
        return sigunguShort(sidoLabel, sigungu.name(), sigungu.label());
    }

    /** "강남구", 전남광주의 옛 광주 구는 "광주 서구" */
    static String sigunguShort(String sidoLabel, String name, String label) {
        return label.startsWith(sidoLabel + " ") ? name : label;
    }

    static List<String> summaryTexts(AreaPageResponse page) {
        AreaPageResponse.Summary s = page.summary();
        List<String> texts = new ArrayList<>();
        if (page.type().companion()) {
            addIf(texts, s.largeOk(), "대형견 가능 %d곳");
            addIf(texts, s.smallOnly(), "소형견만 %d곳");
            addIf(texts, s.indoorOk(), "실내 가능 %d곳");
            addIf(texts, s.sizeUnknown(), "크기 정보 없음 %d곳");
        }
        addIf(texts, s.recentlyConfirmed(), "한 달 안 방문자 확인 %d곳");
        return texts;
    }

    private static void addIf(List<String> texts, long count, String format) {
        if (count > 0) {
            texts.add(String.format(format, count));
        }
    }

    private static String collectionDescription(AreaPageResponse page) {
        String chips = String.join(", ", summaryTexts(page));
        String text = page.label() + "에서 " + (page.type().companion() ? "반려견과 함께 갈 수 있는 " : "")
                + page.type().label() + " " + page.summary().total() + "곳"
                + (chips.isEmpty() ? "" : ": " + chips) + ". 동반 조건과 마지막 확인일을 한눈에.";
        return SeoService.truncate(text, SeoService.DESCRIPTION_MAX);
    }

    /** 받침이 있으면 "이", 없으면 "가" */
    static String subjectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < 0xAC00 || last > 0xD7A3) {
            return "가";
        }
        return (last - 0xAC00) % 28 == 0 ? "가" : "이";
    }

    static List<String[]> faq(AreaPageResponse page) {
        AreaPageResponse.Summary s = page.summary();
        AreaPageResponse.TypeInfo type = page.type();
        if (!type.companion()) {
            return List.of();
        }
        String where = page.label() + " " + typePhrase(type);
        List<String[]> items = new ArrayList<>();
        items.add(new String[]{
                page.label() + "에서 대형견과 갈 수 있는 " + type.label() + subjectParticle(type.label()) + " 있나요?",
                s.largeOk() > 0
                        ? where + " " + s.total() + "곳 중 " + s.largeOk() + "곳이 대형견 동반 가능으로 알려져 있어요."
                        : where + " " + s.total() + "곳 중 대형견 동반이 확인된 곳은 아직 없어요."});
        items.add(new String[]{
                "실내까지 같이 들어갈 수 있나요?",
                s.indoorOk() > 0
                        ? s.indoorOk() + "곳이 실내 동반 가능으로 확인됐어요. 나머지는 야외만 되거나 정보가 없어요."
                        : "실내 동반이 확인된 곳은 아직 없어요. 야외 자리만 되는 곳이 많아요."});
        if (s.sizeUnknown() > 0) {
            items.add(new String[]{"크기 정보가 없는 곳은 어떻게 하나요?",
                    s.sizeUnknown() + "곳은 받는 크기가 알려지지 않았어요. 가기 전에 전화로 확인해 주세요."});
        }
        return items;
    }

    static String sizeText(List<String> sizes, boolean companion) {
        if (!companion || (sizes != null && sizes.isEmpty())) {
            return null;
        }
        if (sizes == null) {
            return "크기 정보 없음";
        }
        return SIZE_ORDER.stream().filter(sizes::contains).map(SIZE_SHORT::get).collect(Collectors.joining("·")) + "견 가능";
    }

    static String lastChecked(PlaceSearchResponseDto place) {
        ZonedDateTime at = place.getLastCheckedAt();
        if (at == null) {
            return "마지막 확인일 정보 없음";
        }
        String by = "VISITOR".equals(place.getLastCheckedBy()) ? "방문자 확인" : "공식 정보";
        return "마지막 확인 " + at.withZoneSameInstant(SEOUL).toLocalDate() + " · " + by;
    }

    static Optional<String> visitText(PlaceVisitSummaryDto visits) {
        if (visits == null || visits.count() == 0) {
            return Optional.empty();
        }
        String sizes = SIZE_ORDER.stream()
                .filter(size -> visits.sizeCounts().getOrDefault(size, 0L) > 0)
                .map(size -> SIZE_SHORT.get(size) + " " + visits.sizeCounts().get(size))
                .collect(Collectors.joining("·"));
        StringBuilder sb = new StringBuilder("같이 다녀왔어요 ").append(visits.count()).append("건");
        if (!sizes.isEmpty()) {
            sb.append(" (").append(sizes).append(')');
        }
        if (visits.indoorYes() > 0) {
            sb.append(", 실내에 함께 들어감 ").append(visits.indoorYes()).append("건");
        }
        return Optional.of(sb.toString());
    }

    /** 이스케이프를 빠뜨리지 않게 글은 text()/tag()로만 넣는다 */
    static final class Html {
        private final StringBuilder sb = new StringBuilder();

        Html raw(String markup) {
            sb.append(markup);
            return this;
        }

        Html text(String text) {
            sb.append(escapeXml(text));
            return this;
        }

        Html tag(String name, String text) {
            sb.append('<').append(name).append('>').append(escapeXml(text)).append("</").append(name).append(">\n");
            return this;
        }

        Html open(String name) {
            sb.append('<').append(name).append(">\n");
            return this;
        }

        Html close(String name) {
            sb.append("</").append(name).append(">\n");
            return this;
        }

        Html link(String href, String text) {
            sb.append("<a href=\"").append(escapeXml(href)).append("\">").append(escapeXml(text)).append("</a>");
            return this;
        }

        Html crumbs(List<String[]> crumbs) {
            sb.append("<nav aria-label=\"지역 경로\">");
            for (int i = 0; i < crumbs.size(); i++) {
                if (i > 0) {
                    sb.append(" › ");
                }
                String[] crumb = crumbs.get(i);
                if (crumb[1] == null) {
                    text(crumb[0]);
                } else {
                    link(crumb[1], crumb[0]);
                }
            }
            sb.append("</nav>\n");
            return this;
        }

        /** Vue가 뜨기 전 잠깐 보이는 글이라 읽을 수 있게만 꾸민다 */
        String wrap() {
            return "<main data-seo-body style=\"max-width:42rem;margin:0 auto;padding:1rem;font-family:sans-serif;"
                    + "line-height:1.6;color:#44403c\">\n" + sb + "</main>\n";
        }
    }
}
