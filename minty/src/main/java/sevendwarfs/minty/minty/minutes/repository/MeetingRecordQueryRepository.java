package sevendwarfs.minty.minty.minutes.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.MeetingRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.ParticipantRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.SegmentRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.TranscriptRow;

/**
 * 회의·참여자·회원·회의 내용 테이블을 읽기 전용으로 조회합니다.
 */
@Repository
@RequiredArgsConstructor
public class MeetingRecordQueryRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public Optional<MeetingRow> findMeeting(Long meetingId) {
        List<MeetingRow> rows = jdbcTemplate.query("""
                select m.id, m.title, m.status, m.start_at, m.end_at, r.name as room_name, m.location, m.agenda
                from meetings m
                left join meeting_rooms r on r.id = m.meeting_room_id
                where m.id = :meetingId
                """, Map.of("meetingId", meetingId), (rs, rowNum) -> new MeetingRow(
                rs.getLong("id"), rs.getString("title"), rs.getString("status"),
                time(rs, "start_at"), time(rs, "end_at"), rs.getString("room_name"),
                rs.getString("location"), rs.getString("agenda")));
        return rows.stream().findFirst();
    }

    public List<ParticipantRow> findParticipants(Long meetingId) {
        return jdbcTemplate.query("""
                select p.id, p.member_id, p.role, p.invite_status, p.joined_at,
                       mb.name, mb.nickname, mb.status as member_status
                from meeting_participants p
                join members mb on mb.id = p.member_id
                where p.meeting_id = :meetingId
                order by p.id
                """, Map.of("meetingId", meetingId), (rs, rowNum) -> new ParticipantRow(
                rs.getLong("id"), rs.getLong("member_id"), rs.getString("role"),
                rs.getString("invite_status"), time(rs, "joined_at"), rs.getString("name"),
                rs.getString("nickname"), rs.getString("member_status")));
    }

    public List<TranscriptRow> findTranscripts(Long meetingId) {
        return jdbcTemplate.query("""
                select t.id, t.recording_id, t.status
                from transcripts t
                join recordings r on r.id = t.recording_id
                where r.meeting_id = :meetingId
                order by r.id
                """, Map.of("meetingId", meetingId), (rs, rowNum) -> new TranscriptRow(
                rs.getLong("id"), rs.getLong("recording_id"), rs.getString("status")));
    }

    public List<SegmentRow> findSegments(List<Long> transcriptIds) {
        return jdbcTemplate.query("""
                select s.id, t.recording_id, s.start_ms, s.end_ms, s.content
                from transcript_segments s
                join transcripts t on t.id = s.transcript_id
                where s.transcript_id in (:transcriptIds)
                order by t.recording_id, s.start_ms, s.id
                """, Map.of("transcriptIds", transcriptIds), (rs, rowNum) -> new SegmentRow(
                rs.getLong("id"), rs.getLong("recording_id"), rs.getInt("start_ms"),
                rs.getInt("end_ms"), rs.getString("content")));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
