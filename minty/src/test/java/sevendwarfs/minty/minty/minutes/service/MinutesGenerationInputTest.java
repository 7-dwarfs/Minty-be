package sevendwarfs.minty.minty.minutes.service;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.DOC;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.ITEMS;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.generationResponse;

class MinutesGenerationInputTest {

    private final JsonMapper mapper = JsonMapper.shared();
    private final MinutesGenerationInput input = new MinutesGenerationInput(mapper,
            new MinutesGeneratedItemsConverter(mapper));

    @Test
    @DisplayName("Tiptap 입력의 표와 서식은 노드를 바꾸지 않고 보존한다")
    void preservesDocument() {
        // given
        JsonNode body = mapper.readTree(DOC);
        JsonNode before = body.deepCopy();

        // when
        JsonNode result = input.document(body);

        // then
        assertThat(result).isSameAs(body).isEqualTo(before);
        assertThat(new MinutesContentValidator(mapper).validate(result)).isEmpty();
    }

    @Test
    @DisplayName("익명 응답 자료는 제목 7개·블록 14개·실행 과제 2행 3열 표와 다음 회의를 갖는다")
    void responseFixtureShape() throws IOException {
        // given
        JsonNode response = generationResponse(mapper);

        // when
        JsonNode content = response.path("data").path("content").path("content");

        // then
        assertThat(content.size()).isEqualTo(14);
        for (int index = 0; index < content.size(); index += 2) {
            assertThat(content.path(index).path("type").asString()).isEqualTo("heading");
            assertThat(content.path(index).path("attrs").path("level").asInt()).isEqualTo(2);
        }
        JsonNode table = content.path(11);
        assertThat(table.path("type").asString()).isEqualTo("table");
        assertThat(table.path("content").size()).isEqualTo(2);
        for (JsonNode row : table.path("content")) {
            assertThat(row.path("content").size()).isEqualTo(3);
            for (JsonNode cell : row.path("content")) {
                assertThat(cell.path("attrs").path("colwidth").isNull()).isTrue();
            }
        }
        assertThat(content.path(13).path("type").asString()).isEqualTo("bulletList");
    }

