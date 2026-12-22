package io.github.songuj.meetingroom.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginReqDTO(@NotBlank String username, @NotBlank String password) {
}
