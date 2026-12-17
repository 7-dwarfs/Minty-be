package sevendwarfs.minty.minty.minutes.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MinutesErrorResponseDTO {

    private final String code;
    private final Object detail;

    public static MinutesErrorResponseDTO of(MinutesErrorCode errorCode, Object detail) {
        return new MinutesErrorResponseDTO(errorCode.name(), detail);
    }
}
