package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

public record PeerEventResponse(
    long meetingId,
    String peerId,
    BroadcastRole role
) {
}
