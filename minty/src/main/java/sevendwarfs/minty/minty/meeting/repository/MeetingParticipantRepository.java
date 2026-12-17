package sevendwarfs.minty.minty.meeting.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의 참여자 데이터를 저장하고 조회합니다.
 */
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    // 회의 ID와 회원 ID로 그 회의의 참여자 행을 찾는다
    // 회의 참여자(meeting_participants) 행을 저장하고 조회합니다
    Optional<MeetingParticipant> findByMeetingIdAndMemberId(Long meetingId, Long memberId);

    // 회의의 참여자를 회원과 함께 한 번에 조회한다. 먼저 저장된 주최자가 앞에 온다.
    @Query("""
            select p
            from MeetingParticipant p
            join fetch p.member
            where p.meeting.id = :meetingId
            order by p.id
            """)
    List<MeetingParticipant> findAllWithMemberByMeetingId(@Param("meetingId") Long meetingId);

    // 회의의 참여자 중 초대 상태가 주어진 상태인 행의 수를 센다
    long countByMeetingIdAndInviteStatusIn(Long meetingId, List<InviteStatus> inviteStatuses);
}
