package sevendwarfs.minty.minty.recording.integration;

/**
 * 워커에 닿지 못했거나(연결 거부, 타임아웃) 약속과 다른 응답을 받았습니다.
 * 녹음 파일 탓이 아니므로 서비스는 다시 시도 횟수를 세지 않고 다음 차례에 다시 시도합니다.
 */
public class SttWorkerUnavailableException extends RuntimeException {

    public SttWorkerUnavailableException(String message) {
        super(message);
    }

    public SttWorkerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
