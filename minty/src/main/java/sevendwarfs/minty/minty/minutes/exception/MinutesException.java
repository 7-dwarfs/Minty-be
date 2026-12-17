package sevendwarfs.minty.minty.minutes.exception;

import lombok.Getter;

@Getter
public class MinutesException extends RuntimeException {

    private final MinutesErrorCode errorCode;
    private final Object detail;

    public MinutesException(MinutesErrorCode errorCode) {
        this(errorCode, null);
    }

    public MinutesException(MinutesErrorCode errorCode, Object detail) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.detail = detail;
    }
}
