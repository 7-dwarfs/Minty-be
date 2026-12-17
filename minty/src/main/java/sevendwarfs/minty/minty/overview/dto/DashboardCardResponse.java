package sevendwarfs.minty.minty.overview.dto;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

/**
 * 홈 화면의 회의 카드 하나입니다.
 * 회의록이 아직 없는 회의는 minutesStatus부터 lastEditorName까지 모두 null입니다.
 */
@Getter
@AllArgsConstructor
public class DashboardCardResponse {

    private final Long meetingId;
    private final String title;
    private final MeetingStatus meetingStatus;
    private final LocalDateTime startAt;
    private final LocalDateTime endAt;
    // 사내 회의는 회의실 이름, 외부 회의는 장소
    private final String place;
    private final List<String> participants;
    private final MinutesStatus minutesStatus;
    private final String oneLineSummary;
    private final LocalDateTime publishedAt;
    private final String lastEditorName;

    // 참여자 이름은 회의 엔티티에서 바로 알 수 없어 Service가 모아서 넘긴다.
    public static DashboardCardResponse from(Meeting meeting, List<String> participants, Minutes minutes) {
        String place = meeting.getMeetingRoom() == null
            ? meeting.getLocation()
            : meeting.getMeetingRoom().getName();

        if (minutes == null) {
            return new DashboardCardResponse(
                meeting.getId(), meeting.getTitle(), meeting.getStatus(),
                meeting.getStartAt(), meeting.getEndAt(), place,
                participants, null, null, null, null);
        }

        String lastEditorName = minutes.getLastEditor() == null
            ? null
            : minutes.getLastEditor().getMember().getName();

        return new DashboardCardResponse(
            meeting.getId(), meeting.getTitle(), meeting.getStatus(),
            meeting.getStartAt(), meeting.getEndAt(), place,
            participants,
            minutes.getStatus(), minutes.getOneLineSummary(), minutes.getPublishedAt(), lastEditorName);
    }
}
