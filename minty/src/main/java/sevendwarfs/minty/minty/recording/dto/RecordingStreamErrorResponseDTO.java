package sevendwarfs.minty.minty.recording.dto;

import sevendwarfs.minty.minty.recording.type.RecordingStreamError;

/**
 * 녹음 WebSocket 요청이 거절됐을 때 보내는 ERROR 메시지의 payload입니다.
 */
public record RecordingStreamErrorResponseDTO(RecordingStreamError code, String message) {

    public static RecordingStreamErrorResponseDTO of(RecordingStreamError error) {
        return new RecordingStreamErrorResponseDTO(error, error.getMessage());
    }
}
