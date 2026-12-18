package sevendwarfs.minty.minty.broadcast.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;

public interface BroadcastMeetingAccessRepository    extends JpaRepository<Meeting, Long> {

    @Query("""
        select m
        from Meeting m
        join fetch m.host
        where m.id = :meetingId
        """)
    Optional<Meeting> findMeetingWithHost(
        @Param("meetingId") Long meetingId
    );

    @Query("""
        select p
        from MeetingParticipant p
        join fetch p.member
        where p.meeting.id = :meetingId
          and p.member.id = :memberId
        """)
    Optional<MeetingParticipant> findParticipant(
        @Param("meetingId") Long meetingId,
        @Param("memberId") Long memberId
    );

    @Query("""
        select count(p)
        from MeetingParticipant p
        where p.meeting.id = :meetingId
          and p.inviteStatus = :inviteStatus
        """)
    long countParticipantsByInviteStatus(
        @Param("meetingId") Long meetingId,
        @Param("inviteStatus") InviteStatus inviteStatus
    );

    // 주최자가 처음 입장한 시각만 기록한다. 이미 기록됐으면 바꾸지 않아
    // 재입장해도 처음 값이 유지되고, 동시 입장해도 한 번만 기록된다.
    @Modifying
    @Transactional
    @Query("""
        update Meeting m
        set m.broadcastStartedAt = :broadcastStartedAt
        where m.id = :meetingId
          and m.broadcastStartedAt is null
        """)
    int recordBroadcastStartedAtIfAbsent(
        @Param("meetingId") Long meetingId,
        @Param("broadcastStartedAt") LocalDateTime broadcastStartedAt
    );

    // 회의가 종료된 시간을 등록한다
    // 회의가 이미 종료되면 다시 기록하지 않는다
    @Modifying
    @Transactional
    @Query("""
        update Meeting m
        set m.broadcastEndedAt = :broadcastEndedAt,
            m.status = :status
        where m.id = :meetingId
          and m.broadcastStartedAt is not null
          and m.broadcastEndedAt is null
        """)
    int recordBroadcastEndedAtIfAbsent(
        @Param("meetingId") Long meetingId,
        @Param("broadcastEndedAt") LocalDateTime broadcastEndedAt,
        @Param("status") MeetingStatus status
    );

    // 매일 자정 종료가 안 된 회의 일괄 종료 (회의실에 호스트만 있을 경우)
    @Query("""
    select m
    from Meeting m
    join fetch m.host
    where m.broadcastStartedAt is not null
      and m.broadcastEndedAt is null
      and m.status = sevendwarfs.minty.minty.meeting.entity.MeetingStatus.IN_PROGRESS
    """)
    List<Meeting> findOngoingBroadcastMeetings();
}
