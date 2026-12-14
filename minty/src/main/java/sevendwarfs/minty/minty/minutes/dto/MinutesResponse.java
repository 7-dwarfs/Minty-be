package sevendwarfs.minty.minty.minutes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

/**
 * 회의록 조회 응답 DTO입니다.
 * 응답 형태 : TipTap JSON 회의록
 */
@Getter
@AllArgsConstructor
public class MinutesResponse {

    // 클라이언트에서 TipTap Json? 형태로 사용한다고 하여 JsonNode로 반환합니다.
    private JsonNode content;

    public static MinutesResponse of(JsonNode content) {
        return new MinutesResponse(content);
    }
}
