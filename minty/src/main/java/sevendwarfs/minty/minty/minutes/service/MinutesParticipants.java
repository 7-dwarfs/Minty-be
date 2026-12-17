package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditorDTO;

final class MinutesParticipants {

    private MinutesParticipants() {
    }

    static EditorDTO editor(List<MeetingParticipant> participants, Long id) {
        if (id == null) {
            return null;
        }
        return participants.stream().filter(p -> p.getId().equals(id)).findFirst()
                .map(MinutesParticipants::editor).orElse(null);
    }

    static EditorDTO editor(MeetingParticipant participant) {
        if (participant == null) {
            return null;
        }
        Member member = participant.getMember();
        String name = member.getStatus() == MemberStatus.WITHDRAWN ? "탈퇴한 회원"
                : member.getName() != null && !member.getName().isBlank() ? member.getName()
                : member.getNickname() != null && !member.getNickname().isBlank() ? member.getNickname() : "이름 없음";
        return new EditorDTO(participant.getId(), name);
    }
}
