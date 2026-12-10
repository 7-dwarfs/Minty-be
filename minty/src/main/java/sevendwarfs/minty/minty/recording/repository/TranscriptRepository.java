package sevendwarfs.minty.minty.recording.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.recording.entity.Transcript;

public interface TranscriptRepository extends JpaRepository<Transcript, Long> {

    @Query("""
            select t from Transcript t
            join fetch t.recording r
            where r.meeting.id = :meetingId
            order by r.id
            """)
    List<Transcript> findRecordTranscripts(@Param("meetingId") Long meetingId);
}

