package com.petspot.infrastructure.publicdata.walk;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 한국환경공단 에어코리아 (TSK-BE-042, ADR-017): 측정소 목록과 전국 실시간 측정값.
 *
 * <p>2026-12-09 실제 호출로 확인:
 * <ul>
 *   <li>측정소 목록 {@code MsrstnInfoInqireSvc/getMsrstnList}: 674곳, {@code dmX} = 위도, {@code dmY} = 경도. 측정소 이름은 겹치지 않는다.</li>
 *   <li>실시간 {@code ArpltnInforInqireSvc/getCtprvnRltmMesureDnsty?sidoName=전국}: 한 번에 674행.
 *       {@code pm10Value}·{@code pm25Value}는 점검 중이면 "-", 등급({@code pm10Grade}·{@code pm25Grade}, 1~4)은 null일 수 있다(147곳).</li>
 * </ul>
 */
@Slf4j
@Component
public class AirKoreaClient {

    private static final String STATION_API = "에어코리아 측정소정보 API";
    private static final String MEASURE_API = "에어코리아 대기오염정보 API";
    private static final String FORECAST_API = "에어코리아 미세먼지 예보 API";
    /** 전국 측정소가 674곳이라 한 번에 받는다 */
    private static final int ROWS = 1000;
    /**
     * 전국 실시간 측정값은 응답이 2~30초로 들쭉날쭉하다(2026-12-18 확인, 30초면 data.go.kr이 504).
     * 사용자 요청이 아니라 매시 미리 받는 작업(WalkIndexService.refreshMeasurements)에서 부르므로 길게 기다린다.
     */
    static final int MEASURE_READ_TIMEOUT_MS = 25_000;

    private final RestClient restClient;
    private final RestClient measureClient;

    @Value("${public-data.tour-api.service-key:test-service-key}")
    private String serviceKey;

    @Value("${public-data.air-korea.base-url:https://apis.data.go.kr/B552584}")
    private String baseUrl;

    @Autowired
    public AirKoreaClient(RestClient.Builder restClientBuilder) {
        this.restClient = DataGoKrJson.buildClient(restClientBuilder);
        this.measureClient = DataGoKrJson.buildClient(restClientBuilder, MEASURE_READ_TIMEOUT_MS);
    }

    AirKoreaClient(RestClient restClient, String serviceKey, String baseUrl) {
        this.restClient = restClient;
        this.measureClient = restClient;
        this.serviceKey = serviceKey;
        this.baseUrl = baseUrl;
    }

    /** 위경도가 있는 측정소 목록 */
    public List<Station> fetchStations() {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/MsrstnInfoInqireSvc/getMsrstnList")
                .queryParam("serviceKey", DataGoKrJson.encodeKey(serviceKey))
                .queryParam("returnType", "json")
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", ROWS)
                .build(true).toUri();
        JsonNode response = DataGoKrJson.call(restClient, uri, STATION_API, serviceKey);
        List<Station> stations = new ArrayList<>();
        for (JsonNode item : DataGoKrJson.items(response.path("body").path("items"))) {
            Double lat = DataGoKrJson.number(item.path("dmX"));
            Double lon = DataGoKrJson.number(item.path("dmY"));
            String name = item.path("stationName").asText("");
            if (lat != null && lon != null && !name.isBlank()) {
                stations.add(new Station(name, lat, lon, AirForecastRegion.of(item.path("addr").asText(""))));
            }
        }
        log.info("[AIRKOREA] stations={}", stations.size());
        return stations;
    }

    /** 전국 실시간 측정값, 측정소 이름별 */
    public Map<String, Measurement> fetchNationwide() {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/ArpltnInforInqireSvc/getCtprvnRltmMesureDnsty")
                .queryParam("serviceKey", DataGoKrJson.encodeKey(serviceKey))
                .queryParam("returnType", "json")
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", ROWS)
                .queryParam("sidoName", URLEncoder.encode("전국", StandardCharsets.UTF_8))
                .queryParam("ver", "1.0")
                .build(true).toUri();
        JsonNode response = DataGoKrJson.call(measureClient, uri, MEASURE_API, serviceKey);
        Map<String, Measurement> measurements = new HashMap<>();
        for (JsonNode item : DataGoKrJson.items(response.path("body").path("items"))) {
            String name = item.path("stationName").asText("");
            if (name.isBlank()) {
                continue;
            }
            measurements.put(name, new Measurement(
                    name,
                    toInteger(DataGoKrJson.number(item.path("pm10Value"))),
                    toInteger(DataGoKrJson.number(item.path("pm25Value"))),
                    toInteger(DataGoKrJson.number(item.path("pm10Grade"))),
                    toInteger(DataGoKrJson.number(item.path("pm25Grade"))),
                    item.path("dataTime").asText(null)));
        }
        log.info("[AIRKOREA] measurements={}", measurements.size());
        return measurements;
    }

