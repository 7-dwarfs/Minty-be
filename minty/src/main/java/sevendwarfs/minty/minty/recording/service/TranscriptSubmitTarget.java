package sevendwarfs.minty.minty.recording.service;

import java.nio.file.Path;

/**
 * 워커에 보낼 전사 하나와 그 녹음 파일입니다. 트랜잭션 밖에서 워커를 부르려고 엔티티 대신 값만 넘깁니다.
 */
public record TranscriptSubmitTarget(Long transcriptId, Long recordingId, Path file) {
}
