package sevendwarfs.minty.minty.common.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;
import sevendwarfs.minty.minty.common.error.ErrorCode;

@Getter
@AllArgsConstructor
public class ApiResponse<T> {

    private final int status;
    private final String message;
    private final T data;

    public static <T> ApiResponse<T> success(HttpStatus status, String message, T data) {
        return new ApiResponse<>(status.value(), message, data);
    }

    public static ApiResponse<ErrorData> failure(ErrorCode errorCode, Object detail) {
        return new ApiResponse<>(errorCode.getStatus().value(), errorCode.getMessage(),
                new ErrorData(errorCode.name(), detail));
    }

    @Getter
    @AllArgsConstructor
    public static class ErrorData {

        private final String code;
        private final Object detail;
    }
}

