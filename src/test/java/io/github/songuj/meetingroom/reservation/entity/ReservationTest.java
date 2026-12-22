package io.github.songuj.meetingroom.reservation.entity;

import static io.github.songuj.meetingroom.TestFixtures.member;
import static io.github.songuj.meetingroom.TestFixtures.room;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.room.entity.Room;

// 엔티티 단위 테스트: 스프링도 DB도 안 띄움 (new로 만들고 메서드만 호출)
// 확인할 것: 시간 규칙(종료 > 시작, 24시간 이하)을 엔티티가 스스로 지키는지
class ReservationTest {

    LocalDateTime ten    = LocalDateTime.of(2026, 11, 13, 10, 0);
    LocalDateTime eleven = LocalDateTime.of(2026, 11, 13, 11, 0);
    LocalDateTime noon   = LocalDateTime.of(2026, 11, 13, 12, 0);

    Room roomA = room(1L, "A회의실");
    Member hong = member(1L, "hong");

    // ---- changeTime ----

    @Test
    void 정상_시간으로_changeTime_하면_두_필드가_바뀐다() {
        // given
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        // when
        reservation.changeTime(eleven, noon);

        // then
        assertEquals(eleven, reservation.getStartAt());
        assertEquals(noon, reservation.getEndAt());
    }

    @Test
    void 거꾸로_된_시간으로_changeTime_하면_예외가_나고_필드는_원래_값_그대로다() {
        // given
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        // when + then - 종료(10시)가 시작(12시)보다 앞
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> reservation.changeTime(noon, ten));
        assertEquals("종료 시각이 시작 시각보다 뒤여야 합니다.", e.getMessage());

        // then - 검증이 변경보다 먼저라서 반쯤 바뀐 상태가 없다
        assertEquals(ten, reservation.getStartAt());
        assertEquals(eleven, reservation.getEndAt());
    }

    @Test
    void 시작과_종료가_같으면_changeTime_예외() {
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        assertThrows(IllegalArgumentException.class,
                () -> reservation.changeTime(noon, noon));
    }

    @Test
    void 최대_길이를_1분이라도_넘겨서_changeTime_하면_예외가_나고_필드는_그대로다() {
        // given
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);
        LocalDateTime overByOneMinute = ten.plusHours(24).plusMinutes(1);

        // when + then
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> reservation.changeTime(ten, overByOneMinute));
        assertEquals("예약은 최대 24시간까지 가능합니다.", e.getMessage());

        assertEquals(ten, reservation.getStartAt());
        assertEquals(eleven, reservation.getEndAt());
    }

    @Test
    void 정확히_24시간으로_changeTime_하면_바뀐다() {
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        reservation.changeTime(ten, ten.plusHours(24));

        assertEquals(ten.plusHours(24), reservation.getEndAt());
    }

    // ---- 생성자 ----

    @Test
    void 최대_길이를_넘겨서_생성하면_예외() {
        // 생성자도 검증 → 24시간 넘는 예약은 객체 자체를 만들 수 없다
        assertThrows(IllegalArgumentException.class,
                () -> new Reservation(roomA, hong, ten, ten.plusHours(24).plusMinutes(1)));
    }

    @Test
    void 거꾸로_된_시간으로_생성하면_예외() {
        assertThrows(IllegalArgumentException.class,
                () -> new Reservation(roomA, hong, eleven, ten));
    }

    @Test
    void 정확히_24시간이면_생성된다() {
        assertDoesNotThrow(() -> new Reservation(roomA, hong, ten, ten.plusHours(24)));
    }

    // ---- isOwnedBy: 본인 예약인지 ----

    @Test
    void 예약한_회원의_id면_true() {
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        assertTrue(reservation.isOwnedBy(1L));
    }

    @Test
    void 다른_회원의_id면_false() {
        Reservation reservation = new Reservation(roomA, hong, ten, eleven);

        assertFalse(reservation.isOwnedBy(2L));
    }
}
