package com.petspot.infrastructure.publicdata.walk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.petspot.infrastructure.publicdata.exception.PublicDataException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 공공데이터포털(data.go.kr) JSON API 공통 처리 (TSK-BE-042): 서비스키 인코딩, 호출, 오류 봉투 확인, 키 가리기.
 * 산책 지수는 홈 화면에서 부르므로 오래 기다리지 않도록 연결 3초·응답 5초로 끊는다.
 */
final class DataGoKrJson {

    static final int CONNECT_TIMEOUT_MS = 3_000;
    static final int READ_TIMEOUT_MS = 5_000;

    /** 결과 없음 (기상청: 아직 발표 전인 시각) */
    static final String NO_DATA = "03";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private DataGoKrJson() {
    }

    static RestClient buildClient(RestClient.Builder builder) {
        return buildClient(builder, READ_TIMEOUT_MS);
    }

    static RestClient buildClient(RestClient.Builder builder, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(readTimeoutMs);
        return builder.clone().requestFactory(factory).build();
    }

    /** 원문 키(+, /, = 포함)면 인코딩하고, 이미 인코딩된 키(% 포함)는 그대로 쓴다 (TourApiClient와 같은 규칙) */
    static String encodeKey(String serviceKey) {
        if (serviceKey == null) {
            return "";
        }
        return serviceKey.contains("%") ? serviceKey : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
    }

    /**
     * 호출해서 {@code response}를 돌려준다. 결과 코드가 "00"/"0"이거나 {@code NO_DATA}면 그대로 돌려주고
     * (호출한 쪽이 header.resultCode로 구분), 그 밖의 오류는 예외.
     */
    static JsonNode call(RestClient restClient, URI uri, String apiName, String serviceKey) {
        String raw;
        try {
            raw = restClient.get().uri(uri).retrieve().body(String.class);
        } catch (Exception e) {
            throw new PublicDataException(apiName + " 통신 오류: " + mask(e.getMessage(), serviceKey));
        }
        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(raw == null ? "" : raw);
        } catch (Exception e) {
            throw new PublicDataException(apiName + " 응답을 읽을 수 없습니다");
        }
        if (root == null || root.isMissingNode() || root.isEmpty()) {
            throw new PublicDataException(apiName + " 응답 본문이 비어 있습니다");
        }
        JsonNode gatewayError = root.path("OpenAPI_ServiceResponse").path("cmmMsgHeader");
        if (!gatewayError.isMissingNode()) {
            throw new PublicDataException(apiName + " 오류: " + gatewayError.path("errMsg").asText()
                    + " (" + gatewayError.path("returnAuthMsg").asText() + ")");
        }
        JsonNode response = root.path("response");
        String code = response.path("header").path("resultCode").asText("");
        if (!"00".equals(code) && !"0".equals(code) && !NO_DATA.equals(code)) {
            throw new PublicDataException(apiName + " 오류: resultCode=" + code + ", "
                    + response.path("header").path("resultMsg").asText());
        }
        return response;
    }

    static String resultCode(JsonNode response) {
        return response.path("header").path("resultCode").asText("");
    }

    /** item 목록. 한 건이면 객체로 오는 경우도 배열처럼 다룬다 */
    static Iterable<JsonNode> items(JsonNode list) {
        if (list.isArray()) {
            return list;
        }
        if (list.isObject()) {
            return java.util.List.of(list);
        }
        return java.util.List.of();
    }

    /** "-", 빈 값, 숫자가 아닌 값은 null */
    static Double number(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty() || "-".equals(text)) {
            return null;
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String mask(String message, String serviceKey) {
        if (message == null || serviceKey == null || serviceKey.isBlank()) {
            return message;
        }
        return message.replace(serviceKey, "***").replace(encodeKey(serviceKey), "***")
                .replaceAll("serviceKey=[^&\s]*", "serviceKey=***");
    }
}
