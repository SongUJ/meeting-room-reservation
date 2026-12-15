package io.github.songuj.meetingroom.reservation.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import io.github.songuj.meetingroom.reservation.entity.Reservation;

public interface ReservationRepository {
    Reservation save(Reservation reservation);

    Optional<Reservation> findById(Long id);

    Optional<Reservation> findByIdForUpdate(Long id);   // 예약 행에 X 락을 걸며 조회 (changeTime 전용)

    void deleteById(Long id);

    boolean existsOverlap(Long roomId, LocalDateTime start, LocalDateTime end);

    boolean existsOverlapExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeId);

    List<Reservation> findPage(int page, int size);
}
