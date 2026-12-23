package io.github.songuj.meetingroom.common.logging;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.songuj.meetingroom.security.LoginMember;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 요청 하나당 한 줄: "POST /reservations 201 142ms member=1"
// ⚠️ 헤더·본문·쿼리 문자열은 찍지 않는다 (토큰·비밀번호가 들어 있음)
// @Component를 붙이지 않는다: SecurityConfig에서 new로 시큐리티 체인에 넣는다 (붙이면 톰캣 필터로도 등록돼 두 번 실행)
public class RequestLogFilter extends OncePerRequestFilter {

    // 로거 이름을 클래스 이름 대신 "request"로: 운영에서 이 로거만 따로 파일로 빼거나 레벨을 바꾸기 쉽게
    private static final Logger log = LoggerFactory.getLogger("request");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        int status = 0;
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } catch (IOException | ServletException | RuntimeException e) {
            // 처리 못 한 예외가 올라오면 아직 응답 상태가 정해지지 않았다 → 톰캣이 만들 500으로 적는다
            status = 500;
            throw e;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            log.info("{} {} {} {}ms member={}", request.getMethod(), request.getRequestURI(), status, ms, memberId());
        }
    }

    // 토큰이 맞았으면 JwtAuthFilter가 넣은 LoginMember의 번호, 아니면 "-"
    private String memberId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginMember member) {
            return String.valueOf(member.id());
        }
        return "-";
    }
}
