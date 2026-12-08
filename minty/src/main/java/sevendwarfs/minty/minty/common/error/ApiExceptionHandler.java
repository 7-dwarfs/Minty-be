package sevendwarfs.minty.minty.common.error;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleBusinessException(BusinessException exception) {
        return failure(exception.getErrorCode(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleValidation(
            MethodArgumentNotValidException exception) {
        // 검증 메시지와 거절된 값에는 개인정보가 섞일 수 있어 필드 이름만 반환한다.
        List<String> fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField()).toList();
        return failure(CommonErrorCode.INVALID_INPUT, fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleInvalidInput(Exception exception) {
        return failure(CommonErrorCode.INVALID_INPUT, null);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleMissingHeader(
            MissingRequestHeaderException exception) {
        return failure(CommonErrorCode.UNAUTHORIZED, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleNotFound(NoResourceFoundException exception) {
        return failure(CommonErrorCode.NOT_FOUND, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception) {
        return failure(CommonErrorCode.METHOD_NOT_ALLOWED, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<ApiResponse.ErrorData>> handleUnexpectedException(Exception exception) {
        // 응답에는 원문을 숨기고, 원인 추적을 위해 로그에만 남긴다.
        log.error("처리하지 못한 예외가 발생했습니다.", exception);
        return failure(CommonErrorCode.INTERNAL_ERROR, null);
    }

    private ResponseEntity<ApiResponse<ApiResponse.ErrorData>> failure(ErrorCode code, Object detail) {
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.failure(code, detail));
    }
}

