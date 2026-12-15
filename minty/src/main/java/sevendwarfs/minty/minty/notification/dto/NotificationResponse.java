package sevendwarfs.minty.minty.notification.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.notification.entity.Notification;
import sevendwarfs.minty.minty.notification.entity.NotificationType;

/**
 * 사용자 알림 응답입니다.
 */
@Getter
@AllArgsConstructor
public class NotificationResponse {

    private final Long notificationId;
    private final Long meetingId;
    private final NotificationType type;
    private final String message;
    private final LocalDateTime readAt;
    private final LocalDateTime createdAt;

    public NotificationResponse(Long notificationId, Long meetingId, NotificationType type,
            String message, LocalDateTime createdAt) {
        this(notificationId, meetingId, type, message, null, createdAt);
    }

    public static NotificationResponse from(Notification notification) {
        Long meetingId = notification.getMeeting() == null ? null : notification.getMeeting().getId();
        return new NotificationResponse(
                notification.getId(),
                meetingId,
                notification.getType(),
                notification.getMessage(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
