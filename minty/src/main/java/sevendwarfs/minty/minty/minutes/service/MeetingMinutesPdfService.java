package sevendwarfs.minty.minty.minutes.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;

import static sevendwarfs.minty.minty.minutes.service.MinutesPdfBlockConverter.xmlSafe;

/**
 * 배포된 회의록을 회의 정보와 함께 PDF로 만듭니다.
 * 조회와 권한 확인은 읽기 전용 트랜잭션인 MeetingMinutesService가 끝내고, 시간이 걸리는 렌더링은 트랜잭션 밖에서 합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingMinutesPdfService {

    static final String TEMPLATE = "pdf/meeting-minutes";
    static final String FONT_PATH = "/fonts/NanumGothic-Regular.ttf";
    static final String FONT_FAMILY = "NanumGothic";
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Locale KOREAN = Locale.KOREAN;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E) HH:mm", KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", KOREAN);
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm", KOREAN);
    private static final int MAX_FILE_NAME_LENGTH = 100;
    private static final String DEFAULT_TITLE = "회의록";
    private static final String UNSAFE_FILE_CHARS = "[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}\\u2028\\u2029]";

    private final MeetingMinutesService meetingMinutesService;
    private final TemplateEngine templateEngine;
    private final MinutesPdfBlockConverter blockConverter;

    public record PdfFile(String fileName, byte[] content) {
    }

    public PdfFile createPdf(Long meetingId, Long loginMemberId) {
        MeetingMinutesResponseDTO minutesView = meetingMinutesService.findMeetingMinutes(meetingId, loginMemberId);
        MinutesDTO minutes = minutesView.getMinutes();
        if (minutes == null || minutes.getStatus() != MinutesStatus.COMPLETED || minutes.getContent() == null) {
            throw new MinutesException(MinutesErrorCode.MINUTES_NOT_READY);
        }
        if (minutes.getPublishedAt() == null) {
            throw new MinutesException(MinutesErrorCode.MINUTES_NOT_PUBLISHED);
        }
        MeetingDTO meeting = minutesView.getMeeting();
        String html = renderHtml(meeting, minutes, LocalDateTime.now(KST));
        byte[] pdf = renderPdf(html);
        // 회의록 내용은 로그에 남기지 않는다.
        log.info("회의 기록 PDF를 만들었습니다. meetingId={}, bytes={}", meetingId, pdf.length);
        return new PdfFile(fileName(meeting), pdf);
    }

    String renderHtml(MeetingDTO meeting, MinutesDTO minutes, LocalDateTime createdAt) {
        List<MinutesPdfBlock> blocks = blockConverter.convert(minutes.getContent());
        Context context = new Context(KOREAN);
        // 템플릿에 들어가는 사용자 문자열은 모두 XML 안전 문자만 남긴다(제어 문자가 있으면 변환이 깨짐).
        context.setVariable("title", xmlSafe(titleOf(meeting)));
        context.setVariable("dateTimeText", dateTimeText(meeting));
        context.setVariable("placeText", xmlSafe(placeText(meeting)));
        context.setVariable("hostName", xmlSafe(meeting.getHost() == null ? "-" : meeting.getHost().getName()));
        context.setVariable("participantsText", xmlSafe(participantsText(meeting.getParticipants())));
        context.setVariable("blocks", blocks);
        context.setVariable("editedText", xmlSafe(editedText(minutes)));
        context.setVariable("footerText", "Minty 회의록 · 만든 시각 " + STAMP.format(createdAt));
        return templateEngine.process(TEMPLATE, context);
    }

    byte[] renderPdf(String html) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = configuredBuilder(html);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("PDF를 만들지 못했습니다.", exception);
        }
    }

    PdfRendererBuilder configuredBuilder(String html) {
        // fast mode는 openhtmltopdf 1.2.x의 기본값이라 따로 켜지 않는다.
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useUriResolver(PdfResourcePolicy.RESOLVER);
        builder.useFont(() -> openFont(), FONT_FAMILY);
        // base URI를 주지 않는다: 상대 주소가 어디로도 풀리지 않게 한다.
        builder.withHtmlContent(html, null);
        return builder;
    }

    private InputStream openFont() {
        InputStream font = MeetingMinutesPdfService.class.getResourceAsStream(FONT_PATH);
        if (font == null) {
            throw new IllegalStateException("PDF 글꼴 파일을 찾을 수 없습니다.");
        }
        return font;
    }

    String fileName(MeetingDTO meeting) {
        String date = meeting.getStartAt() == null ? "" : "_" + FILE_DATE.format(meeting.getStartAt());
        String suffix = date + ".pdf";
        String base = titleOf(meeting).replaceAll(UNSAFE_FILE_CHARS, "_").strip();
        if (base.isEmpty()) {
            base = DEFAULT_TITLE;
        }
        int maxBase = MAX_FILE_NAME_LENGTH - suffix.length();
        if (base.codePointCount(0, base.length()) > maxBase) {
            base = base.substring(0, base.offsetByCodePoints(0, maxBase));
        }
        return base + suffix;
    }

    private String titleOf(MeetingDTO meeting) {
        String title = meeting.getTitle();
        return title == null || title.isBlank() ? DEFAULT_TITLE : title;
    }

    private String dateTimeText(MeetingDTO meeting) {
        LocalDateTime start = meeting.getStartAt();
        if (start == null) {
            return "-";
        }
        LocalDateTime end = meeting.getEndAt();
        if (end == null) {
            return DATE_TIME.format(start);
        }
        String endText = end.toLocalDate().equals(start.toLocalDate()) ? TIME.format(end) : DATE_TIME.format(end);
        return DATE_TIME.format(start) + " ~ " + endText;
    }

    private String placeText(MeetingDTO meeting) {
        String place = meeting.getRoomName() != null ? meeting.getRoomName() : meeting.getLocation();
        return place == null || place.isBlank() ? "-" : place;
    }

    private String participantsText(List<ParticipantDTO> participants) {
        if (participants == null || participants.isEmpty()) {
            return "-";
        }
        return participants.stream().map(ParticipantDTO::getName).collect(Collectors.joining(", "));
    }

    private String editedText(MinutesDTO minutes) {
        if (minutes.getLastEditor() == null) {
            return null;
        }
        String time = minutes.getUpdatedAt() == null ? "" : " " + STAMP.format(minutes.getUpdatedAt());
        return "수정됨 (" + minutes.getLastEditor().getName() + ")" + time;
    }
}
