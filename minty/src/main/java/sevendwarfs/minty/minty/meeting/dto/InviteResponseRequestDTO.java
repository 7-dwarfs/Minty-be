package sevendwarfs.minty.minty.meeting.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;

/**
 * 초대받은 회원이 회의 초대에 응답할 때 받는 값입니다.
 * 수락(ACCEPTED) 또는 거절(DECLINED)만 받습니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class InviteResponseRequestDTO {

    @NotNull(message = "초대 응답은 필수 입력입니다.")
    private InviteStatus status;
}
