package sevendwarfs.minty.minty.overview.exception;

import lombok.Getter;

@Getter
public class OverviewException extends RuntimeException {

    private final OverviewErrorCode errorCode;
    // 잘못된 쿼리 이름. 사용자가 보낸 값은 응답과 로그에 남기지 않는다.
    private final String parameter;

    public OverviewException(OverviewErrorCode errorCode, String parameter) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.parameter = parameter;
    }
}
