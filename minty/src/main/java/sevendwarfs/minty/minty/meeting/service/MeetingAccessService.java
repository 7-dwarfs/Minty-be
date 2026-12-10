package sevendwarfs.minty.minty.meeting.service;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.common.exception.BusinessException;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingAccessService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;

    public MeetingParticipant getAccessibleParticipant(Long meetingId, Long loginMemberId) {
        return findAccessibleMeeting(meetingId, loginMemberId).getLoginParticipant();
    }

    public AccessibleMeeting findAccessibleMeeting(Long meetingId, Long loginMemberId) {
        Meeting meeting = meetingRepository.findRecordMeetingById(meetingId)
                .orElseThrow(() -> new BusinessException(MeetingErrorCode.MEETING_NOT_FOUND));
        List<MeetingParticipant> participants = meetingParticipantRepository.findRecordParticipants(meetingId);
        MeetingParticipant participant = participants.stream()
                .filter(p -> p.getMember().getId().equals(loginMemberId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(MeetingErrorCode.MEETING_ACCESS_DENIED));
        if (participant.getRole() != ParticipantRole.HOST
                && participant.getInviteStatus() != InviteStatus.ACCEPTED) {
            throw new BusinessException(MeetingErrorCode.MEETING_ACCESS_DENIED);
        }
        if (participant.getMember().getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(MeetingErrorCode.MEETING_ACCESS_DENIED);
        }
        return new AccessibleMeeting(meeting, List.copyOf(participants), participant);
    }

    // 조회 API가 권한 확인 때 읽은 목록을 재사용해 쿼리 수를 유지한다.
    @Getter
    @AllArgsConstructor
    public static class AccessibleMeeting {

        private final Meeting meeting;
        private final List<MeetingParticipant> participants;
        private final MeetingParticipant loginParticipant;
    }
}

