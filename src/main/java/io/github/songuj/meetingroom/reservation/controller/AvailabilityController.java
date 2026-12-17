package io.github.songuj.meetingroom.reservation.controller;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.songuj.meetingroom.reservation.dto.AvailabilityResDTO;
import io.github.songuj.meetingroom.reservation.service.ReservationService;

@RestController 
public class AvailabilityController {
    
    private final ReservationService reservationService;

    public AvailabilityController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping("/rooms/{roomId}/availability")
    public AvailabilityResDTO check(
        @PathVariable("roomId") Long roomId,
        @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
        @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        boolean available = reservationService.isAvailable(roomId, start, end);

        return new AvailabilityResDTO(available);
    }

}
