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

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        kmaClient = new KmaNowcastClient(restClient, "test-service-key", "https://apis.example.com/kma");
        airClient = new AirKoreaClient(restClient, "test-service-key", "https://apis.example.com/air");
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
}
