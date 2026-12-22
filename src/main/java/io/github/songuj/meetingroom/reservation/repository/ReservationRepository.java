package io.github.songuj.meetingroom.reservation.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import jakarta.persistence.LockModeType;

// 예약 저장소 (Spring Data JPA 인터페이스 하나)
// save·deleteById 등은 JpaRepository에서 물려받는다
// 쿼리 전에 자바로 계산할 것(24시간 하한, Pageable)은 default 메서드로 → 구현 클래스가 필요 없음
//   (9단계 04 뒤 리팩터링: 예전에는 자체 인터페이스 + JpaReservationRepository + SpringDataReservationRepository 3겹이었다.
//    6단계에서 메모리·JPA 구현을 바꿔 끼우려고 나눴는데, 구현이 JPA 하나로 정리돼서 합쳤다)
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    // ── 단건 조회 ──────────────────────────────────────────

    // 물려받은 findById를 다시 선언해서 room·member를 같이 가져오게 한다 (LEFT JOIN 한 번)
    // 없으면 open-in-view=false라 컨트롤러에서 ReservationResDTO.from()이 LAZY를 건드릴 때 LazyInitializationException(500)
    @Override
    @EntityGraph(attributePaths = {"room", "member"})
    Optional<Reservation> findById(Long id);

    // changeTime() 전용: 예약 행에 X 락(FOR UPDATE)을 걸며 읽기 (8단계 04 [4])
    // 일반 SELECT로 읽으면 그 순간 REPEATABLE READ 스냅샷이 찍혀서, 뒤에 회의실 락을 얻어도
    // 겹침 검사가 락을 얻기 전의 옛날 데이터를 읽는다. 잠그며 읽기는 스냅샷을 만들지 않는다
    // join fetch해도 SQL은 "for update of r1_0" → 예약 행만 잠그고 회의실·회원 행은 안 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r join fetch r.room join fetch r.member where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    // ── 겹침 검사 ──────────────────────────────────────────
    // 겹침 조건: 기존 시작 < 요청 끝 AND 기존 끝 > 요청 시작
    // + 하한(기존 시작 >= 요청 시작 - 24시간): 예약은 최대 24시간이라 그보다 먼저 시작한 예약은 겹칠 수 없음
    //   → idx_room_start(room_id, start_at) 인덱스를 범위로 탈 수 있게 (7단계)

    default boolean existsOverlap(Long roomId, LocalDateTime start, LocalDateTime end) {
        return existsOverlapWithLowerBound(roomId, start, end, start.minus(Reservation.MAX_DURATION));
    }

    // changeTime() 전용: 자기 자신(excludeId)은 빼고 검사
    default boolean existsOverlapExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        return existsOverlapExcludingWithLowerBound(roomId, start, end, start.minus(Reservation.MAX_DURATION), excludeId);
    }

    @Query("""
            select count(r) > 0 from Reservation r
             where r.room.id = :roomId
               and r.startAt >= :lowerBound
               and r.startAt < :endAt
               and r.endAt   > :startAt
            """)
    boolean existsOverlapWithLowerBound(
        @Param("roomId") Long roomId,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("lowerBound") LocalDateTime lowerBound
    );

    @Query("""
            select count(r) > 0 from Reservation r
             where r.room.id = :roomId
               and r.startAt >= :lowerBound
               and r.startAt < :endAt
               and r.endAt   > :startAt
               and r.id     <> :excludeId
            """)
    boolean existsOverlapExcludingWithLowerBound(
        @Param("roomId") Long roomId,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("lowerBound") LocalDateTime lowerBound,
        @Param("excludeId") Long excludeId
    );

    // ── 목록 ──────────────────────────────────────────────

    // 최신 예약부터 page번째 묶음 (페이지 범위 검사는 서비스에서)
    default List<Reservation> findPage(int page, int size) {
        return findPage(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
    }

    // room·member를 join fetch → 목록 20건이어도 쿼리 1번 (N+1 방지)
    // List로 받아서 count 쿼리는 안 나감 (Page로 받으면 전체 건수 count가 추가로 나감)
    @Query("select r from Reservation r join fetch r.room join fetch r.member")
    List<Reservation> findPage(Pageable pageable);
}
