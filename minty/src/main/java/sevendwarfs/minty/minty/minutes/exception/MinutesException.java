package sevendwarfs.minty.minty.minutes.exception;

import lombok.Getter;

@Getter
public class MinutesException extends RuntimeException {

    private final MinutesErrorCode errorCode;

    public MinutesException(MinutesErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
