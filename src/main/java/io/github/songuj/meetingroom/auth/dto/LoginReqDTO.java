package io.github.songuj.meetingroom.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginReqDTO(@NotBlank String username, @NotBlank String password) {

    // record가 자동으로 만드는 toString()은 모든 필드를 찍는다 → 비밀번호 원문이 로그에 남음
    // (스프링 DEBUG 로그가 요청 본문을 읽은 뒤 이 toString()을 찍는다)
    @Override
    public String toString() {
        return "LoginReqDTO[username=" + username + ", password=****]";
    }
}
