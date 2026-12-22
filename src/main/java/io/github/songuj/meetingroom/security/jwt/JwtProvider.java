package io.github.songuj.meetingroom.security.jwt;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.github.songuj.meetingroom.member.entity.MemberRole;
import io.github.songuj.meetingroom.security.LoginMember;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtProvider {

    private final SecretKey key;
    private final long ttlSeconds;

    public JwtProvider(@Value("${jwt.secret}") String secret,
                       @Value("${jwt.access-token-ttl-seconds}") long ttlSeconds) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));   // 32바이트보다 짧으면 WeakKeyException
        this.ttlSeconds = ttlSeconds;
    }

    public String create(Long memberId, String username, MemberRole role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(memberId))   // "sub": 회원 번호 (아이디가 아니라 안 바뀌는 번호)
                .claim("username", username)
                .claim("role", role.name())          // "USER" / "ADMIN"
                .issuedAt(new Date(now))
                .expiration(new Date(now + ttlSeconds * 1000))
                .signWith(key)
                .compact();
    }

    // 서명·만료 검사 → 통과하면 LoginMember. 실패하면 JwtException 계열 예외
    public LoginMember parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return new LoginMember(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                MemberRole.valueOf(claims.get("role", String.class)));
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }
}
