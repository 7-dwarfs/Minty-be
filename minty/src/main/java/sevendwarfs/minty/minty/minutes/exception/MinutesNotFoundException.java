package sevendwarfs.minty.minty.minutes.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * 회의 ID에 해당하는 회의록이 없을 때 던집니다.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class MinutesNotFoundException extends RuntimeException {

    public MinutesNotFoundException(long meetingId) {
        super("회의록을 찾을 수 없습니다. meetingId=" + meetingId);
    }
}
