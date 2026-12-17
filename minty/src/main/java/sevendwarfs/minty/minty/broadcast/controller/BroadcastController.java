package sevendwarfs.minty.minty.broadcast.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMeetingEndResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastRoomInfoResponseDTO;
import sevendwarfs.minty.minty.broadcast.service.BroadcastService;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.recording.service.RecordingStreamService;

/**
 * WebRTC 시그널링 메시지와 송출 관련 요청을 받습니다.
 */
@Slf4j
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Broadcast", description = "실시간 화면·음성 송출 API")
@RequiredArgsConstructor
public class BroadcastController {

    private final BroadcastService broadcastService;
    private final RecordingStreamService recordingStreamService;

    @Operation(summary = "실시간 회의실 입장 정보 조회")
    @GetMapping("/{meetingId}/room")
    public ResponseEntity<ApiResponse<BroadcastRoomInfoResponseDTO>> findRoomInfo(
            @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId) {
        if (memberId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        BroadcastRoomInfoResponseDTO response = broadcastService.findRoomInfo(meetingId, memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
    @Operation(summary = "실시간 회의실 종료 상태 변경")
    @PostMapping("/{meetingId}/end")
    public ResponseEntity<ApiResponse<BroadcastMeetingEndResponseDTO>> endMeeting(@PathVariable Long meetingId, @AuthenticationPrincipal Long memberId) {

        BroadcastMeetingEndResponseDTO response  =  broadcastService.endMeeting(meetingId,memberId);

        // 녹음종료가 실패해도 회의는 정상적으로 종료되도록 방어코딩
        try {
            recordingStreamService.closeMeetingRecordings(meetingId);

        } catch (RuntimeException e) {
            log.warn("녹음 종료 실패 meetingId={}", meetingId, e);
        }
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK,response,ResponseMessage.SUCCESS));

    }
}
