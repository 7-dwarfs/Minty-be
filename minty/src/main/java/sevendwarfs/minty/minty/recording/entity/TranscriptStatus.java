package sevendwarfs.minty.minty.recording.entity;

/**
 * 녹음을 텍스트로 바꾸는(STT) 변환 상태입니다. 대기(PENDING) → 변환 중(PROCESSING) → 완료(COMPLETED) 또는 실패(FAILED)입니다.
 * 회의록 상태(MinutesStatus)와 같은 이름을 씁니다.
 */
public enum TranscriptStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}
