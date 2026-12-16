package sevendwarfs.minty.minty.recording.dto;

/**
 * START가 받아들여졌을 때 보내는 STARTED 메시지의 payload입니다.
 * 이 응답을 받은 뒤부터 클라이언트가 녹음 조각(바이너리)을 보냅니다.
 */
public record RecordingStreamStartedResponseDTO(Long recordingId) {
}
