package com.petspot.infrastructure.publicdata.walk;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 기상청 단기예보 조회서비스의 단기예보 {@code getVilageFcst} (TSK-BE-043). 초단기실황과 같은 서비스라 추가 활용신청이 없다.
 *
 * <p>2026-12-09 실제 호출로 확인: 02·05·08·11·14·17·20·23시 발표(10분 뒤부터 조회), 한 시간마다 요소별 한 줄.
 * 17시 발표 한 번에 1,052행(다음 날부터 사흘치 + 그날 남은 시간). 쓰는 요소는 기온 {@code TMP}(℃), 강수 형태 {@code PTY}
 * (0 없음, 1 비, 2 비/눈, 3 눈, 4 소나기), 강수확률 {@code POP}(%), 1시간 강수량 {@code PCP}, 풍속 {@code WSD}(m/s),
 * 하늘 {@code SKY}(1 맑음, 3 구름많음, 4 흐림). {@code PCP}는 "강수없음"·"0"·"1mm 미만"·"1.0mm"·"30.0~50.0mm"·"50.0mm 이상"
 * 같은 글자로 온다.
 */
@Slf4j
@Component
public class KmaForecastClient {

    private static final String API_NAME = "기상청 단기예보 API";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmm");
    /** 한 번 발표에 1,100행 안팎이라 한 번에 받는다 */
    private static final int ROWS = 1500;
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");

    private final RestClient restClient;

    @Value("${public-data.tour-api.service-key:test-service-key}")
    private String serviceKey;

    @Value("${public-data.kma.base-url:https://apis.data.go.kr/1360000/VilageFcstInfoService_2.0}")
    private String baseUrl;

    @Autowired
    public KmaForecastClient(RestClient.Builder restClientBuilder) {
        this.restClient = DataGoKrJson.buildClient(restClientBuilder);
    }

    KmaForecastClient(RestClient restClient, String serviceKey, String baseUrl) {
        this.restClient = restClient;
        this.serviceKey = serviceKey;
        this.baseUrl = baseUrl;
    }

    /**
     * 격자 한 곳의 시간별 예보. 그 발표가 아직 없으면 null.
     *
     * @param baseTime 발표 시각 (02·05·…·23시 정각)
     */
    public Map<LocalDateTime, HourForecast> fetch(KmaGrid grid, LocalDateTime baseTime) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/getVilageFcst")
                .queryParam("serviceKey", DataGoKrJson.encodeKey(serviceKey))
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", ROWS)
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
        Map<LocalDateTime, Builder> byTime = new HashMap<>();
        for (JsonNode item : DataGoKrJson.items(response.path("body").path("items").path("item"))) {
            LocalDateTime time;
            try {
                time = LocalDateTime.of(LocalDate.parse(item.path("fcstDate").asText(), DATE),
                        LocalTime.parse(item.path("fcstTime").asText(), TIME));
            } catch (Exception e) {
                continue;
            }
            Builder b = byTime.computeIfAbsent(time, t -> new Builder());
            JsonNode value = item.path("fcstValue");
            switch (item.path("category").asText("")) {
                case "TMP" -> b.temperature = DataGoKrJson.number(value);
                case "PTY" -> b.precipitationType = toInteger(DataGoKrJson.number(value));
                case "POP" -> b.precipitationProbability = toInteger(DataGoKrJson.number(value));
                case "PCP" -> b.rainfallMm = rainfall(value.asText(""));
                case "WSD" -> b.windSpeed = DataGoKrJson.number(value);
                case "SKY" -> b.sky = toInteger(DataGoKrJson.number(value));
                default -> {
                    // 최저·최고기온(TMN·TMX)은 시간별 기온에서 다시 구하고, 습도·적설·파고·바람 성분은 쓰지 않는다
                }
            }
        }
        Map<LocalDateTime, HourForecast> result = new TreeMap<>();
        byTime.forEach((time, b) -> {
            if (b.temperature != null || b.precipitationType != null) {
                result.put(time, b.build());
            }
        });
        log.debug("[KMA FORECAST] grid={} base={} hours={}", grid, baseTime, result.size());
        return result;
    }

    /** "강수없음"·"0" → 0, "1mm 미만" → 0.5, "1.0mm" → 1.0, "30.0~50.0mm" → 30.0, "50.0mm 이상" → 50.0. 알 수 없으면 null */
    static Double rainfall(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty() || "-".equals(t)) {
            return null;
        }
        if ("강수없음".equals(t) || "0".equals(t)) {
            return 0.0;
        }
        if (t.contains("미만")) {
            return 0.5;
        }
        // 범위("30.0~50.0mm")는 아래쪽 값
        Matcher m = NUMBER.matcher(t);
        return m.find() ? Double.parseDouble(m.group()) : null;
    }

    private static Integer toInteger(Double value) {
        return value == null ? null : (int) Math.round(value);
    }

    private static final class Builder {
        Double temperature;
        Integer precipitationType;
        Integer precipitationProbability;
        Double rainfallMm;
        Double windSpeed;
        Integer sky;

        HourForecast build() {
            return new HourForecast(temperature, precipitationType, precipitationProbability, rainfallMm, windSpeed, sky);
        }
    }

    /**
     * @param precipitationType 강수 형태: 0 없음, 1 비, 2 비/눈, 3 눈, 4 소나기
     * @param sky               하늘: 1 맑음, 3 구름많음, 4 흐림
     */
    public record HourForecast(Double temperature, Integer precipitationType, Integer precipitationProbability,
                               Double rainfallMm, Double windSpeed, Integer sky) {
    }
}
