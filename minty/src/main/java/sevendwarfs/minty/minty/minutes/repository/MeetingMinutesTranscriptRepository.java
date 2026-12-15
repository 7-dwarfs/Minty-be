package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.recording.entity.Transcript;

/**
 * 회의 기록 조회용으로 회의의 전사 결과 한 건을 읽습니다.
 */
public interface MeetingMinutesTranscriptRepository extends JpaRepository<Transcript, Long> {

    @Query("""
            select t from Transcript t
            join t.recording r
            where r.meeting.id = :meetingId
            """)
    Optional<Transcript> findByMeetingId(@Param("meetingId") Long meetingId);
}
