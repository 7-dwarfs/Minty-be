package sevendwarfs.minty.minty.broadcast.dto;

/**
 * 호스트의 송출 상태 요청
 */
public record BroadcastJoinRequest(
    long meetingId,
    String accessToken
) {
}
