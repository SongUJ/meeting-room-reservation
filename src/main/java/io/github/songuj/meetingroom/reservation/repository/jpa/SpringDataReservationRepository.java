package io.github.songuj.meetingroom.reservation.repository.jpa;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.songuj.meetingroom.reservation.entity.Reservation;

public interface SpringDataReservationRepository extends JpaRepository<Reservation, Long> {
    
    boolean existsByRoomIdAndStartAtLessThanAndEndAtGreaterThan(Long roomId, LocalDateTime end, LocalDateTime start);

}
