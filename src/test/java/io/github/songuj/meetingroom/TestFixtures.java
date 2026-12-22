package io.github.songuj.meetingroom;

import java.time.LocalDateTime;

import org.springframework.test.util.ReflectionTestUtils;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.entity.MemberRole;
import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.security.LoginMember;

// 테스트용 엔티티를 만드는 도우미.
// 엔티티는 id를 DB가 정해서 setter가 없다. DB 없이 "id가 이미 붙은 엔티티"가 필요할 때는
// ReflectionTestUtils(스프링 테스트 도구)로 private id 필드에 직접 값을 넣는다.
public final class TestFixtures {

    private TestFixtures() { }

    public static Room room(Long id, String name) {
        Room room = new Room(name, 10);
        ReflectionTestUtils.setField(room, "id", id);
        return room;
    }

    public static Member member(Long id, String username) {
        Member member = new Member(username, "encoded-password");
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    // 로그인한 사용자 (JWT 필터가 SecurityContext에 넣는 값과 같은 모양)
    public static LoginMember loginUser(Long id, String username) {
        return new LoginMember(id, username, MemberRole.USER);
    }

    public static LoginMember loginAdmin(Long id, String username) {
        return new LoginMember(id, username, MemberRole.ADMIN);
    }

    public static Reservation reservation(Long id, Room room, Member member,
                                          LocalDateTime start, LocalDateTime end) {
        Reservation reservation = new Reservation(room, member, start, end);
        ReflectionTestUtils.setField(reservation, "id", id);
        // DB에서 읽은 예약처럼 version도 채운다 (처음 INSERT된 예약은 0). 비워 두면 changeTime()의 버전 비교에서 NullPointerException
        ReflectionTestUtils.setField(reservation, "version", 0L);
        return reservation;
    }
}
