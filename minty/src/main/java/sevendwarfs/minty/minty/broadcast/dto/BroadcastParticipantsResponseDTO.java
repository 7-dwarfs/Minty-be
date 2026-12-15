package sevendwarfs.minty.minty.broadcast.dto;

import java.util.List;

public record BroadcastParticipantsResponseDTO(
    long meetingId,
    int count,
    List<BroadcastParticipantResponseDTO> participants
) {
}
