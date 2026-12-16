package sevendwarfs.minty.minty.overview.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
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

    //내 역할 화면 설계에서 뺼 것.
    // 작업도 뺄 것.
    private final Long meetingId;
    private final String title;
    // 날짜와 시각을 함께 보여 주고, ERD의 start_at이 DATETIME이라 LocalDateTime을 씁니다.
    private final String location;
    private final LocalDateTime startAt;
    private final MeetingStatus meetingStatus;
    private final MinutesStatus minuteStatus;

    public static MeetingOverviewResponse from(Meeting meeting, MinutesStatus minutes) {
        return new MeetingOverviewResponse(meeting.getId(),meeting.getTitle(), meeting.getLocation(), meeting.getStartAt(), meeting.getStatus(),minutes);
    }


}
