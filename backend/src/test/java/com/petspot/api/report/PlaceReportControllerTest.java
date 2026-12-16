package com.petspot.api.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.api.report.dto.PolicyProposalDto;
import com.petspot.application.report.PlaceReportService;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.report.entity.ReportType;
import com.petspot.domain.user.entity.User;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.error.exception.ReportDailyLimitException;
import com.petspot.global.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 제보 API의 로그인 요구·HTTP 상태 (TSK-BE-045). 규칙은 PlaceReportIntegrationTest(실DB).
 */
@WebMvcTest(PlaceReportController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class PlaceReportControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private PlaceReportService placeReportService;
    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;
    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;
    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    private User user;
    private UsernamePasswordAuthenticationToken auth;
    private final UUID placeId = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            jakarta.servlet.http.HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(401);
            return null;
        }).when(customAuthenticationEntryPoint).commence(any(), any(), any());
        user = User.register("reporter@petspot.com", "hash", "제보자");
        CustomUserDetails details = new CustomUserDetails(user);
        auth = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
    }

    private String policyBody(String description) throws Exception {
        return objectMapper.writeValueAsString(PlaceReportCreateRequestDto.builder()
                .type(ReportType.POLICY)
                .policy(PolicyProposalDto.builder().allowedSizes(List.of(PetSizeCategory.LARGE)).build())
                .description(description)
                .build());
    }

    @Test
    @DisplayName("장소 아래 경로지만 로그인하지 않으면 401 (/places/**는 원래 누구나 열림)")
    void submit_without_login_is_401() throws Exception {
        mockMvc.perform(post("/api/v1/places/" + placeId + "/reports")
                        .contentType(MediaType.APPLICATION_JSON).content(policyBody(null)))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(placeReportService);
    }

    @Test
    @DisplayName("로그인하면 201과 대기 상태 제보")
    void submit_returns_201() throws Exception {
        given(placeReportService.submit(eq(user.getId()), eq(placeId), any())).willReturn(new PlaceReportResponseDto(
                UUID.randomUUID(), placeId, "멍멍 카페", "POLICY", Map.of("allowedSizes", List.of("LARGE")),
                null, "PENDING", null, ZonedDateTime.now(), null));

        mockMvc.perform(post("/api/v1/places/" + placeId + "/reports").with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON).content(policyBody(null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", is("PENDING")))
                .andExpect(jsonPath("$.data.proposed.allowedSizes[0]", is("LARGE")));
    }

    @Test
    @DisplayName("설명 500자 초과는 400, 하루 제한은 429")
    void validation_and_daily_limit() throws Exception {
        mockMvc.perform(post("/api/v1/places/" + placeId + "/reports").with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON).content(policyBody("가".repeat(501))))
                .andExpect(status().isBadRequest());

        given(placeReportService.submit(eq(user.getId()), eq(placeId), any())).willThrow(new ReportDailyLimitException());
        mockMvc.perform(post("/api/v1/places/" + placeId + "/reports").with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON).content(policyBody(null)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.success", is(false)));
    }
}
