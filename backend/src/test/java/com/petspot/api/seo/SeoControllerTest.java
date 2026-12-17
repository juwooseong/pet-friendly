package com.petspot.api.seo;

import com.petspot.application.seo.SeoService;
import com.petspot.global.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SeoController.class)
@Import({SecurityConfig.class, com.petspot.global.security.JwtAuthenticationFilter.class})
class SeoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SeoService seoService;

    @MockBean
    private com.petspot.global.util.JwtTokenProvider jwtTokenProvider;

    @MockBean
    private com.petspot.global.security.CustomUserDetailsService customUserDetailsService;

    @MockBean
    private com.petspot.global.security.CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    @Test
    @DisplayName("로그인 없이 robots.txt를 text/plain으로 받는다")
    void robotsTxt() throws Exception {
        given(seoService.robotsTxt()).willReturn("User-agent: *\n");

        mockMvc.perform(get("/api/v1/seo/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "max-age=3600, public"))
                .andExpect(content().string("User-agent: *\n"));
    }

    @Test
    @DisplayName("로그인 없이 sitemap.xml을 application/xml로 받는다")
    void sitemapXml() throws Exception {
        given(seoService.sitemapXml()).willReturn("<urlset/>");

        mockMvc.perform(get("/api/v1/seo/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/xml;charset=UTF-8"))
                .andExpect(content().string("<urlset/>"));
    }

    @Test
    @DisplayName("로그인 없이 장소 head 조각을 text/html로 받는다")
    void placeHead() throws Exception {
        given(seoService.placeHead("abc")).willReturn("<title>t</title>\n");

        mockMvc.perform(get("/api/v1/seo/place-head/abc"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string("<title>t</title>\n"));
    }
}
