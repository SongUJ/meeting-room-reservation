package io.github.songuj.meetingroom.auth.controller;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import io.github.songuj.meetingroom.auth.dto.LoginReqDTO;
import io.github.songuj.meetingroom.auth.dto.TokenResDTO;
import io.github.songuj.meetingroom.security.jwt.JwtProvider;
import io.github.songuj.meetingroom.security.userdetails.MemberDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtProvider jwtProvider;

    @PostMapping("/auth/login")
    public TokenResDTO login(@Valid @RequestBody LoginReqDTO req) {
        // 실패하면 AuthenticationException → GlobalExceptionHandler가 401
        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(req.username(), req.password()));

        // 인증 성공 → principal은 MemberUserDetailsService가 돌려준 MemberDetails
        MemberDetails member = (MemberDetails) result.getPrincipal();
        String token = jwtProvider.create(member.id(), member.username(), member.role());
        return new TokenResDTO(token, "Bearer", jwtProvider.getTtlSeconds());
    }
}
