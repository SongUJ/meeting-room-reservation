package io.github.songuj.meetingroom.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.repository.MemberRepository;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;
import io.github.songuj.meetingroom.security.LoginMember;
import io.github.songuj.meetingroom.member.entity.MemberRole;

// 갱신 분실(lost update) 재현: A와 B가 같은 예약 화면을 열고, A가 먼저 저장한 뒤 B가 예전 화면으로 저장
// 서비스 메서드 호출 하나 = HTTP 요청 하나 = 트랜잭션 하나 (화면 열기 = findById, 저장 = changeTime)
// ⚠️ 실제 MySQL(meetingroom)에 붙는 테스트. DB가 떠 있고 reservation.version 컬럼이 있어야 한다 (8단계 04 [6-3])
// ⚠️ @Transactional을 붙이지 않는다: 붙이면 전부 한 트랜잭션이 되어 커밋(=version 증가)이 일어나지 않는다
//    → 대신 테스트가 남긴 데이터는 @AfterEach에서 직접 지운다
@SpringBootTest
class ReservationLostUpdateTest {

    @Autowired ReservationService reservationService;
    @Autowired RoomRepository roomRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long roomId;
    Long memberId;
    LoginMember owner;   // 예약한 본인 (A와 B 모두 본인이 두 화면에서 수정하는 상황)
    Long reservationId;

    LocalDateTime ten = LocalDateTime.of(2026, 6, 15, 10, 0);

    @BeforeEach
    void setUp() {
        // 이름이 unique라 기초 데이터·이전 실행의 잔여 데이터와 안 겹치게 시각을 붙임
        roomId = roomRepository.save(new Room("갱신분실테스트-" + System.nanoTime(), 4)).getId();
        Member member = memberRepository.save(new Member("lostupdate-" + System.nanoTime(), "NO_LOGIN"));
        memberId = member.getId();
        owner = new LoginMember(memberId, member.getUsername(), MemberRole.USER);
        reservationId = reservationService.reserve(roomId, memberId, ten, ten.plusHours(1)).getId();   // 10~11시, version 0
    }

    @AfterEach
    void tearDown() {
        // 예약(자식) → 회의실(부모) 순서로 지운다
        jdbcTemplate.update("delete from reservation where room_id = ?", roomId);
        jdbcTemplate.update("delete from room where id = ?", roomId);
        jdbcTemplate.update("delete from member where id = ?", memberId);   // 예약이 회원도 가리키므로 예약 다음에 지운다
    }

    @Test
    void 화면을_연_뒤_다른_사람이_먼저_저장했으면_409이고_먼저_저장한_내용이_남는다() {
        // given - A와 B가 같은 수정 화면을 엶 (둘 다 version 0을 받음)
        Long seenByA = reservationService.findById(reservationId).getVersion();
        Long seenByB = reservationService.findById(reservationId).getVersion();

        // when - A가 먼저 14~15시로 저장 → 커밋 때 Hibernate가 version을 1로 올림
        reservationService.changeTime(reservationId, ten.plusHours(4), ten.plusHours(5), seenByA, owner);

        // then - B는 A의 변경을 모르는 채 예전 화면(version 0)으로 16~17시 저장 → 409로 바뀌는 예외
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> reservationService.changeTime(reservationId, ten.plusHours(6), ten.plusHours(7), seenByB, owner));
        assertEquals("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요.", e.getMessage());

        // then - DB에는 A가 바꾼 14시가 남아 있다 (버전 검사가 없으면 B의 16시로 덮여서 A의 변경이 사라짐)
        Reservation result = reservationService.findById(reservationId);
        assertEquals(ten.plusHours(4), result.getStartAt());
        assertEquals(1L, result.getVersion());
    }

    @Test
    void 새로_고침해서_최신_버전으로_다시_저장하면_성공하고_버전이_또_오른다() {
        // given - A가 먼저 저장해서 version 1이 됨
        Long seenByA = reservationService.findById(reservationId).getVersion();
        reservationService.changeTime(reservationId, ten.plusHours(4), ten.plusHours(5), seenByA, owner);

        // when - B가 409를 받고 화면을 새로 고침 → 최신 버전(1)으로 다시 저장
        Long refreshedByB = reservationService.findById(reservationId).getVersion();
        reservationService.changeTime(reservationId, ten.plusHours(6), ten.plusHours(7), refreshedByB, owner);

        // then - 이번에는 B가 A의 변경을 보고 판단한 것이므로 저장되고, version은 2
        Reservation result = reservationService.findById(reservationId);
        assertEquals(ten.plusHours(6), result.getStartAt());
        assertEquals(2L, result.getVersion());
    }
}
