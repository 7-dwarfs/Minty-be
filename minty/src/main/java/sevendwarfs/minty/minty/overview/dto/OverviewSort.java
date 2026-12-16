package sevendwarfs.minty.minty.overview.dto;

import sevendwarfs.minty.minty.overview.exception.OverviewErrorCode;
import sevendwarfs.minty.minty.overview.exception.OverviewException;

/**
 * 회의 목록 정렬 요청입니다.
 * - sortBy와 direction을 모두 생략하면 기본 순서(DEFAULT)입니다.
 * - 화면에서 열을 골라 방향을 정했을 때만 둘을 함께 보내고, 하나만 오면 잘못된 입력입니다.
 */
public record OverviewSort(OverviewSortKey key, OverviewSortDirection direction) {

    public static final OverviewSort DEFAULT = new OverviewSort(null, null);

    public static OverviewSort of(String sortBy, String direction) {
        if (sortBy == null && direction == null) {
            return DEFAULT;
        }
        if (sortBy == null) {
            throw new OverviewException(OverviewErrorCode.INVALID_INPUT, "sortBy");
        }
        if (direction == null) {
            throw new OverviewException(OverviewErrorCode.INVALID_INPUT, "direction");
        }
        return new OverviewSort(OverviewSortKey.from(sortBy), OverviewSortDirection.from(direction));
    }

    public boolean isDefault() {
        return key == null;
    }
}
