package io.github.songuj.meetingroom.reservation.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.songuj.meetingroom.reservation.dto.ReservationReqDTO;
import io.github.songuj.meetingroom.reservation.dto.ReservationResDTO;
import io.github.songuj.meetingroom.reservation.dto.ReservationTimeReqDTO;
import io.github.songuj.meetingroom.reservation.entity.Reservation;
import io.github.songuj.meetingroom.reservation.service.ReservationService;
import io.github.songuj.meetingroom.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// @RestController	return한 객체를 JSON으로 바꿔 응답 본문에 넣음
// @RequestMapping("/reservations")	클래스에 붙임. URL 앞부분
// @PostMapping / @GetMapping / @DeleteMapping	받을 HTTP 메서드. 괄호 안에 URL 뒷부분("/{id}")
// @RequestBody	요청 본문 JSON을 이 매개변수 객체로 바꿈
// @Valid	바꾼 뒤 ⑧의 @NotBlank/@NotNull을 검사함. 없으면 검사 안 해요
// @PathVariable	URL의 {id} 값을 매개변수에 넣음 (/reservations/3 → id = 3)
// @PathVariable("id"), @RequestParam(name = "page")	이름을 직접 적음. 생략하면 컴파일된 매개변수 이름에 기대는데,
//                	VS Code 디버거로 띄우면 그 이름이 없어서 400 + Swagger에 입력칸이 안 나옴 (Gradle 빌드는 -parameters로 남겨서 괜찮음)
// @ResponseStatus(HttpStatus.NO_CONTENT)	성공하면 200 대신 204로 응답
@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
public class ReservationController {
    
    private final ReservationService reservationService;

    // public ReservationController(ReservationService reservationService) { -- @RequiredArgsConstructor 있어서 생성자 알아서 만들어줌
    //     this.reservationService = reservationService;
    // }

    @PostMapping 
    public ResponseEntity<ReservationResDTO> reserve(@AuthenticationPrincipal LoginMember loginMember,
                                                     @Valid @RequestBody ReservationReqDTO reservationReqDTO) {
        // 1. 예약자는 요청 본문이 아니라 토큰에서 꺼낸 로그인 회원 (JwtAuthFilter가 SecurityContext에 넣은 LoginMember)
        //    본문에 reservedBy를 넣어 보내도 DTO에 그 필드가 없어서 Jackson이 무시한다
        Reservation saved = reservationService.reserve(reservationReqDTO.roomId(), loginMember.id(), reservationReqDTO.start(), reservationReqDTO.end());

        // 2. return ResponseEntity.created(URI.create("/reservations/" + 번호)).body(응답 DTO);
        return ResponseEntity.created(URI.create("/reservations/" + saved.getId())).body(ReservationResDTO.from(saved));
    }

    @GetMapping("/{id}")
    public ReservationResDTO findById(@PathVariable("id") Long id) {
        Reservation reservation = reservationService.findById(id);

        return ReservationResDTO.from(reservation);
        // return ReservationResDTO.from(reservationService.findById(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteById(@PathVariable("id") Long id, @AuthenticationPrincipal LoginMember loginMember) {
        reservationService.deleteById(id, loginMember);
    }

    @GetMapping
    public List<ReservationResDTO> findPage(
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "20") int size) {
        List<Reservation> reservations = reservationService.findPage(page, size);

        return reservations.stream().map(r -> ReservationResDTO.from(r)).toList();
    }

    // PATCH: 자원의 "일부"(시간)만 바꿀 때. 응답은 200 + 바뀐 예약 (다시 조회하지 않아도 결과 확인 가능)
    @PatchMapping("/{id}")
    public ReservationResDTO changeTime(@PathVariable("id") Long id, @AuthenticationPrincipal LoginMember loginMember,
                                        @Valid @RequestBody ReservationTimeReqDTO reservationTimeReqDTO) {
        Reservation changed = reservationService.changeTime(id, reservationTimeReqDTO.start(), reservationTimeReqDTO.end(), reservationTimeReqDTO.version(), loginMember);

        // 트랜잭션 밖이지만 getRoom().getName()이 안전함: 서비스의 findById()가 @EntityGraph로 진짜 Room을 가져옴
        return ReservationResDTO.from(changed);
    }

}
