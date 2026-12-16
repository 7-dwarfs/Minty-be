package sevendwarfs.minty.minty.member.dto;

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

    @NotBlank
    @Pattern(regexp = "^[0-9]{9,11}$")
    private String phone;

    @NotNull
    private Long organizationId;

    private Long department;

    @Size(max = 50)
    private String position;
}
