package sevendwarfs.minty.minty.minutes.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;

public interface MinutesRevisionRepository extends JpaRepository<MinutesRevision, Long> {

    @Query(
            "select coalesce(max(r.revisionNo), 0) from MinutesRevision r where r.minutes.id = :minutesId")
    int findLatestRevisionNo(@Param("minutesId") Long minutesId);

    Optional<MinutesRevision> findByMinutesIdAndRevisionNo(Long minutesId, Integer revisionNo);

    @Query("select new sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository$RevisionMeta("
            + "r.revisionNo, r.changeType, r.editor.id, r.createdAt) from MinutesRevision r"
            + " where r.minutes.id = :minutesId order by r.revisionNo")
    List<RevisionMeta> findMetas(@Param("minutesId") Long minutesId);

    List<MinutesRevision> findByMinutesIdAndRevisionNoIn(Long minutesId, Collection<Integer> revisionNos);

    record RevisionMeta(Integer revisionNo, RevisionChangeType changeType, Long editorId, LocalDateTime createdAt) {
    }
}
