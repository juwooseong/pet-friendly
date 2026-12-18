package com.petspot.api.area;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.application.area.AreaService;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.error.exception.AreaNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 지역 모음 API: 로그인 없이, 시도·시군구 주소, 없는 모음 404 (TSK-BE-051). 규칙은 AreaRulesTest, 실DB는 AreaIntegrationTest */
@WebMvcTest(AreaController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class AreaControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private AreaService areaService;
    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;
    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;
    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    @Test
    @DisplayName("목록·시도 모음·시군구 모음은 로그인 없이 열리고 주소 조각을 그대로 넘긴다")
    void publicEndpoints() throws Exception {
        given(areaService.listAreas()).willReturn(new AreaListResponse(3, List.of()));
        mockMvc.perform(get("/api/v1/areas")).andExpect(status().isOk()).andExpect(jsonPath("$.data.minPlaces", is(3)));

        mockMvc.perform(get("/api/v1/areas/seoul/cafe")).andExpect(status().isOk());
        verify(areaService).getArea(eq("seoul"), isNull(), eq("cafe"), eq(0), eq(30));

        mockMvc.perform(get("/api/v1/areas/seoul/gangnam-gu/cafe").param("page", "2").param("size", "10"))
                .andExpect(status().isOk());
        verify(areaService).getArea("seoul", "gangnam-gu", "cafe", 2, 10);

        java.util.UUID placeId = java.util.UUID.randomUUID();
        given(areaService.placeArea(placeId)).willReturn(java.util.Optional.empty());
        mockMvc.perform(get("/api/v1/places/" + placeId + "/area")).andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("없는 모음은 404와 안내 문구")
    void notFound() throws Exception {
        given(areaService.getArea("seoul", "nowhere-gu", "cafe", 0, 30)).willThrow(new AreaNotFoundException());
        mockMvc.perform(get("/api/v1/areas/seoul/nowhere-gu/cafe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("이 지역에는 아직 모은 장소가 없어요.")));
    }
}
