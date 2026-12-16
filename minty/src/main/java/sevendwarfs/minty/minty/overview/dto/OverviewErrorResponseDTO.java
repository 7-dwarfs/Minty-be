package sevendwarfs.minty.minty.overview.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.overview.exception.OverviewErrorCode;

/**
 * 회의 목록 요청 실패 응답의 data입니다. detail에는 잘못된 쿼리 이름만 담고 보낸 값은 담지 않습니다.
 */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class OverviewErrorResponseDTO {

    private final String code;
    private final String detail;

    public static OverviewErrorResponseDTO of(OverviewErrorCode errorCode, String parameter) {
        return new OverviewErrorResponseDTO(errorCode.name(), parameter);
    }
}
