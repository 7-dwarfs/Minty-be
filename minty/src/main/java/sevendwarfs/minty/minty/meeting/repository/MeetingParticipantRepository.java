package sevendwarfs.minty.minty.meeting.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    @Query("""
            select p from MeetingParticipant p
            join fetch p.member
            where p.meeting.id = :meetingId
            order by p.id
            """)
    List<MeetingParticipant> findRecordParticipants(@Param("meetingId") Long meetingId);
}

