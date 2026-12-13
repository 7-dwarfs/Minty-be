package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesMeetingRepository;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesParticipantRepository;

/**
 * 회의 참여자인지 확인합니다. 호스트이거나 초대를 수락한 탈퇴하지 않은 회원만 열람할 수 있습니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesAccessService {

    private final MeetingMinutesMeetingRepository meetingRepository;
    private final MeetingMinutesParticipantRepository participantRepository;

    public AccessibleMeeting findAccessibleMeeting(Long meetingId, Long loginMemberId) {
        Meeting meeting = meetingRepository.findWithRoomById(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_NOT_FOUND));
        List<MeetingParticipant> participants = participantRepository.findAllWithMemberByMeetingId(meetingId);
        MeetingParticipant participant = participants.stream()
                .filter(p -> p.getMember().getId().equals(loginMemberId))
                .findFirst()
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));
        if (!canRead(participant) || isWithdrawn(participant)) {
            throw new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED);
        }
        return new AccessibleMeeting(meeting, List.copyOf(participants), participant);
    }

    static boolean canRead(MeetingParticipant participant) {
        return participant.getRole() == ParticipantRole.HOST
                || participant.getInviteStatus() == InviteStatus.ACCEPTED;
    }

    static boolean isWithdrawn(MeetingParticipant participant) {
        return participant.getMember().getStatus() == MemberStatus.WITHDRAWN;
    }

    // 조회 API가 권한 확인 때 읽은 목록을 재사용해 쿼리 수를 유지한다.
    public record AccessibleMeeting(Meeting meeting, List<MeetingParticipant> participants,
            MeetingParticipant loginParticipant) {
    }
}
