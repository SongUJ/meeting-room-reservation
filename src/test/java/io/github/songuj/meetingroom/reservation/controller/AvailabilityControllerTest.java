package io.github.songuj.meetingroom.reservation.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.security.jwt.JwtProvider;
import io.github.songuj.meetingroom.security.config.SecurityConfig;

// 겹침 조회 API의 웹 계층만 확인 (서비스는 가짜)
// - 쿼리 파라미터(?start=...&end=...)가 LocalDateTime으로 잘 바뀌는지 (@DateTimeFormat)
// - 서비스 결과가 {"available": true/false} 로 나가는지
// - 겹쳐도 에러가 아니라 200 + false 인지 (예약하기 POST의 409와 다른 점)
// 9단계 04: 빈 시간 조회는 로그인 없이 열려 있다 → 아래 테스트는 전부 토큰 없이 요청한다
@WebMvcTest(AvailabilityController.class)
@Import({SecurityConfig.class, JwtProvider.class})
class AvailabilityControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ReservationService reservationService;

    LocalDateTime ten    = LocalDateTime.of(2026, 12, 1, 10, 0);
    LocalDateTime eleven = LocalDateTime.of(2026, 12, 1, 11, 0);

    @Test
    void 비어_있으면_200과_true() throws Exception {
        // given - 문자열 "2026-12-01T10:00:00"이 LocalDateTime(ten)으로 바뀌어 넘어와야 이 설정이 맞는다
        when(reservationService.isAvailable(1L, ten, eleven)).thenReturn(true);

        // when + then
        mockMvc.perform(get("/rooms/1/availability")
                        .param("start", "2026-12-01T10:00:00")
                        .param("end", "2026-12-01T11:00:00"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void 겹치는_예약이_있으면_에러가_아니라_200과_false() throws Exception {
        // given
        when(reservationService.isAvailable(1L, ten, eleven)).thenReturn(false);

        // when + then
        mockMvc.perform(get("/rooms/1/availability")
                        .param("start", "2026-12-01T10:00:00")
                        .param("end", "2026-12-01T11:00:00"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void 서비스가_잘못된_입력으로_거부하면_400() throws Exception {
        // given - 24시간 초과, 기간 거꾸로, 없는 회의실은 서비스가 IllegalArgumentException을 던진다
        LocalDateTime nextDayEleven = LocalDateTime.of(2026, 12, 2, 11, 0);   // 25시간
        when(reservationService.isAvailable(1L, ten, nextDayEleven))
                .thenThrow(new IllegalArgumentException("예약은 최대 24시간까지 가능합니다."));

        // when + then
        mockMvc.perform(get("/rooms/1/availability")
                        .param("start", "2026-12-01T10:00:00")
                        .param("end", "2026-12-02T11:00:00"))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("예약은 최대 24시간까지 가능합니다."));
    }

    @Test
    void end_파라미터가_없으면_400이고_서비스를_부르지_않는다() throws Exception {
        // @RequestParam은 기본이 필수(required = true) → 빠지면 스프링이 컨트롤러 전에 400으로 막는다

        // when + then
        mockMvc.perform(get("/rooms/1/availability")
                        .param("start", "2026-12-01T10:00:00"))
                .andDo(print())
                .andExpect(status().isBadRequest());

        verify(reservationService, never()).isAvailable(any(), any(), any());
    }

    @Test
    void 날짜_형식이_틀리면_400이고_서비스를_부르지_않는다() throws Exception {
        // "2026/12/01 10:00"은 ISO 형식(2026-12-01T10:00:00)이 아니라 LocalDateTime으로 못 바꾼다

        // when + then
        mockMvc.perform(get("/rooms/1/availability")
                        .param("start", "2026/12/01 10:00")
                        .param("end", "2026-12-01T11:00:00"))
                .andDo(print())
                .andExpect(status().isBadRequest());

        verify(reservationService, never()).isAvailable(any(), any(), any());
    }
}
