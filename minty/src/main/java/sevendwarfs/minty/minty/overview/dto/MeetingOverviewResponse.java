package sevendwarfs.minty.minty.overview.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 홈과 회의 목록에 표시하는 회의 요약 정보 응답의 초안입니다.
 */
@Getter
@ToString
@RequiredArgsConstructor
public class MeetingOverviewResponse {

    // 작업 칸은 화면이 회의 상태로 정하므로 응답에 넣지 않는다.
    private final Long meetingId;
    private final String title;
    // 날짜와 시각을 함께 보여 주고, ERD의 start_at이 DATETIME이라 LocalDateTime을 씁니다.
    private final String location;
    // 사내 회의실 회의의 회의실 이름. 외부 장소 회의면 null이고 장소 이름은 location에 있다.
    private final String meetingRoomName;
    private final LocalDateTime startAt;
    private final MeetingStatus meetingStatus;
    private final MinutesStatus minuteStatus;
    // 회의록이 배포됐으면 true, 배포 전이거나 회의록이 없으면 false
    private final boolean minutesPublished;
    // 로그인 회원이 개설한 회의면 HOST, 초대를 수락했으면 ATTENDEE, 그 밖에는 null
    private final ParticipantRole myRole;
    // 로그인 회원의 부서 회원이 초대 상태와 관계없이 참여자로 있으면 true, 부서가 없으면 false (부서 회의 목록의 범위 규칙)
    private final boolean inMyDepartment;
    // 주최자 이름. 주최자가 로그인 회원과 다른 회사면 null
    private final String hostName;
    // 초대를 수락한 참여자 중 로그인 회원과 같은 회사 회원의 이름. 없으면 빈 배열
    private final List<String> attendeeNames;

    public static MeetingOverviewResponse from(Meeting meeting, MinutesStatus minutes, boolean minutesPublished,
            ParticipantRole myRole) {
        return from(meeting, minutes, minutesPublished, myRole, false, null, List.of());
    }

    public static MeetingOverviewResponse from(Meeting meeting, MinutesStatus minutes, boolean minutesPublished,
            ParticipantRole myRole, boolean inMyDepartment, String hostName, List<String> attendeeNames) {
        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        String meetingRoomName = meetingRoom == null ? null : meetingRoom.getName();
        return new MeetingOverviewResponse(meeting.getId(), meeting.getTitle(), meeting.getLocation(),
                meetingRoomName, meeting.getStartAt(), meeting.getStatus(), minutes, minutesPublished, myRole,
                inMyDepartment, hostName, attendeeNames);
    }


}
