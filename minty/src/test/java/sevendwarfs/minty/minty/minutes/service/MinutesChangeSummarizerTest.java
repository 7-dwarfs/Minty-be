package sevendwarfs.minty.minty.minutes.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class MinutesChangeSummarizerTest {

    private static final String ID = "11111111-1111-4111-8111-111111111111";
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    @DisplayName("구역에 문단이 늘면 구역 이름과 건수로 추가를 설명한다")
    void added() {
        // given
        JsonNode before = doc(heading("주요 결정 사항"), p("가"));
        JsonNode after = doc(heading("주요 결정 사항"), p("가"), p("나"));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("주요 결정 사항 1건 추가");
    }

    @Test
    @DisplayName("글이 바뀐 문단은 수정이고 없어진 문단은 삭제다")
    void modifiedAndRemoved() {
        // given
        JsonNode before = doc(heading("요약"), p("가"), p("나"), heading("실행 과제"), p("다"));
        JsonNode after = doc(heading("요약"), p("가2"), p("나"), heading("실행 과제"));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("요약 1건 수정, 실행 과제 1건 삭제");
    }

    @Test
    @DisplayName("글은 같고 하이라이트만 바뀌면 하이라이트 변경이다")
    void highlightOnly() {
        // given
        JsonNode before = doc(heading("요약"), p("가"));
        JsonNode after = mapper.readTree(before.toString().replace("\"text\":\"가\"",
                "\"text\":\"가\",\"marks\":[{\"type\":\"highlight\",\"attrs\":{\"color\":\"blue\"}}]"));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("하이라이트 변경");
    }

    @Test
    @DisplayName("의견 표시만 생기거나 없어진 것은 설명에 넣지 않고 구분할 수 없으면 문서 내용 수정이다")
    void commentMarkIgnored() {
        // given
        JsonNode before = doc(heading("요약"), p("가나다"));
        JsonNode after = doc(heading("요약"), mapper.readTree("""
                {"type":"paragraph","content":[
                  {"type":"text","text":"가"},
                  {"type":"text","text":"나","marks":[{"type":"comment","attrs":{"commentId":"%s"}}]},
                  {"type":"text","text":"다"}]}""".formatted(ID)));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("문서 내용 수정");
    }

    @Test
    @DisplayName("구역 제목 앞의 문단은 본문 구역으로 센다")
    void noSection() {
        // given
        JsonNode before = doc(p("가"));
        JsonNode after = doc(p("가"), p("나"));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("본문 1건 추가");
    }

    @Test
    @DisplayName("표는 행 단위로 비교해 실행 과제 행의 추가를 1건 추가로 설명한다")
    void tableRowAdded() {
        // given
        JsonNode before = doc(heading("실행 과제"), table(header(), row("홍길동", "점검")));
        JsonNode after = doc(heading("실행 과제"), table(header(), row("홍길동", "점검"), row("김민지", "시안")));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, after)).isEqualTo("실행 과제 1건 추가");
    }

    @Test
    @DisplayName("표의 행이 없어지면 삭제, 칸의 글이 바뀌면 수정이다")
    void tableRowRemovedAndModified() {
        // given
        JsonNode before = doc(heading("실행 과제"), table(header(), row("홍길동", "점검"), row("김민지", "시안")));
        JsonNode removed = doc(heading("실행 과제"), table(header(), row("홍길동", "점검")));
        JsonNode modified = doc(heading("실행 과제"), table(header(), row("홍길동", "배포"), row("김민지", "시안")));

        // when & then
        assertThat(MinutesChangeSummarizer.summarize(before, removed)).isEqualTo("실행 과제 1건 삭제");
        assertThat(MinutesChangeSummarizer.summarize(before, modified)).isEqualTo("실행 과제 1건 수정");
    }

    private String table(String... rows) {
        return "{\"type\":\"table\",\"content\":[" + String.join(",", rows) + "]}";
    }

    private String header() {
        return "{\"type\":\"tableRow\",\"content\":[" + cell("tableHeader", "담당자") + ","
                + cell("tableHeader", "할 일") + "]}";
    }

    private String row(String owner, String task) {
        return "{\"type\":\"tableRow\",\"content\":[" + cell("tableCell", owner) + ","
                + cell("tableCell", task) + "]}";
    }

    private String cell(String type, String text) {
        return "{\"type\":\"" + type + "\",\"content\":[" + p(text) + "]}";
    }

    private JsonNode doc(Object... blocks) {
        StringBuilder json = new StringBuilder("{\"type\":\"doc\",\"content\":[");
        for (int i = 0; i < blocks.length; i++) {
            json.append(i == 0 ? "" : ",").append(blocks[i]);
        }
        return mapper.readTree(json.append("]}").toString());
    }

    private String heading(String text) {
        return "{\"type\":\"heading\",\"attrs\":{\"level\":2},\"content\":[{\"type\":\"text\",\"text\":\"" + text
                + "\"}]}";
    }

    private String p(String text) {
        return "{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"" + text + "\"}]}";
    }
}
