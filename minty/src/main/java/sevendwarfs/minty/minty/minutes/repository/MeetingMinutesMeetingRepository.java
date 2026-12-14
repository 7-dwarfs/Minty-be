package sevendwarfs.minty.minty.minutes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의 기록 조회용으로 회의를 읽습니다. 회의 엔티티는 읽기만 합니다.
 * 회의록 열람 화면에서 회의 정보와 회의실 정보가 함께 필요. 외부장소에서 진행한 회의도 조화할 수 있도록 LEFT JOIN 사용
 * 지연 로딩에 따른 추가 쿼리를 방지하기 위해 FETCH JOIN 적용
 */
public interface MeetingMinutesMeetingRepository extends JpaRepository<Meeting, Long> {

    @Query("""
            select m from Meeting m
            left join fetch m.meetingRoom
            where m.id = :meetingId
            """)
    Optional<Meeting> findWithRoomById(@Param("meetingId") Long meetingId);
}
