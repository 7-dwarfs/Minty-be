package sevendwarfs.minty.minty.minutes.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.minutes.entity.MinutesComment;

public interface MinutesCommentRepository extends JpaRepository<MinutesComment, Long> {

    List<MinutesComment> findByMinutesIdAndParentIsNullAndDeletedAtIsNull(Long minutesId);

    @Query("select c.anchorId from MinutesComment c where c.minutes.id = :minutesId and c.parent is null")
    List<String> findAnchorIds(@Param("minutesId") Long minutesId);

    @Query("select c.anchorId from MinutesComment c where c.minutes.id = :minutesId"
            + " and c.parent is null and c.deletedAt is not null")
    List<String> findDeletedAnchorIds(@Param("minutesId") Long minutesId);

    List<MinutesComment> findByMinutesId(Long minutesId);

    boolean existsByMinutesIdAndAnchorId(Long minutesId, String anchorId);

    @Query("select c from MinutesComment c left join fetch c.parent where c.minutes.id = :minutesId"
            + " and c.createdAt > :after and c.createdAt <= :until")
    List<MinutesComment> findCreatedBetween(@Param("minutesId") Long minutesId, @Param("after") LocalDateTime after,
            @Param("until") LocalDateTime until);

    boolean existsByMinutesIdAndCreatedAtLessThanEqual(Long minutesId, LocalDateTime at);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MinutesComment> findByIdAndMinutesId(Long id, Long minutesId);

    List<MinutesComment> findByMinutesIdAndParentIsNullAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(Long minutesId);

    @Query("select c from MinutesComment c where c.parent.id in :parentIds order by c.createdAt, c.id")
    List<MinutesComment> findReplies(@Param("parentIds") Collection<Long> parentIds);

    // 엔티티를 바꾸기 전에 불러야 조회 중 자동 flush가 생기지 않는다.
    default List<MinutesComment> findLiveThreads(List<MinutesComment> roots) {
        if (roots.isEmpty()) {
            return List.of();
        }
        List<MinutesComment> threads = new ArrayList<>(roots);
        findReplies(roots.stream().map(MinutesComment::getId).toList()).stream()
                .filter(reply -> reply.getDeletedAt() == null).forEach(threads::add);
        return threads;
    }
}