    /**
     * 미세먼지 예보 {@code ArpltnInforInqireSvc/getMinuDustFrcstDspth} (TSK-BE-043). 실시간 측정값과 같은 서비스라 추가 신청이 없다.
     *
     * <p>2026-12-09 실제 호출로 확인: 05·11·17·23시 발표, 발표마다 PM10·PM25(·O3) 줄이 예보 날짜({@code informData})별로 온다.
     * {@code informGrade}는 "서울 : 좋음,제주 : 좋음,…,경기남부 : 좋음,경기북부 : 좋음,인천 : 좋음" (19개 권역),
     * {@code dataTime}은 "2026-12-09 17시 발표". 모레 예보는 17시 발표부터 온다.
     *
     * @param searchDate 발표한 날
     * @return 예보 날짜 → 권역 → PM10·PM2.5 중 나쁜 등급(1~4). 같은 날짜는 가장 늦은 발표를 쓴다. 발표가 없으면 빈 맵
     */
    public Map<LocalDate, Map<String, Integer>> fetchDustForecast(LocalDate searchDate) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/ArpltnInforInqireSvc/getMinuDustFrcstDspth")
                .queryParam("serviceKey", DataGoKrJson.encodeKey(serviceKey))
                .queryParam("returnType", "json")
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", 100)
                .queryParam("searchDate", searchDate.toString())
                .build(true).toUri();
        JsonNode response = DataGoKrJson.call(restClient, uri, FORECAST_API, serviceKey);
        // (예보 날짜, 항목) → 가장 늦은 발표
        Map<String, JsonNode> latest = new HashMap<>();
        for (JsonNode item : DataGoKrJson.items(response.path("body").path("items"))) {
            String code = item.path("informCode").asText("");
            if (!"PM10".equals(code) && !"PM25".equals(code)) {
                continue;
            }
            String key = item.path("informData").asText("") + "|" + code;
            JsonNode previous = latest.get(key);
            if (previous == null || item.path("dataTime").asText("").compareTo(previous.path("dataTime").asText("")) > 0) {
                latest.put(key, item);
            }
        }
        Map<LocalDate, Map<String, Integer>> result = new TreeMap<>();
        for (JsonNode item : latest.values()) {
            LocalDate date;
            try {
                date = LocalDate.parse(item.path("informData").asText(""));
            } catch (Exception e) {
                continue;
            }
            Map<String, Integer> byRegion = result.computeIfAbsent(date, d -> new HashMap<>());
            for (String part : item.path("informGrade").asText("").split(",")) {
                String[] pair = part.split(":");
                if (pair.length != 2) {
                    continue;
                }
                Integer grade = gradeOf(pair[1].trim());
                if (grade != null) {
                    byRegion.merge(pair[0].trim(), grade, Math::max);
                }
            }
        }
        return result;
    }

    static Integer gradeOf(String label) {
        return switch (label) {
            case "좋음" -> 1;
            case "보통" -> 2;
            case "나쁨" -> 3;
            case "매우나쁨", "매우 나쁨" -> 4;
            default -> null;
        };
    }

    private static Integer toInteger(Double value) {
        return value == null ? null : (int) Math.round(value);
    }

    /**
     * @param forecastRegion 미세먼지 예보 권역 ({@link AirForecastRegion}). 주소로 알 수 없으면 null
     */
    public record Station(String name, double latitude, double longitude, String forecastRegion) {

        public Station(String name, double latitude, double longitude) {
            this(name, latitude, longitude, null);
        }
    }

    /**
     * @param dataTime 측정 시각 "yyyy-MM-dd HH:mm" (24:00이 올 수 있다)
     */
    public record Measurement(String stationName, Integer pm10, Integer pm25, Integer pm10Grade, Integer pm25Grade,
                              String dataTime) {

        public boolean hasValue() {
            return pm10 != null || pm25 != null;
        }
    }
}
