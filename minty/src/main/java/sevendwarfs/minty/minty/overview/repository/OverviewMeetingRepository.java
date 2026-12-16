package sevendwarfs.minty.minty.overview.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의 목록 조회용으로 회의를 읽습니다. 회의 엔티티는 읽기만 합니다.
 */
public interface OverviewMeetingRepository extends JpaRepository<Meeting, Long>, OverviewMeetingQueryRepository {
}
