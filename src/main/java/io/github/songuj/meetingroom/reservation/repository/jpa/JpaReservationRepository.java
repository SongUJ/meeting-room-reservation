package io.github.songuj.meetingroom.reservation.repository.jpa;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor       // ← final 필드(jpa)를 받는 생성자를 Lombok이 만들어 줌 (생성자 주입)
public class JpaReservationRepository implements ReservationRepository {

    private final SpringDataReservationRepository jpa;

    @Override
    public Reservation save(Reservation reservation) {
        return jpa.save(reservation);
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return jpa.findWithRoomById(id);
    }

    @Override
    public Optional<Reservation> findByIdForUpdate(Long id) {
        return jpa.findWithRoomByIdForUpdate(id);
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }

    // 겹침 조건: 기존 시작 < 요청 끝 AND 기존 끝 > 요청 시작
    // 메서드 이름의 조건 순서(StartAtLessThan → EndAtGreaterThan)대로 값이 들어가서 start, end 순서로 넘긴다
    @Override
    public boolean existsOverlap(Long roomId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime lowerBound = start.minus(Reservation.MAX_DURATION);

        return jpa.existsOverlapWithLowerBound(roomId, start, end, lowerBound);
    }

    @Override 
    public List<Reservation> findPage(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return jpa.findPage(pageable);
    }

    @Override 
    public boolean existsOverlapExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        LocalDateTime lowerBound = start.minus(Reservation.MAX_DURATION);

        return jpa.existsOverlapExcluding(roomId, start, end, lowerBound, excludeId);
    }
}
