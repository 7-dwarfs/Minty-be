package sevendwarfs.minty.minty.overview.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 탭과 정렬에 따라 JPQL이 달라지는 회의 목록 조회입니다. 구현은 OverviewMeetingQueryRepositoryImpl입니다.
 */
public interface OverviewMeetingQueryRepository {

    Page<OverviewMeetingRow> findAllOverviewRows(OverviewMeetingCondition condition, Pageable pageable);
}
