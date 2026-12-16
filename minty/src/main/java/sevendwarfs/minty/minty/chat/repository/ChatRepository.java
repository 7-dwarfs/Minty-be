package sevendwarfs.minty.minty.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.chat.entity.ChatMessage;

import java.util.List;

/**
 * 채팅 메시지를 저장하고 이력을 조회합니다.
 */
@Repository
public interface ChatRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByMeetingIdOrderByCreatedAtAsc(Long meetingId);

}
