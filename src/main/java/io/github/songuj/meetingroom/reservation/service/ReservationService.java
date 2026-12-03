package io.github.songuj.meetingroom.reservation.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.repository.ReservationRepository;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;

@Service
@Transactional(readOnly = true)              // 클래스 기본값: 조회용 (스냅샷·flush 없음)
public class ReservationService {

    public static final int MAX_PAGE_SIZE = 100;

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;

    public ReservationService(ReservationRepository reservationRepository, RoomRepository roomRepository) {
        this.reservationRepository = reservationRepository;
        this.roomRepository = roomRepository;
    }

    @Transactional                           // 쓰는 메서드만 readOnly를 덮어씀
    public Reservation reserve(Long roomId, String reservedBy, LocalDateTime start, LocalDateTime end) {
        Room room = validateAndGetRoom(roomId, start, end);

        boolean overlap = reservationRepository.existsOverlap(roomId, start, end);

        if (overlap) {
            throw new IllegalStateException("이미 예약된 회의실 입니다.");
        }

        return reservationRepository.save(new Reservation(room, reservedBy, start, end));
    }

    public Reservation findById(Long id) {
        return reservationRepository.findById(id).orElseThrow();
    }

    @Transactional
    public void deleteById(Long id) {
        findById(id);                    // 없으면 여기서 NoSuchElementException이 나고 아래 줄은 실행 안 됨
        reservationRepository.deleteById(id);
    }

    public boolean isAvailable(Long roomId, LocalDateTime start, LocalDateTime end) {
        validateAndGetRoom(roomId, start, end);   // 돌려받은 Room은 여기서는 안 씀

        return !reservationRepository.existsOverlap(roomId, start, end);
    }

    public List<Reservation> findPage(int page, int size) {
        if(page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page는 0 이상, size는 1~" + MAX_PAGE_SIZE + " 사이여야 합니다.");
        }

        return reservationRepository.findPage(page, size);
    }

    // reserve()와 isAvailable()이 같이 쓰는 입력 검사. 통과하면 회의실을 찾아서 돌려줌
    // (private 메서드라 @Transactional과 관계없이, 부른 메서드의 트랜잭션 안에서 실행됨)
    private Room validateAndGetRoom(Long roomId, LocalDateTime start, LocalDateTime end) {
        if(!end.isAfter(start)) {   // 종료가 시작보다 뒤가 아니면(거꾸로이거나 같으면) 거부
            throw new IllegalArgumentException("종료 시각이 시작 시각보다 뒤여야 합니다.");
        }

        if(Duration.between(start, end).compareTo(Reservation.MAX_DURATION) > 0) {
            throw new IllegalArgumentException("예약은 최대 24시간까지 가능합니다.");
        }

        // 요청에 들어온 회의실 id가 DB에 없으면 → 일단 400 (README 7-1 질문: 400? 404? 직접 정하기)
        return roomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다. id=" + roomId));
    }
}
