package io.github.songuj.meetingroom.security.jwt;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.songuj.meetingroom.security.LoginMember;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// @Component를 붙이지 않는다 (붙이면 톰캣 필터로도 등록돼서 두 번 실행. 03 [9] 함정 2)
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ERROR_ATTRIBUTE = "jwt.error";
    private static final String PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    public JwtAuthFilter(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith(PREFIX)) {
            try {
                LoginMember loginMember = jwtProvider.parse(header.substring(PREFIX.length()));

                // 권한 목록: hasRole("ADMIN")이 찾는 "ROLE_ADMIN" 모양으로
                List<SimpleGrantedAuthority> authorities =
                        List.of(new SimpleGrantedAuthority("ROLE_" + loginMember.role().name()));

                // 생성자에 권한 목록을 주면 "인증 완료" 객체 (03 [5]). 비밀번호 자리는 필요 없어서 null
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(loginMember, null, authorities);

                // 빈 SecurityContext를 새로 만들어 넣는다 (기존 것을 꺼내 고치지 않는다: 다른 스레드와 공유될 수 있어서)
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            } catch (ExpiredJwtException e) {
                request.setAttribute(ERROR_ATTRIBUTE, "만료된 토큰입니다.");
            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute(ERROR_ATTRIBUTE, "올바르지 않은 토큰입니다.");
            }
        }

        // 토큰이 없거나 틀려도 여기서 막지 않는다. 막는 건 뒤의 AuthorizationFilter (03 [5])
        chain.doFilter(request, response);
    }
}
