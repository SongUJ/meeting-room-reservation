package io.github.songuj.meetingroom.reservation.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.repository.MemberRepository;
import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.repository.ReservationRepository;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;
import io.github.songuj.meetingroom.security.LoginMember;

@Service
@Transactional(readOnly = true)              // 클래스 기본값: 조회용 (스냅샷·flush 없음)
public class ReservationService {

    public static final int MAX_PAGE_SIZE = 100;

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;

    public ReservationService(ReservationRepository reservationRepository, RoomRepository roomRepository, MemberRepository memberRepository) {
        this.reservationRepository = reservationRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
    }

    // 동시 예약 중복 방지: 락 → 검사 → 쓰기 순서 (8단계 04)
    @Transactional                           // 쓰는 메서드만 readOnly를 덮어씀
    public Reservation reserve(Long roomId, Long memberId, LocalDateTime start, LocalDateTime end) {
        // [1] 시간 규칙 검사를 DB보다 먼저 (잘못된 요청으로 락을 잡지 않게)
        Reservation.validateTime(start, end);

        // [2] 회의실 행에 X 락(FOR UPDATE). 같은 회의실 요청은 여기서 한 줄로 서고, 앞 요청이 커밋한 뒤에 다음 줄로 넘어감
        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다. id=" + roomId));

        // [3] 락을 잡은 뒤에 겹침 검사 → 앞 요청이 커밋한 예약이 보임 (락 전에 검사하면 다시 check-then-act)
        if (reservationRepository.existsOverlap(roomId, start, end)) {
            throw new IllegalStateException("이미 예약된 회의실 입니다.");
        }

        // [4] 회원 조회는 락 "뒤에" (아래 함정)
        Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다. id=" + memberId));

        return reservationRepository.save(new Reservation(room, member, start, end));
    }

    // 예약 한 건 조회 (GET /reservations/{id}). 없으면 NoSuchElementException → 404
    // deleteById()도 이 메서드로 찾는다 (없을 때의 처리를 한 곳에)
    public Reservation findById(Long id) {
        return reservationRepository.findById(id).orElseThrow();
    }

    @Transactional
    public void deleteById(Long id, LoginMember loginMember) {
        Reservation reservation = findById(id);   // [1] 없으면 여기서 NoSuchElementException(404)이 나고 아래 줄은 실행 안 됨
        checkOwner(reservation, loginMember);     // [2] 남의 것이면 403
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

    // 예약 시간 변경. 순서: 찾기(락) → 버전 비교 → 시간 검증 → 회의실 락 → 겹침 검사(자기 자신 제외) → 변경
    @Transactional
    public Reservation changeTime(Long id, LocalDateTime start, LocalDateTime end, Long version, LoginMember loginMember) {
        // [1] 예약 행에 X 락을 걸며 찾기. 없으면 NoSuchElementException → 404. join fetch라 회의실(Room)도 같이 옴
        //     ⚠️ 일반 SELECT(findById)로 찾으면 여기서 스냅샷이 찍혀서 [5]가 [4]의 락을 얻기 전 데이터를 읽는다
        //        (8단계 04 [4]에서 임시 MySQL로 재현: 그사이 커밋된 예약을 못 보고 중복 저장)
        Reservation reservation = reservationRepository.findByIdForUpdate(id).orElseThrow();

        // ⭐ 본인 확인은 버전 비교·회의실 락보다 먼저
        //    - 버전 비교보다 먼저: 남의 예약인데 409("다른 사용자가 먼저 수정")가 나가면 안 됨 → 403이 맞다
        //    - 회의실 락보다 먼저: 권한 없는 요청이 같은 회의실 예약들을 줄 세우지 않게
        checkOwner(reservation, loginMember);

        // [2] 낙관적 락: 화면이 본 버전과 지금 버전이 다르면 그사이 누가 수정한 것 → 409 (갱신 분실 방지)
        //     [1]에서 예약 행에 X 락을 잡았으니 비교 후 저장까지 남이 버전을 바꿀 수 없다
        //     Long은 객체라 != 는 같은 객체인지를 본다 (-128~127만 캐시돼서 128부터 틀림) → equals로 값 비교
        if (!reservation.getVersion().equals(version)) {
            throw new IllegalStateException("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요.");
        }

        // [3] 시간 규칙 검사를 겹침 쿼리보다 먼저 (잘못된 값으로 DB 조회를 하지 않게)
        Reservation.validateTime(start, end);

        // [4] reserve()와 같은 자물쇠(회의실 행 X 락). 같은 회의실의 예약·변경은 여기서 한 줄로 선다
        //     회의실은 외래 키로 반드시 있으니 결과는 쓰지 않고 락만 잡는다
        Long roomId = reservation.getRoom().getId();
        roomRepository.findByIdForUpdate(roomId);

        // [5] 자기 자신은 빼고 겹치는 예약이 있으면 409
        if (reservationRepository.existsOverlapExcluding(roomId, start, end, id)) {
            throw new IllegalStateException("이미 예약된 회의실 입니다.");
        }

        // [6] 검사를 모두 통과한 뒤에 변경 (먼저 바꾸면 [5]의 쿼리 전에 자동 flush로 UPDATE가 나감)
        reservation.changeTime(start, end);

        // [7] save() 없음 → 커밋할 때 변경 감지가 UPDATE를 보냄 (Hibernate가 version + 1, where version = ? 를 자동으로 붙임)
        return reservation;
    }

    // 본인 예약이 아니면 403. 관리자는 통과 (IDOR 방지: 로그인 확인만으로는 남의 번호를 넣은 요청을 못 막음)
    // URL 규칙(SecurityConfig)은 주소와 역할만 볼 수 있어서, "이 예약이 이 사람 것인가"는 DB를 읽은 서비스가 확인한다
    private void checkOwner(Reservation reservation, LoginMember loginMember) {
        if (loginMember.isAdmin()) {
            return;
        }
        if (!reservation.isOwnedBy(loginMember.id())) {
            throw new AccessDeniedException("본인 예약만 변경·취소할 수 있습니다.");
        }
    }

    // isAvailable() 전용 입력 검사. 통과하면 회의실을 찾아서 돌려줌 (락 없음)
    // reserve()는 락을 걸고 회의실을 가져와야 해서 이 메서드를 쓰지 않음 (조회 API까지 줄 세우지 않으려고)
    // (private 메서드라 @Transactional과 관계없이, 부른 메서드의 트랜잭션 안에서 실행됨)
    private Room validateAndGetRoom(Long roomId, LocalDateTime start, LocalDateTime end) {
        Reservation.validateTime(start, end);   // 시간 규칙(종료 > 시작, 24시간 이하)은 엔티티 한 곳에만 있음

        // 요청에 들어온 회의실 id가 DB에 없으면 → 일단 400 (README 7-1 질문: 400? 404? 직접 정하기)
        return roomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다. id=" + roomId));
    }
}
