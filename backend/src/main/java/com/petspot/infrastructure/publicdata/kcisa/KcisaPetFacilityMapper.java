package com.petspot.infrastructure.publicdata.kcisa;

import com.petspot.infrastructure.publicdata.mapper.ParsedPetPolicy;
import com.petspot.infrastructure.publicdata.mapper.TourApiPetPolicyParser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 문화정보원 "전국 반려동물 동반 가능 문화시설 위치 데이터" CSV 한 행을 PetSpot 장소 값으로 바꾼다 (TSK-DATA-016, ADR-016).
 *
 * <ul>
 *   <li>대상: 반려동반여행·반려동물식당카페·반려문화시설 중 동반 가능(Y)인 행. 동물병원·약국·미용 등은 v1.2.0.</li>
 *   <li>크기: "모두 가능"·"소형"·"소형/중형"·"대형"·"10kg 이하" 등을 SMALL/MEDIUM/LARGE로. 경계는 TourAPI 파서와 같다(≤10 소형, ≤20 중형).</li>
 *   <li>제한사항(목줄·최대 n마리·케이지 등)은 TourAPI 정책 파서로 같은 규칙을 적용한다.</li>
 *   <li>근거가 없는 항목은 null(ADR-007). "정보없음"·"해당없음"·"변동"은 값이 없는 것으로 본다.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class KcisaPetFacilityMapper {

    public static final String ID_PREFIX = "kcisa:";

    static final String COL_NAME = "시설명";
    static final String COL_CATEGORY2 = "카테고리2";
    static final String COL_CATEGORY3 = "카테고리3";
    static final String COL_LAT = "위도";
    static final String COL_LON = "경도";
    static final String COL_ROAD_ADDRESS = "도로명주소";
    static final String COL_LOT_ADDRESS = "지번주소";
    static final String COL_PHONE = "전화번호";
    static final String COL_HOMEPAGE = "홈페이지";
    static final String COL_CLOSED_DAYS = "휴무일";
    static final String COL_HOURS = "운영시간";
    static final String COL_PARKING = "주차 가능여부";
    static final String COL_FEE = "입장(이용료)가격 정보";
    static final String COL_PET_ALLOWED = "반려동물 동반 가능정보";
    static final String COL_PET_ONLY = "반려동물 전용 정보";
    static final String COL_SIZE = "입장 가능 동물 크기";
    static final String COL_RESTRICTIONS = "반려동물 제한사항";
    static final String COL_INDOOR = "장소(실내) 여부";
    static final String COL_OUTDOOR = "장소(실외)여부";
    static final String COL_DESCRIPTION = "기본 정보_장소설명";
    static final String COL_PET_FEE = "애견 동반 추가 요금";
    static final String COL_WRITTEN_AT = "최종작성일";

    private static final Set<String> TARGET_CATEGORY2 = Set.of("반려동반여행", "반려동물식당카페", "반려문화시설");
    /** 값이 없는 것으로 보는 표기 */
    private static final Set<String> EMPTY_MARKERS = Set.of("정보없음", "해당없음", "없음", "변동", "-");

    private static final String SMALL = "SMALL";
    private static final String MEDIUM = "MEDIUM";
    private static final String LARGE = "LARGE";
    private static final List<String> ALL_SIZES = List.of(SMALL, MEDIUM, LARGE);

    private static final Pattern WEIGHT = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(?:kg|KG|Kg|㎏)");
    private static final Pattern LARGE_DENIED = Pattern.compile("대형견[^,]{0,6}(?:불가|제한|금지)");
    /** "야외만 반려동물 동반 가능", "실외만 동반 가능", "야외테라스만 동반 가능", "테라스와 루프탑만 동반 가능" */
    private static final Pattern OUTDOOR_ONLY = Pattern.compile("(?:야외|실외|테라스|마당)[^,]{0,8}만");
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final TourApiPetPolicyParser policyParser;

    /** CSV 행 → 장소 값. 대상이 아니거나(병원·동반 불가 등) 좌표·주소·이름이 없으면 빈 값 */
    public Optional<KcisaPlace> map(Map<String, String> row) {
        if (!TARGET_CATEGORY2.contains(get(row, COL_CATEGORY2)) || !"Y".equals(get(row, COL_PET_ALLOWED))) {
            return Optional.empty();
        }
        String[] category = mapCategory(get(row, COL_CATEGORY3));
        String name = get(row, COL_NAME);
        String address = firstPresent(get(row, COL_ROAD_ADDRESS), get(row, COL_LOT_ADDRESS));
        Double lat = parseDouble(get(row, COL_LAT));
        Double lon = parseDouble(get(row, COL_LON));
        if (category == null || name.isEmpty() || address == null || lat == null || lon == null
                || lat < 33 || lat > 39 || lon < 124 || lon > 132) {
            return Optional.empty();
        }

        String sizeText = value(get(row, COL_SIZE));
        String restrictions = value(get(row, COL_RESTRICTIONS));
        if ("제한사항 없음".equals(restrictions)) {
            restrictions = null;
        }
        BigDecimal maxWeight = findWeight(sizeText);
        List<String> sizes = mapSizes(sizeText, maxWeight, restrictions);

        ParsedPetPolicy parsed = policyParser.parseTexts(null, restrictions, null, null);
        Boolean indoor = mapIndoor(get(row, COL_INDOOR), restrictions, parsed.indoorAllowed());
        Boolean outdoor = "Y".equals(get(row, COL_OUTDOOR)) ? Boolean.TRUE : null;

        return Optional.of(new KcisaPlace(
                publicDataId(name, address),
                name,
                category[0],
                category[1],
                address,
                lat,
                lon,
                truncate(value(get(row, COL_PHONE)), 50),
                operatingHours(get(row, COL_HOURS), get(row, COL_CLOSED_DAYS), category[0]),
                value(get(row, COL_DESCRIPTION)),
                detailInfo(row),
                maxWeight,
                sizes,
                indoor,
                outdoor,
                policyDetail(parsed, sizeText, restrictions, row),
                writtenAt(get(row, COL_WRITTEN_AT))
        ));
    }

    /** 문화정보원 카테고리3 → {PetSpot 카테고리, 표시명}. TourAPI 장소와 같은 표시명을 쓴다 */
    static String[] mapCategory(String category3) {
        return switch (category3) {
            case "여행지" -> new String[]{"PARK", "관광지"};
            case "카페", "식당" -> new String[]{"CAFE", "음식점·카페"};
            case "펜션", "호텔" -> new String[]{"HOTEL", "숙박"};
            case "박물관", "미술관", "문예회관" -> new String[]{"CULTURE", "문화시설"};
            default -> null;
        };
    }

    /** CSV에 고유 ID가 없어 이름과 주소로 만든다 - 같은 파일을 다시 들여와도 같은 ID */
    static String publicDataId(String name, String address) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha.digest((name.replaceAll("\\s+", "") + "|" + address.replaceAll("\\s+", ""))
                    .getBytes(StandardCharsets.UTF_8));
            return ID_PREFIX + HexFormat.of().formatHex(hash).substring(0, 20);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<String> mapSizes(String sizeText, BigDecimal maxWeight, String restrictions) {
        List<String> sizes = null;
        if (maxWeight != null) {
            double w = maxWeight.doubleValue();
            sizes = w <= 10.0 ? List.of(SMALL) : w <= 20.0 ? List.of(SMALL, MEDIUM) : ALL_SIZES;
        } else if (sizeText != null) {
            String compact = sizeText.replace(" ", "");
            if (compact.contains("모두") || compact.equals("대형")) {
                sizes = ALL_SIZES; // "대형"은 대형견까지 받는다는 뜻으로 본다
            } else if (compact.contains("중형")) {
                sizes = List.of(SMALL, MEDIUM);
            } else if (compact.contains("소형")) {
                sizes = List.of(SMALL);
            }
        }
        if (sizes != null && sizes.contains(LARGE) && restrictions != null && LARGE_DENIED.matcher(restrictions).find()) {
            sizes = List.of(SMALL, MEDIUM);
        }
        return sizes;
    }

    /**
     * 실내 동반: 제한사항에 "야외만"·"실내 … 불가"가 있으면 false, 실내 시설(실내=Y)이면서 동반 가능이면 true, 그 밖은 null.
     */
    private Boolean mapIndoor(String indoorFlag, String restrictions, Boolean parsedIndoor) {
        if (Boolean.FALSE.equals(parsedIndoor) || (restrictions != null && OUTDOOR_ONLY.matcher(restrictions).find())) {
            return false;
        }
        return "Y".equals(indoorFlag) ? Boolean.TRUE : null;
    }

    /** TourAPI 장소와 같은 형식("이용 시간: …\n쉬는 날: …"). 숙박은 입실~퇴실 시간이라 이름을 바꾼다 */
    private String operatingHours(String hours, String closedDays, String category) {
        List<String> lines = new ArrayList<>();
        String h = value(hours);
        if (h != null) {
            lines.add(("HOTEL".equals(category) ? "입실~퇴실: " : "이용 시간: ") + h);
        }
        String c = value(closedDays);
        if (c != null) {
            lines.add("쉬는 날: " + c);
        }
        return lines.isEmpty() ? null : String.join("\n", lines);
    }

    /** TourAPI 상세 부가 정보와 같은 키 (homepage, parking, useFee) */
    private Map<String, String> detailInfo(Map<String, String> row) {
        Map<String, String> info = new LinkedHashMap<>();
        String homepage = normalizeUrl(value(get(row, COL_HOMEPAGE)));
        if (homepage != null) {
            info.put("homepage", homepage);
        }
        String parking = get(row, COL_PARKING);
        if ("Y".equals(parking)) {
            info.put("parking", "가능"); // 화면이 "주차" 이름표를 붙인다
        } else if ("N".equals(parking)) {
            info.put("parking", "불가");
        }
        String fee = value(get(row, COL_FEE));
        if (fee != null) {
            info.put("useFee", fee);
        }
        return info.isEmpty() ? null : info;
    }

    /** TourAPI 정책 상세와 같은 키. 화면에 보이는 원문은 allowedPetsText·etcText */
    private Map<String, Object> policyDetail(ParsedPetPolicy parsed, String sizeText, String restrictions,
                                             Map<String, String> row) {
        Map<String, Object> map = new LinkedHashMap<>();
        putIfPresent(map, "maxPetCount", parsed.maxPetCount());
        putIfPresent(map, "leashRequired", parsed.leashRequired());
        putIfPresent(map, "carrierRequired", parsed.carrierRequired());
        putIfPresent(map, "vaccinationRequired", parsed.vaccinationRequired());
        putIfPresent(map, "muzzleRequiredForDangerousDogs", parsed.muzzleRequiredForDangerousDogs());
        putIfPresent(map, "allowedPetsText", sizeText != null ? "입장 가능 크기: " + sizeText : null);
        putIfPresent(map, "requirementsText", restrictions);

        List<String> etc = new ArrayList<>();
        if (restrictions != null) {
            etc.add("제한 사항: " + restrictions);
        }
        String petFee = value(get(row, COL_PET_FEE));
        if (petFee != null) {
            etc.add("반려동물 동반 추가 요금: " + petFee);
        }
        if ("반려동물 전용".equals(get(row, COL_PET_ONLY))) {
            etc.add("반려동물 전용 시설");
        }
        putIfPresent(map, "etcText", etc.isEmpty() ? null : String.join("\n", etc));
        return map.isEmpty() ? null : map;
    }

    private static ZonedDateTime writtenAt(String text) {
        try {
            return text.isEmpty() ? null : LocalDate.parse(text).atStartOfDay(KOREA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String normalizeUrl(String url) {
        if (url == null) {
            return null;
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        if (url.startsWith("www.")) {
            return "https://" + url;
        }
        return null; // 그 밖의 형식은 링크로 걸지 않는다 (ADR-012: http/https만)
    }

    private static BigDecimal findWeight(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = WEIGHT.matcher(text);
        return m.find() ? new BigDecimal(m.group(1)) : null;
    }

    private static Double parseDouble(String text) {
        try {
            return text.isEmpty() ? null : Double.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String get(Map<String, String> row, String column) {
        String v = row.get(column);
        return v == null ? "" : v.trim();
    }

    /** 빈 값과 "정보없음"·"해당없음"·"없음"·"변동"은 null */
    private static String value(String text) {
        if (text == null || text.isBlank() || EMPTY_MARKERS.contains(text.trim())) {
            return null;
        }
        return text.trim();
    }

    private static String firstPresent(String a, String b) {
        return !a.isEmpty() ? a : (!b.isEmpty() ? b : null);
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
    }

    private static void putIfPresent(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    /** 장소 하나로 바꾼 문화정보원 행 */
    public record KcisaPlace(
            String publicDataId,
            String name,
            String category,
            String categoryName,
            String address,
            double latitude,
            double longitude,
            String phone,
            String operatingHours,
            String description,
            Map<String, String> detailInfo,
            BigDecimal maxWeightLimitKg,
            List<String> allowedSizes,
            Boolean indoorAllowed,
            Boolean outdoorAllowed,
            Map<String, Object> policyDetail,
            ZonedDateTime writtenAt
    ) {
    }
}
