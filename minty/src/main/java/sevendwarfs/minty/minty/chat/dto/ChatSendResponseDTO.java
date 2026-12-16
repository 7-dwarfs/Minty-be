package sevendwarfs.minty.minty.chat.dto;

import java.time.LocalDateTime;

public record ChatSendResponseDTO(
    Long meetingId,
    String senderName,
    String content,
    LocalDateTime createdAt

) {
}
