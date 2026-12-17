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
 * - 공통 권한 검사 로직: 관심사 분리와 코드 재사용을 위함.
 *   - 회의 존재 여부
 *   - 참여자 여부
 *   - 초대 수락 여부
 *   - 탈퇴 여부
 */

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesAccessService {

    private final MeetingMinutesMeetingRepository meetingRepository;
    private final MeetingMinutesParticipantRepository participantRepository;

    public MeetingParticipant getAccessibleParticipant(Long meetingId, Long loginMemberId) {
        return findAccessibleMeeting(meetingId, loginMemberId).loginParticipant();
    }

    public AccessibleMeeting findAccessibleMeeting(Long meetingId, Long loginMemberId) {
        Meeting meeting = meetingRepository.findWithRoomById(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_NOT_FOUND));
        //참여자와 회원을 함께 조회. 다음 코드를 실행할 때 회원 조회를 위한 추가 SQL이 발생하지 않도록
        List<MeetingParticipant> participants = participantRepository.findAllWithMemberByMeetingId(meetingId);
        MeetingParticipant participant = participants.stream()
                .filter(p -> p.getMember().getId().equals(loginMemberId))
                .findFirst()
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));
        if (!canRead(participant) || isWithdrawn(participant)) {
            throw new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED);
        }
        // 참석자의 목록을 수정할 수 없는 형태로 복사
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
    // Java Record 문법 활용 : 여러 데이터를 묶어서 전달하기 편하도록 Java에서 제공하는 문법.
    // Record를 사용하여 기본 메서드를 Java가 생성.
    // AccesibleMeeting은 백엔드 내부의 Service들이 데이터를 주고받는 용도로 사용.
    public record AccessibleMeeting(Meeting meeting, List<MeetingParticipant> participants,
            MeetingParticipant loginParticipant) {
    }
}
