package sevendwarfs.minty.minty.meeting.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의, 회의실과 참석자 데이터를 저장하고 조회합니다.
 */
@Repository
public interface MeetingRepository extends JpaRepository<Meeting, Long> {
}
