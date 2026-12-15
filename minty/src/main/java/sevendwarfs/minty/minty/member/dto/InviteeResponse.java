package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;

@Getter
@AllArgsConstructor
public class InviteeResponse {

    private final Long memberId;
    private final String name;
    private final String email;
    private final String departmentName;
    private final String jobTitle;
    private final String profileImageUrl;

    public static InviteeResponse from(Member member) {
        Department department = member.getDepartment();
        String departmentName = department == null ? null : department.getName();

        return new InviteeResponse(
            member.getId(),
            member.getName(),
            member.getEmail(),
            departmentName,
            member.getJobTitle(),
            member.getProfileImageUrl()
        );
    }
}
