package sevendwarfs.minty.minty.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.dto.MeetingPlaceResponseDTO;
import sevendwarfs.minty.minty.meeting.service.MeetingPlaceService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meetings/places")
@Tag(name = "Meeting")
public class MeetingPlaceController {

    private final MeetingPlaceService meetingPlaceService;

    @Operation(summary = "외부 회의 장소 검색")
    @GetMapping
    public ResponseEntity<ApiResponse<List<MeetingPlaceResponseDTO>>> searchPlaces(
        @RequestParam("keyword") String keyword) {
        List<MeetingPlaceResponseDTO> response = meetingPlaceService.search(keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
