package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;

/**
 * 회의록과 생성 상태를 저장하고 조회합니다.
 */
public interface MinutesRepository extends JpaRepository<Minutes, Long> {

    Optional<Minutes> findByMeetingId(Long meetingId);
}

