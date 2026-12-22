package io.github.songuj.meetingroom.member.dto;

import io.github.songuj.meetingroom.member.entity.Member;

public record MemberResDTO(Long id, String username) {
    public static MemberResDTO from(Member member) {
        return new MemberResDTO(member.getId(), member.getUsername());
    }
}
