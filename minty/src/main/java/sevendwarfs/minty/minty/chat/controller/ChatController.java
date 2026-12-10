package sevendwarfs.minty.minty.chat.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 실시간 채팅 메시지와 이력 조회 요청을 받습니다.
 */
@RequestMapping("/api/chat")
@RestController
@Tag(name = "Chat", description = "실시간 채팅 및 이력 조회 API")
@RequiredArgsConstructor
public class ChatController {
}
