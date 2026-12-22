package io.github.songuj.meetingroom.member.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.songuj.meetingroom.member.dto.MemberResDTO;
import io.github.songuj.meetingroom.member.dto.SignUpReqDTO;
import io.github.songuj.meetingroom.member.service.MemberService;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class MemberController {
    
    private final MemberService memberService;

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResDTO signUp(@Valid @RequestBody SignUpReqDTO req) {
        return MemberResDTO.from(memberService.signUp(req.username(), req.password()));
    }

}
