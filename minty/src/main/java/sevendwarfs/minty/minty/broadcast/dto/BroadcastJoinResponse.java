package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

/**
 * 호스트의 송출 상태 응답
 */
public record BroadcastJoinResponse(
     long meetingId,
     String peerId,
     String hostPeerId,
     BroadcastRole role){


}
