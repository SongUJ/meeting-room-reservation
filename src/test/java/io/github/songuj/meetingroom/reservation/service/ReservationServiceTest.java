package io.github.songuj.meetingroom.reservation.service;

import static io.github.songuj.meetingroom.TestFixtures.reservation;
import static io.github.songuj.meetingroom.TestFixtures.room;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.repository.ReservationRepository;
import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;

class ReservationServiceTest {
    // 테스트에 쓸 시각 3개 (05와 같은 방식)
    LocalDateTime ten    = LocalDateTime.of(2026, 11, 13, 10, 0);
    LocalDateTime eleven = LocalDateTime.of(2026, 11, 13, 11, 0);
    LocalDateTime noon   = LocalDateTime.of(2026, 11, 13, 12, 0);

    Room roomA = room(1L, "A회의실");
    Reservation saved = reservation(1L, roomA, "홍길동", ten, eleven);

    ReservationRepository reservationRepository;
    RoomRepository roomRepository;
    ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationRepository = mock(ReservationRepository.class);
        roomRepository = mock(RoomRepository.class);
        reservationService = new ReservationService(reservationRepository, roomRepository);
    }

    @Test
    void 예약하면_저장소가_붙인_번호가_돌아온다() {
        // given
        when(roomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, eleven)).thenReturn(false);
        when(reservationRepository.save(any())).thenReturn(saved);
        //given에서 return 값으로 셋팅후 when reserve를 호출한다.

        // when
        Reservation result = reservationService.reserve(1L, "홍길동", ten, eleven);

        // then
        assertEquals(1L, result.getId());
        //times(2) 정확히 2번, never() 0번
        verify(reservationRepository).save(any()); // 정확히 1번
    }

    @Test
    void 없는_회의실이면_예외가_나고_저장하지_않는다() {
        // given
        when(roomRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.reserve(99L, "홍길동", ten, eleven));

        // then
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void 기간이_거꾸로면_예외가_나고_저장소를_부르지_않는다() {
        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.reserve(1L, "홍길동", eleven, ten));

        // then
        verifyNoInteractions(reservationRepository); // 0번(모든 메서드 검사)
    }

    @Test
    void 시작과_종료가_같으면_예외() {
        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.reserve(1L, "홍길동", ten, ten));

        verifyNoInteractions(reservationRepository); // 0번(모든 메서드 검사)
    }

    @Test
    void 겹치면_예외가_나고_저장하지_않는다() {
        // given
        when(roomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, eleven)).thenReturn(true);

        // when + then
        assertThrows(IllegalStateException.class,
                () -> reservationService.reserve(1L, "홍길동", ten, eleven));

        // then
        verify(reservationRepository, never()).save(any());
    }

    // ---- 최대 예약 길이(24시간) 검증: 하한 조건(start - 24시간)의 전제를 지키는 코드 ----

    @Test
    void 정확히_24시간이면_예약된다() {
        // given - compareTo(24시간) == 0 → 허용
        LocalDateTime nextDayTen = ten.plusHours(24);
        when(roomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, nextDayTen)).thenReturn(false);
        when(reservationRepository.save(any())).thenReturn(saved);

        // when
        reservationService.reserve(1L, "홍길동", ten, nextDayTen);

        // then
        verify(reservationRepository).save(any());
    }

    @Test
    void 최대_길이를_1분이라도_넘으면_예외가_나고_저장소를_부르지_않는다() {
        // given - 24시간 1분. toHours()로 비교했다면 24로 잘려서 통과했을 값
        LocalDateTime overByOneMinute = ten.plusHours(24).plusMinutes(1);

        // when + then
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> reservationService.reserve(1L, "홍길동", ten, overByOneMinute));
        assertEquals("예약은 최대 24시간까지 가능합니다.", e.getMessage());

        // then - 검사에서 막혀서 겹침 조회·저장까지 안 간다
        verifyNoInteractions(reservationRepository);
    }

    // ---- isAvailable(): 겹침 조회 API ----

    @Test
    void 겹치는_예약이_없으면_true() {
        // given
        when(roomRepository.findById(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, eleven)).thenReturn(false);

        // when + then
        assertTrue(reservationService.isAvailable(1L, ten, eleven));
    }

    @Test
    void 겹치는_예약이_있으면_false이고_예외가_아니다() {
        // given
        when(roomRepository.findById(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, eleven)).thenReturn(true);

        // when + then - reserve()와 달리 IllegalStateException(409)을 던지지 않는다
        assertFalse(reservationService.isAvailable(1L, ten, eleven));
    }

    @Test
    void isAvailable도_예약을_저장하지_않는다() {
        // given
        when(roomRepository.findById(1L)).thenReturn(Optional.of(roomA));
        when(reservationRepository.existsOverlap(1L, ten, eleven)).thenReturn(false);

        // when
        reservationService.isAvailable(1L, ten, eleven);

        // then - 조회만 해야 한다 (reserve()를 재사용했다면 여기서 걸린다)
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void isAvailable도_없는_회의실이면_예외() {
        // given
        when(roomRepository.findById(99L)).thenReturn(Optional.empty());

        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.isAvailable(99L, ten, eleven));
        verify(reservationRepository, never()).existsOverlap(any(), any(), any());
    }

    @Test
    void isAvailable도_24시간을_넘으면_예외() {
        // given - reserve()와 같은 검사(validateAndGetRoom)를 쓰는지 확인
        LocalDateTime overByOneMinute = ten.plusHours(24).plusMinutes(1);

        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.isAvailable(1L, ten, overByOneMinute));
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void 있는_번호로_조회하면_그_예약이_나온다() {
        // given
        when(reservationRepository.findById(1L)).thenReturn(Optional.of(saved));

        // when
        Reservation result = reservationService.findById(1L);

        // then
        assertEquals(saved, result);
    }

    @Test
    void 없는_번호로_조회하면_예외() {
        // given
        when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

        // when + then
        assertThrows(NoSuchElementException.class, () -> reservationService.findById(99L));
    }

    @Test
    void 있는_번호를_취소하면_삭제된다() {
        // given
        when(reservationRepository.findById(1L)).thenReturn(Optional.of(saved));

        // when
        reservationService.deleteById(1L);

        // then
        verify(reservationRepository).deleteById(1L);
    }

    @Test
    void 없는_번호를_취소하면_예외가_나고_삭제하지_않는다() {
        // given
        when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

        // when + then
        assertThrows(NoSuchElementException.class, () -> reservationService.deleteById(99L));

        // then
        verify(reservationRepository, never()).deleteById(any());
    }

    // ---- findPage(): 목록 페이징 (범위 검증은 서비스 책임 → 여기서 확인) ----

    @Test
    void 한_페이지_크기가_최대를_넘으면_예외가_나고_저장소를_부르지_않는다() {
        // when + then - MAX_PAGE_SIZE(100) + 1
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.findPage(0, ReservationService.MAX_PAGE_SIZE + 1));

        // then - 100만 건 테이블에 큰 조회가 나가기 전에 막는다
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void 페이지_번호가_음수면_예외가_나고_저장소를_부르지_않는다() {
        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.findPage(-1, 20));

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void 정상_범위면_저장소의_findPage를_그대로_부르고_결과를_돌려준다() {
        // given
        List<Reservation> page = List.of(saved);
        when(reservationRepository.findPage(0, 20)).thenReturn(page);

        // when
        List<Reservation> result = reservationService.findPage(0, 20);

        // then - 받은 값(0, 20)을 바꾸지 않고 넘기고, 저장소가 준 목록을 그대로 돌려준다
        assertEquals(page, result);
        verify(reservationRepository).findPage(0, 20);
    }

    // ---- changeTime(): 시간 변경 (찾기(락) → 버전 비교 → 검증 → 회의실 락 → 겹침 검사(자기 제외) → 변경) ----
    // saved의 version은 TestFixtures가 0으로 채움 → 화면이 본 버전도 0L로 넘김

    @Test
    void 겹치지_않으면_시간이_바뀌고_save는_부르지_않는다() {
        // given - saved: 1번 예약, A회의실, 10:00~11:00
        when(reservationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));
        when(reservationRepository.existsOverlapExcluding(1L, eleven, noon, 1L)).thenReturn(false);

        // when
        Reservation result = reservationService.changeTime(1L, eleven, noon, 0L);

        // then - 엔티티의 시간이 바뀌었다
        assertEquals(eleven, result.getStartAt());
        assertEquals(noon, result.getEndAt());

        // then - UPDATE는 커밋 때 변경 감지에 맡기므로 save()를 부르지 않는다
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void 다른_예약과_겹치면_예외가_나고_시간은_그대로다() {
        // given
        when(reservationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));
        when(reservationRepository.existsOverlapExcluding(1L, eleven, noon, 1L)).thenReturn(true);

        // when + then - 409로 바뀌는 예외
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> reservationService.changeTime(1L, eleven, noon, 0L));
        assertEquals("이미 예약된 회의실 입니다.", e.getMessage());

        // then - 겹침 검사가 변경보다 먼저라서 엔티티는 안 바뀌었다
        assertEquals(ten, saved.getStartAt());
        assertEquals(eleven, saved.getEndAt());
    }

    @Test
    void 없는_예약이면_예외가_나고_겹침_조회를_하지_않는다() {
        // given
        when(reservationRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        // when + then - 404로 바뀌는 예외
        assertThrows(NoSuchElementException.class,
                () -> reservationService.changeTime(99L, eleven, noon, 0L));

        verify(reservationRepository, never()).existsOverlapExcluding(any(), any(), any(), any());
    }

    @Test
    void 시간이_거꾸로면_예외가_나고_겹침_조회를_하지_않는다() {
        // given
        when(reservationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));

        // when + then
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.changeTime(1L, noon, eleven, 0L));

        // then - 시간 검증이 겹침 쿼리보다 먼저 (잘못된 값으로 DB를 조회하지 않는다)
        verify(reservationRepository, never()).existsOverlapExcluding(any(), any(), any(), any());
    }

    @Test
    void 화면이_본_버전과_다르면_예외가_나고_회의실_락도_겹침_조회도_하지_않는다() {
        // given - DB의 예약은 버전 1 (그사이 누가 한 번 수정함), 화면은 버전 0을 보고 저장
        ReflectionTestUtils.setField(saved, "version", 1L);
        when(reservationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));

        // when + then - 409로 바뀌는 예외
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> reservationService.changeTime(1L, eleven, noon, 0L));
        assertEquals("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요.", e.getMessage());

        // then - 거절할 요청이 회의실 락을 잡아 다른 요청을 기다리게 하지 않는다
        verify(roomRepository, never()).findByIdForUpdate(any());
        verify(reservationRepository, never()).existsOverlapExcluding(any(), any(), any(), any());

        // then - 시간도 그대로
        assertEquals(ten, saved.getStartAt());
        assertEquals(eleven, saved.getEndAt());
    }

    @Test
    void 버전이_128_이상이어도_같은_값이면_통과한다() {
        // given - Long 캐시(-128~127) 밖의 값. != 로 비교했다면 서로 다른 객체라 여기서 실패
        ReflectionTestUtils.setField(saved, "version", 128L);
        when(reservationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));
        when(reservationRepository.existsOverlapExcluding(1L, eleven, noon, 1L)).thenReturn(false);

        // when - Long.valueOf(128)은 매번 새 객체
        Reservation result = reservationService.changeTime(1L, eleven, noon, Long.valueOf(128));

        // then
        assertEquals(eleven, result.getStartAt());
    }
}
