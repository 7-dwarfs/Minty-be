package sevendwarfs.minty.minty.minutes.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;

public interface MinutesRevisionRepository extends JpaRepository<MinutesRevision, Long> {
}
