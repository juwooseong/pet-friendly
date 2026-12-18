package com.petspot.api.place;

import com.petspot.api.place.dto.PlaceConfirmationResponseDto;
import com.petspot.application.place.PlaceConfirmationService;
import com.petspot.domain.user.entity.User;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.error.exception.ConfirmDailyLimitException;
import com.petspot.global.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;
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
 * "아직 그대로예요" API의 로그인 요구·HTTP 상태 (TSK-BE-049). 규칙은 PlaceFreshnessIntegrationTest(실DB).
 */
@WebMvcTest(PlaceConfirmationController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class PlaceConfirmationControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private PlaceConfirmationService placeConfirmationService;
    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;
    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;
    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    private UsernamePasswordAuthenticationToken auth;
    private final UUID placeId = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            jakarta.servlet.http.HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(401);
            return null;
        }).when(customAuthenticationEntryPoint).commence(any(), any(), any());
        CustomUserDetails details = new CustomUserDetails(User.register("checker@petspot.com", "hash", "확인자"));
        auth = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
    }

    @Test
    @DisplayName("로그인하지 않으면 401 (장소 조회는 로그인 없이 되지만 확인은 아님)")
    void requiresLogin() throws Exception {
        mockMvc.perform(post("/api/v1/places/" + placeId + "/confirmations"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(placeConfirmationService);
    }

    @Test
    @DisplayName("확인하면 200과 갱신된 마지막 확인일, 하루 상한을 넘으면 429")
    void confirmAndDailyLimit() throws Exception {
        given(placeConfirmationService.confirm(any(), eq(placeId))).willReturn(
                new PlaceConfirmationResponseDto(ZonedDateTime.now(), "VISITOR", false, false));
        mockMvc.perform(post("/api/v1/places/" + placeId + "/confirmations").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastCheckedBy", is("VISITOR")))
                .andExpect(jsonPath("$.data.stale", is(false)))
                .andExpect(jsonPath("$.data.alreadyConfirmedToday", is(false)));

        given(placeConfirmationService.confirm(any(), eq(placeId))).willThrow(new ConfirmDailyLimitException());
        mockMvc.perform(post("/api/v1/places/" + placeId + "/confirmations").with(authentication(auth)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error", is("정보 확인은 하루 30곳까지 할 수 있어요. 내일 다시 눌러 주세요.")));
    }
}
