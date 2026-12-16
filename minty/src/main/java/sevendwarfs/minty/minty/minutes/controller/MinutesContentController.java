package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesContentUpdateRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesPublishRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesRestoreRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PublishDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditHistoryDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.RestoreDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.RevisionDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.SaveDTO;
import sevendwarfs.minty.minty.minutes.service.MinutesContentService;
import sevendwarfs.minty.minty.minutes.service.MinutesRevisionService;

@Tag(name = "회의록 문서", description = "회의록 저장, 수정 기록, 배포")
@RestController
@RequestMapping("/api/meetings/{meetingId}/minutes")
@RequiredArgsConstructor
public class MinutesContentController {

    private final MinutesContentService contentService;
    private final MinutesRevisionService revisionService;

    @Operation(summary = "회의록 문서 저장")
    @PatchMapping
    public ResponseEntity<ApiResponse<SaveDTO>> updateContent(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody MinutesContentUpdateRequestDTO request) {
        return ok(contentService.updateContent(meetingId, memberId, request.getBaseVersion(), request.getContent()));
    }

    @Operation(summary = "회의록 히스토리 조회")
    @GetMapping("/revisions")
    public ResponseEntity<ApiResponse<HistoryDTO>> findRevisions(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Integer before, @RequestParam(defaultValue = "30") int size) {
        return ok(revisionService.findRevisions(meetingId, memberId, before, size));
    }

    @Operation(summary = "회의록 수정 기록과 비교 문서 조회")
    @GetMapping("/revisions/{revisionNo}")
    public ResponseEntity<ApiResponse<RevisionDTO>> findRevision(@PathVariable Long meetingId,
            @PathVariable Integer revisionNo, @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Integer compareTo) {
        return ok(revisionService.findRevision(meetingId, memberId, revisionNo, compareTo));
    }

    @Operation(summary = "편집을 마치며 저장한 수정을 수정 기록으로 남기기")
    @PostMapping("/revisions")
    public ResponseEntity<ApiResponse<EditHistoryDTO>> saveEditHistory(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId) {
        return ok(contentService.saveEditHistory(meetingId, memberId));
    }

    @Operation(summary = "회의록 배포 (호스트만, 되돌릴 수 없음)")
    @PostMapping("/publish")
    public ResponseEntity<ApiResponse<PublishDTO>> publish(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody MinutesPublishRequestDTO request) {
        return ok(contentService.publish(meetingId, memberId, request.getBaseVersion()));
    }

    @Operation(summary = "회의록 되돌리기")
    @PostMapping("/revisions/{revisionNo}/restore")
    public ResponseEntity<ApiResponse<RestoreDTO>> restore(@PathVariable Long meetingId,
            @PathVariable Integer revisionNo, @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody MinutesRestoreRequestDTO request) {
        return ok(contentService.restore(meetingId, memberId, revisionNo, request.getBaseVersion()));
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(T data) {
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, data, ResponseMessage.SUCCESS));
    }
}
