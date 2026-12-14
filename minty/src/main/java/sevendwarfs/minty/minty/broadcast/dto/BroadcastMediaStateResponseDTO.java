package sevendwarfs.minty.minty.broadcast.dto;

public record BroadcastMediaStateResponseDTO(
    long meetingId,
    boolean micEnabled,
    boolean screenEnabled
) {
}
