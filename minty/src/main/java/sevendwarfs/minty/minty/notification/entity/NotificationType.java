package sevendwarfs.minty.minty.notification.entity;

/**
 * 알림 유형입니다. 회의 초대·수정·취소·시작과 회의록 생성·배포 때 보냅니다.
 */
public enum NotificationType {
    MEETING_INVITED,
    MEETING_UPDATED,
    MEETING_CANCELED,
    MEETING_STARTED,
    MINUTES_CREATED,
    MINUTES_PUBLISHED
}
