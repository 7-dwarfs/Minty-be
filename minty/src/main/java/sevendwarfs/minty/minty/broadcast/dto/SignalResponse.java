package sevendwarfs.minty.minty.broadcast.dto;


import tools.jackson.databind.JsonNode;

public record SignalResponse(
    long meetingId,
    String sourcesPeerId,
    JsonNode signal
) {
}
