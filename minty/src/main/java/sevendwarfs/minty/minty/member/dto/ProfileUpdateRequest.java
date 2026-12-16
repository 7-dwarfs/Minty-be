package sevendwarfs.minty.minty.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
@Schema(description = "수정할 프로필 항목. 생략한 항목은 기존 값을 유지하고, null을 지정한 항목은 비웁니다.")
public class ProfileUpdateRequest {

    @Schema(description = "이름", maxLength = 50)
    @Size(max = 50)
    private String name;

    @Schema(description = "이메일", maxLength = 255)
    @Email
    @Size(max = 255)
    private String email;

    @Schema(description = "전화번호. 숫자 9~11자리")
    @Pattern(regexp = "^[0-9]{9,11}$")
    private String phone;

    @Schema(description = "현재 소속에 속한 부서 ID")
    private Long department;

    @Schema(description = "직책", maxLength = 50)
    @Size(max = 50)
    private String position;

    @Schema(description = "닉네임", maxLength = 50)
    @Size(max = 50)
    private String nickname;

    private boolean nameProvided;
    private boolean emailProvided;
    private boolean phoneProvided;
    private boolean departmentProvided;
    private boolean positionProvided;
    private boolean nicknameProvided;

    public void setName(String name) {
        this.nameProvided = true;
        this.name = name;
    }

    public void setEmail(String email) {
        this.emailProvided = true;
        this.email = email;
    }

    public void setPhone(String phone) {
        this.phoneProvided = true;
        this.phone = phone;
    }

    public void setDepartment(Long department) {
        this.departmentProvided = true;
        this.department = department;
    }

    public void setPosition(String position) {
        this.positionProvided = true;
        this.position = position;
    }

    public void setNickname(String nickname) {
        this.nicknameProvided = true;
        this.nickname = nickname;
    }

}
