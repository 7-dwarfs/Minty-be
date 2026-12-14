package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.service.MinutesGenerateService;

/**
 * AI 회의록 생성과 실패한 요약의 재시도 요청을 받습니다.
 */
@RequestMapping("/api/minutes")
@RestController
@Tag(name = "Minutes", description = "AI 회의록 요약 재시도 API")
@RequiredArgsConstructor
public class MinutesGenerateController {

    private final MinutesGenerateService minutesGenerateService;

    @Operation(summary = "AI 회의록 생성 (실패한 경우 재시도)")
    @PostMapping("/retry/{meetingId}")
    public ResponseEntity<ApiResponse<MinutesResponse>> retry(@PathVariable long meetingId) {
        MinutesResponse response = minutesGenerateService.generate(meetingId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
