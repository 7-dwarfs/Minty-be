package sevendwarfs.minty.minty.common.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.common.exception.ErrorCode;

/**
 * 실패 응답의 에러 코드와 상세 정보를 담습니다.
 */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ErrorResponseDTO {

    private final String code;
    private final Object detail;

    public static ErrorResponseDTO of(ErrorCode errorCode, Object detail) {
        return new ErrorResponseDTO(errorCode.name(), detail);
    }
}
