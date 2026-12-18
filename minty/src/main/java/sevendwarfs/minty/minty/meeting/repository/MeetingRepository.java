package sevendwarfs.minty.minty.meeting.repository;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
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

    // 주최자가 시작하지 않은 채 종료 시각이 지난 회의를 ENDED로 바꾼다.
    // 이미 시작한 회의(broadcastStartedAt 있음)는 endAbandonedMeetings가 따로 종료한다.
    @Modifying
    @Transactional
    @Query("""
            update Meeting m
            set m.status = sevendwarfs.minty.minty.meeting.entity.MeetingStatus.ENDED
            where m.status in (
                sevendwarfs.minty.minty.meeting.entity.MeetingStatus.SCHEDULED,
                sevendwarfs.minty.minty.meeting.entity.MeetingStatus.IN_PROGRESS)
              and m.broadcastStartedAt is null
              and m.endAt <= :now
            """)
    int endUnstartedMeetings(@Param("now") LocalDateTime now);

    // 주최자가 시작하고 끝내지 않은 회의를 ENDED로 바꾼다.
    // 종료 시각 1시간 뒤(graceDeadline 이전에 끝남)와 회의 날짜 자정(todayStart 이전에 끝남) 중
    // 먼저 오는 때에 바뀐다.
    @Modifying
    @Transactional
    @Query("""
            update Meeting m
            set m.status = sevendwarfs.minty.minty.meeting.entity.MeetingStatus.ENDED
            where m.status in (
                sevendwarfs.minty.minty.meeting.entity.MeetingStatus.SCHEDULED,
                sevendwarfs.minty.minty.meeting.entity.MeetingStatus.IN_PROGRESS)
              and m.broadcastStartedAt is not null
              and m.broadcastEndedAt is null
              and (m.endAt <= :graceDeadline or m.endAt < :todayStart)
            """)
    int endAbandonedMeetings(@Param("graceDeadline") LocalDateTime graceDeadline,
                             @Param("todayStart") LocalDateTime todayStart);

    // 시작 시각이 된 예정 회의를 IN_PROGRESS로 바꾼다.
    @Modifying
    @Transactional
    @Query("""
            update Meeting m
            set m.status = sevendwarfs.minty.minty.meeting.entity.MeetingStatus.IN_PROGRESS
            where m.status = sevendwarfs.minty.minty.meeting.entity.MeetingStatus.SCHEDULED
              and m.startAt <= :now
            """)
    int startScheduledMeetings(@Param("now") LocalDateTime now);
}
