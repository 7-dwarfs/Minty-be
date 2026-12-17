package sevendwarfs.minty.minty.meeting.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.member.entity.Member;

/**
 * 회의 참여자 데이터를 저장하고 조회합니다.
 */
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    // 회의 ID와 회원 ID로 그 회의의 참여자 행을 찾는다
    // 회의 참여자(meeting_participants) 행을 저장하고 조회합니다
    Optional<MeetingParticipant> findByMeetingIdAndMemberId(Long meetingId, Long memberId);

    // 회의의 참여자를 회원과 함께 한 번에 조회한다. 먼저 저장된 주최자가 앞에 온다.
    @Query("""
            select p
            from MeetingParticipant p
            join fetch p.member
            where p.meeting.id = :meetingId
            order by p.id
            """)
    List<MeetingParticipant> findAllWithMemberByMeetingId(@Param("meetingId") Long meetingId);

    // 회의의 참여자 중 초대 상태가 주어진 상태인 행의 수를 센다
    long countByMeetingIdAndInviteStatusIn(Long meetingId, List<InviteStatus> inviteStatuses);

    // 캘린더용: 회원이 주최하거나 참석하는 회의 중 기간에 걸친 것을 시작 시각 순으로 찾는다.
    // 회의와 팝오버에 보여 줄 주최자·회의실을 함께 가져오고(join fetch), 제외할 상태(취소)의 회의는 뺀다.
    // 초대 상태가 주어진 상태(응답 대기·수락)인 참여자만 찾아, 거절하거나 초대가 취소된 회의는 뺀다.
    // 외부 회의는 회의실이 없어서 회의실은 left join으로 가져온다.
    @Query("""
        select p from MeetingParticipant p
        join fetch p.meeting m
        join fetch m.host
        left join fetch m.meetingRoom
        where p.member.id = :memberId
          and p.inviteStatus in :inviteStatuses
          and m.status <> :excludedStatus
          and m.startAt < :end
          and m.endAt > :start
        order by m.startAt
        """)
    List<MeetingParticipant> findCalendar(
        @Param("memberId") Long memberId,
        @Param("inviteStatuses") List<InviteStatus> inviteStatuses,
        @Param("excludedStatus") MeetingStatus excludedStatus,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );

    // 회원들 중 주어진 시간에 겹치는 회의가 있는 회원을 찾는다.
    // 두 회의는 (기존 시작 < 새 종료) 이고 (기존 종료 > 새 시작) 이면 겹친다.
    // 주최자도 참여자 행이 있어서 주최하는 회의와 초대받은 회의를 함께 확인한다.
    @Query("""
        select member from Member member
        where member.id in :memberIds
          and exists (
              select p.id from MeetingParticipant p
              where p.member = member
                and p.inviteStatus in :inviteStatuses
                and p.meeting.status not in :excludedStatuses
                and p.meeting.startAt < :endAt
                and p.meeting.endAt > :startAt
          )
        order by member.id
        """)
    List<Member> findMembersWithOverlappingMeeting(
        @Param("memberIds") Collection<Long> memberIds,
        @Param("inviteStatuses") List<InviteStatus> inviteStatuses,
        @Param("excludedStatuses") List<MeetingStatus> excludedStatuses,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt
    );
}
