package sevendwarfs.minty.minty.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;

/**
 * 회의실 데이터를 저장하고 조회합니다.
 */
public interface MeetingRoomRepository extends JpaRepository<MeetingRoom, Long> {

    // 소속의 회의실 목록을 이름순으로 조회한다
    List<MeetingRoom> findByOrganizationIdOrderByNameAsc(Long organizationId);

    // 소속 회의실 중 주어진 시간에 겹치는 회의가 있는 회의실 ID를 한 번에 조회한다.
    // 예약할 때의 회의실 겹침 검사(MeetingRepository.existsOverlappingMeeting)와 같게 취소된 회의만 뺀다.
    @Query("""
            select distinct m.meetingRoom.id
            from Meeting m
            where m.meetingRoom.organization.id = :organizationId
              and m.status <> sevendwarfs.minty.minty.meeting.entity.MeetingStatus.CANCELED
              and m.startAt < :endAt
              and m.endAt > :startAt
            """)
    Set<Long> findBookedRoomIds(@Param("organizationId") Long organizationId,
                                @Param("startAt") LocalDateTime startAt,
                                @Param("endAt") LocalDateTime endAt);
}
