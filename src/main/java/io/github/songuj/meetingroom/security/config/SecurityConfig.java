package io.github.songuj.meetingroom.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import io.github.songuj.meetingroom.common.logging.RequestLogFilter;
import io.github.songuj.meetingroom.security.handler.RestAccessDeniedHandler;
import io.github.songuj.meetingroom.security.handler.RestAuthenticationEntryPoint;
import io.github.songuj.meetingroom.security.jwt.JwtAuthFilter;
import io.github.songuj.meetingroom.security.jwt.JwtProvider;
import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity   // ⚠️ 03에는 없던 줄: Boot 4의 @WebMvcTest는 시큐리티 자동 설정을 안 불러와서, 없으면 HttpSecurity 빈이 없다는 오류 (README [8])
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtProvider jwtProvider) throws Exception {
        http
                .csrf(csrf -> csrf.disable())                 // 토큰을 헤더로 받음 → CSRF 성립 안 함 (03 [9] 함정 3)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))   // 세션 안 만듦: 매 요청 토큰으로 확인
                .formLogin(form -> form.disable())            // 로그인 HTML 화면 끔 (로그인은 POST /auth/login)
                .httpBasic(basic -> basic.disable())          // 브라우저 아이디·비밀번호 팝업 끔
                // 위에서부터 처음 맞는 줄 하나만 적용된다 → 좁은 규칙을 위에, 넓은 규칙을 아래에
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()   // ⭐ 없으면 404·405가 401로 바뀜 (03 [9] 함정 1)
                        .requestMatchers(HttpMethod.POST, "/members", "/auth/login").permitAll()   // 가입·로그인: 토큰이 없을 때 쓰는 주소
                        .requestMatchers(HttpMethod.GET, "/rooms/*/availability").permitAll()      // 빈 시간 조회만 공개
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()   // API 문서
                        .requestMatchers("/actuator/health").permitAll()                    // k6 준비 요청 (8단계 05)
                        .requestMatchers("/actuator/**").hasRole("ADMIN")                   // metrics 등에는 서버 내부 정보 → 관리자만 ("ROLE_ADMIN"을 찾음)
                        .anyRequest().authenticated())                                     // 나머지는 로그인 필요
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new RestAuthenticationEntryPoint())   // 누군지 모름 → 401
                        .accessDeniedHandler(new RestAccessDeniedHandler()))           // 권한 없음 → 403
                // 토큰 확인 필터를 시큐리티 기본 로그인 필터 자리 앞에 끼운다 (@Component가 아니라 여기서 new)
                .addFilterBefore(new JwtAuthFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class)
                // 요청 로그: JwtAuthFilter 바로 뒤 (회원 번호를 알 수 있고, 401·403 응답보다 바깥)
                .addFilterAfter(new RequestLogFilter(), JwtAuthFilter.class);

        return http.build();
    }
}
