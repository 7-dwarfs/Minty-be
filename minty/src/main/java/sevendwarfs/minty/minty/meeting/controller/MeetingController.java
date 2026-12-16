package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequestDTO;
import sevendwarfs.minty.minty.meeting.service.MeetingService;

/**
 * 회의 예약, 입장, 종료 및 조회 요청을 받습니다.
 */
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Meeting", description = "회의 예약, 입장, 종료 및 조회 API")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    @Operation(summary = "회의 예약")
    @PostMapping
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> createMeeting(
        @Valid @RequestBody MeetingCreateRequestDTO request,
        @AuthenticationPrincipal Long hostId) {
        MeetingResponseDTO response = meetingService.createMeeting(request, hostId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.of(HttpStatus.CREATED, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 수정")
    @PatchMapping("/{meetingId}")
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> updateMeeting(
        @PathVariable Long meetingId,
        @Valid @RequestBody MeetingUpdateRequestDTO request) {
        MeetingResponseDTO response = meetingService.updateMeeting(meetingId, request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 취소")
    @DeleteMapping("/{meetingId}")
    public ResponseEntity<Void> cancelMeeting(@PathVariable Long meetingId) {
        meetingService.cancelMeeting(meetingId);
        return ResponseEntity.noContent().build();
    }
}
