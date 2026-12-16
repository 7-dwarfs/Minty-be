package sevendwarfs.minty.minty.overview.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.overview.dto.DashboardCardResponse;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import sevendwarfs.minty.minty.overview.dto.OverviewSort;
import sevendwarfs.minty.minty.overview.dto.PageResponse;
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

    // 세 목록 공통 선택 쿼리: sortBy·direction(둘 다 없으면 기본 순서), absentOnly(내 역할이 없는 회의만)
    // keyword(회의명·주최자·수락한 참여자 이름 부분 일치, 앞뒤 공백 제거, 공백뿐이면 검색하지 않음)
    @Operation(summary = "전체 회의 목록 조회")
    @GetMapping

    public ResponseEntity<ApiResponse<PageResponse<MeetingOverviewResponse>>> findMeetings(
        @AuthenticationPrincipal Long memberId, @RequestParam int page, @RequestParam int size,
        @RequestParam(required = false) String sortBy, @RequestParam(required = false) String direction,
        @RequestParam(defaultValue = "false") boolean absentOnly, @RequestParam(required = false) String keyword) {
        Pageable pageable = PageRequest.of(Math.max(page,0), Math.max(size,1));
        OverviewSort sort = OverviewSort.of(sortBy, direction);
        PageResponse<MeetingOverviewResponse> response =
            overviewService.findMeetings(memberId, pageable, sort, absentOnly, keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "내 회의 목록 조회")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PageResponse<MeetingOverviewResponse>>> findMyMeetings(
        @AuthenticationPrincipal Long id, @RequestParam int page, @RequestParam int size,
        @RequestParam(required = false) String sortBy, @RequestParam(required = false) String direction,
        @RequestParam(defaultValue = "false") boolean absentOnly, @RequestParam(required = false) String keyword) {
        Pageable pageable = PageRequest.of(Math.max(page,0), Math.max(size,1));
        OverviewSort sort = OverviewSort.of(sortBy, direction);
        PageResponse<MeetingOverviewResponse> response =
            overviewService.findMyMeetings(id, pageable, sort, absentOnly, keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "부서별 회의 목록 조회")
    // 부서는 요청 값으로 받지 않고 로그인 회원의 부서를 씁니다.
    @GetMapping("/department")
    public ResponseEntity<ApiResponse<PageResponse<MeetingOverviewResponse>>> findDepartmentMeetings(
        @AuthenticationPrincipal Long id, @RequestParam int page, @RequestParam int size,
        @RequestParam(required = false) String sortBy, @RequestParam(required = false) String direction,
        @RequestParam(defaultValue = "false") boolean absentOnly, @RequestParam(required = false) String keyword) {
        Pageable pageable = PageRequest.of(Math.max(page,0), Math.max(size,1));
        OverviewSort sort = OverviewSort.of(sortBy, direction);
        PageResponse<MeetingOverviewResponse> response =
            overviewService.findDepartmentMeetings(id, pageable, sort, absentOnly, keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }




    @Operation(summary = "회의 카드 조회")
    @GetMapping("/dashboard/card")
    public ResponseEntity<ApiResponse<List<DashboardCardResponse>>> findCardMeetings(
        @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        if (memberId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        List<DashboardCardResponse> response = overviewService.findCardMeetings(memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

}
