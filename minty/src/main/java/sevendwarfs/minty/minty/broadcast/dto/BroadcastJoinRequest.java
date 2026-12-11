package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

/**
 * 호스트의 송출 상태 요청
 */
public record BroadcastJoinRequest(
    long meetingId,
    BroadcastRole role
) {
}
