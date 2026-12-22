package io.github.songuj.meetingroom.reservation.entity;

import java.time.Duration;
import java.time.LocalDateTime;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.room.entity.Room;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity 
@Table(name="reservation", indexes = @Index(name = "idx_room_start", columnList = "room_id, start_at"))
@Getter 
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

    public static final Duration MAX_DURATION = Duration.ofHours(24);

    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // optional = false
    // DDL: room_id NOT NULL (회의실 없는 예약은 저장 불가)
    // 조회: Hibernate가 JOIN할 때 inner join 사용 (true면 left outer join) FetchType이 EAGER이거나 Hibernate가 자동으로 JOIN할 때만 적용
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", foreignKey = @ForeignKey(name = "fk_reservation_room"))
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", foreignKey = @ForeignKey(name = "fk_reservation_member"))
    private Member member;

    @Column(name="start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name="end_at", nullable = false)
    private LocalDateTime endAt;

    @Version
    private Long version;

    public Reservation(Room room, Member member, LocalDateTime startAt, LocalDateTime endAt) {
        validateTime(startAt, endAt);   // 잘못된 예약은 만들 수조차 없게
        this.room = room;
        this.member = member;
        this.startAt = startAt;
        this.endAt = endAt;
    }

    // 시작·종료를 "같이" 바꾸는 유일한 방법
    // 트랜잭션 안에서 부르면 변경 감지로 UPDATE가 나감 (save() 필요 없음)
    public void changeTime(LocalDateTime startAt, LocalDateTime endAt) {
        validateTime(startAt, endAt);   // 실패하면 여기서 예외 → 아래 두 줄은 실행 안 됨 (필드는 원래 값 그대로)
        this.startAt = startAt;
        this.endAt = endAt;
    }

    // 이 예약이 memberId 회원의 것인지 (서비스의 본인 확인 checkOwner에서 씀)
    // Long끼리 == 는 숫자가 아니라 "같은 객체인지"를 비교 → -128~127만 우연히 맞고 128부터 틀림 (8단계 04 [6]) → equals
    // member.getId()는 LAZY 프록시여도 쿼리 없이 꺼낼 수 있다 (프록시가 id는 이미 들고 있음)
    public boolean isOwnedBy(Long memberId) {
        return member.getId().equals(memberId);
    }

    // 서비스의 isAvailable()처럼 "엔티티 없이" 시간만 검사할 때도 쓰려고 static
    public static void validateTime(LocalDateTime startAt, LocalDateTime endAt) {
        if (!endAt.isAfter(startAt)) {   // 종료가 시작보다 뒤가 아니면(거꾸로이거나 같으면) 거부
            throw new IllegalArgumentException("종료 시각이 시작 시각보다 뒤여야 합니다.");
        }

        if (Duration.between(startAt, endAt).compareTo(MAX_DURATION) > 0) {   // 24시간 초과 거부 (정확히 24시간은 허용)
            throw new IllegalArgumentException("예약은 최대 24시간까지 가능합니다.");
        }
    }
}
