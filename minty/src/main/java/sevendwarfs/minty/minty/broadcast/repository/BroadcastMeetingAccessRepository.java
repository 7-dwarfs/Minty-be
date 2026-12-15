package sevendwarfs.minty.minty.broadcast.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

import java.util.Optional;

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
}
