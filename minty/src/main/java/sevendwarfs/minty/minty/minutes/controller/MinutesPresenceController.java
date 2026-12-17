package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesPresenceRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PresenceDTO;
import sevendwarfs.minty.minty.minutes.service.MinutesPresenceService;

@Tag(name = "회의록 편집 현황", description = "함께 편집 중인 참여자의 위치 표시")
@RestController
@RequestMapping("/api/meetings/{meetingId}/minutes/presence")
@RequiredArgsConstructor
public class MinutesPresenceController {

    private final MinutesPresenceService presenceService;

    @Operation(summary = "내 편집 위치 알리고 다른 참여자의 편집 위치 받기")
    @PostMapping
    public ResponseEntity<ApiResponse<List<PresenceDTO>>> heartbeat(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody MinutesPresenceRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK,
                presenceService.heartbeat(meetingId, memberId, request), ResponseMessage.SUCCESS));
    }
}
