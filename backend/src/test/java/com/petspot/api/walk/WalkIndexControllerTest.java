package com.petspot.api.walk;

import com.petspot.api.walk.dto.WalkIndexResponse;
import com.petspot.application.walk.WalkIndexService;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalkIndexController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class WalkIndexControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WalkIndexService walkIndexService;

    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;

    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;

    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    @Test
    @DisplayName("로그인 없이 산책 지수를 받는다")
    void publicAccess() throws Exception {
        given(walkIndexService.getWalkIndex(37.5665, 126.978)).willReturn(new WalkIndexResponse(
                100, "GOOD", "좋음", "산책하기 좋은 날이에요.", List.of(), true, null, null));

        mockMvc.perform(get("/api/v1/walk-index").param("lat", "37.5665").param("lng", "126.978"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grade", is("GOOD")))
                .andExpect(jsonPath("$.data.partial", is(true)));
    }

    @Test
    @DisplayName("한국 밖 좌표나 빠진 값은 400")
    void invalidCoordinates() throws Exception {
        mockMvc.perform(get("/api/v1/walk-index").param("lat", "10").param("lng", "126.978"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/walk-index").param("lat", "37.5"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("날씨·미세먼지를 모두 받지 못하면 503")
    void unavailable() throws Exception {
        given(walkIndexService.getWalkIndex(anyDouble(), anyDouble())).willThrow(new WalkIndexUnavailableException());

        mockMvc.perform(get("/api/v1/walk-index").param("lat", "37.5665").param("lng", "126.978"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success", is(false)));
    }
}
