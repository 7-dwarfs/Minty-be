package sevendwarfs.minty.minty.meeting.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의 참여자 데이터를 저장하고 조회합니다.
 */
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {
}
