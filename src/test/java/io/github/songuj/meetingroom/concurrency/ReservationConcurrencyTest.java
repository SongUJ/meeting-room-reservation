package io.github.songuj.meetingroom.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.member.entity.Member;
import io.github.songuj.meetingroom.member.repository.MemberRepository;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;

// ⚠️ 실제 MySQL(meetingroom)에 붙는 테스트. DB가 떠 있어야 한다
// ⚠️ @Transactional을 붙이지 않는다: 스레드 100개가 각자 트랜잭션을 열고 커밋해야 서로의 결과가 보인다
//    → 대신 테스트가 남긴 데이터는 @AfterEach에서 직접 지운다
@SpringBootTest
class ReservationConcurrencyTest {

    @Autowired ReservationService reservationService;
    @Autowired RoomRepository roomRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired JdbcTemplate jdbcTemplate;   // 정리·건수 확인을 SQL 한 줄로 하려고

    Long roomId;
    Long memberId;

    @BeforeEach
    void setUp() {
        // 이름이 unique라 기초 데이터·이전 실행의 잔여 데이터와 안 겹치게 시각을 붙임
        Room room = roomRepository.save(new Room("동시성테스트-" + System.nanoTime(), 4));
        roomId = room.getId();
        // 예약자(회원). 100명 모두 같은 회원으로 예약해도 된다 (이 테스트는 "같은 회의실·같은 시간"을 보는 것)
        memberId = memberRepository.save(new Member("concurrency-" + System.nanoTime(), "NO_LOGIN")).getId();
    }

    @AfterEach
    void tearDown() {
        // 예약이 회의실을 외래 키로 가리키므로 예약(자식) → 회의실(부모) 순서로 지운다
        jdbcTemplate.update("delete from reservation where room_id = ?", roomId);
        jdbcTemplate.update("delete from room where id = ?", roomId);
        jdbcTemplate.update("delete from member where id = ?", memberId);   // 예약이 회원도 가리키므로 예약 다음에 지운다
    }

    @Test
    void 같은_회의실_같은_시간에_100명이_동시에_예약하면_1건만_저장된다() throws InterruptedException {
        int threadCount = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);   // 100개가 출발선에 설 때까지
        CountDownLatch start = new CountDownLatch(1);             // 출발 신호 (한 번에 출발)
        CountDownLatch done  = new CountDownLatch(threadCount);   // 100개가 다 끝날 때까지

        AtomicInteger success  = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();   // IllegalStateException = 409
        AtomicInteger other    = new AtomicInteger();   // 그 밖의 예외 (있으면 안 됨)

        LocalDateTime from = LocalDateTime.of(2026, 6, 15, 14, 0);
        LocalDateTime to   = from.plusHours(1);

        for (int i = 0; i < threadCount; i++) {
            pool.submit(() -> {
                ready.countDown();                 // "나 준비됐어"
                try {
                    start.await();                 // 출발 신호까지 대기
                    reservationService.reserve(roomId, memberId, from, to);
                    success.incrementAndGet();
                } catch (IllegalStateException e) {
                    conflict.incrementAndGet();    // "이미 예약된 회의실" → 409
                } catch (Exception e) {
                    other.incrementAndGet();
                    System.out.println("[그 밖의 예외] " + e.getClass().getSimpleName() + " : " + e.getMessage());
                } finally {
                    done.countDown();              // 성공이든 실패든 "나 끝났어"
                }
            });
        }

        ready.await();       // [1] 100개가 전부 출발선에 설 때까지
        start.countDown();   // [2] 출발 신호 → 100개 동시 출발
        done.await();        // [3] 100개가 전부 끝날 때까지
        pool.shutdown();

        Integer saved = jdbcTemplate.queryForObject(
                "select count(*) from reservation where room_id = ?", Integer.class, roomId);

        System.out.printf("저장 %d건 / 성공 %d / 충돌(409) %d / 그 밖의 예외 %d%n",
                saved, success.get(), conflict.get(), other.get());

        assertEquals(1, saved);                         // assertEquals(기대, 실제)
        assertEquals(1, success.get());
        assertEquals(threadCount - 1, conflict.get());
        assertEquals(0, other.get());
    }
}
