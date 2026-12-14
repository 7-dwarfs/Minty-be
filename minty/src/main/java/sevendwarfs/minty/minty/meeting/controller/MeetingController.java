package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarResponseDTO;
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

    @Operation(summary = "캘린더 회의 조회")
    @GetMapping("/calendar")
    public ResponseEntity<ApiResponse<List<MeetingCalendarResponseDTO>>> getCalendar(
        @Valid @ModelAttribute MeetingCalendarRequestDTO request) {
        List<MeetingCalendarResponseDTO> response = meetingService.getCalendar(request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
