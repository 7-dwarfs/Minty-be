package sevendwarfs.minty.minty.minutes.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.support.MinutesSamples;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinutesContentValidatorTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final MinutesContentValidator validator = new MinutesContentValidator(mapper);

    @Test
    @DisplayName("프론트엔드 공용 예시 문서는 허용된다")
    void validate_sharedSample() {
        // given
        JsonNode document = mapper.readTree(MinutesSamples.DOCUMENT_JSON);

        // when
        var anchors = validator.validate(document);

        // then
        assertThat(anchors).containsExactly("11111111-1111-4111-8111-111111111111");
    }

    @ParameterizedTest
    @ValueSource(strings = {"link", "image", "script", "tableRow", "codeBlock"})
    @DisplayName("허용하지 않은 노드는 거절하고 종류 이름만 반환한다")
    void validate_disallowedNode(String type) {
        // given
        ObjectNode doc = document();
        doc.withArray("content").addObject().put("type", type);

        // when & then
        assertInvalid(doc, type);
    }

    @ParameterizedTest
    @ValueSource(strings = {"link", "image", "script", "code"})
    @DisplayName("허용하지 않은 표시는 거절한다")
    void validate_disallowedMark(String type) {
        // given
        ObjectNode doc = textDocument("회의 내용");
        doc.path("content").path(0).path("content").path(0).asObject()
                .putArray("marks").addObject().put("type", type);

        // when & then
        assertInvalid(doc, type);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\":\"highlight\",\"attrs\":{\"color\":\"red\"}}",
            "{\"type\":\"highlight\",\"attrs\":{\"color\":null}}",
            "{\"type\":\"highlight\"}",
            "{\"type\":\"highlight\",\"attrs\":{\"color\":\"orange\",\"authorParticipantId\":100}}",
            "{\"type\":\"comment\",\"attrs\":{\"commentId\":\"invalid\"}}"
    })
    @DisplayName("표시 속성의 색과 작성자 위조와 잘못된 의견 고정점을 거절한다")
    void validate_invalidMarkAttributes(String mark) {
        // given
        ObjectNode doc = textDocument("회의 내용");
        doc.path("content").path(0).path("content").path(0).asObject()
                .putArray("marks").add(mapper.readTree(mark));

        // when & then
        assertInvalid(doc, mapper.readTree(mark).path("type").asString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"orange", "blue", "teal"})
    @DisplayName("확정된 하이라이트 색 세 가지는 허용된다")
    void validate_allowedHighlightColor(String color) {
        // given
        ObjectNode doc = textDocument("회의 내용");
        doc.path("content").path(0).path("content").path(0).asObject()
                .putArray("marks").addObject().put("type", "highlight").putObject("attrs").put("color", color);

        // when & then
        assertThat(validator.validate(doc)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"yellow", "green", "pink", "Orange", "key-orange"})
    @DisplayName("이전 하이라이트 색과 정확히 같지 않은 색 이름은 거절한다")
    void validate_oldHighlightColor(String color) {
        // given
        ObjectNode doc = textDocument("회의 내용");
        doc.path("content").path(0).path("content").path(0).asObject()
                .putArray("marks").addObject().put("type", "highlight").putObject("attrs").put("color", color);

        // when & then
        assertInvalid(doc, "highlight");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\":\"doc\",\"content\":[{\"type\":\"bulletList\",\"content\":[{\"type\":\"paragraph\"}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"text\",\"text\":\"비공개\"}]}",
            "{\"type\":\"doc\",\"content\":[]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"\"}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"heading\",\"attrs\":{\"level\":4}}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"orderedList\",\"attrs\":{\"start\":0},"
                    + "\"content\":[{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\"}]}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"taskList\",\"content\":[{\"type\":\"taskItem\","
                    + "\"attrs\":{\"checked\":\"true\"},\"content\":[{\"type\":\"paragraph\"}]}]}]}"
    })
    @DisplayName("문서 구조와 숫자 및 불리언 속성을 검사한다")
    void validate_invalidStructure(String document) {
        // given
        JsonNode doc = mapper.readTree(document);

        // when & then
        assertThatThrownBy(() -> validator.validate(doc)).isInstanceOf(MinutesException.class);
    }

    @Test
    @DisplayName("표 노드와 편집기가 붙이는 칸 속성은 허용된다")
    void validate_table() {
        // given
        JsonNode doc = mapper.readTree("""
                {"type":"doc","content":[{"type":"table","content":[
                  {"type":"tableRow","content":[{"type":"tableHeader",
                    "attrs":{"colspan":1,"rowspan":1,"colwidth":null},
                    "content":[{"type":"paragraph","content":[{"type":"text","text":"담당자"}]}]}]},
                  {"type":"tableRow","content":[{"type":"tableCell","attrs":{"colspan":1,"rowspan":1,"colwidth":[120]},
                    "content":[{"type":"paragraph"}]}]}]}]}
                """);

        // when & then
        assertThat(validator.validate(doc)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"tableCell, colspan", "tableCell, rowspan", "tableHeader, colspan", "tableHeader, rowspan"})
    @DisplayName("표 셀 병합 크기는 100까지 허용하고 101부터 거절한다")
    void validate_tableSpanBoundary(String cellType, String span) {
        // given
        JsonNode doc = mapper.readTree("""
                {"type":"doc","content":[{"type":"table","content":[
                  {"type":"tableRow","content":[{"type":"%s","attrs":{"%s":100},
                    "content":[{"type":"paragraph"}]}]}]}]}
                """.formatted(cellType, span));
        ObjectNode attrs = doc.path("content").path(0).path("content").path(0)
                .path("content").path(0).path("attrs").asObject();

        // when & then
        assertThat(validator.validate(doc)).isEmpty();
        attrs.put(span, 101);
        assertInvalid(doc, cellType);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\":\"doc\",\"content\":[{\"type\":\"table\",\"content\":[{\"type\":\"tableCell\","
                    + "\"content\":[{\"type\":\"paragraph\"}]}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"table\",\"content\":[{\"type\":\"tableRow\","
                    + "\"content\":[{\"type\":\"tableCell\"}]}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"table\",\"content\":[{\"type\":\"tableRow\","
                    + "\"content\":[{\"type\":\"tableCell\",\"attrs\":{\"colspan\":0},"
                    + "\"content\":[{\"type\":\"paragraph\"}]}]}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"table\",\"content\":[{\"type\":\"tableRow\","
                    + "\"content\":[{\"type\":\"tableCell\",\"attrs\":{\"colwidth\":\"wide\"},"
                    + "\"content\":[{\"type\":\"paragraph\"}]}]}]}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"table\",\"content\":[{\"type\":\"tableRow\","
                    + "\"content\":[{\"type\":\"tableCell\",\"attrs\":{\"align\":\"left\"},"
                    + "\"content\":[{\"type\":\"paragraph\"}]}]}]}]}"
    })
    @DisplayName("표의 구조와 칸 속성이 맞지 않으면 거절한다")
    void validate_invalidTable(String document) {
        // given
        JsonNode doc = mapper.readTree(document);

        // when & then
        assertThatThrownBy(() -> validator.validate(doc)).isInstanceOf(MinutesException.class);
    }

    @Test
    @DisplayName("직렬화한 UTF-8 문서가 512KB를 넘으면 거절한다")
    void validate_sizeLimit() {
        // given
        ObjectNode doc = document();
        ArrayNode blocks = doc.withArray("content");
        for (int i = 0; i < 60; i++) {
            blocks.add(textDocument("가".repeat(4000)).path("content").path(0));
        }

        // when & then
        assertInvalid(doc, "doc");
    }

    @Test
    @DisplayName("노드 5000개와 깊이 20과 글 10000자 제한을 검사한다")
    void validate_complexityLimits() {
        // given
        ObjectNode many = document();
        for (int i = 0; i < 5000; i++) {
            many.withArray("content").addObject().put("type", "paragraph");
        }
        ObjectNode deep = document();
        ObjectNode current = deep;
        for (int i = 0; i < 20; i++) {
            current = current.putArray("content").addObject().put("type", "blockquote");
        }
        current.putArray("content").addObject().put("type", "paragraph");

        // when & then
        assertInvalid(many, "doc");
        assertInvalid(deep, "doc");
        assertInvalid(textDocument("가".repeat(10001)), "text");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\":{},\"content\":[{\"type\":\"paragraph\"}]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\","
                    + "\"text\":\"내용\",\"marks\":[{\"type\":{}}]}]}]}"
    })
    @DisplayName("종류가 문자열이 아닌 문서와 표시는 변환 오류 대신 문서 검증 오류로 거절한다")
    void validate_nonStringType(String document) {
        // given
        JsonNode doc = mapper.readTree(document);

        // when & then
        assertInvalid(doc, "doc");
    }

    @Test
    @DisplayName("의견 인용문은 표시된 글만 문서 순서대로 모아 말줄임표를 포함한 500자로 자른다")
    void quotedText_documentOrder() {
        // given
        ObjectNode doc = textDocument("가".repeat(600));
        String anchor = "11111111-1111-4111-8111-111111111111";
        doc.path("content").path(0).path("content").path(0).asObject().putArray("marks")
                .addObject().put("type", "comment").putObject("attrs").put("commentId", anchor);

        // when
        String quote = validator.quotedText(doc, anchor);

        // then
        assertThat(quote).hasSize(500).endsWith("…");
    }

    @Test
    @DisplayName("여러 글 블록에 걸친 의견 인용문은 블록 사이를 공백 하나로 잇는다")
    void quotedText_crossBlock() {
        // given
        String anchor = "11111111-1111-4111-8111-111111111111";
        ObjectNode doc = document();
        addParagraph(doc, anchor, "세 번째 결정");
        addParagraph(doc, anchor, "네 번째 결정");

        // when & then
        assertThat(validator.quotedText(doc, anchor)).isEqualTo("세 번째 결정 네 번째 결정");
    }

    @Test
    @DisplayName("의견 인용문 범위 안의 줄바꿈은 공백 하나로 본다")
    void quotedText_hardBreak() {
        // given
        String anchor = "11111111-1111-4111-8111-111111111111";
        ObjectNode doc = document();
        ArrayNode content = doc.withArray("content").get(0).withArray("content");
        content.add(commentText("앞줄", anchor, false));
        content.addObject().put("type", "hardBreak");
        content.add(commentText("뒷줄", anchor, false));

        // when & then
        assertThat(validator.quotedText(doc, anchor)).isEqualTo("앞줄 뒷줄");
    }

    @Test
    @DisplayName("한 블록 안에서 굵은 표시로 쪼개진 인용문에는 공백을 넣지 않는다")
    void quotedText_sameBlockSplitByMark() {
        // given
        String anchor = "11111111-1111-4111-8111-111111111111";
        ObjectNode doc = document();
        ArrayNode content = doc.withArray("content").get(0).withArray("content");
        content.add(commentText("홍길동", anchor, false));
        content.add(commentText("김철수", anchor, true));

        // when & then
        assertThat(validator.quotedText(doc, anchor)).isEqualTo("홍길동김철수");
    }

    @Test
    @DisplayName("여러 블록 인용문도 500자를 넘지 않게 자른다")
    void quotedText_crossBlockTruncated() {
        // given
        String anchor = "11111111-1111-4111-8111-111111111111";
        ObjectNode doc = document();
        addParagraph(doc, anchor, "가".repeat(300));
        addParagraph(doc, anchor, "나".repeat(300));

        // when
        String quote = validator.quotedText(doc, anchor);

        // then
        assertThat(quote).hasSize(500).endsWith("…").contains(" ");
    }

    private void addParagraph(ObjectNode doc, String anchor, String text) {
        ArrayNode blocks = doc.withArray("content");
        ObjectNode paragraph = blocks.size() == 1 && !blocks.get(0).has("content")
                ? (ObjectNode) blocks.get(0) : blocks.addObject().put("type", "paragraph");
        paragraph.withArray("content").add(commentText(text, anchor, false));
    }

    private ObjectNode commentText(String text, String anchor, boolean bold) {
        ObjectNode node = mapper.createObjectNode().put("type", "text").put("text", text);
        ArrayNode marks = node.putArray("marks");
        if (bold) {
            marks.addObject().put("type", "bold");
        }
        marks.addObject().put("type", "comment").putObject("attrs").put("commentId", anchor);
        return node;
    }

    private ObjectNode document() {
        ObjectNode doc = mapper.createObjectNode().put("type", "doc");
        doc.putArray("content").addObject().put("type", "paragraph");
        return doc;
    }

    private ObjectNode textDocument(String text) {
        ObjectNode doc = document();
        doc.path("content").path(0).asObject().putArray("content")
                .addObject().put("type", "text").put("text", text);
        return doc;
    }

    private void assertInvalid(JsonNode document, String type) {
        assertThatThrownBy(() -> validator.validate(document))
                .isInstanceOfSatisfying(MinutesException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(MinutesErrorCode.INVALID_MINUTES_CONTENT);
                    assertThat(exception.getDetail()).isEqualTo(type);
                });
    }
}
