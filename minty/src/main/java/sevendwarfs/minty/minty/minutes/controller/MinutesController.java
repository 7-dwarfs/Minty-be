package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.service.MinutesService;

/**
 * 회의록 조회, 수정, 재시도와 PDF 요청을 받습니다.
 */
@RequestMapping("/api/minutes")
@RestController
@Tag(name = "Minutes", description = "회의록 조회, 수정, 재시도 및 PDF 내보내기 API")
@RequiredArgsConstructor
public class MinutesController {
    private final MinutesService minutesService;

    @GetMapping("/{minutesId}")
    public ResponseEntity<ApiResponse<MinutesResponse>> findMinutes(
        @PathVariable long minutesId
    ) {
        MinutesResponse response = minutesService.findMinutes(minutesId);
        return ResponseEntity.ok(
            ApiResponse.of(HttpStatus.OK,
                response,
                ResponseMessage.SUCCESS)
        );
    }


    @Operation(summary = "AI 회의록 재생성 시도 API")
    @PostMapping("/retry/{meetingId}")
    public ResponseEntity<ApiResponse<MinutesResponse>> retry(@PathVariable long meetingId) {
        MinutesResponse response = minutesService.generate(meetingId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
