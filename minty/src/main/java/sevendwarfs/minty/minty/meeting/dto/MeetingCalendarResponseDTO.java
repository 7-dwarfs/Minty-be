package sevendwarfs.minty.minty.meeting.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.EventColor;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;

/**
 * 캘린더의 일정 하나(회의 하나)를 돌려줄 때 쓰는 값입니다.
 */
@Getter
@AllArgsConstructor
public class MeetingCalendarResponseDTO {

    private Long meetingId;
    private String title;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private EventColor eventColor;  // 일정 칩의 색
    private ParticipantRole role;   // HOST(주최) 또는 ATTENDEE(참석)
    private InviteStatus inviteStatus; // 로그인한 사용자의 초대 응답 상태
    private MeetingStatus status;   // 예정, 진행 중, 끝남 (취소된 회의는 조회에서 뺀다)

    // 일정을 클릭했을 때 팝오버에 보여 줄 값
    private String meetingRoomName; // 외부 회의면 null
    private String location;        // 내부 회의면 null
    private String hostName;        // 주최자 이름

    // 참여자 행에서 만든다. 회의 정보와 내 역할을 함께 담는다.
    public static MeetingCalendarResponseDTO from(MeetingParticipant participant) {
        Meeting meeting = participant.getMeeting();

        // 내부 회의일 때만 회의실 이름을 넣는다
        String meetingRoomName = null;
        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        if (meetingRoom != null) {
            meetingRoomName = meetingRoom.getName();
        }

        return new MeetingCalendarResponseDTO(
            meeting.getId(),
            meeting.getTitle(),
            meeting.getStartAt(),
            meeting.getEndAt(),
            meeting.getEventColor(),
            participant.getRole(),
            participant.getInviteStatus(),
            meeting.getStatus(),
            meetingRoomName,
            meeting.getLocation(),
            meeting.getHost().getName()
        );
    }
}
