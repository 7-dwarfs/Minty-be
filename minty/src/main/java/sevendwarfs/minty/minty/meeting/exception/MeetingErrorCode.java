package sevendwarfs.minty.minty.meeting.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import sevendwarfs.minty.minty.common.exception.ErrorCode;

/**
 * 회의 도메인의 에러 코드입니다.
 */
@Getter
@RequiredArgsConstructor
public enum MeetingErrorCode implements ErrorCode {

    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "회의실을 찾을 수 없습니다."),
    MEETING_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 회의입니다."),
    MEETING_ALREADY_CANCELED(HttpStatus.CONFLICT, "이미 취소된 회의입니다.");

    private final HttpStatus status;
    private final String message;
}
