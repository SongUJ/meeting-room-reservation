package io.github.songuj.meetingroom.reservation.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;

// PATCH /reservations/{id} 요청 본문: 시간만 바꾸므로 시작·종료 2개만 받는다
// (예약 번호는 URL의 {id}로, 회의실·예약자는 바꾸지 않으니 받지 않음)
public record ReservationTimeReqDTO(
    @NotNull LocalDateTime start,
    @NotNull LocalDateTime end,
    @NotNull Long version) {

}
