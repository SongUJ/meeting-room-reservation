package io.github.songuj.meetingroom.security.userdetails;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.songuj.meetingroom.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MemberUserDetailsService implements UserDetailsService {
    
    private final MemberRepository memberRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        // 아이디로 회원을 찾아 시큐리티가 쓰는 모양(MemberDetails)으로 바꿔 준다
        // 없으면 UsernameNotFoundException → 시큐리티가 "비밀번호 틀림"과 똑같이 BadCredentialsException(401)으로 바꾼다
        return memberRepository.findByUsername(username)
                .map(MemberDetails::from)
                .orElseThrow(() -> new UsernameNotFoundException(username));
    }

}
