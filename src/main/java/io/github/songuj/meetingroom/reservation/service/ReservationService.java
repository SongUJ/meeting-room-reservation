package io.github.songuj.meetingroom.reservation.service;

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

    // 예약 시간 변경. 순서: 찾기 → 시간 검증 → 겹침 검사(자기 자신 제외) → 변경
    @Transactional
    public Reservation changeTime(Long id, LocalDateTime start, LocalDateTime end) {
        // [1] 없으면 NoSuchElementException → 404. @EntityGraph라 회의실(Room)도 같이 옴
        Reservation reservation = reservationRepository.findById(id).orElseThrow();

        // [2] 시간 규칙 검사를 겹침 쿼리보다 먼저 (잘못된 값으로 DB 조회를 하지 않게)
        Reservation.validateTime(start, end);

        // [3] 자기 자신은 빼고 겹치는 예약이 있으면 409
        if (reservationRepository.existsOverlapExcluding(reservation.getRoom().getId(), start, end, id)) {
            throw new IllegalStateException("이미 예약된 회의실 입니다.");
        }

        // [4] 검사를 모두 통과한 뒤에 변경 (먼저 바꾸면 [3]의 쿼리 전에 자동 flush로 UPDATE가 나감)
        reservation.changeTime(start, end);

        // [5] save() 없음 → 커밋할 때 변경 감지가 UPDATE를 보냄
        return reservation;
    }

    // reserve()와 isAvailable()이 같이 쓰는 입력 검사. 통과하면 회의실을 찾아서 돌려줌
    // (private 메서드라 @Transactional과 관계없이, 부른 메서드의 트랜잭션 안에서 실행됨)
    private Room validateAndGetRoom(Long roomId, LocalDateTime start, LocalDateTime end) {
        Reservation.validateTime(start, end);   // 시간 규칙(종료 > 시작, 24시간 이하)은 엔티티 한 곳에만 있음

        // 요청에 들어온 회의실 id가 DB에 없으면 → 일단 400 (README 7-1 질문: 400? 404? 직접 정하기)
        return roomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다. id=" + roomId));
    }
}
