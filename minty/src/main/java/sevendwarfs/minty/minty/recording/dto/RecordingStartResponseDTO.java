package sevendwarfs.minty.minty.recording.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;

/**
 * 녹음 시작 API의 응답입니다. ticket은 녹음 WebSocket의 START에 한 번만 쓸 수 있습니다.
 */
@Getter
@ToString
@AllArgsConstructor
public class RecordingStartResponseDTO {

    private final Long recordingId;

    @ToString.Exclude
    private final String ticket;

    private final long ticketExpiresInSeconds;
}
