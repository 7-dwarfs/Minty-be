package sevendwarfs.minty.minty.meeting.dto;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.EventColor;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;

/**
 * 회의 상세 화면에 보여 줄 회의 정보와 참여자 목록입니다.
 */
@Getter
@AllArgsConstructor
public class MeetingDetailResponseDTO {

    private final Long meetingId;
    private final String title;
    private final LocalDateTime startAt;
    private final LocalDateTime endAt;
    private final MeetingStatus status;
    private final EventColor eventColor;
    private final Integer maxParticipants;
    private final String agenda;
    private final Long meetingRoomId;      // 외부 회의면 null
    private final String meetingRoomName;  // 외부 회의면 null
    private final String location;         // 내부 회의면 null
    private final String locationDetail;
    private final Long hostId;
    private final LocalDateTime createdAt; // 예약한 시각
    private final List<MeetingParticipantResponseDTO> participants;

    // 회의실과 참여자의 회원을 읽으므로 트랜잭션 안에서 부른다
    public static MeetingDetailResponseDTO of(Meeting meeting, List<MeetingParticipant> participants) {
        Long meetingRoomId = null;
        String meetingRoomName = null;

        // 내부 회의일 때만 회의실 정보를 넣는다
        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        if (meetingRoom != null) {
            meetingRoomId = meetingRoom.getId();
            meetingRoomName = meetingRoom.getName();
        }

        return new MeetingDetailResponseDTO(
            meeting.getId(),
            meeting.getTitle(),
            meeting.getStartAt(),
            meeting.getEndAt(),
            meeting.getStatus(),
            meeting.getEventColor(),
            meeting.getMaxParticipants(),
            meeting.getAgenda(),
            meetingRoomId,
            meetingRoomName,
            meeting.getLocation(),
            meeting.getLocationDetail(),
            meeting.getHost().getId(),
            meeting.getCreatedAt(),
            participants.stream()
                .map(MeetingParticipantResponseDTO::from)
                .toList()
        );
    }
}
