package sevendwarfs.minty.minty.common.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;


// 공통 응답에 담아 보내는 message enum입니다.
// 클라이언트에게 어디까지 공개할지 고민 중이라 SUCCESS, FAILURE까지만 구현한 상태입니다.
@Getter
@RequiredArgsConstructor
public enum ResponseMessage {

    SUCCESS("요청이 성공적으로 처리되었습니다."),
    FAILURE("요청 처리에 실패했습니다.");

    private final String message;
}
