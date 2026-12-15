package io.github.songuj.meetingroom.reservation.repository.jpa;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import jakarta.persistence.LockModeType;

public interface SpringDataReservationRepository extends JpaRepository<Reservation, Long> {
    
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
    boolean existsOverlapExcluding(
        @Param("roomId") Long roomId,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("lowerBound") LocalDateTime lowerBound,
        @Param("excludeId") Long excludeId
    );

    @Query("select r from Reservation r join fetch r.room")
    List<Reservation> findPage(Pageable pageable);

    @EntityGraph(attributePaths = "room")
    Optional<Reservation> findWithRoomById(Long id);

    // changeTime() 전용: 예약 행에 X 락(FOR UPDATE)을 걸며 읽기 (8단계 04 [4])
    // 일반 SELECT로 읽으면 그 순간 REPEATABLE READ 스냅샷이 찍혀서, 뒤에 회의실 락을 얻어도
    // 겹침 검사가 락을 얻기 전의 옛날 데이터를 읽는다. 잠그며 읽기는 스냅샷을 만들지 않는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r join fetch r.room where r.id = :id")
    Optional<Reservation> findWithRoomByIdForUpdate(@Param("id") Long id);

}
