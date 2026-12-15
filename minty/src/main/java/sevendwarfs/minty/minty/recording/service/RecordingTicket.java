package sevendwarfs.minty.minty.recording.service;

import java.time.Instant;

/**
 * 녹음 WebSocket에 한 번 들어갈 수 있는 입장권입니다.
 * 입장권 하나가 녹음 하나(recordingId)와 그 녹음을 시작한 주최자(memberId)에 묶입니다.
 */
public record RecordingTicket(
    String value,
    Long recordingId,
    Long meetingId,
    Long memberId,
    String filePath,
    Instant expiresAt
) {

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
