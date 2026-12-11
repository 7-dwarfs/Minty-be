package sevendwarfs.minty.minty.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 실패 응답의 data입니다. 형식은 {code, detail}입니다.
 */
@Getter
@AllArgsConstructor
public class ErrorResponseDTO {

    private String code;
    private String detail;

    public static ErrorResponseDTO of(ErrorCode errorCode, String detail) {
        return new ErrorResponseDTO(errorCode.name(), detail);
    }
}
