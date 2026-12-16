package sevendwarfs.minty.minty.chat.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.chat.dto.ChatSendResponseDTO;
import sevendwarfs.minty.minty.chat.entity.ChatMessage;
import sevendwarfs.minty.minty.chat.service.ChatService;

import java.util.List;

/**
 * 실시간 채팅 메시지와 이력 조회 요청을 받습니다.
 */
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Chat", description = "실시간 채팅 및 이력 조회 API")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;


    @GetMapping("/{meetingId}/chat")
    public List<ChatSendResponseDTO> getChatHistory(@PathVariable Long meetingId, @AuthenticationPrincipal Long memberId ) {
        return chatService.getChatHistory(meetingId,memberId);
    }
}
