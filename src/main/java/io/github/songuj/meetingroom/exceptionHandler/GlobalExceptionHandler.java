package io.github.songuj.meetingroom.exceptionHandler;

import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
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
        FieldError error = e.getBindingResult().getFieldErrors().get(0);
        String message = switch (error.getCode()) {
            case "NotNull", "NotBlank" -> error.getField() + " 값이 비어 있습니다.";

            default -> error.getDefaultMessage();
        };

        return new ErrorResDTO(message);
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResDTO loginFailed(AuthenticationException e) {
        return new ErrorResDTO("아이디 또는 비밀번호가 틀렸습니다.");
    }

    // 서비스의 본인 확인(checkOwner)에서 막힌 경우 → 403 + 서비스가 정한 메시지
    // (URL 규칙에서 막힌 403은 여기가 아니라 시큐리티 필터의 RestAccessDeniedHandler가 만든다)
    // 이 메서드가 없으면 예외가 시큐리티 필터까지 올라가서 RestAccessDeniedHandler가 "권한이 없습니다."로 바꿔 버린다
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResDTO forbidden(AccessDeniedException e) {
        return new ErrorResDTO(e.getMessage());
    }
}
