package sevendwarfs.minty.minty.minutes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.recording.entity.TranscriptSegment;

/**
 * 회의 기록 조회용으로 전사 구간을 녹음 순서와 시작 시각 순서로 읽습니다.
 */
public interface MeetingMinutesSegmentRepository extends JpaRepository<TranscriptSegment, Long> {

    @Query("""
            select s from TranscriptSegment s
            join fetch s.transcript t
            join fetch t.recording r
            where t.id in :transcriptIds
            order by r.id, s.startMs, s.id
            """)
    List<TranscriptSegment> findAllByTranscriptIds(@Param("transcriptIds") List<Long> transcriptIds);
}