    @Test
    @DisplayName("성공 응답은 메시지 문구와 관계없이 본문 노드만 그대로 반환한다")
    void responsePreservesDocumentAndIgnoresMessageText() throws IOException {
        // given
        var response = generationResponse(mapper).asObject();
        JsonNode before = response.deepCopy();
        JsonNode expected = response.path("data").path("content");

        // when & then
        assertThat(input.document(response)).isSameAs(expected);
        assertThat(input.document(input.parseJson(response.toString()))).isEqualTo(expected);
        assertThat(response).isEqualTo(before);
        for (String message : new String[]{"", "다른 생성 안내"}) {
            response.put("message", message);
            assertThat(input.document(response)).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("일반 항목과 doc의 JSON 문자열은 노드 경로와 같은 문서이며 이중 인코딩하지 않는다")
    void jsonStrings() {
        // given
        for (String source : new String[]{ITEMS, DOC}) {
            // when
            JsonNode nodeResult = input.document(mapper.readTree(source));
            JsonNode parsed = input.document(input.parseJson(source));

            // then
            assertThat(parsed).isEqualTo(nodeResult);
            assertThat(parsed.isObject()).isTrue();
        }
    }

    @Test
    @DisplayName("7개 필드 모두 필수이고 summary 외에는 배열이며 nullable은 중첩 지정 필드만 허용한다")
    void rejectsEveryMissingOrWrongField() {
        // given
        var body = mapper.readTree(ITEMS).asObject();
        for (String field : body.propertyNames()) {
            var missing = body.deepCopy();
            missing.remove(field);
            var wrong = body.deepCopy();
            wrong.put(field, 1);
            var nullValue = body.deepCopy();
            nullValue.putNull(field);

            // when & then
            assertInvalid(() -> input.document(missing));
            assertInvalid(() -> input.document(wrong));
            assertInvalid(() -> input.document(nullValue));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"purposes", "discussions", "decisions", "openIssues"})
    @DisplayName("문자열 목록은 null·숫자·객체·배열 항목을 거절한다")
    void rejectsWrongListElements(String field) {
        // given
        for (String value : new String[]{"null", "1", "{}", "[]"}) {
            var body = mapper.readTree(ITEMS).asObject();
            body.putArray(field).add(mapper.readTree(value));

            // when & then
            assertInvalid(() -> input.document(body));
        }
    }

    @Test
    @DisplayName("실행 과제와 다음 회의는 필수 중첩 키와 자료형 및 추가 키 금지를 검사한다")
    void rejectsWrongNestedItems() {
        // given
        for (String field : new String[]{"actionItems", "nextMeetings"}) {
            var original = mapper.readTree(ITEMS).path(field).path(0).asObject();
            for (String key : original.propertyNames()) {
                var body = mapper.readTree(ITEMS).asObject();
                body.path(field).path(0).asObject().remove(key);
                var wrong = mapper.readTree(ITEMS).asObject();
                wrong.path(field).path(0).asObject().put(key, false);

                // when & then
                assertInvalid(() -> input.document(body));
                assertInvalid(() -> input.document(wrong));
            }
            var extra = mapper.readTree(ITEMS).asObject();
            extra.path(field).path(0).asObject().put("extra", "금지");
            assertInvalid(() -> input.document(extra));
            for (String value : new String[]{"null", "1", "[]", "\"문자열\""}) {
                var wrong = mapper.readTree(ITEMS).asObject();
                wrong.putArray(field).add(mapper.readTree(value));
                assertInvalid(() -> input.document(wrong));
            }
        }
        var nullTask = mapper.readTree(ITEMS).asObject();
        nullTask.path("actionItems").path(0).asObject().putNull("task");
        assertInvalid(() -> input.document(nullTask));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "[]", "null", "true", "42", "\"문서\"", "{\"content\":[]}"})
    @DisplayName("무관한 구조와 객체 아닌 JSON은 일반 회의록으로 대체하지 않는다")
    void rejectsUnrelatedJson(String source) {
        // when & then
        assertInvalid(() -> input.document(input.parseJson(source)));
    }

    @Test
    @DisplayName("일반 항목에 doc 필드를 섞거나 추가 필드를 붙이면 거절한다")
    void rejectsMixedFields() {
        // given
        for (String field : new String[]{"type", "content", "extra"}) {
            var body = mapper.readTree(ITEMS).asObject();
            body.put(field, "혼합");

            // when & then
            assertInvalid(() -> input.document(body));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "[", "\"", "{broken}", "{\"type\":\"doc\",}", "{} {}", "{} 뒤의 문자"})
    @DisplayName("JSON 파싱 실패와 뒤에 붙은 내용은 거절한다")
    void rejectsBrokenJson(String source) {
        // when & then
        assertInvalid(() -> input.parseJson(source));
    }

    @Test
    @DisplayName("변환 전에 UTF-8 512KiB와 과도한 노드 개수 및 깊이를 제한한다")
    void rejectsOversizedInput() {
        // given
        var large = mapper.readTree(ITEMS).asObject();
        large.put("summary", "가".repeat(180000));
        var many = mapper.readTree(ITEMS).asObject();
        var purposes = many.putArray("purposes");
        for (int i = 0; i < 50001; i++) {
            purposes.add("");
        }
        var deep = mapper.createObjectNode();
        var child = deep;
        for (int i = 0; i < 65; i++) {
            child = child.putObject("child");
        }

        // when & then
        assertInvalid(() -> input.document(large));
        assertInvalid(() -> input.parseJson(large.toString()));
        assertInvalid(() -> input.document(many));
        assertInvalid(() -> input.document(deep));
        assertInvalid(() -> input.document(null));
        assertInvalid(() -> input.parseJson(null));
    }

    private void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(MinutesException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(MinutesErrorCode.INVALID_MINUTES_CONTENT));
    }
}
