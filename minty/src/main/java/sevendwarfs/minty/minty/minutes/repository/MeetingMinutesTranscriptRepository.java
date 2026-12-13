package sevendwarfs.minty.minty.minutes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.recording.entity.Transcript;

/**
 * 회의 기록 조회용으로 회의의 전사 결과를 녹음 순서로 읽습니다.
 */
public interface MeetingMinutesTranscriptRepository extends JpaRepository<Transcript, Long> {

    @Query("""
            select t from Transcript t
            join fetch t.recording r
            where r.meeting.id = :meetingId
            order by r.id
            """)
    List<Transcript> findAllWithRecordingByMeetingId(@Param("meetingId") Long meetingId);
}
