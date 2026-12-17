package sevendwarfs.minty.minty.meeting.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 회의 도메인의 에러 코드입니다.
 */
@Getter
@RequiredArgsConstructor
public enum MeetingErrorCode {

    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "회의실을 찾을 수 없습니다."),
    MEETING_ACCESS_DENIED(HttpStatus.FORBIDDEN, "회의를 조회할 권한이 없습니다."),
    MEETING_NOT_HOST(HttpStatus.FORBIDDEN, "주최자만 수정하거나 취소 할 수 있습니다."),
    MEETING_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 회의입니다."),
    MEETING_ALREADY_CANCELED(HttpStatus.CONFLICT, "이미 취소된 회의입니다."),
    MEETING_INVALID_TIME(HttpStatus.BAD_REQUEST, "종료 시간은 시작 시간 이후로 설정해 주세요."),
    MEETING_INVALID_PLACE(HttpStatus.BAD_REQUEST, "회의실과 외부 장소 중 하나만 선택해 주세요."),
    MEETING_EXCEEDS_ROOM_CAPACITY(HttpStatus.BAD_REQUEST, "최대 인원이 회의실 수용 인원보다 많습니다."),
    MEETING_ROOM_TIME_CONFLICT(HttpStatus.CONFLICT, "이 시간에는 이미 예약된 회의실입니다. 다른 회의실이나 시간을 골라 주세요."),
    MEETING_PARTICIPANT_TIME_CONFLICT(HttpStatus.CONFLICT, "다른 회의가 있는 참여자가 포함되어 있습니다."),
    MEETING_ROOM_TIME_REQUIRED(HttpStatus.BAD_REQUEST, "시작 시간과 종료 시간을 함께 보내 주세요.");

    private final HttpStatus status;
    private final String message;
}
