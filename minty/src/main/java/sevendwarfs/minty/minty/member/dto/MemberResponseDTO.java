package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Member;

@Getter
@AllArgsConstructor
public class MemberResponseDTO {

    private final Long id;
    private final String name;
    private final boolean profileCompleted;

    public static MemberResponseDTO from(Member member) {
        return new MemberResponseDTO(member.getId(), member.getName(), member.isProfileCompleted());
    }
}
