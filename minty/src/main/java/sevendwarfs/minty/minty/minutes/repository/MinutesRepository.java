package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;

/**
 * 회의록과 생성 상태를 저장하고 조회합니다.
 */
@Repository
public interface MinutesRepository extends JpaRepository<Minutes, Long> {

    Optional<Minutes> findByMeetingId(Long meetingId);

    boolean existsByMeetingId(Long meetingId);
}
