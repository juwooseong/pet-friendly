package com.petspot.infrastructure.publicdata.walk;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 기상청 단기예보 조회서비스의 초단기실황 {@code getUltraSrtNcst} (TSK-BE-042, ADR-017).
 *
 * <p>2026-12-09 실제 호출로 확인: 정상이면 {@code header.resultCode = "00"}, 요소마다 한 줄씩
 * {@code category}와 {@code obsrValue}(문자열 숫자)가 온다. 쓰는 요소는 기온 {@code T1H}(℃), 1시간 강수량 {@code RN1}(mm),
 * 강수 형태 {@code PTY}, 풍속 {@code WSD}(m/s), 습도 {@code REH}(%). 아직 발표 전인 시각을 물으면 {@code resultCode = "03"}.
 * 서비스키는 TourAPI와 같은 data.go.kr 키.
 */
@Slf4j
@Component
public class KmaNowcastClient {

    private static final String API_NAME = "기상청 초단기실황 API";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmm");

    private final RestClient restClient;

    @Value("${public-data.tour-api.service-key:test-service-key}")
    private String serviceKey;

    @Value("${public-data.kma.base-url:https://apis.data.go.kr/1360000/VilageFcstInfoService_2.0}")
    private String baseUrl;

    @Autowired
    public KmaNowcastClient(RestClient.Builder restClientBuilder) {
        this.restClient = DataGoKrJson.buildClient(restClientBuilder);
    }

    KmaNowcastClient(RestClient restClient, String serviceKey, String baseUrl) {
        this.restClient = restClient;
        this.serviceKey = serviceKey;
        this.baseUrl = baseUrl;
    }

    /**
     * 격자 한 곳의 실황. 그 시각 자료가 아직 없으면 null.
     *
     * @param baseTime 발표 시각 (정시)
     */
    public Nowcast fetch(KmaGrid grid, LocalDateTime baseTime) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/getUltraSrtNcst")
                .queryParam("serviceKey", DataGoKrJson.encodeKey(serviceKey))
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", 20)
                .queryParam("dataType", "JSON")
                .queryParam("base_date", baseTime.format(DATE))
                .queryParam("base_time", baseTime.format(TIME))
                .queryParam("nx", grid.nx())
                .queryParam("ny", grid.ny())
                .build(true).toUri();
        JsonNode response = DataGoKrJson.call(restClient, uri, API_NAME, serviceKey);
        if (DataGoKrJson.NO_DATA.equals(DataGoKrJson.resultCode(response))) {
            return null;
        }
        Double temperature = null;
        Double rainfall = null;
        Integer precipitationType = null;
        Double windSpeed = null;
        Integer humidity = null;
        for (JsonNode item : DataGoKrJson.items(response.path("body").path("items").path("item"))) {
            Double value = DataGoKrJson.number(item.path("obsrValue"));
            switch (item.path("category").asText("")) {
                case "T1H" -> temperature = value;
                case "RN1" -> rainfall = value;
                case "PTY" -> precipitationType = value == null ? null : value.intValue();
                case "WSD" -> windSpeed = value;
                case "REH" -> humidity = value == null ? null : value.intValue();
                default -> {
                    // 풍향·동서/남북 바람 성분은 쓰지 않는다
                }
            }
        }
        if (temperature == null && precipitationType == null && windSpeed == null) {
            return null;
        }
        return new Nowcast(temperature, rainfall, precipitationType, windSpeed, humidity, baseTime);
    }

    /**
     * @param precipitationType 강수 형태: 0 없음, 1 비, 2 비/눈, 3 눈, 5 빗방울, 6 빗방울눈날림, 7 눈날림
     */
    public record Nowcast(Double temperature, Double rainfallMm, Integer precipitationType, Double windSpeed,
                          Integer humidity, LocalDateTime baseTime) {
    }
}
