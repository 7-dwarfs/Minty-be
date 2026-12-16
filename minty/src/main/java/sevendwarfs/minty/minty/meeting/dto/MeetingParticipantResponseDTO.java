package sevendwarfs.minty.minty.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;

/**
 * 회의 상세에서 참여자 한 명의 정보를 돌려줄 때 쓰는 값입니다.
 */
@Getter
@AllArgsConstructor
public class MeetingParticipantResponseDTO {

    private final Long memberId;
    private final String name;
    private final ParticipantRole role;
    private final InviteStatus inviteStatus;

    // 참여자의 회원을 읽으므로 트랜잭션 안에서 부른다
    public static MeetingParticipantResponseDTO from(MeetingParticipant participant) {
        return new MeetingParticipantResponseDTO(
            participant.getMember().getId(),
            participant.getMember().getName(),
            participant.getRole(),
            participant.getInviteStatus()
        );
    }
}
