package sevendwarfs.minty.minty.recording.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.recording.entity.Recording;

/**
 * 녹음 메타데이터와 전사 결과를 저장하고 조회합니다.
 */
@Repository
public interface RecordingRepository extends JpaRepository<Recording, Long> {

    // 이미 끝난 녹음의 종료 시각은 바꾸지 않는다. 정상 종료와 끊김 처리가 겹쳐도 처음 값이 남는다.
    @Modifying(clearAutomatically = true)
    @Query("""
        update Recording r
        set r.endedAt = :endedAt, r.updatedAt = :endedAt
        where r.id = :recordingId
          and r.endedAt is null
        """)
    int markEndedIfOpen(
        @Param("recordingId") Long recordingId,
        @Param("endedAt") LocalDateTime endedAt
    );

    // 서버가 꺼지는 동안 받고 있던 녹음은 다시 이어 받을 수 없으므로, 켜질 때 한 번에 끝난 녹음으로 표시한다.
    @Modifying(clearAutomatically = true)
    @Query("""
        update Recording r
        set r.endedAt = :endedAt, r.updatedAt = :endedAt
        where r.endedAt is null
        """)
    int markAllOpenEnded(@Param("endedAt") LocalDateTime endedAt);

    // 끝났지만 아직 전사를 만들지 않은 녹음. 녹음은 끝나면 다시 이어 받지 않으므로 회의 종료를 기다리지 않는다.
    @Query("""
        select r
        from Recording r
        where r.endedAt is not null
          and not exists (
            select t.id
            from Transcript t
            where t.recording = r
          )
        order by r.id
        """)
    List<Recording> findAllEndedWithoutTranscript();
}
