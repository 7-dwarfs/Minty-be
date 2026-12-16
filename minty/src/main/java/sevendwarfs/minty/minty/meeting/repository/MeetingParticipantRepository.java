package sevendwarfs.minty.minty.meeting.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의 참여자 데이터를 저장하고 조회합니다.
 */
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    // 회의 ID와 회원 ID로 그 회의의 참여자 행을 찾는다
    // 회의 참여자(meeting_participants) 행을 저장하고 조회합니다
    Optional<MeetingParticipant> findByMeetingIdAndMemberId(Long meetingId, Long memberId);
}
