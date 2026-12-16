package com.petspot.api.report;

import com.petspot.application.report.AdminReportService;
import com.petspot.domain.report.entity.ReportStatus;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.entity.UserRole;
import com.petspot.global.config.SecurityConfig;
import com.petspot.global.dto.PageResponse;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 관리자 제보 API 권한 (TSK-BE-046): 비로그인 401, 일반 회원 403, 관리자만 통과. 처리 규칙은 AdminReportIntegrationTest(실DB).
 */
@WebMvcTest(AdminReportController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class AdminReportControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private AdminReportService adminReportService;
    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;
    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;
    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    private UsernamePasswordAuthenticationToken userAuth;
    private UsernamePasswordAuthenticationToken adminAuth;

    @BeforeEach
    void setUp() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            jakarta.servlet.http.HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(401);
            return null;
        }).when(customAuthenticationEntryPoint).commence(any(), any(), any());
        userAuth = auth(User.register("user@petspot.com", "hash", "회원"));
        User admin = User.register("admin@petspot.com", "hash", "관리자");
        ReflectionTestUtils.setField(admin, "role", UserRole.ADMIN); // 관리자는 DB에서 지정한다 (RUNBOOK)
        adminAuth = auth(admin);
    }

    private UsernamePasswordAuthenticationToken auth(User user) {
        CustomUserDetails details = new CustomUserDetails(user);
        return new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
    }

    @Test
    @DisplayName("비로그인 401, 일반 회원 403(JSON 오류 문구), 관리자는 목록을 받는다")
    void only_admin_can_list() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/reports").with(authentication(userAuth)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error", is("관리자만 쓸 수 있습니다.")));
        mockMvc.perform(post("/api/v1/admin/reports/" + UUID.randomUUID() + "/approve").with(authentication(userAuth)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(adminReportService);

        given(adminReportService.list(ReportStatus.PENDING, 0, 20)).willReturn(new PageResponse<>(List.of(), 0, 20, 3, 1, true));
        mockMvc.perform(get("/api/v1/admin/reports").with(authentication(adminAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements", is(3)));
    }

    @Test
    @DisplayName("거절 사유가 없으면 400")
    void reject_requires_reason() throws Exception {
        mockMvc.perform(post("/api/v1/admin/reports/" + UUID.randomUUID() + "/reject").with(authentication(adminAuth))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(adminReportService);
    }
}
