package sevendwarfs.minty.minty.meeting.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.EventColor;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;

/**
 * 회의 하나의 정보를 돌려줄 때 쓰는 값입니다.
 */
@Getter
@AllArgsConstructor
public class MeetingResponseDTO {

    private Long meetingId;
    private String title;
    private Long meetingRoomId;      // 외부 회의면 null
    private String meetingRoomName;  // 외부 회의면 null
    private String location;         // 내부 회의면 null
    private String locationDetail;
    private EventColor eventColor;
    private int maxParticipants;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String agenda;
    private MeetingStatus status;

    public static MeetingResponseDTO from(Meeting meeting) {
        Long meetingRoomId = null;
        String meetingRoomName = null;

        // 내부 회의일 때만 회의실 정보를 넣는다
        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        if (meetingRoom != null) {
            meetingRoomId = meetingRoom.getId();
            meetingRoomName = meetingRoom.getName();
        }

        return new MeetingResponseDTO(
                meeting.getId(),
                meeting.getTitle(),
                meetingRoomId,
                meetingRoomName,
                meeting.getLocation(),
                meeting.getLocationDetail(),
                meeting.getEventColor(),
                meeting.getMaxParticipants(),
                meeting.getStartAt(),
                meeting.getEndAt(),
                meeting.getAgenda(),
                meeting.getStatus()
        );
    }
}
