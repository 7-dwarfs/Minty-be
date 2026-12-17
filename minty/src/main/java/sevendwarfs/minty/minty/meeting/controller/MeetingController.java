package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.dto.InviteResponseRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingDetailResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequestDTO;
import sevendwarfs.minty.minty.meeting.service.MeetingInvitationService;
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
    private final MeetingInvitationService meetingInvitationService;

    @Operation(summary = "회의 예약")
    @PostMapping
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> createMeeting(
        @Valid @RequestBody MeetingCreateRequestDTO request,
        @AuthenticationPrincipal Long hostId //로그인 토큰(AuthenticationPrincipal 누가 요청했는지)
    ) {
        MeetingResponseDTO response = meetingService.createMeeting(request, hostId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.of(HttpStatus.CREATED, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "캘린더 회의 조회", description = "기간(from~to)에 걸친 내 회의(주최·참석)를 조회합니다. 취소된 회의는 빠집니다.")
    @GetMapping("/calendar")
    public ResponseEntity<ApiResponse<List<MeetingCalendarResponseDTO>>> getCalendar(
        @Valid @ModelAttribute MeetingCalendarRequestDTO request,
        @AuthenticationPrincipal Long memberId) {
        List<MeetingCalendarResponseDTO> response = meetingService.getCalendar(request, memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "참여자 일정 중복 조회",
        description = "로그인 회원과 memberIds의 회원 중 그 시간에 다른 회의가 있는 회원을 조회합니다. 없으면 빈 목록입니다.")
    @GetMapping("/participant-conflicts")
    public ResponseEntity<ApiResponse<List<MeetingParticipantConflictResponseDTO>>> findParticipantConflicts(
        @Valid @ModelAttribute MeetingParticipantConflictRequestDTO request,
        @AuthenticationPrincipal Long memberId) {
        List<MeetingParticipantConflictResponseDTO> response =
            meetingService.findParticipantConflicts(request, memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 상세 조회", description = "주최자와 초대에 응답 대기·수락한 참여자가 회의 정보와 참여자 목록을 조회합니다.")
    @GetMapping("/{meetingId}")
    public ResponseEntity<ApiResponse<MeetingDetailResponseDTO>> getMeetingDetail(
        @PathVariable Long meetingId,
        @AuthenticationPrincipal Long memberId) {
        MeetingDetailResponseDTO response = meetingService.getMeetingDetail(meetingId, memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 수정")
    @PatchMapping("/{meetingId}")
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> updateMeeting(
        @PathVariable Long meetingId, // 주소 경로(URL 주소 안에 들어 있는 값을 꺼내서 메서드 인자로 받는 어노테이션)
        @Valid @RequestBody MeetingUpdateRequestDTO request,
        @AuthenticationPrincipal Long memberId) {
        MeetingResponseDTO response = meetingService.updateMeeting(meetingId, request, memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 취소")
    @DeleteMapping("/{meetingId}")
    public ResponseEntity<Void> cancelMeeting(
        @PathVariable Long meetingId,
        @AuthenticationPrincipal Long memberId) {
        meetingService.cancelMeeting(meetingId, memberId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "회의 초대 응답", description = "초대받은 회원이 대기 중인 초대를 수락하거나 거절합니다.")
    @PatchMapping("/{meetingId}/invitation")
    public ResponseEntity<ApiResponse<Void>> respondToInvitation(
        @PathVariable Long meetingId,
        @Valid @RequestBody InviteResponseRequestDTO request,
        @AuthenticationPrincipal Long memberId) {
        meetingInvitationService.respondToInvitation(meetingId, memberId, request.getStatus());
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, null, ResponseMessage.SUCCESS));
    }
}
