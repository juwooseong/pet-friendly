package com.petspot.infrastructure.publicdata.mois;

import com.petspot.infrastructure.publicdata.exception.PublicDataException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MoisApiClientTest {

    private static final String BASE_URL = "https://apis.example.com/1741000";

    private MockRestServiceServer mockServer;
    private MoisApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new MoisApiClient(builder.build(), "test-service-key", BASE_URL);
    }

    private static String page(int pageNo, String mngNo) {
        // 2026-12-09 실제 응답 형식 (필드 일부)
        return """
                {"response":{"body":{"dataType":"JSON","items":{"item":[{"BPLC_NM":"더프라임고양이의료원","MNG_NO":"%s",
                "SALS_STTS_CD":"01","ROAD_NM_ADDR":"부산광역시 수영구 수영로 405-1","TELNO":"051-623-8275",
                "CRD_INFO_X":"392056.806623363","CRD_INFO_Y":"184646.206638513","LAST_MDFCN_PNT":"2026-12-07 15:06:54"}]},
                "numOfRows":100,"pageNo":%d,"totalCount":2},"header":{"resultCode":"0","resultMsg":"정상"}}}
                """.formatted(mngNo, pageNo);
    }

    @Test
    @DisplayName("영업 중 조건으로 페이지를 넘기며 전체 건수만큼 받는다")
    void fetchAllOpen_PagesUntilTotalCount() {
        mockServer.expect(requestTo(allOf(containsString("/animal_hospitals/info"), containsString("pageNo=1"),
                        containsString("cond%5BSALS_STTS_CD::EQ%5D=01"))))
                .andRespond(withSuccess(page(1, "A1"), MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(containsString("pageNo=2")))
                .andRespond(withSuccess(page(2, "A2"), MediaType.APPLICATION_JSON));

        MoisApiClient.FetchResult result = client.fetchAllOpen("animal_hospitals");

        assertThat(result.items()).extracting(MoisBusinessItem::managementNo).containsExactly("A1", "A2");
        assertThat(result.items().get(0).x()).isEqualTo("392056.806623363");
        assertThat(result.complete()).isTrue();
        assertThat(result.calls()).isEqualTo(2);
        mockServer.verify();
    }

    @Test
    @DisplayName("서비스키가 등록되지 않은 오류 봉투는 예외로 바꾼다")
    void fetchAllOpen_GatewayError() {
        mockServer.expect(requestTo(containsString("/animal_hospitals/info")))
                .andRespond(withSuccess("""
                        {"OpenAPI_ServiceResponse":{"cmmMsgHeader":{"errMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR",
                        "returnAuthMsg":"등록되지 않은 서비스키","returnReasonCode":"30"}}}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchAllOpen("animal_hospitals"))
                .isInstanceOf(PublicDataException.class)
                .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
    }
}
