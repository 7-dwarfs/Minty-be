package sevendwarfs.minty.minty.meeting.dto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 회의를 예약할 때 받는 값입니다.
 * 내부 회의는 meetingRoomId를, 외부 회의는 location을 보냅니다. 둘 중 하나만 보냅니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class MeetingCreateRequestDTO {
    static final int MAX_PARTICIPANTS = 15;
    static final int MAX_AGENDA_LENGTH = 1000;

    // 내부 회의일 때 고른 사내 회의실 ID
    private Long meetingRoomId;

    // 외부 회의일 때 장소
    @Size(max = 255)
    private String location;

    @Size(max = 255)
    private String locationDetail;

    @NotBlank(message = "회의명은 필수 입력입니다.")
    @Size(max = 100)
    private String title;

    @NotNull
    private LocalDateTime startAt;

    @NotNull
    private LocalDateTime endAt;

    // 호스트를 포함한 최대 인원
    @NotNull
    @Positive
    @Max(value = MAX_PARTICIPANTS, message = "최대 참여 인원은 주최자를 포함해 {value}명까지 설정할 수 있습니다.")
    private Integer maxParticipants;

    @Size(max = MAX_AGENDA_LENGTH, message = "1,000자 이내로 입력해 주세요.")
    private String agenda;

    private List<Long> participantIds;
}
