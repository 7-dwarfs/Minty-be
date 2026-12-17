package sevendwarfs.minty.minty.meeting.repository;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의, 회의실과 참석자 데이터를 저장하고 조회합니다.
 */
@Repository
public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    // 같은 회의실에 시간이 겹치는 회의가 있는지 확인한다.
    // 두 회의는 (기존 시작 < 새 종료) 이고 (기존 종료 > 새 시작) 이면 겹친다.
    // 취소된 회의는 빼고, 수정할 때는 자기 자신(excludeMeetingId)도 뺀다.
    @Query("""
            select count(m) > 0
            from Meeting m
            where m.meetingRoom.id = :meetingRoomId
              and m.status <> sevendwarfs.minty.minty.meeting.entity.MeetingStatus.CANCELED
              and m.startAt < :endAt
              and m.endAt > :startAt
              and (:excludeMeetingId is null or m.id <> :excludeMeetingId)
            """)
    boolean existsOverlappingMeeting(@Param("meetingRoomId") Long meetingRoomId,
                                     @Param("startAt") LocalDateTime startAt,
                                     @Param("endAt") LocalDateTime endAt,
                                     @Param("excludeMeetingId") Long excludeMeetingId);
}
