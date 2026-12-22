package io.github.songuj.meetingroom.reservation.dto;

import java.time.LocalDateTime;

import io.github.songuj.meetingroom.reservation.entity.Reservation;

public record ReservationResDTO(
    Long id,
    String room,
    String reservedBy,
    LocalDateTime start,
    LocalDateTime end,
    Long version) {

    // ⚠️ getRoom().getName(), getMember().getUsername(): room·member 둘 다 LAZY라서 여기서 SELECT가 나간다
    //    → 목록에서는 N+1의 씨앗. 그래서 조회 쿼리 3개에서 room·member를 join fetch 한다 (README 6-3)
    // 응답 필드 이름 reservedBy는 그대로 (화면 입장에서 뜻이 같음). 값만 "로그인한 회원의 아이디"로
    public static ReservationResDTO from(Reservation reservation) {
        return new ReservationResDTO(reservation.getId(), reservation.getRoom().getName(), reservation.getMember().getUsername(),
        reservation.getStartAt(), reservation.getEndAt(), reservation.getVersion());
    }
}
