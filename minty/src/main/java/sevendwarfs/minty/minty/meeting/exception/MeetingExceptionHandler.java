package sevendwarfs.minty.minty.meeting.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.controller.MeetingController;
import sevendwarfs.minty.minty.meeting.dto.MeetingErrorResponseDTO;

/**
 * 회의 패키지 컨트롤러의 예외만 공통 응답 형식으로 바꿉니다.
 * 화면에 보여 줄 문구는 data.reason에 담습니다.
 */
@Slf4j
@RestControllerAdvice(basePackageClasses = MeetingController.class)
public class MeetingExceptionHandler {

    private static final String INVALID_FORMAT_REASON = "요청 형식이 올바르지 않습니다.";

    // 서비스에서 던진 오류: 상태 코드와 문구를 그대로 돌려준다
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponse<MeetingErrorResponseDTO>> handleResponseStatus(
        ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        return failure(status, exception.getReason(), null);
    }

    // @Valid 검증 실패: 첫 번째로 실패한 필드와 그 문구를 돌려준다
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<MeetingErrorResponseDTO>> handleValidation(
        MethodArgumentNotValidException exception) {
        FieldError fieldError = exception.getBindingResult().getFieldError();
        if (fieldError == null) {
            return failure(HttpStatus.BAD_REQUEST, INVALID_FORMAT_REASON, null);
        }
        return failure(HttpStatus.BAD_REQUEST, fieldError.getDefaultMessage(), fieldError.getField());
    }

    // JSON 문법이나 날짜 형식이 잘못된 요청
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<MeetingErrorResponseDTO>> handleUnreadable(
        HttpMessageNotReadableException exception) {
        log.debug("회의 요청 본문을 읽지 못했습니다.", exception);
        return failure(HttpStatus.BAD_REQUEST, INVALID_FORMAT_REASON, null);
    }

    // 주소 파라미터 값의 형식이 잘못된 요청 (날짜·숫자 변환 실패)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<MeetingErrorResponseDTO>> handleTypeMismatch(
        MethodArgumentTypeMismatchException exception) {
        return failure(HttpStatus.BAD_REQUEST, INVALID_FORMAT_REASON, exception.getName());
    }

    private ResponseEntity<ApiResponse<MeetingErrorResponseDTO>> failure(
        HttpStatus status, String reason, String field) {
        return ResponseEntity.status(status).body(ApiResponse.of(status,
            new MeetingErrorResponseDTO(reason, field), ResponseMessage.FAILURE));
    }
}
