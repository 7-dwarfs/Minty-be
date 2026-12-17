package sevendwarfs.minty.minty.recording.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.recording.service.TranscriptService;
import sevendwarfs.minty.minty.recording.service.TranscriptSubmissionService;

/**
 * 회의 전사(STT)를 다시 변환하는 요청을 받습니다. 전사 결과는 회의록 열람 API가 함께 돌려줍니다.
 */
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Transcript", description = "회의 전사 다시 변환 API")
@RequiredArgsConstructor
public class MeetingTranscriptController {

    private final TranscriptService transcriptService;
    private final TranscriptSubmissionService submissionService;

    @Operation(summary = "실패한 회의 전사 다시 변환 (호스트만)")
    @PostMapping("/{meetingId}/transcripts/retry")
    public ResponseEntity<ApiResponse<Void>> retryTranscripts(
            @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId) {
        if (memberId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        transcriptService.retryFailedTranscripts(meetingId, memberId).forEach(submissionService::submitRecording);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, null, ResponseMessage.SUCCESS));
    }
}
