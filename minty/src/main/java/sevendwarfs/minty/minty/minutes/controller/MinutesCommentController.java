package sevendwarfs.minty.minty.minutes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentBodyRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentCreateRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentResponseDTO.CreatedDTO;
import sevendwarfs.minty.minty.minutes.service.MinutesCommentService;

@Tag(name = "회의록 의견", description = "의견과 답글 관리")
@RestController
@RequestMapping("/api/meetings/{meetingId}/minutes/comments")
@RequiredArgsConstructor
public class MinutesCommentController {

    private final MinutesCommentService commentService;

    @Operation(summary = "회의록 의견 목록 조회")
    @GetMapping
    public ResponseEntity<ApiResponse<List<MinutesCommentResponseDTO>>> findComments(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId) {
        return response(HttpStatus.OK, commentService.findComments(meetingId, memberId));
    }

    @Operation(summary = "회의록 문서에 의견 등록")
    @PostMapping
    public ResponseEntity<ApiResponse<CreatedDTO>> createComment(@PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody MinutesCommentCreateRequestDTO request) {
        return response(HttpStatus.CREATED, commentService.createComment(meetingId, memberId, request));
    }

    @Operation(summary = "의견 답글 등록")
    @PostMapping("/{commentId}/replies")
    public ResponseEntity<ApiResponse<MinutesCommentResponseDTO>> createReply(@PathVariable Long meetingId,
            @PathVariable Long commentId, @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody MinutesCommentBodyRequestDTO request) {
        return response(HttpStatus.CREATED,
                commentService.createReply(meetingId, memberId, commentId, request.getBody()));
    }

    @Operation(summary = "내 의견 삭제 (원 의견이면 스레드 전체와 문서의 표시)")
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long meetingId, @PathVariable Long commentId,
            @AuthenticationPrincipal Long memberId) {
        commentService.deleteComment(meetingId, memberId, commentId);
        return ResponseEntity.noContent().build();
    }

    private <T> ResponseEntity<ApiResponse<T>> response(HttpStatus status, T data) {
        return ResponseEntity.status(status).body(ApiResponse.of(status, data, ResponseMessage.SUCCESS));
    }
}
