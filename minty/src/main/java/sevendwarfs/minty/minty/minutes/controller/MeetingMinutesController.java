package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesService;

@Tag(name = "회의록", description = "회의 정보·회의 내용·회의록 열람")
@RestController
@RequestMapping("/api/meetings")
@RequiredArgsConstructor
public class MeetingMinutesController {

    private final MeetingMinutesService meetingMinutesService;

    @Operation(summary = "회의록 조회")
    @GetMapping("/{meetingId}/minutes")
    public ResponseEntity<ApiResponse<MeetingMinutesResponseDTO>> findMeetingMinutes(
            @PathVariable Long meetingId,
            // TODO(#21): Spring Security 적용 후 @AuthenticationPrincipal로 교체
            @RequestHeader("X-Member-Id") Long loginMemberId) {
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(meetingId, loginMemberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
