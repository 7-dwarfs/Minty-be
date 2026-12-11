package sevendwarfs.minty.minty.meeting.entity;

/**
 * 초대 응답 상태입니다. 호스트는 처음부터 ACCEPTED입니다.
 */
public enum InviteStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    CANCELED
}
