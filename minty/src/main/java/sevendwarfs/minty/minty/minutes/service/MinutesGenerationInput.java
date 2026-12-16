package sevendwarfs.minty.minty.minutes.service;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 생성 인계 입력만 해석한다. 편집 PATCH의 doc 계약에는 적용하지 않는다. */
@Component
@RequiredArgsConstructor
public class MinutesGenerationInput {

    private static final int MAX_BYTES = 512 * 1024;
    private static final int MAX_JSON_DEPTH = 64;
    private static final int MAX_JSON_VALUES = 50000;
    private static final Set<String> RESPONSE_FIELDS = Set.of("status", "message", "data");
    private static final Set<String> DATA_FIELDS = Set.of("status", "content");
    private static final int SUCCESS_STATUS = 200;
    private final ObjectMapper objectMapper;
    private final MinutesGeneratedItemsConverter itemsConverter;

    public JsonNode document(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw invalid();
        }
        // 변환으로 노드가 늘어나기 전에 입력 자체를 제한한다. 직렬화 전에도 깊이·개수·문자 수를 제한한다.
        checkTree(body, 1, new int[]{0, 0});
        checkSize(objectMapper.writeValueAsString(body));
        if (body.has("data") || body.has("status") || body.has("message")) {
            return responseDocument(body);
        }
        if ("doc".equals(body.path("type").asString(""))) {
            return body;
        }
        return itemsConverter.convertToTiptap(body);
    }

    private JsonNode responseDocument(JsonNode response) {
        requireFields(response, RESPONSE_FIELDS);
        JsonNode status = response.path("status");
        if (!status.isIntegralNumber() || !status.canConvertToInt() || status.asInt() != SUCCESS_STATUS
                || !response.path("message").isString()) {
            throw invalid();
        }
        JsonNode data = response.path("data");
        requireFields(data, DATA_FIELDS);
        if (!data.path("status").isString() || !"COMPLETED".equals(data.path("status").asString())) {
            throw invalid();
        }
        JsonNode content = data.path("content");
        // 공유된 성공 응답 한 겹만 해석한다. 래퍼 안에서는 항목 변환이나 재귀적인 본문 탐색을 하지 않는다.
        if (!content.isObject() || !content.path("type").isString()
                || !"doc".equals(content.path("type").asString())) {
            throw invalid();
        }
        return content;
    }

    private void requireFields(JsonNode node, Set<String> fields) {
        if (!node.isObject() || node.size() != fields.size() || !node.propertyNames().containsAll(fields)) {
            throw invalid();
        }
    }

    public JsonNode parseJson(String json) {
        checkSize(json);
        try {
            return objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(json);
        } catch (JacksonException exception) {
            throw invalid();
        }
    }

    private void checkSize(String source) {
        if (source == null || source.isBlank() || source.length() > MAX_BYTES
                || source.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw invalid();
        }
    }

    private void checkTree(JsonNode node, int depth, int[] budget) {
        if (depth > MAX_JSON_DEPTH || ++budget[0] > MAX_JSON_VALUES) {
            throw invalid();
        }
        if (node.isString()) {
            budget[1] += node.asString().length();
            if (budget[1] > MAX_BYTES) {
                throw invalid();
            }
        }
        if (node.isObject()) {
            for (String name : node.propertyNames()) {
                budget[1] += name.length();
                if (budget[1] > MAX_BYTES) {
                    throw invalid();
                }
            }
        }
        if (node.isObject() || node.isArray()) {
            for (JsonNode child : node) {
                checkTree(child, depth + 1, budget);
            }
        }
    }

    private MinutesException invalid() {
        return new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "doc");
    }
}
