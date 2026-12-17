package sevendwarfs.minty.minty.recording.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;

/**
 * 녹음별 전사(STT) 결과와 변환 상태를 저장하고 조회합니다.
 */
public interface TranscriptRepository extends JpaRepository<Transcript, Long> {

    Optional<Transcript> findByRecordingId(Long recordingId);

    boolean existsByStatus(TranscriptStatus status);

    // 먼저 끝난 녹음부터 보내도록 id 순서로 하나만 꺼낸다.
    Optional<Transcript> findFirstByStatusOrderByIdAsc(TranscriptStatus status);

    List<Transcript> findAllByStatusOrderByIdAsc(TranscriptStatus status);

    @Query("""
        select t
        from Transcript t
        join t.recording r
        where r.meeting.id = :meetingId
          and t.status = :status
        order by t.id
        """)
    List<Transcript> findAllByMeetingIdAndStatus(
        @Param("meetingId") Long meetingId,
        @Param("status") TranscriptStatus status
    );
}
