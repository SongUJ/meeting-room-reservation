package io.github.songuj.meetingroom.auth.dto;

public record TokenResDTO(String accessToken, String tokenType, long expiresIn) {   // expiresIn: 몇 초 뒤 만료
}
