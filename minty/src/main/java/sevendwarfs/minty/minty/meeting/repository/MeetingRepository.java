package sevendwarfs.minty.minty.meeting.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의 데이터를 저장하고 조회합니다.
 */
public interface MeetingRepository extends JpaRepository<Meeting, Long> {
}
