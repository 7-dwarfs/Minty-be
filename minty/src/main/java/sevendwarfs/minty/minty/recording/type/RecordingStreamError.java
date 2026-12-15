package sevendwarfs.minty.minty.recording.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 녹음 WebSocket의 START가 거절되거나 받는 중에 실패한 이유입니다.
 */
@Getter
@RequiredArgsConstructor
public enum RecordingStreamError {
    INVALID_TICKET("입장권이 없거나 만료되었거나 이미 사용되었습니다."),
    ALREADY_STARTED("이 연결은 이미 녹음을 받고 있습니다."),
    STORAGE_FAILED("녹음 파일을 저장하지 못했습니다.");

    private final String message;
}
