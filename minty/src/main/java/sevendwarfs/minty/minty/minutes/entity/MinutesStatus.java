package sevendwarfs.minty.minty.minutes.entity;

/**
 * AI 요약 상태입니다. 대기(PENDING) → 요약 중(PROCESSING) → 완료(COMPLETED) 또는 실패(FAILED)입니다.
 */
public enum MinutesStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}
