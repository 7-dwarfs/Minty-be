package sevendwarfs.minty.minty.minutes.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.minutes.entity.Minutes;

/**
 * 회의 목록 조립용으로 여러 회의의 회의록 상태와 배포 시각만 읽습니다.
 * 목록의 행마다 회의록을 따로 읽으면 행 수만큼 SQL이 늘어나므로 IN 조건 한 번으로 읽습니다.
 * 문서 본문·한 줄 요약·수정자 같은 다른 컬럼은 목록에 필요 없어 고르지 않습니다.
 * 회의 상세 조회가 쓰는 MinutesRepository와 분리해 두어 회의록 생성 기능의 변경과 겹치지 않게 합니다.
 */
public interface MinutesOverviewRepository extends JpaRepository<Minutes, Long> {

    @Query("""
            select new sevendwarfs.minty.minty.minutes.repository.MinutesOverviewRow(
                m.meeting.id, m.status, m.publishedAt)
            from Minutes m
            where m.meeting.id in :meetingIds
            """)
    List<MinutesOverviewRow> findAllOverviewByMeetingIds(@Param("meetingIds") Collection<Long> meetingIds);
}
