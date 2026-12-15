package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

public record BroadcastParticipantResponseDTO(
    String peerId,
    String name,
    BroadcastRole role
) {
}
