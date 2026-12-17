package sevendwarfs.minty.minty.meeting.dto;


import jakarta.validation.constraints.Max;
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
    @Max(value = MeetingCreateRequestDTO.MAX_PARTICIPANTS,
        message = "최대 참여 인원은 주최자를 포함해 {value}명까지 설정할 수 있습니다.")
    private Integer maxParticipants;

    @Size(max = MeetingCreateRequestDTO.MAX_AGENDA_LENGTH,
        message = "1,000자 이내로 입력해 주세요.")
    private String agenda;

    private EventColor eventColor;
}
