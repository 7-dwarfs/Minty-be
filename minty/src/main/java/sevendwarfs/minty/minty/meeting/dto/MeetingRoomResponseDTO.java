package sevendwarfs.minty.minty.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;

@Getter
@AllArgsConstructor
public class MeetingRoomResponseDTO {

    private final Long id;
    private final String name;
    private final Integer capacity;
    // 그 시간에 예약할 수 있으면 true, 겹치는 회의가 있으면 false, 시간을 보내지 않으면 null
    private final Boolean available;

    public static MeetingRoomResponseDTO of(MeetingRoom meetingRoom, Boolean available) {
        return new MeetingRoomResponseDTO(meetingRoom.getId(), meetingRoom.getName(), meetingRoom.getCapacity(),
            available);
    }
}
