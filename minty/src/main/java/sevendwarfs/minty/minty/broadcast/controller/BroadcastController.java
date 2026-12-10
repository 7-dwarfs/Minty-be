package sevendwarfs.minty.minty.broadcast.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * WebRTC 시그널링 메시지와 송출 관련 요청을 받습니다.
 */
@RequestMapping("/api/broadcast")
@RestController
@Tag(name = "Broadcast", description = "WebRTC 시그널링 및 송출 관리 API")
@RequiredArgsConstructor
public class BroadcastController {
}
