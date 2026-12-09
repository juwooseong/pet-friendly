package com.petspot.infrastructure.publicdata.mois;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.petspot.infrastructure.publicdata.exception.PublicDataException;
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
import java.util.List;

/**
 * 행정안전부 인허가 조회서비스 클라이언트 (TSK-DATA-018, ADR-017). 동물병원 {@code animal_hospitals}, 동물미용업 {@code pet_grooming}.
 *
 * <p>2026-12-09 실제 호출로 확인한 것:
 * <ul>
 *   <li>주소 {@code apis.data.go.kr/1741000/{서비스}/info}, {@code returnType=json}. 정상이면 {@code header.resultCode = "0"}.</li>
 *   <li>한 번에 최대 100건({@code numOfRows}를 더 크게 줘도 100건). 범위를 넘은 페이지는 빈 목록.</li>
 *   <li>{@code cond[SALS_STTS_CD::EQ]=01}로 영업 중인 곳만 받을 수 있다(동물병원 10,687건 → 5,509건).</li>
 *   <li>키가 등록되지 않으면 {@code OpenAPI_ServiceResponse} 봉투로 오류를 준다.</li>
 * </ul>
 * 서비스키는 TourAPI와 같은 data.go.kr 키를 쓴다.
 */
@Slf4j
@Component
public class MoisApiClient {

    static final int PAGE_SIZE = 100;

    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${public-data.tour-api.service-key:test-service-key}")
    private String serviceKey;

    @Value("${public-data.mois.base-url:https://apis.data.go.kr/1741000}")
    private String baseUrl;

    @Value("${public-data.mois.call-delay-ms:50}")
    private long callDelayMs;

    @Autowired
    public MoisApiClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    MoisApiClient(RestClient restClient, String serviceKey, String baseUrl) {
        this.restClient = restClient;
        this.serviceKey = serviceKey;
        this.baseUrl = baseUrl;
        this.callDelayMs = 0;
    }

    /**
     * 영업 중인 업소를 모두 받는다. 중간에 실패하면 예외를 던진다(일부만 받은 결과로 다른 업소를 숨기지 않도록).
     *
     * @param service 서비스 이름 ({@code animal_hospitals}, {@code pet_grooming})
     */
    public FetchResult fetchAllOpen(String service) {
        List<MoisBusinessItem> items = new ArrayList<>();
        int totalCount = 0;
        int calls = 0;
        for (int page = 1; ; page++) {
            JsonNode body = fetchPage(service, page);
            calls++;
            totalCount = body.path("totalCount").asInt(0);
            JsonNode list = body.path("items").path("item");
            int before = items.size();
            if (list.isArray()) {
                for (JsonNode node : list) {
                    items.add(objectMapper.convertValue(node, MoisBusinessItem.class));
                }
            } else if (list.isObject()) {
                items.add(objectMapper.convertValue(list, MoisBusinessItem.class));
            }
            if (items.size() == before || items.size() >= totalCount) {
                break;
            }
            sleep();
        }
        log.info("[MOIS FETCH] service={}, items={}, totalCount={}, calls={}", service, items.size(), totalCount, calls);
        return new FetchResult(items, totalCount, calls);
    }

    private JsonNode fetchPage(String service, int page) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/" + service + "/info")
                .queryParam("serviceKey", encodedServiceKey())
                .queryParam("pageNo", page)
                .queryParam("numOfRows", PAGE_SIZE)
                .queryParam("returnType", "json")
                .queryParam("cond%5BSALS_STTS_CD::EQ%5D", MoisBusinessItem.STATUS_OPEN)
                .build(true).toUri();
        String raw;
        try {
            raw = restClient.get().uri(uri).retrieve().body(String.class);
        } catch (Exception e) {
            throw new PublicDataException("행정안전부 인허가 API 통신 오류: " + mask(e.getMessage()));
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(raw == null ? "" : raw);
        } catch (Exception e) {
            throw new PublicDataException("행정안전부 인허가 API 응답을 읽을 수 없습니다");
        }
        if (root == null || root.isMissingNode() || root.isEmpty()) {
            throw new PublicDataException("행정안전부 인허가 API 응답 본문이 비어 있습니다");
        }
        JsonNode gatewayError = root.path("OpenAPI_ServiceResponse").path("cmmMsgHeader");
        if (!gatewayError.isMissingNode()) {
            throw new PublicDataException("행정안전부 인허가 API 오류: " + gatewayError.path("errMsg").asText()
                    + " (" + gatewayError.path("returnAuthMsg").asText() + ")");
        }
        JsonNode header = root.path("response").path("header");
        String code = header.path("resultCode").asText("");
        if (!"0".equals(code) && !"00".equals(code)) {
            throw new PublicDataException("행정안전부 인허가 API 오류: resultCode=" + code + ", "
                    + header.path("resultMsg").asText());
        }
        return root.path("response").path("body");
    }

    /** 원문 키(+, /, = 포함)면 인코딩하고, 이미 인코딩된 키(% 포함)는 그대로 쓴다 (TourApiClient와 같은 규칙) */
    private String encodedServiceKey() {
        if (serviceKey == null) {
            return "";
        }
        return serviceKey.contains("%") ? serviceKey : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
    }

    private String mask(String message) {
        if (message == null || serviceKey == null || serviceKey.isBlank()) {
            return message;
        }
        return message.replace(serviceKey, "***").replace(encodedServiceKey(), "***")
                .replaceAll("serviceKey=[^&\\s]*", "serviceKey=***");
    }

    private void sleep() {
        if (callDelayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(callDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublicDataException("행정안전부 인허가 API 조회가 중단되었습니다");
        }
    }

    /**
     * @param items      받은 업소
     * @param totalCount API가 알려 준 전체 건수
     * @param calls      호출 횟수
     */
    public record FetchResult(List<MoisBusinessItem> items, int totalCount, int calls) {

        /** 알려 준 건수만큼 다 받았는지 (아니면 없는 업소를 숨기지 않는다) */
        public boolean complete() {
            return items.size() >= totalCount;
        }
    }
}
