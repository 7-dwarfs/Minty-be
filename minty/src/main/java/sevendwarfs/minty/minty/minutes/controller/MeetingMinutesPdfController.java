package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesPdfService;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesPdfService.PdfFile;

@Tag(name = "회의록", description = "회의 정보·회의 내용·회의록 열람")
@RestController
@RequestMapping("/api/meetings")
@RequiredArgsConstructor
public class MeetingMinutesPdfController {

    private static final String PDF_FORMAT = "pdf";

    private final MeetingMinutesPdfService meetingMinutesPdfService;

    // 실패 응답은 JSON이라 클라이언트는 Accept를 지정하지 않거나 */*로 보내야 한다.
    @Operation(summary = "회의록 PDF 내려받기")
    @GetMapping("/{meetingId}/minutes/export")
    public ResponseEntity<byte[]> downloadMeetingMinutesPdf(
            @PathVariable Long meetingId,
            @RequestParam(required = false) String format,
            @AuthenticationPrincipal Long loginMemberId) {
        if (!PDF_FORMAT.equals(format)) {
            throw new MinutesException(MinutesErrorCode.INVALID_INPUT);
        }
        PdfFile file = meetingMinutesPdfService.createPdf(meetingId, loginMemberId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                // 개인 회의 내용이라 중간 캐시에 남기지 않는다.
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }
}
