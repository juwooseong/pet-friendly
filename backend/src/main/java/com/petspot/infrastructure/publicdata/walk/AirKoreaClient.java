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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    /** 전국 측정소가 674곳이라 한 번에 받는다 */
    private static final int ROWS = 1000;

    private final RestClient restClient;

    @Value("${public-data.tour-api.service-key:test-service-key}")
    private String serviceKey;

    @Value("${public-data.air-korea.base-url:https://apis.data.go.kr/B552584}")
    private String baseUrl;

    @Autowired
    public AirKoreaClient(RestClient.Builder restClientBuilder) {
        this.restClient = DataGoKrJson.buildClient(restClientBuilder);
    }

    AirKoreaClient(RestClient restClient, String serviceKey, String baseUrl) {
        this.restClient = restClient;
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
                stations.add(new Station(name, lat, lon));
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
        JsonNode response = DataGoKrJson.call(restClient, uri, MEASURE_API, serviceKey);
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

    private static Integer toInteger(Double value) {
        return value == null ? null : (int) Math.round(value);
    }

    public record Station(String name, double latitude, double longitude) {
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
