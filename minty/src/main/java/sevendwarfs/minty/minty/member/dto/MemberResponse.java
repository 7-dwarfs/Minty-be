package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Member;

@Getter
@AllArgsConstructor
public class MemberResponse {

    private final Long id;
    private final String name;
    private final boolean profileCompleted;

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getName(), member.isProfileCompleted());
    }
}
