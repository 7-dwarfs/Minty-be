package sevendwarfs.minty.minty.minutes.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;

/**
 * 회의록과 생성 상태를 저장하고 조회합니다.
 */
@Repository
public interface MinutesRepository extends JpaRepository<Minutes, Long> {

    Optional<Minutes> findByMeetingId(Long meetingId);

    boolean existsByMeetingId(Long meetingId);

    // 편집 위치 확인은 본문을 읽지 않고 상태만 조회한다.
    @Query("""
            select new sevendwarfs.minty.minty.minutes.repository.MinutesStateView(m.status, m.publishedAt)
            from Minutes m where m.meeting.id = :meetingId
            """)
    Optional<MinutesStateView> findStateByMeetingId(@Param("meetingId") Long meetingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Minutes m where m.meeting.id = :meetingId")
    Optional<Minutes> findLockedByMeetingId(@Param("meetingId") Long meetingId);

    // 버전과 수정 시각을 그대로 둔다. 다른 참여자의 다음 저장이 409가 되지 않게 한다.
    @Modifying
    @Query("update Minutes m set m.pendingHistorySince = null where m.id = :minutesId")
    int clearPendingHistory(@Param("minutesId") Long minutesId);
}
