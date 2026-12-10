package sevendwarfs.minty.minty.common.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class ApiResponse<T> {

    private final int status;
    private final T data;
    private final String message;

    public static <T> ApiResponse<T> of(HttpStatus status, T data, ResponseMessage message) {
        return new ApiResponse<>(status.value(), data, message.getMessage());
    }
}
