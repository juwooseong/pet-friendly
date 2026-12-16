package com.petspot.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.util.SecureTokens;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 갱신 토큰 (TSK-BE-048, ADR-019): 로그인 → 갱신(회전) → 재사용 탐지, 로그아웃, 비밀번호 변경, 만료, 탈퇴. 실DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RefreshTokenIntegrationTest {

    private static final String PASSWORD = "RefreshPass1!";
    private static final String NEW_PASSWORD = "RefreshPass2@";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("로그인하면 갱신 토큰을 받고, 갱신하면 새 액세스·갱신 토큰을 받으며 새 액세스 토큰으로 API를 쓸 수 있다. DB에는 해시만 남는다")
    void login_Then_Refresh_RotatesTokens() throws Exception {
        String email = register("refresh_rotate");
        JsonNode login = data(login(email, PASSWORD).andExpect(status().isOk()));
        String refresh1 = login.get("refreshToken").asText();
        assertThat(refresh1).isNotBlank();
        assertThat(login.get("refreshExpiresIn").asLong()).isEqualTo(30L * 24 * 60 * 60);

        JsonNode refreshed = data(refresh(refresh1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer")));
        String refresh2 = refreshed.get("refreshToken").asText();
        assertThat(refresh2).isNotEqualTo(refresh1);

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + refreshed.get("accessToken").asText()))
                .andExpect(status().isOk());

        // 원문은 저장하지 않는다
        entityManager.flush();
        Integer rawStored = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE token_hash IN (?, ?)", Integer.class, refresh1, refresh2);
        Integer hashStored = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE token_hash IN (?, ?)", Integer.class,
                SecureTokens.sha256(refresh1), SecureTokens.sha256(refresh2));
        assertThat(rawStored).isZero();
        assertThat(hashStored).isEqualTo(2);
    }

    @Test
    @DisplayName("이미 쓴 갱신 토큰이 다시 오면 401이고, 탈취로 보고 그 회원의 갱신 토큰을 모두 폐기한다")
    void reusedRefreshToken_RevokesAll() throws Exception {
        String email = register("refresh_reuse");
        String refresh1 = data(login(email, PASSWORD)).get("refreshToken").asText();
        String refresh2 = data(refresh(refresh1).andExpect(status().isOk())).get("refreshToken").asText();

        refresh(refresh1)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("로그인이 만료되었습니다. 다시 로그인해주세요."));
        // 정상 사용자가 가진 최신 토큰도 함께 폐기되어 다시 로그인해야 한다
        refresh(refresh2).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("로그아웃하면 그 갱신 토큰은 쓸 수 없고, 다른 기기의 갱신 토큰은 그대로다. 다시 로그아웃해도 200")
    void logout_RevokesOnlyThatToken() throws Exception {
        String email = register("refresh_logout");
        String phone = data(login(email, PASSWORD)).get("refreshToken").asText();
        String tablet = data(login(email, PASSWORD)).get("refreshToken").asText();

        logout(phone).andExpect(status().isOk());
        logout(phone).andExpect(status().isOk());
        logout("없는-토큰").andExpect(status().isOk());

        // 로그아웃한 토큰이 다시 와도 탈취로 보지 않는다: 다른 기기는 계속 쓸 수 있다
        refresh(phone).andExpect(status().isUnauthorized());
        refresh(tablet).andExpect(status().isOk());
    }

    @Test
    @DisplayName("비밀번호를 바꾸면 이전 갱신 토큰은 401이고, 변경 응답의 새 갱신 토큰은 쓸 수 있다")
    void changePassword_InvalidatesOldRefreshTokens() throws Exception {
        String email = register("refresh_pwchange");
        JsonNode login = data(login(email, PASSWORD));
        String oldRefresh = login.get("refreshToken").asText();

        JsonNode changed = data(mockMvc.perform(patch("/api/v1/auth/password")
                        .header("Authorization", "Bearer " + login.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("newPassword", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD))))
                .andExpect(status().isOk()));

        refresh(oldRefresh).andExpect(status().isUnauthorized());
        refresh(changed.get("refreshToken").asText()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("만료된 갱신 토큰과 탈퇴한 회원의 갱신 토큰은 401")
    void expiredOrWithdrawn_Rejected() throws Exception {
        String expiredEmail = register("refresh_expired");
        String expired = data(login(expiredEmail, PASSWORD)).get("refreshToken").asText();
        entityManager.flush();
        jdbcTemplate.update("UPDATE refresh_tokens SET expires_at = now() - interval '1 minute' WHERE token_hash = ?",
                SecureTokens.sha256(expired));
        entityManager.clear(); // JDBC로 바꾼 만료 시각을 다시 읽게 한다
        refresh(expired).andExpect(status().isUnauthorized());

        String withdrawnEmail = register("refresh_withdrawn");
        String withdrawn = data(login(withdrawnEmail, PASSWORD)).get("refreshToken").asText();
        User user = userRepository.findByEmail(withdrawnEmail).orElseThrow();
        user.withdraw();
        entityManager.flush();
        refresh(withdrawn).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("갱신 토큰을 빼먹으면 400")
    void blankRefreshToken_BadRequest() throws Exception {
        refresh("").andExpect(status().isBadRequest());
    }

    private String register(String prefix) throws Exception {
        String email = prefix + "@petspot.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD, "nickname", prefix.replace("_", "")))))
                .andExpect(status().isCreated());
        return email;
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password))));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refreshToken", refreshToken))));
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refreshToken", refreshToken))));
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
