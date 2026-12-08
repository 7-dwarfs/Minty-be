package sevendwarfs.minty.minty.transcript.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.transcript.entity.TranscriptSegment;

public interface TranscriptSegmentRepository extends JpaRepository<TranscriptSegment, Long> {

    @Query("""
            select s from TranscriptSegment s
            where s.transcript.id in :transcriptIds
            order by s.transcript.recording.id, s.startMs, s.id
            """)
    List<TranscriptSegment> findRecordSegments(@Param("transcriptIds") List<Long> transcriptIds);
}

