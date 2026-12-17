package sevendwarfs.minty.minty.recording.integration;

/**
 * 워커가 알려 준 작업 상태입니다. 워커 응답의 status 값과 404를 서비스가 다루기 쉬운 이름으로 옮깁니다.
 * transcripts.status(TranscriptStatus)와는 다릅니다. 둘 사이의 대응은 TranscriptService가 합니다.
 */
public enum SttJobStatus {
    QUEUED,
    PROCESSING,
    DONE,
    FAILED,
    NOT_FOUND
}
