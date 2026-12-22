package io.github.songuj.meetingroom.member.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MemberService {
    
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;   // [4]의 AuthConfig에서 만드는 BCrypt

    @Transactional
    public Member signUp(String username, String rawPassword) {
        // [1] 빠른 확인: 대부분의 중복은 여기서 친절한 메시지로 끝남
        if (memberRepository.existsByUsername(username)) {
            throw new IllegalStateException("이미 사용 중인 아이디입니다.");
        }
        // [2] 최종 확인: 같은 아이디로 "동시에" 가입하면 둘 다 [1]을 통과할 수 있다 → DB 유니크 제약이 막는다
        try {
            return memberRepository.saveAndFlush(new Member(username, passwordEncoder.encode(rawPassword)));
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("이미 사용 중인 아이디입니다.");
        }
    }
}
