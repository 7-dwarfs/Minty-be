package sevendwarfs.minty.minty.minutes.document;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.minutes.document.MinutesDocumentFactory.ActionItem;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class MinutesDocumentFactoryTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final MinutesDocumentFactory minutesDocumentFactory = new MinutesDocumentFactory(objectMapper);

    @Test
    @DisplayName("AI 결과를 세 제목과 결정 목록과 할 일 목록이 있는 한글 문서로 만든다")
    void create_template() {
        // given
        String summary = "첫 번째 요약\n\n두 번째 요약";
        List<String> decisions = List.of("일정 확정", "범위 합의");
        List<ActionItem> actionItems = List.of(
                new ActionItem("자료 정리", "홍길동", LocalDate.of(2026, 12, 20)));

        // when
        String content = minutesDocumentFactory.create(summary, decisions, actionItems);
        JsonNode document = objectMapper.readTree(content);

        // then
        assertThat(document.path("type").asString()).isEqualTo("doc");
        List<JsonNode> headings = document.path("content").valueStream()
                .filter(node -> node.path("type").asString().equals("heading")).toList();
        assertThat(headings).hasSize(3);
        assertThat(headings).extracting(node -> node.at("/attrs/level").asInt()).containsOnly(2);
        assertThat(headings).extracting(node -> node.at("/content/0/text").asString())
                .containsExactly("핵심 요약", "주요 결정 사항", "실행 과제");
        assertThat(document.at("/content/1/content/0/text").asString()).isEqualTo("첫 번째 요약");
        assertThat(document.at("/content/2/content/0/text").asString()).isEqualTo("두 번째 요약");
        JsonNode orderedList = document.path("content").valueStream()
                .filter(node -> node.path("type").asString().equals("orderedList")).findFirst().orElseThrow();
        assertThat(orderedList.at("/attrs/start").asInt()).isEqualTo(1);
        assertThat(orderedList.path("content").size()).isEqualTo(2);
        assertThat(orderedList.at("/content/0/type").asString()).isEqualTo("listItem");
        assertThat(orderedList.at("/content/0/content/0/content/0/text").asString()).isEqualTo("일정 확정");
        JsonNode taskList = document.path("content").valueStream()
                .filter(node -> node.path("type").asString().equals("taskList")).findFirst().orElseThrow();
        assertThat(taskList.at("/content/0/type").asString()).isEqualTo("taskItem");
        assertThat(taskList.at("/content/0/attrs/checked").asBoolean()).isFalse();
        assertThat(taskList.at("/content/0/content/0/content/0/text").asString())
                .isEqualTo("자료 정리 — 홍길동 · 기한 12월 20일");
        assertThat(content).contains("핵심 요약", "주요 결정 사항", "실행 과제", "홍길동");
    }

    @Test
    @DisplayName("선택한 담당자와 기한만 문서에 표시하고 따옴표와 줄바꿈을 안전하게 보존한다")
    void create_optionalFieldsAndEscaping() {
        // given
        List<ActionItem> actionItems = List.of(
                new ActionItem("자료 \"정리\"", null, null),
                new ActionItem("자료 확인", "김철수", null),
                new ActionItem("결과 공유", " ", LocalDate.of(2026, 12, 20)));

        // when
        JsonNode document = objectMapper.readTree(minutesDocumentFactory.create(
                "요약 \"확인\"\n다음 문단", List.of("경로 \\ 확인"), actionItems));

        // then
        JsonNode tasks = document.path("content").valueStream()
                .filter(node -> node.path("type").asString().equals("taskList"))
                .findFirst().orElseThrow().path("content");
        assertThat(tasks.valueStream().map(node -> node.at("/content/0/content/0/text").asString()).toList())
                .containsExactly("자료 \"정리\"", "자료 확인 — 김철수", "결과 공유 — 기한 12월 20일");
        assertThat(document.at("/content/1/content/0/text").asString()).isEqualTo("요약 \"확인\"");
        JsonNode decisions = document.path("content").valueStream()
                .filter(node -> node.path("type").asString().equals("orderedList")).findFirst().orElseThrow();
        assertThat(decisions.at("/content/0/content/0/content/0/text").asString()).isEqualTo("경로 \\ 확인");
    }

    @Test
    @DisplayName("AI 결과가 비어 있으면 제목 아래 편집 가능한 빈 문단을 만든다")
    void create_emptySections() {
        // given
        String summary = null;

        // when
        JsonNode document = objectMapper.readTree(minutesDocumentFactory.create(summary, List.of(), List.of()));

        // then
        assertThat(document.path("content").size()).isEqualTo(6);
        for (int index : List.of(1, 3, 5)) {
            JsonNode paragraph = document.path("content").path(index);
            assertThat(paragraph.path("type").asString()).isEqualTo("paragraph");
            assertThat(paragraph.has("content")).isFalse();
        }
    }
}

