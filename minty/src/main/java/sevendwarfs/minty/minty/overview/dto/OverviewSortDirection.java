package sevendwarfs.minty.minty.overview.dto;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import sevendwarfs.minty.minty.overview.exception.OverviewErrorCode;
import sevendwarfs.minty.minty.overview.exception.OverviewException;

/**
 * 회의 목록 열 정렬 방향입니다. direction 쿼리 값은 asc 또는 desc입니다.
 */
@Getter
@RequiredArgsConstructor
public enum OverviewSortDirection {

    ASC("asc"),
    DESC("desc");

    private final String parameterValue;

    public static OverviewSortDirection from(String parameterValue) {
        return Arrays.stream(values())
                .filter(direction -> direction.parameterValue.equals(parameterValue))
                .findFirst()
                .orElseThrow(() -> new OverviewException(OverviewErrorCode.INVALID_INPUT, "direction"));
    }
}
