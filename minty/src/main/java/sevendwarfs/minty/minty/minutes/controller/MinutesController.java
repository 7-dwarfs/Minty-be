package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.service.MinutesService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 회의록 조회, 수정, 재시도와 PDF 요청을 받습니다.
 */
@RequestMapping("/api/minutes")
@RestController
@Tag(name = "Minutes", description = "회의록 조회, 수정, 재시도 및 PDF 내보내기 API")
@RequiredArgsConstructor
public class MinutesController {
    private final MinutesService minutesService;
    private final JsonMapper jsonMapper;

    @GetMapping("/{minutesId}")
    public ResponseEntity<ApiResponse<MinutesResponse>> findMinutes(
        @PathVariable long minutesId
    ) {
        String rawContent = minutesService.findContent(minutesId);
        JsonNode content = rawContent == null ? null : jsonMapper.readTree(rawContent);
        MinutesResponse response = MinutesResponse.of(content);
        return ResponseEntity.ok(
            ApiResponse.of(HttpStatus.OK,
                response,
                ResponseMessage.SUCCESS)
        );
    }
}
