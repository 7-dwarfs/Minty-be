package sevendwarfs.minty.minty.overview.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 홈과 회의 목록의 통합 조회 요청을 받습니다.
 */
@RequestMapping("/api/overview")
@RestController
@Tag(name = "Overview", description = "홈 및 회의 목록 통합 조회 API")
@RequiredArgsConstructor
public class OverviewController {
}
