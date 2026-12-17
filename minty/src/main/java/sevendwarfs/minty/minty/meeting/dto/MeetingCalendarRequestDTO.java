package sevendwarfs.minty.minty.meeting.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 캘린더에 보여 줄 회의를 조회할 때 받는 기간입니다.
 * 쿼리로 받습니다. 예: ?from=2026-11-29&to=2027-01-02
 */
@Getter
@Setter
@NoArgsConstructor
public class MeetingCalendarRequestDTO {

    // 캘린더 화면의 첫 날짜
    @NotNull(message = "시작일은 필수 입력입니다.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    // 캘린더 화면의 마지막 날짜
    @NotNull(message = "종료일은 필수 입력입니다.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;

    // 시작일이 종료일보다 뒤면 안 된다. 값이 없는 경우는 @NotNull이 막는다.
    @AssertTrue(message = "시작일은 종료일보다 뒤일 수 없습니다.")
    public boolean isValidPeriod() {
        if (from == null || to == null) {
            return true;
        }
        return !from.isAfter(to);
    }
}
