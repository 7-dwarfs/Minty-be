package sevendwarfs.minty.minty.meeting.service;

import java.util.HashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

/**
 * 회의 참여자 초대를 처리합니다.
 */
@Service
@RequiredArgsConstructor
public class MeetingInvitationService {

    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MemberRepository memberRepository;

    public List<MeetingParticipant> saveInvitees(Meeting meeting, Long hostId, List<Long> participantIds) {
        List<MeetingParticipant> inviteeParticipants = getInvitees(participantIds, hostId).stream()
            .map(invitee -> MeetingParticipant.builder()
                .meeting(meeting)
                .member(invitee)
                .role(ParticipantRole.ATTENDEE)
                .inviteStatus(InviteStatus.PENDING)
                .build())
            .toList();
        return meetingParticipantRepository.saveAll(inviteeParticipants);
    }

    private List<Member> getInvitees(List<Long> participantIds, Long hostId) {
        for (Long participantId : participantIds) {
            if (participantId == null || participantId <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "초대할 회원 ID가 올바르지 않습니다.");
            }
        }
        if (new HashSet<>(participantIds).size() != participantIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "초대할 회원 ID가 중복되었습니다.");
        }
        if (participantIds.contains(hostId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "호스트는 초대할 수 없습니다.");
        }

        List<Member> invitees = memberRepository.findAllById(participantIds);
        if (invitees.size() != participantIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "초대할 회원을 찾을 수 없습니다.");
        }
        boolean hasInactive = invitees.stream()
            .anyMatch(invitee -> invitee.getStatus() != MemberStatus.ACTIVE || invitee.getWithdrawnAt() != null);
        if (hasInactive) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "활성 회원만 초대할 수 있습니다.");
        }
        return invitees;
    }
}
