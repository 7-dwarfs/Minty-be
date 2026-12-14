package sevendwarfs.minty.minty.broadcast.dto;

import tools.jackson.databind.JsonNode;

public record SignalRequest(
    long meetingId,
    String targetPeerId,
    JsonNode signal) {
}
