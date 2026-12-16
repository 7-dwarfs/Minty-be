package sevendwarfs.minty.minty.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Member;

@Getter
@AllArgsConstructor
@Schema(description = "회원 프로필 상세 정보")
public class ProfileDetailResponse {

    private final Long id;
    private final String name;
    private final String email;
    private final String phone;
    private final String nickname;
    @Schema(description = "OAuth 제공자가 반환한 프로필 사진 URL")
    private final String profileImageUrl;
    private final Long organizationId;
    private final String organizationName;
    private final Long departmentId;
    private final String departmentName;
    private final String position;
    private final boolean profileCompleted;

    public static ProfileDetailResponse from(Member member) {
        return new ProfileDetailResponse(
                member.getId(),
                member.getName(),
                member.getEmail(),
                member.getPhone(),
                member.getNickname(),
                member.getProfileImageUrl(),
                member.getOrganization() == null ? null : member.getOrganization().getId(),
                member.getOrganization() == null ? null : member.getOrganization().getName(),
                member.getDepartment() == null ? null : member.getDepartment().getId(),
                member.getDepartment() == null ? null : member.getDepartment().getName(),
                member.getJobTitle(),
                member.isProfileCompleted());
    }
}
