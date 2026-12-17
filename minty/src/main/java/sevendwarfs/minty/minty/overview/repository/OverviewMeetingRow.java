package sevendwarfs.minty.minty.overview.repository;

import java.util.List;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

/**
 * 회의 목록 조회 결과 한 행입니다. 회의(회의실 포함)와 함께 내 역할을 정할 값과 회의록 상태를 담습니다.
 * - myInviteStatus는 로그인 회원의 참여자 행 초대 상태이고, 참여자 행이 없으면 null입니다.
 * - minuteStatus는 회의록 행이 없으면 null입니다.
 * - minutesPublished는 회의록이 배포됐을 때만 true이고, 회의록 행이 없으면 false입니다.
 * - inMyDepartment는 로그인 회원의 부서 회원이 초대 상태와 관계없이 참여자로 있으면 true이고, 부서가 없으면 false입니다.
 * - hostName은 개설한 회원이 로그인 회원과 같은 회사일 때만 이름이 있고, 아니면 null입니다.
 * - attendeeNames는 초대를 수락한 참여자 중 로그인 회원과 같은 회사 회원의 이름이고, 없으면 빈 목록입니다.
 */
public record OverviewMeetingRow(Meeting meeting, Long hostId, InviteStatus myInviteStatus,
        MinutesStatus minuteStatus, boolean minutesPublished, boolean inMyDepartment, String hostName,
        List<String> attendeeNames) {

    public OverviewMeetingRow(Meeting meeting, Long hostId, InviteStatus myInviteStatus, MinutesStatus minuteStatus,
            boolean minutesPublished) {
        this(meeting, hostId, myInviteStatus, minuteStatus, minutesPublished, false, null, List.of());
    }
}
