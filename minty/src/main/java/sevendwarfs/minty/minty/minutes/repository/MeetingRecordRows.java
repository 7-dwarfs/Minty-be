package sevendwarfs.minty.minty.minutes.repository;

import java.time.LocalDateTime;

/**
 * 회의록 기능이 읽는 다른 도메인 테이블의 행입니다. 엔티티 대신 필요한 열만 읽습니다.
 */
public final class MeetingRecordRows {

    private MeetingRecordRows() {
    }

    public record MeetingRow(Long id, String title, String status, LocalDateTime startAt, LocalDateTime endAt,
            String roomName, String location, String agenda) {
    }

    public record ParticipantRow(Long id, Long memberId, String role, String inviteStatus, LocalDateTime joinedAt,
            String memberName, String memberNickname, String memberStatus) {
    }

    public record TranscriptRow(Long id, Long recordingId, String status) {
    }

    public record SegmentRow(Long id, Long recordingId, Integer startMs, Integer endMs, String content) {
    }
}
