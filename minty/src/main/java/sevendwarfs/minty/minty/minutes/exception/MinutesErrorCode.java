package sevendwarfs.minty.minty.minutes.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MinutesErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    CONFLICT(HttpStatus.CONFLICT, "다른 요청과 충돌했습니다. 다시 시도해 주세요."),
    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_ACCESS_DENIED(HttpStatus.FORBIDDEN, "회의를 열람할 권한이 없습니다."),
    MINUTES_NOT_FOUND(HttpStatus.NOT_FOUND, "회의록을 찾을 수 없습니다."),
    MINUTES_NOT_READY(HttpStatus.CONFLICT, "회의록이 아직 만들어지지 않았습니다."),
    MINUTES_NOT_PUBLISHED(HttpStatus.CONFLICT, "배포된 회의록만 PDF로 받을 수 있습니다."),
    MINUTES_EDIT_CONFLICT(HttpStatus.CONFLICT, "회의록이 바뀌었습니다. 최신 내용을 확인해 주세요."),
    INVALID_MINUTES_CONTENT(HttpStatus.BAD_REQUEST, "회의록 문서 형식을 확인해 주세요."),
    MINUTES_REVISION_NOT_FOUND(HttpStatus.NOT_FOUND, "수정 기록을 찾을 수 없습니다."),
    MINUTES_COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "의견을 찾을 수 없습니다."),
    MINUTES_COMMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "작성한 의견만 삭제할 수 있습니다."),
    MINUTES_COMMENT_DUPLICATED(HttpStatus.CONFLICT, "이미 등록한 의견입니다."),
    MINUTES_PUBLISHED(HttpStatus.CONFLICT, "배포된 회의록은 고칠 수 없습니다."),
    MINUTES_PUBLISH_FORBIDDEN(HttpStatus.FORBIDDEN, "회의 호스트만 회의록을 배포할 수 있습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.");

    private final HttpStatus status;
    private final String message;
}
