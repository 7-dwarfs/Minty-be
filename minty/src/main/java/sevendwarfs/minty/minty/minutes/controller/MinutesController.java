package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회의록 조회, 수정, 재시도와 PDF 요청을 받습니다.
 */
@RequestMapping("/api/minutes")
@RestController
@Tag(name = "Minutes", description = "회의록 조회, 수정, 재시도 및 PDF 내보내기 API")
@RequiredArgsConstructor
public class MinutesController {
}
