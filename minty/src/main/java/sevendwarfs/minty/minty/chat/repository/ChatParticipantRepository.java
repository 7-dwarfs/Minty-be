package sevendwarfs.minty.minty.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.chat.entity.ChatMessage;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

import java.util.List;
import java.util.Optional;

public interface ChatParticipantRepository extends JpaRepository<MeetingParticipant, Long> {
    Optional<MeetingParticipant> findByMeetingIdAndMemberId(Long meetingId, Long memberId);


}
