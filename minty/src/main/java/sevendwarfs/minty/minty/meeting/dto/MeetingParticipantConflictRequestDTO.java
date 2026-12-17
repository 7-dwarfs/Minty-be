package sevendwarfs.minty.minty.meeting.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 참여자 일정 중복을 조회할 때 받는 시간과 회원입니다.
 * 쿼리로 받습니다. 예: ?startAt=2026-12-20T14:00:00&endAt=2026-12-20T15:00:00&memberIds=2,3
 */
@Getter
@Setter
@NoArgsConstructor
public class MeetingParticipantConflictRequestDTO {

    @NotNull(message = "시작 시간은 필수 입력입니다.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startAt;

    @NotNull(message = "종료 시간은 필수 입력입니다.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endAt;

    // 초대할 회원 ID. 로그인 회원은 보내지 않아도 함께 확인한다
    private List<Long> memberIds;
}
