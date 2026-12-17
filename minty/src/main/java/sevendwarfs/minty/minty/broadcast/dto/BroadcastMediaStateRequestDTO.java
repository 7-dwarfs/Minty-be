package sevendwarfs.minty.minty.broadcast.dto;

public record BroadcastMediaStateRequestDTO(
    Long meetingId,
    Boolean micEnabled,
    Boolean screenEnabled
) {
}
