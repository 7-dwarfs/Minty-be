package sevendwarfs.minty.minty.member.exception;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.member.controller.MemberController;
import sevendwarfs.minty.minty.member.dto.MemberProfileErrorResponse;

@RestControllerAdvice(basePackageClasses = MemberController.class)
public class MemberProfileExceptionHandler {

    @ExceptionHandler(MemberProfileException.class)
    public ResponseEntity<ApiResponse<MemberProfileErrorResponse>> handleProfile(MemberProfileException exception) {
        return failure(exception.getStatus(), exception.getCode(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<MemberProfileErrorResponse>> handleValidation(
            MethodArgumentNotValidException exception) {
        List<String> fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField()).distinct().toList();
        return failure(HttpStatus.BAD_REQUEST, "INVALID_INPUT", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<MemberProfileErrorResponse>> handleUnreadable() {
        return failure(HttpStatus.BAD_REQUEST, "INVALID_INPUT", null);
    }

    private ResponseEntity<ApiResponse<MemberProfileErrorResponse>> failure(
            HttpStatus status, String code, Object detail) {
        return ResponseEntity.status(status).body(ApiResponse.of(status,
                new MemberProfileErrorResponse(code, detail), ResponseMessage.FAILURE));
    }
}
