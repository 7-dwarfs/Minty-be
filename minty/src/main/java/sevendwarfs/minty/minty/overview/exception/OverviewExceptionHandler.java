package sevendwarfs.minty.minty.overview.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.overview.dto.OverviewErrorResponseDTO;

/**
 * 회의 목록 컨트롤러의 잘못된 쿼리(정렬 열·방향, 미참석 필터, 페이지 값)를 400 공통 응답으로 바꿉니다.
 */
@RestControllerAdvice(basePackages = "sevendwarfs.minty.minty.overview")
public class OverviewExceptionHandler {

    @ExceptionHandler(OverviewException.class)
    public ResponseEntity<ApiResponse<OverviewErrorResponseDTO>> handleOverviewException(
            OverviewException exception) {
        return failure(exception.getErrorCode(), exception.getParameter());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<OverviewErrorResponseDTO>> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception) {
        return failure(OverviewErrorCode.INVALID_INPUT, exception.getName());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<OverviewErrorResponseDTO>> handleMissingParameter(
            MissingServletRequestParameterException exception) {
        return failure(OverviewErrorCode.INVALID_INPUT, exception.getParameterName());
    }

    private ResponseEntity<ApiResponse<OverviewErrorResponseDTO>> failure(OverviewErrorCode code, String parameter) {
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.of(code.getStatus(),
                OverviewErrorResponseDTO.of(code, parameter), ResponseMessage.FAILURE));
    }
}
