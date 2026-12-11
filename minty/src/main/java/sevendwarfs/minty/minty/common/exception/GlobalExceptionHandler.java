package sevendwarfs.minty.minty.common.exception;

import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;

/**
 * 애플리케이션 공통 예외 응답을 처리합니다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Service가 던진 예외
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<ErrorResponseDTO>> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return errorResponse(errorCode, errorCode.getMessage());
    }

    // @Valid 검증 실패: 실패한 필드를 모두 detail에 담는다
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<ErrorResponseDTO>> handleValidException(
            MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return errorResponse(CommonErrorCode.INVALID_INPUT, detail);
    }

    // 잘못된 JSON, 경로 값의 타입이 틀림
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<ErrorResponseDTO>> handleBadRequest(Exception exception) {
        return errorResponse(CommonErrorCode.INVALID_INPUT, CommonErrorCode.INVALID_INPUT.getMessage());
    }

    // 처리하지 못한 예외: 원인은 로그에만 남기고, 응답에는 내부 내용을 넣지 않는다
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<ErrorResponseDTO>> handleException(Exception exception) {
        log.error("처리하지 못한 예외", exception);
        return errorResponse(CommonErrorCode.INTERNAL_ERROR, CommonErrorCode.INTERNAL_ERROR.getMessage());
    }

    private ResponseEntity<ApiResponse<ErrorResponseDTO>> errorResponse(ErrorCode errorCode, String detail) {
        HttpStatus status = errorCode.getStatus();
        ErrorResponseDTO error = ErrorResponseDTO.of(errorCode, detail);
        // TODO(#31): ApiResponse가 고정 문구(ResponseMessage)만 받아서 message는 FAILURE이다. 오류별 문구는 detail에 담는다
        return ResponseEntity.status(status)
                .body(ApiResponse.of(status, error, ResponseMessage.FAILURE));
    }
}
