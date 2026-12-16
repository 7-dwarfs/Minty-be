package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.dto.MeetingRoomResponseDTO;
import sevendwarfs.minty.minty.meeting.service.MeetingRoomService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meeting-rooms")
@Tag(name = "Meeting")
public class MeetingRoomController {

    private final MeetingRoomService meetingRoomService;

    @Operation(summary = "회의실 목록 조회",
        description = "로그인 회원 소속의 회의실 목록을 조회합니다. 시간을 함께 보내면 그 시간의 예약 가능 여부를 알려 줍니다.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<MeetingRoomResponseDTO>>> findMeetingRooms(
        @Parameter(hidden = true) @AuthenticationPrincipal Long memberId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt) {
        List<MeetingRoomResponseDTO> response = meetingRoomService.findMeetingRooms(memberId, startAt, endAt);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
