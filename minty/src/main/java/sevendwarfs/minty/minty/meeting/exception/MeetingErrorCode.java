package sevendwarfs.minty.minty.meeting.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import sevendwarfs.minty.minty.common.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum MeetingErrorCode implements ErrorCode {

    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_ACCESS_DENIED(HttpStatus.FORBIDDEN, "회의를 열람할 권한이 없습니다.");

    private final HttpStatus status;
    private final String message;
}

