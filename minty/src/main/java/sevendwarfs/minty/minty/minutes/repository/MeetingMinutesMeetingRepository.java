package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의 기록 조회용으로 회의를 읽습니다. 회의 엔티티는 읽기만 합니다.
 */
public interface MeetingMinutesMeetingRepository extends JpaRepository<Meeting, Long> {

    @Query("""
            select m from Meeting m
            left join fetch m.meetingRoom
            where m.id = :meetingId
            """)
    Optional<Meeting> findWithRoomById(@Param("meetingId") Long meetingId);
}
