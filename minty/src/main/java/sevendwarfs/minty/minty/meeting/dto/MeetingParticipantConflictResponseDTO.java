package sevendwarfs.minty.minty.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Member;

/**
 * 고른 시간에 다른 회의가 있는 회원입니다.
 * 다른 사람의 일정이 드러나지 않도록 어떤 회의인지는 담지 않습니다.
 */
@Getter
@AllArgsConstructor
public class MeetingParticipantConflictResponseDTO {

    private final Long memberId;
    private final String name;

    public static MeetingParticipantConflictResponseDTO from(Member member) {
        return new MeetingParticipantConflictResponseDTO(member.getId(), member.getName());
    }
}
