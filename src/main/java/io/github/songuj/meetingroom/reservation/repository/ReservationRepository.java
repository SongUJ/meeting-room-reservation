package io.github.songuj.meetingroom.reservation.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import io.github.songuj.meetingroom.reservation.entity.Reservation;

public interface ReservationRepository {
    Reservation save(Reservation reservation);

    Optional<Reservation> findById(Long id);

    void deleteById(Long id);

    boolean existsOverlap(Long roomId, LocalDateTime start, LocalDateTime end);

    boolean existsOverlapExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeId);

    List<Reservation> findPage(int page, int size);
}
