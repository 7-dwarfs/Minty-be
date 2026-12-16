package sevendwarfs.minty.minty.member.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class MemberProfileException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public MemberProfileException(HttpStatus status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }
}
