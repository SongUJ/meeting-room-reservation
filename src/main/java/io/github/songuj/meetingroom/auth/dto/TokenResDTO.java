package io.github.songuj.meetingroom.auth.dto;

public record TokenResDTO(String accessToken, String tokenType, long expiresIn) {   // expiresIn: 몇 초 뒤 만료

    // 스프링 DEBUG 로그가 응답을 쓸 때 이 toString()을 찍는다 → 토큰을 가린다 (JSON 응답 본문에는 그대로 나감)
    @Override
    public String toString() {
        return "TokenResDTO[accessToken=****, tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}
