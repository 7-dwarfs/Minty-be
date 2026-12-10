package sevendwarfs.minty.minty.meeting.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의, 회의실과 참석자 데이터를 저장하고 조회합니다.
 */
public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    @Query("""
            select m from Meeting m
            join fetch m.host
            left join fetch m.meetingRoom
            where m.id = :meetingId
            """)
    Optional<Meeting> findRecordMeetingById(@Param("meetingId") Long meetingId);
}

