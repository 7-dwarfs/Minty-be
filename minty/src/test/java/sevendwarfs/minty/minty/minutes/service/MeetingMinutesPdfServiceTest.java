package sevendwarfs.minty.minty.minutes.service;

import com.openhtmltopdf.extend.FSStream;
import com.openhtmltopdf.extend.FSStreamFactory;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.awt.geom.Point2D;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantNameDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesPdfService.PdfFile;
import sevendwarfs.minty.minty.minutes.support.MinutesSamples;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.START_AT;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;

@ExtendWith(MockitoExtension.class)
class MeetingMinutesPdfServiceTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final String EXTERNAL_HTML = """
            <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/>
            <link rel="stylesheet" href="http://example.com/a.css"/>
            <link rel="stylesheet" href="file:///etc/hosts"/>
            <style>@import url("https://example.com/b.css"); body { font-family: 'NanumGothic'; }
            p { background-image: url(http://example.com/bg.png); }</style></head>
            <body><p>외부 자원 차단</p><img src="https://example.com/x.png"/>
            <img src="http://example.com/y.png"/><img src="file:///etc/hosts"/></body></html>
            """;

    @Mock
    private MeetingMinutesService meetingMinutesService;

    private MeetingMinutesPdfService service() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        TemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return new MeetingMinutesPdfService(meetingMinutesService, engine, new MinutesPdfBlockConverter());
    }

    @Test
    @DisplayName("회의록 변환기가 만든 문서(제목·줄바꿈·글머리 목록·표)의 내용이 PDF에서 빠지지 않는다")
    void createPdf_generatedDocument() throws IOException {
        // given
        JsonNode items = MAPPER.readTree("""
                {
                  "summary": "첫째 줄 요약\\n둘째 줄 요약",
                  "purposes": ["목적 하나", "목적 둘"],
                  "discussions": ["논의 하나"],
                  "decisions": ["결정 하나"],
                  "openIssues": ["이슈 하나"],
                  "actionItems": [
                    {"task": "체크리스트 작성", "assignee": "김민수", "dueDate": "다음 주 화요일"},
                    {"task": "문서 정리", "assignee": null, "dueDate": null}
                  ],
                  "nextMeetings": [
                    {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"}
                  ]
                }
                """);
        JsonNode document = new MinutesTiptapConverter(MAPPER).convertToTiptap(items);
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, document));

        // when
        PdfFile file = service().createPdf(10L, 1L);
        String text = extractText(file.content());

        // then
        assertThat(new String(file.content(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(text).contains("핵심 회의 요약", "첫째 줄 요약", "둘째 줄 요약", "회의 목적", "목적 하나",
                "목적 둘", "논의 하나", "결정 하나", "이슈 하나", "실행 과제", "과제 내용", "담당자", "기한",
                "체크리스트 작성", "김민수", "다음 주 화요일", "문서 정리", "다음 회의 일정",
                "다음 주 금요일 오후 3시", "배포 결과 점검");
    }

    @Test
    @DisplayName("한글 회의명과 회의록으로 PDF를 만들고 글자를 뽑을 수 있다")
    void createPdf_success() throws IOException {
        // given
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED,
                        MAPPER.readTree(minutesDocument("핵심 요약"))));

        // when
        PdfFile file = service().createPdf(10L, 1L);
        String text = extractText(file.content());

        // then
        assertThat(new String(file.content(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(file.fileName()).isEqualTo("주간 회의_2026-12-15.pdf");
        assertThat(text).contains("주간 회의", "2026년 12월 15일 (화) 14:00 ~ 15:00", "회의실 A",
                "홍길동", "김철수", "핵심 요약",
                "수정됨 (홍길동)", "Minty 회의록 · 만든 시각");
    }

    @Test
    @DisplayName("공용 예시 문서(하이라이트 체크된 할 일 번호 목록)로 PDF를 만들고 글자를 뽑을 수 있다")
    void createPdf_sampleDocument() throws IOException {
        // given
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, readSample()));

        // when
        PdfFile file = service().createPdf(10L, 1L);
        String text = extractText(file.content());

        // then
        assertThat(text).contains("회의록 문서 예시", "세 번째 결정", "네 번째 결정", "완료한 과제 — 홍길동", "진행할 과제");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "MINTY_PDF_SAMPLE_DIR", matches = ".+")
    @DisplayName("환경 변수 MINTY_PDF_SAMPLE_DIR가 있을 때만 사람이 볼 샘플 PDF를 그 폴더에 쓴다")
    void writeSamplePdf() throws IOException {
        // given
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, readSample()));

        // when
        PdfFile file = service().createPdf(10L, 1L);

        // then
        Path directory = Path.of(System.getenv("MINTY_PDF_SAMPLE_DIR"));
        Files.createDirectories(directory);
        Files.write(directory.resolve("sample-meeting-minutes.pdf"), file.content());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "MINTY_PDF_SAMPLE_DIR", matches = ".+")
    @DisplayName("환경 변수 MINTY_PDF_SAMPLE_DIR가 있을 때만 여러 쪽 한글 문서와 표 샘플 PDF를 그 폴더에 쓴다")
    void writeLongSamplePdf() throws IOException {
        // given
        StringBuilder blocks = new StringBuilder();
        for (int i = 1; i <= 40; i++) {
            blocks.append("""
                    {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"안건 %d 논의"}]},
                    {"type":"paragraph","content":[
                    {"type":"text","text":"긴 문단입니다. 가나다라마바사아자차카타파하 "},
                    {"type":"text","text":"하이라이트 글","marks":[{"type":"highlight","attrs":{"color":"orange"}}]},
                    {"type":"text","text":" 와 "},
                    {"type":"text","text":"의견이 달린 글","marks":[{"type":"comment",
                    "attrs":{"commentId":"11111111-1111-4111-8111-111111111111"}}]},
                    {"type":"text","text":" 이후 이어지는 문장이 길어져서 줄바꿈이 여러 번 일어나도록 반복한다. "},
                    {"type":"text","text":"회의에서 논의한 내용을 자세히 풀어 쓴 문단으로 여러 쪽에 걸쳐 나타난다."}]},
                    """.formatted(i));
        }
        JsonNode document = MAPPER.readTree("""
                {"type":"doc","content":[
                {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"긴 회의록 샘플"}]},
                %s
                {"type":"table","content":[
                {"type":"tableRow","content":[
                {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"담당자"}]}]},
                {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"할 일"}]}]},
                {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"기한"}]}]}]},
                {"type":"tableRow","content":[
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"홍길동"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"API 명세 정리",
                "marks":[{"type":"highlight","attrs":{"color":"blue"}}]}]}]},
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"12월 20일"}]}]}]},
                {"type":"tableRow","content":[
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"김철수"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"PDF 출력 확인"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"12월 22일"}]}]}]}]},
                {"type":"taskList","content":[
                {"type":"taskItem","attrs":{"checked":true},"content":[
                {"type":"paragraph","content":[{"type":"text","text":"완료한 과제 — 홍길동"}]}]},
                {"type":"taskItem","attrs":{"checked":false},"content":[
                {"type":"paragraph","content":[{"type":"text","text":"진행할 과제 — 김철수"}]}]}]}
                ]}
                """.formatted(blocks));
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, document));

        // when
        PdfFile file = service().createPdf(10L, 1L);

        // then
        Path directory = Path.of(System.getenv("MINTY_PDF_SAMPLE_DIR"));
        Files.createDirectories(directory);
        Files.write(directory.resolve("sample-long-minutes.pdf"), file.content());
    }

    @Test
    @DisplayName("회의명 장소 이름에 XML에서 쓸 수 없는 문자가 있어도 PDF를 만들고 나머지 글자는 남는다")
    void createPdf_invalidXmlCharsInMeetingFields() throws IOException {
        // given
        ParticipantNameDTO host = new ParticipantNameDTO(100L, "홍\u0001길동");
        MeetingDTO meeting = new MeetingDTO(10L, "주간\u0001회의\u000B끝\uFFFE",
                MeetingStatus.ENDED.name(), START_AT, START_AT.plusHours(1), null, "본관\u0003 3층",
                "안건", host, List.of(new ParticipantDTO(100L, "홍\u0001길동", ParticipantRole.HOST.name(), START_AT),
                        new ParticipantDTO(101L, "김\u000C철수", ParticipantRole.ATTENDEE.name(), START_AT)));
        MinutesDTO minutes = new MinutesDTO(MinutesStatus.COMPLETED, MAPPER.readTree(minutesDocument()), 3,
                new ParticipantNameDTO(100L, "홍\u0001길동"), START_AT.plusHours(1), null, START_AT.plusHours(2), host);
        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willReturn(new MeetingMinutesResponseDTO(
                meeting, new TranscriptDTO(null, null), minutes, new ViewerDTO(100L, "홍길동", true, true)));

        // when
        PdfFile file = service().createPdf(10L, 1L);
        String text = extractText(file.content());

        // then
        assertThat(text).contains("주간회의끝", "본관 3층", "홍길동", "김철수", "수정됨 (홍길동)");
        assertThat(file.fileName()).startsWith("주간_회의_끝");
    }

    @Test
    @DisplayName("HTML이 들어 있는 회의록은 태그로 해석되지 않고 글자로 PDF에 나온다")
    void createPdf_htmlIsEscaped() throws IOException {
        // given
        JsonNode document = MAPPER.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"<img src=http://example.com/x.png> <script>alert(1)</script>"}]}]}
                """);
        MeetingMinutesPdfService service = service();
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, document));

        // when
        PdfFile file = service.createPdf(10L, 1L);
        String html = service.renderHtml(minutesView("주간 회의", MinutesStatus.COMPLETED, document).getMeeting(),
                minutesView("주간 회의", MinutesStatus.COMPLETED, document).getMinutes(),
                LocalDateTime.of(2026, 12, 15, 16, 0));

        // then
        assertThat(extractText(file.content()))
                .contains("<img src=http://example.com/x.png>", "<script>alert(1)</script>");
        assertThat(html).contains("&lt;img src=http://example.com/x.png&gt;").doesNotContain("<img", "<script");
    }

    @Test
    @DisplayName("회의록이 생성 중이거나 없으면 MINUTES_NOT_READY를 던진다")
    void createPdf_notReady() {
        // given
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.PROCESSING, null));
        given(meetingMinutesService.findMeetingMinutes(11L, 1L))
                .willReturn(minutesView("주간 회의", null, null));
        MeetingMinutesPdfService service = service();

        // when & then
        assertThatThrownBy(() -> service.createPdf(10L, 1L))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MinutesErrorCode.MINUTES_NOT_READY));
        assertThatThrownBy(() -> service.createPdf(11L, 1L))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MinutesErrorCode.MINUTES_NOT_READY));
    }

    @Test
    @DisplayName("완료됐지만 배포 전이면 MINUTES_NOT_PUBLISHED를 던진다")
    void createPdf_notPublished() {
        // given
        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willReturn(
                minutesView("주간 회의", MinutesStatus.COMPLETED, MAPPER.readTree(minutesDocument()), false));

        // when & then
        assertThatThrownBy(() -> service().createPdf(10L, 1L))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MinutesErrorCode.MINUTES_NOT_PUBLISHED));
    }

    @Test
    @DisplayName("하이라이트와 의견 표시는 그리지 않고 글은 남기며 색 이름이 달라도 PDF가 만들어진다")
    void createPdf_ignoresHighlightAndComment() throws IOException {
        // given
        JsonNode document = MAPPER.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                {"type":"text","text":"주황 글","marks":[{"type":"highlight","attrs":{"color":"orange"}}]},
                {"type":"text","text":"의견 글","marks":[{"type":"comment","attrs":{"commentId":"1"}}]}]}]}
                """);
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, document));

        // when
        PdfFile file = service().createPdf(10L, 1L);

        // then
        assertThat(extractText(file.content())).contains("주황 글", "의견 글");
    }

    @Test
    @DisplayName("긴 표 칸의 글은 빠짐없이 순서대로 남고 모든 글자가 여백 안에 있으며 표가 걸친 모든 쪽에 테두리가 있다")
    void createPdf_tableTextCompleteInsideMarginsWithBordersOnEachPage() throws IOException {
        // given
        StringBuilder longCell = new StringBuilder();
        for (int i = 1; i <= 1500; i++) {
            longCell.append("긴셀").append(i).append("끝 ");
        }
        JsonNode document = MAPPER.readTree("""
                {"type":"doc","content":[{"type":"table","content":[
                {"type":"tableRow","content":[
                {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"담당"}]}]},
                {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"내용"}]}]}]},
                {"type":"tableRow","content":[
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"홍길동"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"%s"}]}]}]},
                {"type":"tableRow","content":[
                {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"김철수"}]}]},
                {"type":"tableCell","content":[{"type":"paragraph"}]}]}]}]}
                """.formatted(longCell));
        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
                .willReturn(minutesView("주간 회의", MinutesStatus.COMPLETED, document));

        // when
        PdfFile file = service().createPdf(10L, 1L);
        String text = extractText(file.content());

        // then
        assertThat(text).contains("담당", "내용", "홍길동", "김철수");
        String normalized = text.replaceAll("\\d+\\s*/\\s*\\d+", "").replaceAll("\\s+", "");
        StringBuilder expected = new StringBuilder();
        for (int i = 1; i <= 1500; i++) {
            expected.append("긴셀").append(i).append("끝");
        }
        assertThat(normalized).contains(expected);
        try (PDDocument pdf = Loader.loadPDF(file.content())) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(1);
            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                PDRectangle box = pdf.getPage(page).getMediaBox();
                BodyBounds bounds = new BodyBounds(box);
                bounds.getText(pdf, page + 1);
                assertThat(bounds.outside()).as("쪽 %d의 여백 밖 글자", page + 1).isEmpty();
                assertThat(bounds.bodyGlyphs()).as("쪽 %d의 표 글자 수", page + 1).isPositive();
                BorderCounter borders = new BorderCounter(pdf.getPage(page));
                borders.processPage(pdf.getPage(page));
                assertThat(borders.lines()).as("쪽 %d의 테두리 선 수", page + 1).isPositive();
            }
        }
    }

    @Test
    @DisplayName("파일 이름에 쓸 수 없는 글자는 밑줄로 바꾸고 100자 이내로 자른다")
    void fileName_sanitized() {
        // given
        MeetingMinutesPdfService service = service();
        MeetingDTO unsafe = meeting("a/b\\c:d*e?f\"g<h>i|j\nk");
        MeetingDTO tooLong = meeting("가".repeat(300));
        MeetingDTO blank = meeting("   ");
        MeetingDTO bidi = meeting("회의\u202E표\u200B\u2028끝\u0085");

        // when & then
        assertThat(service.fileName(unsafe)).isEqualTo("a_b_c_d_e_f_g_h_i_j_k_2026-12-15.pdf");
        assertThat(service.fileName(tooLong)).hasSize(100).endsWith("_2026-12-15.pdf");
        assertThat(service.fileName(bidi)).isEqualTo("회의_표__끝__2026-12-15.pdf");
        assertThat(service.fileName(blank)).isEqualTo("회의록_2026-12-15.pdf");
    }

    @Test
    @DisplayName("서비스의 변환 설정은 http https file 자원을 한 번도 열지 않는다")
    void configuredBuilder_neverOpensExternalResources() throws IOException {
        // given
        CountingStreamFactory counter = new CountingStreamFactory();
        PdfRendererBuilder builder = service().configuredBuilder(EXTERNAL_HTML);
        builder.useProtocolsStreamImplementation(counter, "http", "https", "file");
        builder.toStream(new ByteArrayOutputStream());

        // when
        builder.run();

        // then
        assertThat(counter.opened()).isZero();
    }

    @Test
    @DisplayName("같은 HTML을 URI resolver 없이 변환하면 외부 자원을 열려고 하므로 위 검증이 의미가 있다")
    void plainBuilder_opensExternalResources() throws IOException {
        // given
        CountingStreamFactory counter = new CountingStreamFactory();
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.withHtmlContent(EXTERNAL_HTML, null);
        builder.useProtocolsStreamImplementation(counter, "http", "https", "file");
        builder.toStream(new ByteArrayOutputStream());

        // when
        builder.run();

        // then
        assertThat(counter.opened()).isPositive();
    }

    @Test
    @DisplayName("외부 주소가 들어 있는 HTML도 변환은 성공하고 본문은 남는다")
    void renderPdf_externalResourcesInHtml() throws IOException {
        // given & when
        byte[] pdf = service().renderPdf(EXTERNAL_HTML);

        // then
        assertThat(extractText(pdf)).contains("외부 자원 차단");
    }

    private static final class CountingStreamFactory implements FSStreamFactory {

        private final AtomicInteger opened = new AtomicInteger();

        @Override
        public FSStream getUrl(String url) {
            opened.incrementAndGet();
            return new FSStream() {
                @Override
                public InputStream getStream() {
                    return new ByteArrayInputStream(new byte[0]);
                }

                @Override
                public Reader getReader() {
                    return new StringReader("");
                }
            };
        }

        int opened() {
            return opened.get();
        }
    }

    private JsonNode readSample() {
        return MAPPER.readTree(MinutesSamples.DOCUMENT_JSON);
    }

    private static final class BodyBounds extends PDFTextStripper {

        private static final float MARGIN = 20 * 72 / 25.4f;
        private final PDRectangle box;
        private final List<String> outside = new ArrayList<>();
        private int bodyGlyphs;

        BodyBounds(PDRectangle box) {
            this.box = box;
        }

        void getText(PDDocument pdf, int page) throws IOException {
            setStartPage(page);
            setEndPage(page);
            getText(pdf);
        }

        @Override
        protected void writeString(String text, List<TextPosition> positions) {
            for (TextPosition p : positions) {
                if (p.getUnicode().isBlank()) {
                    continue;
                }
                float left = p.getXDirAdj();
                float right = left + p.getWidthDirAdj();
                float top = p.getYDirAdj() - p.getHeightDir();
                float bottom = p.getYDirAdj();
                boolean footer = bottom > box.getHeight() - MARGIN + 1;
                if (footer) {
                    if (!"0123456789/".contains(p.getUnicode()) || bottom > box.getHeight()) {
                        outside.add(p.getUnicode() + "@" + left + "," + bottom);
                    }
                    continue;
                }
                bodyGlyphs++;
                if (left < MARGIN - 1 || right > box.getWidth() - MARGIN + 1 || top < MARGIN - 1) {
                    outside.add(p.getUnicode() + "@" + left + "," + bottom);
                }
            }
        }

        List<String> outside() {
            return outside;
        }

        int bodyGlyphs() {
            return bodyGlyphs;
        }
    }

    private static final class BorderCounter extends PDFGraphicsStreamEngine {

        private final List<Point2D> points = new ArrayList<>();
        private int lines;

        BorderCounter(PDPage page) {
            super(page);
        }

        int lines() {
            return lines;
        }

        private void closePath(boolean stroke) {
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (Point2D p : points) {
                minX = Math.min(minX, p.getX());
                maxX = Math.max(maxX, p.getX());
                minY = Math.min(minY, p.getY());
                maxY = Math.max(maxY, p.getY());
            }
            if (!points.isEmpty() && (stroke || maxX - minX <= 2 || maxY - minY <= 2)) {
                lines++;
            }
            points.clear();
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            points.addAll(List.of(p0, p1, p2, p3));
        }

        @Override
        public void moveTo(float x, float y) {
            points.add(new Point2D.Float(x, y));
        }

        @Override
        public void lineTo(float x, float y) {
            points.add(new Point2D.Float(x, y));
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            points.add(new Point2D.Float(x3, y3));
        }

        @Override
        public void strokePath() {
            closePath(true);
        }

        @Override
        public void fillPath(int windingRule) {
            closePath(false);
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            closePath(true);
        }

        @Override
        public void endPath() {
            points.clear();
        }

        @Override
        public void clip(int windingRule) {
        }

        @Override
        public void closePath() {
        }

        @Override
        public Point2D getCurrentPoint() {
            return points.isEmpty() ? new Point2D.Float() : points.get(points.size() - 1);
        }

        @Override
        public void drawImage(PDImage pdImage) {
        }

        @Override
        public void shadingFill(COSName shadingName) {
        }
    }

    private String extractText(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private MeetingDTO meeting(String title) {
        ParticipantNameDTO host = new ParticipantNameDTO(100L, "홍길동");
        return new MeetingDTO(10L, title, MeetingStatus.ENDED.name(), START_AT, START_AT.plusHours(1),
                "회의실 A", null, "진행 상황 공유", host, List.of());
    }

    private MeetingMinutesResponseDTO minutesView(String title, MinutesStatus status, JsonNode content) {
        return minutesView(title, status, content, true);
    }

    private MeetingMinutesResponseDTO minutesView(String title, MinutesStatus status, JsonNode content,
            boolean published) {
        ParticipantNameDTO host = new ParticipantNameDTO(100L, "홍길동");
        MeetingDTO meeting = new MeetingDTO(10L, title, MeetingStatus.ENDED.name(), START_AT,
                START_AT.plusHours(1), "회의실 A", null, "진행 상황 공유", host,
                List.of(new ParticipantDTO(100L, "홍길동", ParticipantRole.HOST.name(), START_AT),
                        new ParticipantDTO(101L, "김철수", ParticipantRole.ATTENDEE.name(), START_AT)));
        MinutesDTO minutes = status == null ? new MinutesDTO(null, null, null, null, null, null, null, null)
                : new MinutesDTO(status, content, content == null ? null : 3,
                        content == null ? null : host, START_AT.plusHours(1), null,
                        published ? START_AT.plusHours(2) : null, published ? host : null);
        return new MeetingMinutesResponseDTO(meeting, new TranscriptDTO(null, null), minutes,
                new ViewerDTO(100L, "홍길동", true, true));
    }
}
