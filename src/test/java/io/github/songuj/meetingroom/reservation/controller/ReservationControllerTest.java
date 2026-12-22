package io.github.songuj.meetingroom.reservation.controller;

import static io.github.songuj.meetingroom.TestFixtures.loginUser;
import static io.github.songuj.meetingroom.TestFixtures.member;
import static io.github.songuj.meetingroom.TestFixtures.reservation;
import static io.github.songuj.meetingroom.TestFixtures.room;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.songuj.meetingroom.member.entity.MemberRole;
import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.security.jwt.JwtProvider;
import io.github.songuj.meetingroom.security.LoginMember;
import io.github.songuj.meetingroom.security.config.SecurityConfig;

// @WebMvcTest는 우리가 만든 @Configuration을 띄우지 않는다 → 시큐리티 설정과 JWT 도구를 직접 넣는다
// (안 넣으면 스프링 부트 기본 시큐리티가 적용돼서 모든 요청이 401)
@WebMvcTest(ReservationController.class)
@Import({SecurityConfig.class, JwtProvider.class})
class ReservationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ReservationService reservationService;

    @Autowired
    JwtProvider jwtProvider;

    LoginMember hong = loginUser(1L, "hong");
    String hongToken;   // "Bearer eyJ..."

    @BeforeEach
    void setUp() {
        // 실제 로그인 API가 주는 것과 같은 토큰을 만들어 요청 헤더에 붙인다
        hongToken = "Bearer " + jwtProvider.create(1L, "hong", MemberRole.USER);
    }

    String body = """
            {"roomId":1,"start":"2026-11-13T10:00:00","end":"2026-11-13T11:00:00"}
            """;

    // roomId만 빠짐(null), 나머지 3개는 정상
    String noRoomIdBody = """
            {"start":"2026-11-13T10:00:00","end":"2026-11-13T11:00:00"}
            """;

    // 종료(10:00)가 시작(11:00)보다 앞 - 형식은 정상이라 @Valid는 통과한다
    String reversedTimeBody = """
            {"roomId":1,"start":"2026-11-13T11:00:00","end":"2026-11-13T10:00:00"}
            """;

    @Test
    void 예약하면_201과_번호를_준다() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 11, 0);
        Room room = room(1L, "A회의실");
        Reservation saved = reservation(1L, room, member(1L, "hong"), start, end);

        when(reservationService.reserve(1L, 1L, start, end)).thenReturn(saved);

        // when + then
        mockMvc.perform(post("/reservations").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/reservations/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.room").value("A회의실"));
    }

    @Test
    void 회의실_id가_없으면_400이고_서비스를_부르지_않는다() throws Exception {
        // given 없음 - 서비스가 불릴 일이 없다

        // when + then
        mockMvc.perform(post("/reservations").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noRoomIdBody))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("roomId 값이 비어 있습니다."));

        // then - 잘못된 요청은 서비스까지 내려가지 않는다
        verify(reservationService, never()).reserve(any(), any(), any(), any());
    }

    @Test
    void 기간이_거꾸로면_400() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 11, 0);   // 시작 11시
        LocalDateTime end   = LocalDateTime.of(2026, 11, 13, 10, 0);   // 종료 10시 (시작보다 앞 = 거꾸로)

        when(reservationService.reserve(1L, 1L, start, end))
                .thenThrow(new IllegalArgumentException("종료 시각이 시작 시각보다 뒤여야 합니다."));

        // when + then
        mockMvc.perform(post("/reservations").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reversedTimeBody))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("종료 시각이 시작 시각보다 뒤여야 합니다."));
    }

    @Test
    void 시간이_겹치면_409() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 11, 0);

        when(reservationService.reserve(1L, 1L, start, end))
                .thenThrow(new IllegalStateException("이미 예약된 회의실 입니다."));

        // when + then
        mockMvc.perform(post("/reservations").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 예약된 회의실 입니다."));
    }

    @Test
    void 없는_번호로_조회하면_404() throws Exception {
        // given
        when(reservationService.findById(99L)).thenThrow(new NoSuchElementException());

        // when + then
        mockMvc.perform(get("/reservations/99").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("예약을 찾을 수 없습니다."));
    }

    @Test
    void 예약을_취소하면_204이고_서비스를_부른다() throws Exception {
        // given 없음 - deleteById는 void라서 아무것도 시킬 게 없다 (기본 동작: 아무 일도 안 함)

        // when + then
        mockMvc.perform(delete("/reservations/1").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isNoContent());

        // then - 서비스에 삭제를 1번 시켰는지
        verify(reservationService, times(1)).deleteById(1L, hong);
    }

    @Test
    void 없는_번호를_취소하면_404() throws Exception {
        // given - void 메서드는 doThrow(...).when(가짜).메서드(...) 순서로 뒤집어 쓴다
        doThrow(new NoSuchElementException()).when(reservationService).deleteById(99L, hong);

        // when + then
        mockMvc.perform(delete("/reservations/99").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("예약을 찾을 수 없습니다."));
    }

    @Test
    void 취소하는_사이에_누가_수정했으면_409() throws Exception {
        // given - 삭제 중 @Version의 "where version = ?"에 걸린 상황 (Hibernate가 0행 삭제를 보고 던지는 예외)
        doThrow(new ObjectOptimisticLockingFailureException(Reservation.class, 1L))
                .when(reservationService).deleteById(1L, hong);

        // when + then - 500이 아니라 409 + 버전 비교와 같은 메시지
        mockMvc.perform(delete("/reservations/1").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요."));
    }

    // ---- 목록: GET /reservations?page=&size= ----

    @Test
    void 목록을_파라미터_없이_부르면_서비스에_기본값_0과_20이_넘어간다() throws Exception {
        // given
        when(reservationService.findPage(0, 20)).thenReturn(List.of());

        // when + then
        mockMvc.perform(get("/reservations").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isOk());

        // then - @RequestParam(defaultValue = "0"), (defaultValue = "20")이 적용됐는지
        verify(reservationService).findPage(0, 20);
    }

    @Test
    void 서비스가_돌려준_목록이_JSON_배열로_나간다() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 11, 0);
        Room roomA = room(1L, "A회의실");
        Room roomB = room(2L, "B회의실");
        List<Reservation> page = List.of(
                reservation(2L, roomB, member(2L, "kim"), start, end),
                reservation(1L, roomA, member(1L, "hong"), start, end));

        when(reservationService.findPage(1, 2)).thenReturn(page);

        // when + then
        mockMvc.perform(get("/reservations").header("Authorization", hongToken).param("page", "1").param("size", "2"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))          // 배열 길이
                .andExpect(jsonPath("$[0].id").value(2))             // 서비스가 준 순서 그대로
                .andExpect(jsonPath("$[0].room").value("B회의실"))
                .andExpect(jsonPath("$[1].id").value(1))
                .andExpect(jsonPath("$[1].room").value("A회의실"));
    }

    // ---- 시간 변경: PATCH /reservations/{id} ----

    // 11:00~12:00으로 바꾸는 요청 본문 (시간 2개만)
    String timeBody = """
            {"start":"2026-11-13T11:00:00","end":"2026-11-13T12:00:00","version":0}
            """;

    // start만 빠짐(null)
    String noStartTimeBody = """
            {"end":"2026-11-13T12:00:00","version":0}
            """;

    // version만 빠짐(null)
    String noVersionTimeBody = """
            {"start":"2026-11-13T11:00:00","end":"2026-11-13T12:00:00"}
            """;

    @Test
    void 시간을_바꾸면_200과_바뀐_예약을_준다() throws Exception {
        // given - 서비스가 시간이 바뀐 예약을 돌려준다고 정함
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 11, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 12, 0);
        Reservation changed = reservation(1L, room(1L, "A회의실"), member(1L, "hong"), start, end);

        when(reservationService.changeTime(1L, start, end, 0L, hong)).thenReturn(changed);

        // when + then - 201도 204도 아닌 200, 본문에 바뀐 예약
        mockMvc.perform(patch("/reservations/1").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(timeBody))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.room").value("A회의실"))
                .andExpect(jsonPath("$.version").value(0));

        // then - URL의 {id}와 본문의 시간 2개·version이 서비스에 그대로 넘어갔는지
        verify(reservationService).changeTime(1L, start, end, 0L, hong);
    }

    @Test
    void 시간_변경에서_start가_없으면_400이고_서비스를_부르지_않는다() throws Exception {
        // when + then - @Valid + @NotNull에서 막힘
        mockMvc.perform(patch("/reservations/1").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noStartTimeBody))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("start 값이 비어 있습니다."));

        verify(reservationService, never()).changeTime(any(), any(), any(), any(), any());
    }

    @Test
    void 시간_변경에서_version이_없으면_400이고_서비스를_부르지_않는다() throws Exception {
        // when + then - version이 없으면 버전 비교를 건너뛰고 덮어쓰게 되므로 입구에서 막는다
        mockMvc.perform(patch("/reservations/1").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noVersionTimeBody))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("version 값이 비어 있습니다."));

        verify(reservationService, never()).changeTime(any(), any(), any(), any(), any());
    }

    @Test
    void 시간_변경에서_그사이_누가_수정했으면_409() throws Exception {
        // given - 서비스가 버전 불일치로 거절한다고 정함
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 11, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 12, 0);

        when(reservationService.changeTime(1L, start, end, 0L, hong))
                .thenThrow(new IllegalStateException("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요."));

        // when + then
        mockMvc.perform(patch("/reservations/1").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(timeBody))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요."));
    }

    @Test
    void 시간_변경에서_다른_예약과_겹치면_409() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 11, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 12, 0);

        when(reservationService.changeTime(1L, start, end, 0L, hong))
                .thenThrow(new IllegalStateException("이미 예약된 회의실 입니다."));

        // when + then
        mockMvc.perform(patch("/reservations/1").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(timeBody))
                .andDo(print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 예약된 회의실 입니다."));
    }

    @Test
    void 없는_번호의_시간을_바꾸면_404() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 11, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 12, 0);

        when(reservationService.changeTime(99L, start, end, 0L, hong)).thenThrow(new NoSuchElementException());

        // when + then
        mockMvc.perform(patch("/reservations/99").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(timeBody))
                .andDo(print())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("예약을 찾을 수 없습니다."));
    }
    // ---- 9단계 04: 401 / 403 ----

    @Test
    void 토큰_없이_예약하면_401이고_서비스를_부르지_않는다() throws Exception {
        // when + then - 시큐리티 필터에서 막혀서 컨트롤러까지 가지 않는다
        mockMvc.perform(post("/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));

        verify(reservationService, never()).reserve(any(), any(), any(), any());
    }

    @Test
    void 서명이_틀린_토큰이면_401() throws Exception {
        // given - 정상 토큰의 서명 "첫 글자"를 바꿈
        //   ⚠️ 마지막 글자를 바꾸면 안 된다: HS256 서명(32바이트)은 Base64URL 43글자인데 마지막 글자는 6비트 중 2비트만 쓰고
        //      4비트는 남는 자리라, A→B처럼 남는 비트만 바뀌면 디코딩 결과가 같아서 위조가 아니게 됨 → 가끔 200 (불안정한 테스트)
        int sigStart = hongToken.lastIndexOf('.') + 1;
        char first = hongToken.charAt(sigStart);
        String tampered = hongToken.substring(0, sigStart)
                + (first == 'A' ? 'B' : 'A')
                + hongToken.substring(sigStart + 1);

        // when + then
        mockMvc.perform(get("/reservations").header("Authorization", tampered))
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("올바르지 않은 토큰입니다."));
    }

    @Test
    void 예약하면_로그인한_회원의_id가_서비스로_넘어간다() throws Exception {
        // given
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 13, 11, 0);
        when(reservationService.reserve(1L, 1L, start, end))
                .thenReturn(reservation(1L, room(1L, "A회의실"), member(1L, "hong"), start, end));

        // when + then - 요청 본문에는 예약자가 없다. 토큰의 회원(hong, 1번)이 예약자
        mockMvc.perform(post("/reservations").header("Authorization", hongToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservedBy").value("hong"));

        verify(reservationService).reserve(1L, 1L, start, end);
    }

    @Test
    void 남의_예약을_취소하면_403() throws Exception {
        // given - 서비스의 본인 확인에서 막힘
        doThrow(new AccessDeniedException("본인 예약만 변경·취소할 수 있습니다."))
                .when(reservationService).deleteById(1L, hong);

        // when + then
        mockMvc.perform(delete("/reservations/1").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("본인 예약만 변경·취소할 수 있습니다."));
    }

    @Test
    void 토큰이_있어도_없는_주소는_404다() throws Exception {
        // ERROR 디스패치를 permitAll 하지 않으면 여기서 401이 나온다 (03 [9] 함정 1)
        mockMvc.perform(get("/nothing").header("Authorization", hongToken))
                .andDo(print())
                .andExpect(status().isNotFound());
    }
}
