package io.github.songuj.meetingroom.security;

import io.github.songuj.meetingroom.member.entity.MemberRole;

// JWT를 검증한 뒤 "이 요청은 누구"를 담는 값. SecurityContext의 principal 자리에 들어간다
// 컨트롤러에서는 @AuthenticationPrincipal LoginMember 로 꺼낸다
public record LoginMember(Long id, String username, MemberRole role) {
    public boolean isAdmin() {
        return role == MemberRole.ADMIN;
    }
}
