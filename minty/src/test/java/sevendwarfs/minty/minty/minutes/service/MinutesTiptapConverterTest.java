//package sevendwarfs.minty.minty.minutes.service;
//
//import java.util.ArrayList;
//import java.util.List;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import tools.jackson.databind.JsonNode;
//import tools.jackson.databind.json.JsonMapper;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//
//class MinutesTiptapConverterTest {
//
//    private static final String FULL_ITEMS_JSON = """
//            {
//              "summary": "핵심 요약입니다.",
//              "purposes": ["목적 하나", "목적 둘"],
//              "discussions": ["논의 하나", "논의 둘"],
//              "decisions": ["결정 하나"],
//              "openIssues": ["이슈 하나"],
//              "actionItems": [
//                {"task": "체크리스트 작성", "assignee": "김민수", "dueDate": "다음 주 화요일"},
//                {"task": "문서 정리", "assignee": null, "dueDate": null}
//              ],
//              "nextMeetings": [
//                {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"},
//                {"schedule": null, "agenda": null}
//              ]
//            }
//            """;
//
//    private static final String EMPTY_ITEMS_JSON = """
//            {
//              "summary": "",
//              "purposes": [],
//              "discussions": [],
//              "decisions": [],
//              "openIssues": [],
//              "actionItems": [],
//              "nextMeetings": []
//            }
//            """;
//
//    private static final String LINE_BREAK_ITEMS_JSON = """
//            {
//              "summary": "첫 줄\\r\\n둘째 줄\\r셋째 줄\\n\\n넷째 줄\\n",
//              "purposes": [],
//              "discussions": [],
//              "decisions": [],
//              "openIssues": [],
//              "actionItems": [],
//              "nextMeetings": []
//            }
//            """;
//
//    private static final String SPECIAL_TEXT = "  \"인용\" <b> & \\ 끝  ";
//
//    private static final String SPECIAL_ITEMS_JSON = """
//            {
//              "summary": "  \\"인용\\" <b> & \\\\ 끝  ",
//              "purposes": ["<script>alert('x')</script>"],
//              "discussions": [],
//              "decisions": [],
//              "openIssues": [],
//              "actionItems": [],
//              "nextMeetings": []
//            }
//            """;
//
//    private final JsonMapper jsonMapper = JsonMapper.shared();
//    private final MinutesTiptapConverter converter = new MinutesTiptapConverter(jsonMapper);
//
//    @Test
//    @DisplayName("7개 제목을 정해진 순서와 level 2로 만든다")
//    void convertToTiptap_headings() {
//        // when
//        JsonNode document = convert(FULL_ITEMS_JSON);
//
//        // then
//        assertThat(document.get("type").asString()).isEqualTo("doc");
//        JsonNode content = document.get("content");
//        assertThat(content.size()).isEqualTo(14);
//
//        List<String> titles = new ArrayList<>();
//        for (int i = 0; i < content.size(); i += 2) {
//            JsonNode heading = content.get(i);
//            assertThat(heading.get("type").asString()).isEqualTo("heading");
//            assertThat(heading.get("attrs").get("level").asInt()).isEqualTo(2);
//            titles.add(inlineText(heading));
//        }
//        assertThat(titles).containsExactly(
//                "핵심 회의 요약", "회의 목적", "논의 내용", "주요 결정 사항",
//                "추가 논의 필요 사항", "실행 과제", "다음 회의 일정");
//    }
//
//    @Test
//    @DisplayName("요약과 목록 항목을 실제 내용과 순서대로 만든다")
//    void convertToTiptap_sections() {
//        // when
//        JsonNode content = convert(FULL_ITEMS_JSON).get("content");
//
//        // then
//        JsonNode summary = content.get(1);
//        assertThat(summary.get("type").asString()).isEqualTo("paragraph");
//        assertThat(inlineText(summary)).isEqualTo("핵심 요약입니다.");
//
//        assertThat(listTexts(content.get(3))).containsExactly("목적 하나", "목적 둘");
//        assertThat(listTexts(content.get(5))).containsExactly("논의 하나", "논의 둘");
//        assertThat(listTexts(content.get(7))).containsExactly("결정 하나");
//        assertThat(listTexts(content.get(9))).containsExactly("이슈 하나");
//    }
//
//    @Test
//    @DisplayName("실행 과제는 3열 표로 만들고 null 값은 미정으로 표시한다")
//    void convertToTiptap_actionItemsTable() {
//        // when
//        JsonNode table = convert(FULL_ITEMS_JSON).get("content").get(11);
//
//        // then
//        assertThat(table.get("type").asString()).isEqualTo("table");
//        JsonNode rows = table.get("content");
//        assertThat(rows.size()).isEqualTo(3);
//
//        JsonNode headerRow = rows.get(0);
//        assertThat(headerRow.get("type").asString()).isEqualTo("tableRow");
//        assertThat(cellTexts(headerRow)).containsExactly("과제 내용", "담당자", "기한");
//        for (JsonNode cell : headerRow.get("content")) {
//            assertThat(cell.get("type").asString()).isEqualTo("tableHeader");
//            assertThat(cell.get("attrs").get("colspan").asInt()).isEqualTo(1);
//            assertThat(cell.get("attrs").get("rowspan").asInt()).isEqualTo(1);
//            assertThat(cell.get("attrs").get("colwidth").isNull()).isTrue();
//        }
//
//        assertThat(cellTexts(rows.get(1)))
//                .containsExactly("체크리스트 작성", "김민수", "다음 주 화요일");
//        assertThat(cellTexts(rows.get(2))).containsExactly("문서 정리", "미정", "미정");
//        for (JsonNode row : rows) {
//            for (JsonNode cell : row.get("content")) {
//                assertThat(cell.get("content").get(0).get("type").asString()).isEqualTo("paragraph");
//            }
//        }
//    }
//
//    @Test
//    @DisplayName("다음 회의 일정은 일시와 안건을 한 문단으로 만들고 null은 미정으로 표시한다")
//    void convertToTiptap_nextMeetings() {
//        // when
//        JsonNode bulletList = convert(FULL_ITEMS_JSON).get("content").get(13);
//
//        // then
//        assertThat(listTexts(bulletList)).containsExactly(
//                "일시: 다음 주 금요일 오후 3시 / 안건: 배포 결과 점검",
//                "일시: 미정 / 안건: 미정");
//    }
//
//    @Test
//    @DisplayName("빈 필드는 해당 없음 문단으로 만들고 빈 text 노드를 만들지 않는다")
//    void convertToTiptap_emptySections() {
//        // when
//        JsonNode content = convert(EMPTY_ITEMS_JSON).get("content");
//
//        // then
//        JsonNode summary = content.get(1);
//        assertThat(summary.get("type").asString()).isEqualTo("paragraph");
//        assertThat(summary.get("content").size()).isZero();
//
//        int[] emptySectionIndexes = {3, 5, 7, 9, 11, 13};
//        for (int index : emptySectionIndexes) {
//            JsonNode section = content.get(index);
//            assertThat(section.get("type").asString()).isEqualTo("paragraph");
//            assertThat(inlineText(section)).isEqualTo("해당 없음");
//        }
//        assertNoEmptyTextNodes(content);
//    }
//
//    @Test
//    @DisplayName("줄바꿈은 hardBreak로 만들고 CRLF, CR, LF와 연속 줄바꿈을 보존한다")
//    void convertToTiptap_lineBreaks() {
//        // when
//        JsonNode summary = convert(LINE_BREAK_ITEMS_JSON).get("content").get(1);
//
//        // then
//        JsonNode inline = summary.get("content");
//        List<String> types = new ArrayList<>();
//        List<String> texts = new ArrayList<>();
//        for (JsonNode node : inline) {
//            types.add(node.get("type").asString());
//            if ("text".equals(node.get("type").asString())) {
//                texts.add(node.get("text").asString());
//            }
//        }
//        assertThat(types).containsExactly(
//                "text", "hardBreak", "text", "hardBreak", "text", "hardBreak",
//                "hardBreak", "text", "hardBreak");
//        assertThat(texts).containsExactly("첫 줄", "둘째 줄", "셋째 줄", "넷째 줄");
//        assertThat(inlineText(summary)).isEqualTo("첫 줄\n둘째 줄\n셋째 줄\n\n넷째 줄\n");
//    }
//
//    @Test
//    @DisplayName("따옴표, 역슬래시, HTML 같은 문자를 일반 텍스트로 그대로 보존한다")
//    void convertToTiptap_specialCharacters() {
//        // when
//        JsonNode content = convert(SPECIAL_ITEMS_JSON).get("content");
//
//        // then
//        assertThat(inlineText(content.get(1))).isEqualTo(SPECIAL_TEXT);
//        assertThat(listTexts(content.get(3)))
//                .containsExactly("<script>alert('x')</script>");
//    }
//
//    @Test
//    @DisplayName("변환은 입력 JSON을 바꾸지 않는다")
//    void convertToTiptap_doesNotModifyInput() {
//        // given
//        JsonNode input = jsonMapper.readTree(FULL_ITEMS_JSON);
//        String before = jsonMapper.writeValueAsString(input);
//
//        // when
//        convert(input);
//
//        // then
//        assertThat(jsonMapper.writeValueAsString(input)).isEqualTo(before);
//    }
//
//    @Test
//    @DisplayName("null 루트, JSON null, 객체가 아닌 루트는 IllegalArgumentException으로 거절한다")
//    void convertToTiptap_rejectsInvalidRoot() {
//        // when & then
//        assertThatThrownBy(() -> convert((JsonNode) null))
//                .isInstanceOf(IllegalArgumentException.class);
//        assertThatThrownBy(() -> convert(jsonMapper.readTree("null")))
//                .isInstanceOf(IllegalArgumentException.class);
//        assertThatThrownBy(() -> convert(jsonMapper.readTree("[]")))
//                .isInstanceOf(IllegalArgumentException.class);
//    }
//
//    private JsonNode convert(String json) {
//        return convert(jsonMapper.readTree(json));
//    }
//
//    private JsonNode convert(JsonNode input) {
//        return converter.convertToTiptap(input);
//    }
//
//    private String inlineText(JsonNode block) {
//        StringBuilder text = new StringBuilder();
//        for (JsonNode inline : block.get("content")) {
//            String type = inline.get("type").asString();
//            if ("text".equals(type)) {
//                text.append(inline.get("text").asString());
//            } else if ("hardBreak".equals(type)) {
//                text.append('\n');
//            }
//        }
//        return text.toString();
//    }
//
//    private List<String> listTexts(JsonNode bulletList) {
//        assertThat(bulletList.get("type").asString()).isEqualTo("bulletList");
//        List<String> texts = new ArrayList<>();
//        for (JsonNode listItem : bulletList.get("content")) {
//            assertThat(listItem.get("type").asString()).isEqualTo("listItem");
//            texts.add(inlineText(listItem.get("content").get(0)));
//        }
//        return texts;
//    }
//
//    private List<String> cellTexts(JsonNode row) {
//        List<String> texts = new ArrayList<>();
//        for (JsonNode cell : row.get("content")) {
//            JsonNode paragraph = cell.get("content").get(0);
//            assertThat(paragraph.get("type").asString()).isEqualTo("paragraph");
//            texts.add(inlineText(paragraph));
//        }
//        return texts;
//    }
//
//    private void assertNoEmptyTextNodes(JsonNode node) {
//        if (node.isObject()) {
//            JsonNode type = node.get("type");
//            if (type != null && "text".equals(type.asString())) {
//                assertThat(node.get("text").asString()).isNotEmpty();
//            }
//        }
//        for (JsonNode child : node) {
//            assertNoEmptyTextNodes(child);
//        }
//    }
//}
