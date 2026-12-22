package io.github.songuj.meetingroom.security.userdetails;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.entity.MemberRole;

public record MemberDetails(Long id, String username, String password, MemberRole role) implements UserDetails {
    
    public static MemberDetails from(Member member) {
        return new MemberDetails(member.getId(), member.getUsername(), member.getPassword(), member.getRole());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // hasRole("ADMIN")은 "ROLE_ADMIN"을 찾는다
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }
}
