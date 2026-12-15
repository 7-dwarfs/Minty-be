package sevendwarfs.minty.minty.recording.entity;

/**
 * 녹음을 텍스트로 바꾸는(STT) 변환 상태입니다. 대기(PENDING) → 변환 중(PROCESSING) → 완료(DONE) 또는 실패(FAILED)입니다.
 * 완료는 이미 병합된 회의록 생성 쿼리가 쓰는 이름(DONE)을 그대로 씁니다.
 */
public enum TranscriptStatus {
    PENDING,
    PROCESSING,
    DONE,
    FAILED
}
