package com.petspot.global.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 운영 프런트 주소에서 온 POST가 CORS에 막히지 않는다 (2026-12-16 운영 로그인 403 회귀).
 * 운영은 프록시 뒤라 API가 요청을 http://…로 보므로 https 주소의 Origin이 다른 출처로 판정된다.
 */
@SpringBootTest(properties = {
        "app.frontend-base-url=https://petspot.example/",
        "app.cors-extra-origins=https://old.petspot.example/, https://other.petspot.example"})
@AutoConfigureMockMvc
class CorsOriginIntegrationTest {

    private static final String LOGIN_BODY = "{\"email\":\"nobody@petspot.test\",\"password\":\"Wrong1234!\"}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 프런트_주소에서_온_로그인_요청은_CORS를_통과한다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://petspot.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                // CORS를 통과해 로그인 처리까지 간다 (없는 계정이라 401)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://petspot.example"));
    }

    @Test
    void 함께_허용한_옛_도메인에서_온_로그인_요청도_CORS를_통과한다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://old.petspot.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://old.petspot.example"));
    }

    @Test
    void 모르는_주소에서_온_요청은_막는다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://evil.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isForbidden());
    }
}
