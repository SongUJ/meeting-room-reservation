package io.github.songuj.meetingroom.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignUpReqDTO(
    @NotBlank @Pattern(regexp = "^[a-z0-9]{4,20}$", message = "아이디는 영문 소문자·숫자 4~20자여야 합니다.") String username,
    @NotBlank @Size(min = 8, max = 64, message = "비밀번호는 8~64자여야 합니다.") String password) {

    // record 자동 toString()은 비밀번호 원문까지 찍는다 → 가린다
    @Override
    public String toString() {
        return "SignUpReqDTO[username=" + username + ", password=****]";
    }
}
