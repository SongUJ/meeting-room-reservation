package io.github.songuj.meetingroom.exceptionHandler;

import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import io.github.songuj.meetingroom.reservation.dto.ErrorResDTO;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResDTO conflict(IllegalStateException e) {
        return new ErrorResDTO(e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResDTO badRequest(IllegalArgumentException e) {
        return new ErrorResDTO(e.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResDTO notFound(NoSuchElementException e) {
        return new ErrorResDTO("예약을 찾을 수 없습니다.");
    }

    // @Version이 붙인 "where version = ?"에 걸린 경우 (수정된 행 0개 → Hibernate가 던짐)
    // 예: 삭제가 예약을 읽은 뒤 다른 요청이 시간을 바꾸고 먼저 커밋 → delete ... where version = 0 이 0행 → 이 예외
    // changeTime()의 직접 비교(IllegalStateException)와 같은 상황이므로 같은 409 + 같은 메시지로 맞춘다
    // (없으면 처리할 핸들러가 없어서 500)
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResDTO optimisticLock(ObjectOptimisticLockingFailureException e) {
        return new ErrorResDTO("다른 사용자가 먼저 수정했습니다. 새로 고침 후 다시 시도하세요.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResDTO invalid(MethodArgumentNotValidException e) {
        String field = e.getBindingResult().getFieldErrors().get(0).getField();
        return new ErrorResDTO(field + " 값이 비어 있습니다.");
    }
}
