package sevendwarfs.minty.minty.overview.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.overview.dto.DashboardCardResponse;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import sevendwarfs.minty.minty.overview.service.OverviewService;

import java.util.List;

/**
 * 홈과 회의 목록의 통합 조회 요청을 받습니다.
 */
@RequestMapping("/api/overview")
@RestController
@Tag(name = "Overview", description = "홈 및 회의 목록 통합 조회 API")
@RequiredArgsConstructor
public class OverviewController {

    private final OverviewService overviewService;


    @Operation(summary = "회의 카드 조회")
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<List<DashboardCardResponse>>> findCardMeetings(
        @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        if (memberId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        List<DashboardCardResponse> response = overviewService.findCardMeetings(memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

}
