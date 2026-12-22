package io.github.songuj.meetingroom.security.handler;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import io.github.songuj.meetingroom.security.jwt.JwtAuthFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 401: 로그인이 필요한 주소인데 누군지 모름
// @Component 없음: SecurityConfig에서 new로 만들어 exceptionHandling에 넣는다
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        // JwtAuthFilter가 남긴 이유(만료·위조)가 있으면 그걸, 없으면(토큰 자체가 없음) 기본 문구
        Object reason = request.getAttribute(JwtAuthFilter.ERROR_ATTRIBUTE);
        String message = reason != null ? reason.toString() : "로그인이 필요합니다.";

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader("WWW-Authenticate", "Bearer");   // "Bearer 토큰으로 인증하라"는 표준 안내
        response.setContentType("application/json;charset=UTF-8");
        // 메시지는 위에서 정한 고정 문구 3개뿐이라 문자열로 직접 만든다 (사용자 입력이 들어가지 않음)
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
