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

    public static MeetingOverviewResponse from(Meeting meeting, MinutesStatus minutes, boolean minutesPublished,
            ParticipantRole myRole) {
        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        String meetingRoomName = meetingRoom == null ? null : meetingRoom.getName();
        return new MeetingOverviewResponse(meeting.getId(), meeting.getTitle(), meeting.getLocation(),
                meetingRoomName, meeting.getStartAt(), meeting.getStatus(), minutes, minutesPublished, myRole);
    }


}
