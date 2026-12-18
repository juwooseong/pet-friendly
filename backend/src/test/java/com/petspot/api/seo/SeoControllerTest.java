package com.petspot.api.seo;

import com.petspot.application.seo.SeoPageService;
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
    private SeoPageService seoPageService;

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
    @DisplayName("로그인 없이 사이트맵 색인·화면·장소 파일을 application/xml로 받는다")
    void sitemaps() throws Exception {
        given(seoService.sitemapIndex()).willReturn("<sitemapindex/>");
        given(seoService.pagesSitemap()).willReturn("<urlset>pages</urlset>");
        given(seoService.placesSitemap(2)).willReturn("<urlset>2</urlset>");

        mockMvc.perform(get("/api/v1/seo/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/xml;charset=UTF-8"))
                .andExpect(content().string("<sitemapindex/>"));
        mockMvc.perform(get("/api/v1/seo/sitemap-pages.xml")).andExpect(content().string("<urlset>pages</urlset>"));
        mockMvc.perform(get("/api/v1/seo/sitemap-places-2.xml")).andExpect(content().string("<urlset>2</urlset>"));
    }

    @Test
    @DisplayName("로그인 없이 장소 head 조각을 text/html로 받는다")
    void placeHead() throws Exception {
        given(seoPageService.placeHead("abc")).willReturn("<title>t</title>\n");

        mockMvc.perform(get("/api/v1/seo/place-head/abc"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string("<title>t</title>\n"));
    }

    @Test
    @DisplayName("로그인 없이 장소 본문·지역 head·지역 본문 조각을 text/html로 받는다 (path는 /area 뒤, 생략하면 전국)")
    void bodies() throws Exception {
        given(seoPageService.placeBody("abc")).willReturn("<main>p</main>");
        given(seoPageService.areaHead("/seoul/gangnam-gu/cafe")).willReturn("<title>a</title>");
        given(seoPageService.areaBody("")).willReturn("<main>all</main>");

        mockMvc.perform(get("/api/v1/seo/place-body/abc"))
                .andExpect(status().isOk()).andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string("<main>p</main>"));
        mockMvc.perform(get("/api/v1/seo/area-head").param("path", "/seoul/gangnam-gu/cafe"))
                .andExpect(status().isOk()).andExpect(content().string("<title>a</title>"));
        mockMvc.perform(get("/api/v1/seo/area-body"))
                .andExpect(status().isOk()).andExpect(content().string("<main>all</main>"));
    }
}
