package sevendwarfs.minty.minty.meeting.entity;

/**
 * 회의 상태입니다. 예약하면 SCHEDULED이고, 시작하면 IN_PROGRESS, 끝나면 ENDED, 취소하면 CANCELED입니다.
 */
public enum MeetingStatus {

    SCHEDULED,
    IN_PROGRESS,
    ENDED,
    CANCELED
}
