package com.petspot.global.config;

import com.petspot.global.security.CustomAuthenticationEntryPoint;
import com.petspot.global.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    /*
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exception -> exception.authenticationEntryPoint(customAuthenticationEntryPoint))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**", "/api/v1/places/**", "/h2-console/**", "/error", "/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
    */

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 1. CORS 설정 추가
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exception -> exception.authenticationEntryPoint(customAuthenticationEntryPoint))
                .authorizeHttpRequests(auth -> auth
                        // 비밀번호 변경은 /api/v1/auth/** 하위 경로이지만 JWT 인증이 필요하므로 permitAll보다 먼저 명시
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/auth/password").authenticated()
                        // 리뷰 사진 보기는 누구나, 올리기는 로그인 필요(anyRequest)
                        .requestMatchers(HttpMethod.GET, "/api/v1/review-images/**").permitAll()
                        // 산책 지수는 로그인하지 않은 홈에서도 보여 준다 (TSK-BE-042)
                        .requestMatchers(HttpMethod.GET, "/api/v1/walk-index", "/api/v1/walk-forecast").permitAll()
                        // 검색엔진용 robots.txt·sitemap.xml (nginx가 /robots.txt, /sitemap.xml을 넘겨준다)
                        .requestMatchers(HttpMethod.GET, "/api/v1/seo/**").permitAll()
                        // 장소 정보 수정 제보는 /api/v1/places/** 아래지만 로그인 필요 (TSK-BE-045)
                        .requestMatchers(HttpMethod.POST, "/api/v1/places/*/reports").authenticated()
                        // 2. "/favicon.ico" 경로를 permitAll에 추가하여 인증 로그 에러 방지
                        .requestMatchers("/api/v1/auth/**", "/api/v1/places/**", "/h2-console/**", "/error", "/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html", "/favicon.ico").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // 3. CORS 구체적 규칙 정의를 위한 Bean 추가
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // 프론트엔드 개발 서버 주소 허용
        // localtest.me:3000은 Kakao Maps JavaScript SDK 도메인 등록(로컬 개발용)에 맞춰 접속하는 주소
        configuration.setAllowedOrigins(List.of(
                "http://localhost:3000",
                "http://127.0.0.1:3000",
                "http://localtest.me:3000"
        ));
        // 모든 HTTP 메서드 허용 (GET, POST, PUT, PATCH, DELETE, OPTIONS 등)
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        // 모든 헤더 허용
        configuration.setAllowedHeaders(List.of("*"));
        // 자격 증명(Cookie, Authorization 헤더 등) 허용 설정
        configuration.setAllowCredentials(true);
        // 강제 비밀번호 변경 여부를 프런트가 판별할 수 있도록 커스텀 응답 헤더 노출
        configuration.setExposedHeaders(List.of(
                com.petspot.global.security.PasswordChangeRequiredInterceptor.PASSWORD_CHANGE_REQUIRED_HEADER));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
