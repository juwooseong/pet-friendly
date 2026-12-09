package com.petspot.infrastructure.publicdata.walk;

import com.petspot.infrastructure.publicdata.exception.PublicDataException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 기상청·에어코리아 클라이언트 (TSK-BE-042). 응답 예시는 2026-12-09 실제 응답 형식 */
class WalkPublicDataClientTest {

    private MockRestServiceServer mockServer;
    private KmaNowcastClient kmaClient;
    private AirKoreaClient airClient;
    private KmaForecastClient forecastClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        kmaClient = new KmaNowcastClient(restClient, "test-service-key", "https://apis.example.com/kma");
        airClient = new AirKoreaClient(restClient, "test-service-key", "https://apis.example.com/air");
        forecastClient = new KmaForecastClient(restClient, "test-service-key", "https://apis.example.com/kma");
    }

    @Test
    @DisplayName("위경도를 기상청 격자로 바꾼다 (서울시청 60,127 / 부산시청 98,76)")
    void grid() {
        assertThat(KmaGrid.from(37.5665, 126.9780)).isEqualTo(new KmaGrid(60, 127));
        assertThat(KmaGrid.from(35.1796, 129.0756)).isEqualTo(new KmaGrid(98, 76));
    }

    @Test
    @DisplayName("초단기실황의 기온·강수·풍속·습도를 읽는다")
    void nowcast() {
        mockServer.expect(requestTo(allOf(containsString("/getUltraSrtNcst"), containsString("base_date=20261209"),
                        containsString("base_time=1100"), containsString("nx=60"), containsString("ny=127"))))
                .andRespond(withSuccess("""
                        {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL_SERVICE"},"body":{"dataType":"JSON","items":{"item":[
                        {"category":"PTY","obsrValue":"1"},{"category":"REH","obsrValue":"73"},{"category":"RN1","obsrValue":"0.5"},
                        {"category":"T1H","obsrValue":"7.5"},{"category":"VEC","obsrValue":"52"},{"category":"WSD","obsrValue":"3"}]},
                        "pageNo":1,"numOfRows":20,"totalCount":8}}}
                        """, MediaType.APPLICATION_JSON));

        LocalDateTime base = LocalDateTime.of(2026, 12, 9, 11, 0);
        KmaNowcastClient.Nowcast nowcast = kmaClient.fetch(new KmaGrid(60, 127), base);

        assertThat(nowcast).isEqualTo(new KmaNowcastClient.Nowcast(7.5, 0.5, 1, 3.0, 73, base));
        mockServer.verify();
    }

    @Test
    @DisplayName("아직 발표 전(resultCode 03)이면 null, 그 밖의 오류는 예외")
    void nowcastNoDataAndError() {
        mockServer.expect(requestTo(containsString("/getUltraSrtNcst")))
                .andRespond(withSuccess("{\"response\":{\"header\":{\"resultCode\":\"03\",\"resultMsg\":\"NO_DATA\"}}}",
                        MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(containsString("/getUltraSrtNcst")))
                .andRespond(withSuccess("""
                        {"OpenAPI_ServiceResponse":{"cmmMsgHeader":{"errMsg":"SERVICE ERROR","returnAuthMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR"}}}
                        """, MediaType.APPLICATION_JSON));

        LocalDateTime base = LocalDateTime.of(2026, 12, 9, 11, 0);
        assertThat(kmaClient.fetch(new KmaGrid(60, 127), base)).isNull();
        assertThatThrownBy(() -> kmaClient.fetch(new KmaGrid(60, 127), base))
                .isInstanceOf(PublicDataException.class)
                .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
    }

    @Test
    @DisplayName("측정소 목록은 dmX를 위도, dmY를 경도로 읽는다")
    void stations() {
        mockServer.expect(requestTo(containsString("/MsrstnInfoInqireSvc/getMsrstnList")))
                .andRespond(withSuccess("""
                        {"response":{"body":{"totalCount":674,"items":[{"dmX":"35.688298","stationName":"신태인","dmY":"126.88977"},
                        {"dmX":"","stationName":"좌표없음","dmY":""}],"pageNo":1,"numOfRows":1000},
                        "header":{"resultMsg":"NORMAL_CODE","resultCode":"00"}}}
                        """, MediaType.APPLICATION_JSON));

        List<AirKoreaClient.Station> stations = airClient.fetchStations();

        assertThat(stations).containsExactly(new AirKoreaClient.Station("신태인", 35.688298, 126.88977));
    }

    @Test
    @DisplayName("전국 실시간 측정값: 점검 중(\"-\")이나 등급 null은 null로")
    void nationwide() {
        mockServer.expect(requestTo(allOf(containsString("/ArpltnInforInqireSvc/getCtprvnRltmMesureDnsty"),
                        containsString("sidoName=%EC%A0%84%EA%B5%AD"), containsString("serviceKey=test-service-key"))))
                .andRespond(withSuccess("""
                        {"response":{"body":{"totalCount":674,"items":[
                        {"pm10Value":"6","pm25Value":"2","pm10Grade":"1","pm25Grade":"1","stationName":"신태인","dataTime":"2026-12-09 11:00"},
                        {"pm10Value":"-","pm25Value":"-","pm10Grade":null,"pm25Grade":null,"pm25Flag":"통신장애","stationName":"영파동","dataTime":"2026-12-09 11:00"}],
                        "pageNo":1,"numOfRows":1000},"header":{"resultMsg":"NORMAL_CODE","resultCode":"00"}}}
                        """, MediaType.APPLICATION_JSON));

        Map<String, AirKoreaClient.Measurement> measurements = airClient.fetchNationwide();

        assertThat(measurements.get("신태인"))
                .isEqualTo(new AirKoreaClient.Measurement("신태인", 6, 2, 1, 1, "2026-12-09 11:00"));
        assertThat(measurements.get("영파동").hasValue()).isFalse();
        mockServer.verify();
    }

    // ===== 산책 예보 (TSK-BE-043) =====

    @Test
    @DisplayName("단기예보를 시각별로 묶어 기온·강수·강수확률·풍속·하늘을 읽는다")
    void villageForecast() {
        mockServer.expect(requestTo(allOf(containsString("/getVilageFcst"), containsString("base_date=20261209"),
                        containsString("base_time=1700"), containsString("nx=60"), containsString("ny=127"))))
                .andRespond(withSuccess("""
                        {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL_SERVICE"},"body":{"dataType":"JSON","items":{"item":[
                        {"baseDate":"20261209","baseTime":"1700","category":"TMP","fcstDate":"20261209","fcstTime":"1800","fcstValue":"6","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"PTY","fcstDate":"20261209","fcstTime":"1800","fcstValue":"0","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"POP","fcstDate":"20261209","fcstTime":"1800","fcstValue":"30","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"PCP","fcstDate":"20261209","fcstTime":"1800","fcstValue":"강수없음","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"WSD","fcstDate":"20261209","fcstTime":"1800","fcstValue":"3.4","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"SKY","fcstDate":"20261209","fcstTime":"1800","fcstValue":"4","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"SNO","fcstDate":"20261209","fcstTime":"1800","fcstValue":"적설없음","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"TMP","fcstDate":"20261210","fcstTime":"0600","fcstValue":"3","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"PTY","fcstDate":"20261210","fcstTime":"0600","fcstValue":"1","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"PCP","fcstDate":"20261210","fcstTime":"0600","fcstValue":"1mm 미만","nx":60,"ny":127},
                        {"baseDate":"20261209","baseTime":"1700","category":"TMN","fcstDate":"20261210","fcstTime":"0600","fcstValue":"3.0","nx":60,"ny":127}]},
                        "pageNo":1,"numOfRows":1500,"totalCount":11}}}
                        """, MediaType.APPLICATION_JSON));

        Map<LocalDateTime, KmaForecastClient.HourForecast> hours =
                forecastClient.fetch(new KmaGrid(60, 127), LocalDateTime.of(2026, 12, 9, 17, 0));

        assertThat(hours).containsExactly(
                Map.entry(LocalDateTime.of(2026, 12, 9, 18, 0), new KmaForecastClient.HourForecast(6.0, 0, 30, 0.0, 3.4, 4)),
                Map.entry(LocalDateTime.of(2026, 12, 10, 6, 0), new KmaForecastClient.HourForecast(3.0, 1, null, 0.5, null, null)));
        mockServer.verify();
    }

    @Test
    @DisplayName("1시간 강수량 글자를 숫자로 바꾼다")
    void rainfallText() {
        assertThat(KmaForecastClient.rainfall("강수없음")).isEqualTo(0.0);
        assertThat(KmaForecastClient.rainfall("0")).isEqualTo(0.0);
        assertThat(KmaForecastClient.rainfall("1mm 미만")).isEqualTo(0.5);
        assertThat(KmaForecastClient.rainfall("2.5mm")).isEqualTo(2.5);
        assertThat(KmaForecastClient.rainfall("30.0~50.0mm")).isEqualTo(30.0);
        assertThat(KmaForecastClient.rainfall("50.0mm 이상")).isEqualTo(50.0);
        assertThat(KmaForecastClient.rainfall("-")).isNull();
    }

    @Test
    @DisplayName("미세먼지 예보는 날짜·항목별 가장 늦은 발표를 쓰고, 권역마다 PM10·PM2.5 중 나쁜 등급")
    void dustForecast() {
        mockServer.expect(requestTo(allOf(containsString("/getMinuDustFrcstDspth"), containsString("searchDate=2026-12-09"))))
                .andRespond(withSuccess("""
                        {"response":{"body":{"totalCount":4,"items":[
                        {"informCode":"PM10","informData":"2026-12-10","dataTime":"2026-12-09 17시 발표","informGrade":"서울 : 좋음,경기북부 : 보통"},
                        {"informCode":"PM25","informData":"2026-12-10","dataTime":"2026-12-09 17시 발표","informGrade":"서울 : 나쁨,경기북부 : 좋음"},
                        {"informCode":"PM10","informData":"2026-12-10","dataTime":"2026-12-09 11시 발표","informGrade":"서울 : 매우나쁨,경기북부 : 매우나쁨"},
                        {"informCode":"O3","informData":"2026-12-10","dataTime":"2026-12-09 17시 발표","informGrade":"서울 : 매우나쁨"}],
                        "pageNo":1,"numOfRows":100},"header":{"resultMsg":"NORMAL_CODE","resultCode":"00"}}}
                        """, MediaType.APPLICATION_JSON));

        Map<java.time.LocalDate, Map<String, Integer>> forecast = airClient.fetchDustForecast(java.time.LocalDate.of(2026, 12, 9));

        assertThat(forecast).containsExactly(Map.entry(java.time.LocalDate.of(2026, 12, 10), Map.of("서울", 3, "경기북부", 2)));
        mockServer.verify();
    }

    @Test
    @DisplayName("측정소 주소로 미세먼지 예보 권역을 찾는다")
    void forecastRegion() {
        assertThat(AirForecastRegion.of("서울 중구 덕수궁길 15")).isEqualTo("서울");
        assertThat(AirForecastRegion.of("서울특별시 종로구 종로35가길 19")).isEqualTo("서울");
        assertThat(AirForecastRegion.of("경기 고양시 덕양구 화중로 26")).isEqualTo("경기북부");
        assertThat(AirForecastRegion.of("경기도 수원시 장안구 경수대로 1")).isEqualTo("경기남부");
        assertThat(AirForecastRegion.of("강원특별자치도 강릉시 옥천로 1")).isEqualTo("영동");
        assertThat(AirForecastRegion.of("강원특별자치도 춘천시 중앙로 1")).isEqualTo("영서");
        assertThat(AirForecastRegion.of("전남광주통합특별시 광산구 1")).isEqualTo("광주");
        assertThat(AirForecastRegion.of("전남광주통합특별시 여수시 1")).isEqualTo("전남");
        assertThat(AirForecastRegion.of("전북특별자치도 전주시 1")).isEqualTo("전북");
        assertThat(AirForecastRegion.of("")).isNull();
    }
}
