package sevendwarfs.minty.minty.recording.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 녹음을 시작할 수 있는지 확인하려고 회의와 주최자를 함께 조회합니다.
 */
public interface RecordingMeetingAccessRepository extends JpaRepository<Meeting, Long> {

    @Query("""
        select m
        from Meeting m
        join fetch m.host
        where m.id = :meetingId
        """)
    Optional<Meeting> findMeetingWithHost(@Param("meetingId") Long meetingId);
}
