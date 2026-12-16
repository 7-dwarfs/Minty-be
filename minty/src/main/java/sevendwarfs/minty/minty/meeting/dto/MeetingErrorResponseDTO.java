package sevendwarfs.minty.minty.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 회의 API가 실패했을 때 ApiResponse의 data에 담는 값입니다.
 * reason은 화면에 보여 줄 문구이고, field는 입력값 검증에 실패한 필드 이름입니다(그 밖의 오류는 null).
 */
@Getter
@AllArgsConstructor
public class MeetingErrorResponseDTO {

    private final String reason;
    private final String field;
}
