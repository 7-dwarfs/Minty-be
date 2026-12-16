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
import sevendwarfs.minty.minty.recording.dto.RecordingStartResponseDTO;
import sevendwarfs.minty.minty.recording.service.RecordingService;

/**
 * 회의 녹음을 시작하는 요청을 받습니다. 녹음 조각은 이 API가 준 입장권으로 /ws에서 받습니다.
 */
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Recording", description = "녹음 업로드 및 전사 결과 조회 API")
@RequiredArgsConstructor
public class MeetingRecordingController {

    private final RecordingService recordingService;

    @Operation(summary = "회의 녹음 시작 (녹음 WebSocket 입장권 발급)")
    @PostMapping("/{meetingId}/recordings")
    public ResponseEntity<ApiResponse<RecordingStartResponseDTO>> startRecording(
            @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId) {
        if (memberId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        RecordingStartResponseDTO response = recordingService.startRecording(meetingId, memberId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.of(HttpStatus.CREATED, response, ResponseMessage.SUCCESS));
    }
}
