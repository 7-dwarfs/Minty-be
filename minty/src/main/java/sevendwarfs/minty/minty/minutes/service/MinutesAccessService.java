package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordQueryRepository;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.MeetingRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.ParticipantRow;

/**
 * 회의 참여자인지 확인합니다. 호스트이거나 초대를 수락한 탈퇴하지 않은 회원만 열람할 수 있습니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesAccessService {

    static final String HOST = "HOST";
    static final String ACCEPTED = "ACCEPTED";
    static final String WITHDRAWN = "WITHDRAWN";

    private final MeetingRecordQueryRepository meetingRecordQueryRepository;

    public AccessibleMeeting findAccessibleMeeting(Long meetingId, Long loginMemberId) {
        MeetingRow meeting = meetingRecordQueryRepository.findMeeting(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_NOT_FOUND));
        List<ParticipantRow> participants = meetingRecordQueryRepository.findParticipants(meetingId);
        ParticipantRow participant = participants.stream()
                .filter(p -> p.memberId().equals(loginMemberId))
                .findFirst()
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));
        if (!canRead(participant) || WITHDRAWN.equals(participant.memberStatus())) {
            throw new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED);
        }
        return new AccessibleMeeting(meeting, List.copyOf(participants), participant);
    }

    static boolean canRead(ParticipantRow participant) {
        return HOST.equals(participant.role()) || ACCEPTED.equals(participant.inviteStatus());
    }

    // 조회 API가 권한 확인 때 읽은 목록을 재사용해 쿼리 수를 유지한다.
    public record AccessibleMeeting(MeetingRow meeting, List<ParticipantRow> participants,
            ParticipantRow loginParticipant) {
    }
}
