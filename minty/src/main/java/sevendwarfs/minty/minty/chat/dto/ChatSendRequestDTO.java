package sevendwarfs.minty.minty.chat.dto;

public record ChatSendRequestDTO(
    Long meetingId,
    String content
) {
}
