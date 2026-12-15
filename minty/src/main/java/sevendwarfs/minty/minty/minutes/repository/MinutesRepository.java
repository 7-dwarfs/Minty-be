package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;

/**
 * 회의록과 생성 상태를 저장하고 조회합니다.
 * Spring Data JPA의 쿼리 메서드를 활용, JPA가 메서드 이름을 분석하여 쿼리를 자동으로 생성하도록 함.
 * 회의가 존재하더라고 회의록이 아직 생성되지 않았을 수 있다 : Optional<Minutes>
 */
@Repository
public interface MinutesRepository extends JpaRepository<Minutes, Long> {

    Optional<Minutes> findByMeetingId(Long meetingId);

    boolean existsByMeetingId(Long meetingId);
}
