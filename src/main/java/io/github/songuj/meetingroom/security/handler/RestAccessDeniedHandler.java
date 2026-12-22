package io.github.songuj.meetingroom.security.handler;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 403: 누군지는 아는데 이 주소를 쓸 권한이 없음 (URL 규칙에서 막힌 경우. 예: USER가 /actuator/metrics)
// 서비스의 본인 확인(checkOwner)에서 나는 403은 여기가 아니라 GlobalExceptionHandler가 만든다
// @Component 없음: SecurityConfig에서 new로 만들어 exceptionHandling에 넣는다
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"권한이 없습니다.\"}");
    }
}
