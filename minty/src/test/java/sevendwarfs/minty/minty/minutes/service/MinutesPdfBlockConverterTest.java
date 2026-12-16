package sevendwarfs.minty.minty.minutes.service;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Kind;
import sevendwarfs.minty.minty.minutes.support.MinutesSamples;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinutesPdfBlockConverterTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final MinutesPdfBlockConverter converter = new MinutesPdfBlockConverter();

    @Test
    @DisplayName("공용 예시 문서의 모든 노드를 고정 종류의 블록으로 바꾼다")
    void convert_sampleDocument() throws IOException {
        // given
        JsonNode document = readSample();

        // when
        List<MinutesPdfBlock> blocks = converter.convert(document);

        // then
        assertThat(blocks).extracting(MinutesPdfBlock::kind).containsExactly(
                Kind.HEADING, Kind.HEADING, Kind.PARAGRAPH, Kind.PARAGRAPH, Kind.HEADING,
                Kind.BULLET_LIST, Kind.ORDERED_LIST, Kind.TASK_LIST, Kind.BLOCKQUOTE, Kind.RULE);
        assertThat(blocks.get(0).level()).isEqualTo(1);
        assertThat(blocks.get(4).level()).isEqualTo(3);
        assertThat(blocks.get(3).runs()).isEmpty();
    }

    @Test
    @DisplayName("글 조각은 굵게 기울임 밑줄 취소선만 고정 클래스로 갖고 하이라이트와 의견 표시는 글자만 남는다")
    void convert_runMarks() throws IOException {
        // given
        List<MinutesPdfBlock> blocks = converter.convert(readSample());

        // when
        List<MinutesPdfBlock.Run> runs = blocks.get(2).runs();

        // then
        assertThat(runs).extracting(MinutesPdfBlock.Run::cssClass).containsExactly(
                "b", "i", "u", "s", "", "", "", "");
        assertThat(runs.get(7).text()).isEqualTo(" 의견이 연결된 글");
    }

    @Test
    @DisplayName("번호 목록은 시작 번호를 유지하고 번호가 없으면 1이다")
    void convert_orderedListStart() throws IOException {
        // given
        List<MinutesPdfBlock> sample = converter.convert(readSample());
        List<MinutesPdfBlock> withoutStart = converter.convert(mapper.readTree("""
                {"type":"doc","content":[{"type":"orderedList","content":[{"type":"listItem","content":[
                {"type":"paragraph","content":[{"type":"text","text":"하나"}]}]}]}]}
                """));

        // when & then
        assertThat(sample.get(6).start()).isEqualTo(3);
        assertThat(sample.get(6).items()).hasSize(2);
        assertThat(withoutStart.get(0).start()).isEqualTo(1);
    }

    @Test
    @DisplayName("할 일 목록은 체크 여부를 항목마다 유지한다")
    void convert_taskChecked() throws IOException {
        // given
        List<MinutesPdfBlock> blocks = converter.convert(readSample());

        // when
        List<MinutesPdfBlock.Item> items = blocks.get(7).items();

        // then
        assertThat(items).extracting(MinutesPdfBlock.Item::checked).containsExactly(true, false);
    }

    @Test
    @DisplayName("줄바꿈 노드는 줄바꿈 글 조각이 된다")
    void convert_hardBreak() throws IOException {
        // given
        List<MinutesPdfBlock> blocks = converter.convert(readSample());

        // when
        MinutesPdfBlock quote = blocks.get(8);
        List<MinutesPdfBlock.Run> runs = quote.children().get(0).runs();

        // then
        assertThat(runs).extracting(MinutesPdfBlock.Run::lineBreak).containsExactly(false, true, false);
    }

    @Test
    @DisplayName("글에 들어 있는 HTML과 스크립트는 태그가 아니라 글자 그대로 남는다")
    void convert_htmlStaysText() throws IOException {
        // given
        JsonNode document = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"<img src=http://example.com/x> <script>alert(1)</script>"}]}]}
                """);

        // when
        List<MinutesPdfBlock> blocks = converter.convert(document);

        // then
        assertThat(blocks.get(0).runs()).hasSize(1);
        assertThat(blocks.get(0).runs().get(0).text())
                .isEqualTo("<img src=http://example.com/x> <script>alert(1)</script>");
        assertThat(blocks.get(0).runs().get(0).cssClass()).isEmpty();
    }

    @Test
    @DisplayName("XML에서 쓸 수 없는 제어 문자는 글에서 뺀다")
    void convert_stripsInvalidXmlChars() throws IOException {
        // given
        JsonNode document = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"가\\u0001나\\u000b다"}]}]}
                """);

        // when
        List<MinutesPdfBlock> blocks = converter.convert(document);

        // then
        assertThat(blocks.get(0).runs().get(0).text()).isEqualTo("가나다");
    }

    @Test
    @DisplayName("모르는 노드나 표시는 건너뛰지 않고 예외를 던진다")
    void convert_unknownThrows() throws IOException {
        // given
        JsonNode unknownNode = mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"image\"}]}");
        JsonNode unknownMark = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"a","marks":[{"type":"link"}]}]}]}
                """);

        // when & then
        assertThatThrownBy(() -> converter.convert(unknownNode)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> converter.convert(unknownMark)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("하이라이트는 색 이름이 무엇이든 무시하고 글자만 남긴다")
    void convert_highlightAnyColorIgnored() throws IOException {
        // given
        JsonNode document = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"주황","marks":[{"type":"highlight","attrs":{"color":"orange"}}]},
                {"type":"text","text":"청록","marks":[{"type":"highlight","attrs":{"color":"teal"}}]},
                {"type":"text","text":"없음","marks":[{"type":"highlight"}]}]}]}
                """);

        // when
        List<MinutesPdfBlock.Run> runs = converter.convert(document).get(0).runs();

        // then
        assertThat(runs).extracting(MinutesPdfBlock.Run::text).containsExactly("주황", "청록", "없음");
        assertThat(runs).extracting(MinutesPdfBlock.Run::cssClass).containsOnly("");
    }

    @Test
    @DisplayName("표는 줄과 칸으로 바뀌고 머리글 칸과 칸 병합 값을 유지한다")
    void convert_table() throws IOException {
        // given
        JsonNode document = mapper.readTree("""
                {"type":"doc","content":[{"type":"table","content":[
                {"type":"tableRow","content":[
                {"type":"tableHeader","attrs":{"colspan":2,"rowspan":1},"content":[
                {"type":"paragraph","content":[{"type":"text","text":"머리"}]}]}]},
                {"type":"tableRow","content":[
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"가"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph"}]}]}]}]}
                """);

        // when
        MinutesPdfBlock table = converter.convert(document).get(0);

        // then
        assertThat(table.kind()).isEqualTo(Kind.TABLE);
        assertThat(table.rows()).hasSize(2);
        assertThat(table.rows().get(0).cells().get(0).header()).isTrue();
        assertThat(table.rows().get(0).cells().get(0).colspan()).isEqualTo(2);
        assertThat(table.rows().get(1).cells()).extracting(MinutesPdfBlock.Cell::header).containsOnly(false);
        assertThat(table.rows().get(1).cells().get(0).blocks().get(0).runs().get(0).text()).isEqualTo("가");
    }

    @Test
    @DisplayName("표 안에 표의 줄이 아닌 노드나 잘못된 병합 값이 있으면 예외를 던진다")
    void convert_tableInvalidThrows() throws IOException {
        // given
        JsonNode badRow = mapper.readTree("""
                {"type":"doc","content":[{"type":"table","content":[{"type":"paragraph"}]}]}
                """);
        JsonNode badSpan = mapper.readTree("""
                {"type":"doc","content":[{"type":"table","content":[{"type":"tableRow","content":[
                {"type":"tableCell","attrs":{"colspan":0},"content":[{"type":"paragraph"}]}]}]}]}
                """);

        // when & then
        assertThatThrownBy(() -> converter.convert(badRow)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> converter.convert(badSpan)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("줄바꿈 노드에 모르는 표시가 있으면 예외를 던지고 허용된 표시는 받는다")
    void convert_hardBreakMarks() throws IOException {
        // given
        JsonNode unknown = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"hardBreak","marks":[{"type":"link"}]}]}]}
                """);
        JsonNode known = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"hardBreak","marks":[{"type":"bold"}]}]}]}
                """);

        // when & then
        assertThatThrownBy(() -> converter.convert(unknown)).isInstanceOf(IllegalStateException.class);
        assertThat(converter.convert(known).get(0).runs().get(0).lineBreak()).isTrue();
    }

    private JsonNode readSample() {
        return mapper.readTree(MinutesSamples.DOCUMENT_JSON);
    }
}
