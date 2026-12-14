package sevendwarfs.minty.minty.minutes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import tools.jackson.databind.JsonNode;

/**
 * 회의록 조회와 재시도 응답 DTO입니다.
 * status는 회의록 생성 상태이고, content는 회의록 본문 전체를 담은 Tiptap 문서 JSON입니다.
 */
@Getter
@AllArgsConstructor
public class MinutesResponse {

    // 회의록 생성 상태입니다.
    private MinutesStatus status;

    // 회의록 본문인 Tiptap 문서 JSON입니다. COMPLETED가 아니면 null입니다.
    private JsonNode content;

    public static MinutesResponse of(MinutesStatus status, JsonNode content) {
        return new MinutesResponse(status, content);
    }
}
