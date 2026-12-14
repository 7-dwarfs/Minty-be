package sevendwarfs.minty.minty.notification.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.notification.entity.NotificationType;

/**
 * 사용자 알림 응답의 초안입니다.
 */
@Getter
@AllArgsConstructor
public class NotificationResponse {

    private final Long notificationId;
    private final Long meetingId;
    private final NotificationType type;
    private final String message;
    private final LocalDateTime createdAt;
}
