package sevendwarfs.minty.minty.recording.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 녹음 데이터 업로드와 전사 결과 조회 요청을 받습니다.
 */
@RequestMapping("/api/recordings")
@RestController
@Tag(name = "Recording", description = "녹음 업로드 및 전사 결과 조회 API")
@RequiredArgsConstructor
public class RecordingController {
}
