package sevendwarfs.minty.minty.meeting.dto;


import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import sevendwarfs.minty.minty.meeting.entity.EventColor;

/**
 * 회의를 수정(PATCH)할 때 받는 값입니다.
 * 보내지 않은(null) 값은 바꾸지 않습니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class MeetingUpdateRequestDTO {

    // 장소를 사내 회의실로 바꿀 때 보낸다
    private Long meetingRoomId;

    // 장소를 외부 장소로 바꿀 때 보낸다
    @Size(max = 255)
    private String location;

    @Size(max = 255)
    private String locationDetail;

    @Size(max = 100)
    private String title;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    @Positive
    private Integer maxParticipants;

    private String agenda;

    private EventColor eventColor;
}
