package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회의 예약, 입장, 종료 및 조회 요청을 받습니다.
 */
@RequestMapping("/api/meetings")
@RestController
@Tag(name = "Meeting", description = "회의 예약, 입장, 종료 및 조회 API")
@RequiredArgsConstructor
public class MeetingController {
}
