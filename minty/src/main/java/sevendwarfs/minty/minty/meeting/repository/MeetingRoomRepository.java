package sevendwarfs.minty.minty.meeting.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;

/**
 * 사내 회의실 데이터를 조회합니다.
 */
public interface MeetingRoomRepository extends JpaRepository<MeetingRoom, Long> {
}
