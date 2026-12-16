package sevendwarfs.minty.minty.overview.dto;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import sevendwarfs.minty.minty.overview.exception.OverviewErrorCode;
import sevendwarfs.minty.minty.overview.exception.OverviewException;

/**
 * 회의 목록에서 정렬할 수 있는 열입니다. sortBy 쿼리 값은 화면 열 이름과 같습니다.
 */
@Getter
@RequiredArgsConstructor
public enum OverviewSortKey {

    TITLE("title"),
    MY_ROLE("myRole"),
    LOCATION("location"),
    START_AT("startAt"),
    MEETING_STATUS("meetingStatus"),
    ACTION("action");

    private final String parameterValue;

    // 화면과 같은 철자만 받는다. 대소문자가 다른 값도 잘못된 입력이다.
    public static OverviewSortKey from(String parameterValue) {
        return Arrays.stream(values())
                .filter(key -> key.parameterValue.equals(parameterValue))
                .findFirst()
                .orElseThrow(() -> new OverviewException(OverviewErrorCode.INVALID_INPUT, "sortBy"));
    }
}
