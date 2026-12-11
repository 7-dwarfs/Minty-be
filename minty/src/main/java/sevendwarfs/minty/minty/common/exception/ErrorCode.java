package sevendwarfs.minty.minty.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 모든 에러 코드 enum이 따르는 모양입니다.
 * 도메인마다 enum을 따로 두어(예: MeetingErrorCode) 한 파일에 모두 모을 때 생기는 병합 충돌을 줄입니다.
 */
public interface ErrorCode {

    HttpStatus getStatus();

    String getMessage();

    String name();
}
