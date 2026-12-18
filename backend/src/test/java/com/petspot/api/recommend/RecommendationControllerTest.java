package com.petspot.api.recommend;

import com.petspot.api.recommend.dto.RecommendationResponse;
import com.petspot.application.recommend.RecommendationService;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.security.CustomUserDetails;
import com.petspot.domain.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 맞춤 추천 API의 로그인 여부·좌표 검증 (TSK-BE-050). 규칙은 RecommendationScorerTest, 실DB는 RecommendationIntegrationTest */
@WebMvcTest(RecommendationController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private RecommendationService recommendationService;
    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;
    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;
    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    private final RecommendationResponse empty = new RecommendationResponse("GUEST", null, null, 10, false, List.of());

    @BeforeEach
    void setUp() {
        given(recommendationService.recommend(any(), anyDouble(), anyDouble())).willReturn(empty);
    }

    @Test
    @DisplayName("로그인하지 않아도 200이고 회원 id 없이 부른다")
    void guest() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations").param("lat", "37.55").param("lng", "126.92"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mode", is("GUEST")));
        org.mockito.Mockito.verify(recommendationService).recommend(isNull(), eq(37.55), eq(126.92));
    }

    @Test
    @DisplayName("로그인했으면 회원 id로 부른다")
    void member() throws Exception {
        User user = User.register("rec@petspot.com", "hash", "추천");
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        CustomUserDetails details = new CustomUserDetails(user);
        mockMvc.perform(get("/api/v1/recommendations").param("lat", "37.55").param("lng", "126.92")
                        .with(authentication(new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()))))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(recommendationService).recommend(eq(user.getId()), eq(37.55), eq(126.92));
    }

    @Test
    @DisplayName("한국 밖 좌표나 좌표가 없으면 400")
    void invalidCoordinates() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations").param("lat", "10").param("lng", "126.92"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/recommendations").param("lat", "37.55"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(recommendationService);
    }
}
