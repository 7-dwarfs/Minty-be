package sevendwarfs.minty.minty.minutes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.minutes.entity.MinutesDecision;

public interface MinutesDecisionRepository extends JpaRepository<MinutesDecision, Long> {

    List<MinutesDecision> findAllByMinutesIdOrderBySortOrderAscIdAsc(Long minutesId);
}

