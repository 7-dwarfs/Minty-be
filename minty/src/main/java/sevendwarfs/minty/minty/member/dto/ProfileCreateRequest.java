package sevendwarfs.minty.minty.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProfileCreateRequest {

    @Schema(description = "필수 이름. 공백만 입력할 수 없으며 OAuth 이름 유무와 관계없이 제출한 이름을 저장합니다.",
            requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 50, example = "민트")
    @NotBlank
    @Size(max = 50)
    private String name;

    @NotBlank
    @Pattern(regexp = "^[0-9]{9,11}$")
    private String phone;

    @NotNull
    private Long organizationId;

    private Long department;

    @Size(max = 50)
    private String position;
}
