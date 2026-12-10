package sevendwarfs.minty.minty.common.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.common.exception.ErrorCode;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ErrorResponseDTO {

    private final String code;
    private final Object detail;

    public static ErrorResponseDTO of(ErrorCode errorCode, Object detail) {
        return new ErrorResponseDTO(errorCode.name(), detail);
    }
}
