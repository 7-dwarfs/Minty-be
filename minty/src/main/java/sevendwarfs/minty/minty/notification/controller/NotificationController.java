package sevendwarfs.minty.minty.notification.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 알림 조회와 읽음 요청을 받고 실시간 알림을 전달합니다.
 */
@RequestMapping("/api/notifications")
@RestController
@Tag(name = "Notification", description = "알림 조회, 읽음 처리 및 실시간 알림 API")
@RequiredArgsConstructor
public class NotificationController {
}
