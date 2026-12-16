package sevendwarfs.minty.minty.recording.service;

/**
 * 워커에 결과를 물어볼 전사 하나와 그 작업 번호입니다.
 */
public record TranscriptPollTarget(Long transcriptId, String sttJobId) {
}
