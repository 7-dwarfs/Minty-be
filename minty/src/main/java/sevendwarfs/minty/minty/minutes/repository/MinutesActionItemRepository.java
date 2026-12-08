package sevendwarfs.minty.minty.minutes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.minutes.entity.MinutesActionItem;

public interface MinutesActionItemRepository extends JpaRepository<MinutesActionItem, Long> {

    List<MinutesActionItem> findAllByMinutesIdOrderBySortOrderAscIdAsc(Long minutesId);
}

