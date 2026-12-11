package sevendwarfs.minty.minty.minutes.exception;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesErrorResponseDTO;

/**
 * 회의록 패키지 컨트롤러의 예외만 공통 응답 형식으로 바꿉니다.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "sevendwarfs.minty.minty.minutes")
public class MinutesExceptionHandler {

    @ExceptionHandler(MinutesException.class)
    public ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> handleMinutesException(
            MinutesException exception) {
        return failure(exception.getErrorCode(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> handleValidation(
            MethodArgumentNotValidException exception) {
        // 검증 메시지와 거절된 값에는 개인정보가 섞일 수 있어 필드 이름만 반환한다.
        List<String> fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField()).toList();
        return failure(MinutesErrorCode.INVALID_INPUT, fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> handleInvalidInput(Exception exception) {
        return failure(MinutesErrorCode.INVALID_INPUT, null);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> handleMissingHeader(
            MissingRequestHeaderException exception) {
        return failure(MinutesErrorCode.UNAUTHORIZED, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> handleUnexpectedException(Exception exception) {
        // 응답에는 원문을 숨기고, 원인 추적을 위해 로그에만 남긴다.
        log.error("처리하지 못한 예외가 발생했습니다.", exception);
        return failure(MinutesErrorCode.INTERNAL_ERROR, null);
    }

    private ResponseEntity<ApiResponse<MinutesErrorResponseDTO>> failure(MinutesErrorCode code, Object detail) {
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.of(code.getStatus(),
                MinutesErrorResponseDTO.of(code, detail), ResponseMessage.FAILURE));
    }
}
