package sevendwarfs.minty.minty.minutes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의 기록 조회용으로 참여자와 회원을 함께 읽습니다. 참여자 엔티티는 읽기만 합니다.
 */
public interface MeetingMinutesParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    //fech join을 통해 연관된 데이터를 1회만 가져온다.
    @Query("""
            select p from MeetingParticipant p
            join fetch p.member
            where p.meeting.id = :meetingId
            order by p.id
            """)
    List<MeetingParticipant> findAllWithMemberByMeetingId(@Param("meetingId") Long meetingId);
}
