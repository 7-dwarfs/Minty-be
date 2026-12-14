package sevendwarfs.minty.minty.minutes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

/**
 * 회의록 조회 응답 DTO입니다.
 * 현재는 TipTap 문서로 변환하기 전의 임시 회의록 항목 JSON을 담습니다.
 */
@Getter
@AllArgsConstructor
public class MinutesResponse {

    // TipTap 변환 전까지는 AI가 만든 회의록 항목 JSON을 그대로 반환합니다.
    private JsonNode content;

    public static MinutesResponse of(JsonNode content) {
        return new MinutesResponse(content);
    }
}
