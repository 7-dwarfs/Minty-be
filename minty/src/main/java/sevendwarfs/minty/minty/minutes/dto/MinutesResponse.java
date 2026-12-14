package sevendwarfs.minty.minty.minutes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

/**
 * 회의록 조회 응답 DTO입니다.
 * content는 회의록 본문 전체를 담은 Tiptap 문서 JSON입니다.
 */
@Getter
@AllArgsConstructor
public class MinutesResponse {

    // 회의록 본문인 Tiptap 문서 JSON입니다. 생성에 실패하면 null입니다.
    private JsonNode content;

    public static MinutesResponse of(JsonNode content) {
        return new MinutesResponse(content);
    }
}
