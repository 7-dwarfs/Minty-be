package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Member;

@Getter
@AllArgsConstructor
public class ProfileCreateResponse {

    private final Long memberId;
    private final String phone;
    private final Long organizationId;
    private final Long department;
    private final String position;
    private final boolean profileCompleted;

    public static ProfileCreateResponse from(Member member) {
        return new ProfileCreateResponse(member.getId(), member.getPhone(),
                member.getOrganization().getId(),
                member.getDepartment() == null ? null : member.getDepartment().getId(),
                member.getJobTitle(), member.isProfileCompleted());
    }
}
