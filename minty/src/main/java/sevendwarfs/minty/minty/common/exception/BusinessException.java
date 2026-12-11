package sevendwarfs.minty.minty.common.exception;

import lombok.Getter;

/**
 * Service가 실패를 알릴 때 던지는 예외입니다.
 * GlobalExceptionHandler가 받아서 에러 코드의 상태로 응답합니다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
