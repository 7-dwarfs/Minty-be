package sevendwarfs.minty.minty.minutes.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * 완료된 회의록의 본문이 없거나 올바른 JSON이 아닐 때 던집니다.
 * 저장된 본문이 깨진 것은 서버가 고쳐야 할 문제이므로 500으로 응답합니다.
 */
@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class MinutesContentException extends RuntimeException {

    public MinutesContentException(String message) {
        super(message);
    }

    public MinutesContentException(String message, Throwable cause) {
        super(message, cause);
    }
}
