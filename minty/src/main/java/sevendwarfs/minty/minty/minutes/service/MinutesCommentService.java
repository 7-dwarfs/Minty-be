package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentCreateRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentResponseDTO.CreatedDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentResponseDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesComment;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesCommentRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesCommentService {

    private final MinutesAccessService accessService;
    private final MinutesRepository minutesRepository;
    private final MinutesCommentRepository comments;
    private final MinutesContentService contentService;
    private final MinutesContentValidator validator;
    private final ObjectMapper objectMapper;
    private final Clock koreaClock;

    public List<MinutesCommentResponseDTO> findComments(Long meetingId, Long memberId) {
        AccessibleMeeting access = accessService.findAccessibleMeeting(meetingId, memberId);
        Minutes minutes = findMinutes(meetingId);
        List<MinutesComment> roots = comments
                .findByMinutesIdAndParentIsNullAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(minutes.getId());
        Map<Long, List<MinutesComment>> replies = roots.isEmpty() ? Map.of()
                : comments.findReplies(roots.stream().map(MinutesComment::getId).toList()).stream()
                        .collect(Collectors.groupingBy(reply -> reply.getParent().getId()));
        return roots.stream().map(root -> toDTO(root, access, replies.getOrDefault(root.getId(), List.of()))).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreatedDTO createComment(Long meetingId, Long memberId, MinutesCommentCreateRequestDTO request) {
        try {
            AccessibleMeeting access = accessService.findAccessibleMeeting(meetingId, memberId);
            Minutes minutes = contentService.writableMinutes(meetingId);
            String anchorId = UUID.fromString(request.getAnchorId()).toString();
            if (comments.existsByMinutesIdAndAnchorId(minutes.getId(), anchorId)) {
                throw new MinutesException(MinutesErrorCode.MINUTES_COMMENT_DUPLICATED);
            }
            var saved = contentService.saveDocument(minutes, access.loginParticipant(), request.getBaseVersion(),
                    request.getContent(), RevisionChangeType.COMMENT, null, anchorId);
            MinutesComment comment = MinutesComment.root(minutes, access.loginParticipant(), anchorId,
                    validator.quotedText(request.getContent(), anchorId), request.getBody());
            comments.saveAndFlush(comment);
            return new CreatedDTO(toDTO(comment, access, List.of()), saved.version(), saved.revisionNo(),
                    saved.lastEditor(), saved.updatedAt());
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    @Transactional
    public MinutesCommentResponseDTO createReply(Long meetingId, Long memberId, Long commentId, String body) {
        AccessibleMeeting access = accessService.findAccessibleMeeting(meetingId, memberId);
        Minutes minutes = contentService.writableMinutes(meetingId);
        MinutesComment parent = findActiveComment(minutes, commentId);
        requireRoot(parent);
        MinutesComment reply = MinutesComment.reply(minutes, access.loginParticipant(), parent, body);
        comments.saveAndFlush(reply);
        return toDTO(reply, access, List.of());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteComment(Long meetingId, Long memberId, Long commentId) {
        try {
            AccessibleMeeting access = accessService.findAccessibleMeeting(meetingId, memberId);
            Minutes minutes = contentService.writableMinutes(meetingId);
            MinutesComment comment = findActiveComment(minutes, commentId);
            requireAuthor(comment, access);
            if (comment.getParent() != null) {
                comment.delete(LocalDateTime.now(koreaClock));
                comments.flush();
                return;
            }
            LocalDateTime deletedAt = LocalDateTime.now(koreaClock);
            comments.findLiveThreads(List.of(comment)).forEach(thread -> thread.delete(deletedAt));
            JsonNode document = validator.withoutCommentMarks(objectMapper.readTree(minutes.getContent()),
                    Set.of(comment.getAnchorId()));
            contentService.saveDocument(minutes, access.loginParticipant(), minutes.getVersion(), document,
                    RevisionChangeType.EDIT, null, null);
            comments.flush();
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    private Minutes findMinutes(Long meetingId) {
        return minutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND));
    }

    private MinutesComment findActiveComment(Minutes minutes, Long commentId) {
        return comments.findByIdAndMinutesId(commentId, minutes.getId()).filter(c -> c.getDeletedAt() == null)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_COMMENT_NOT_FOUND));
    }

    private void requireRoot(MinutesComment comment) {
        if (comment.getParent() != null) {
            throw new MinutesException(MinutesErrorCode.INVALID_INPUT);
        }
    }

    private void requireAuthor(MinutesComment comment, AccessibleMeeting access) {
        if (!comment.getAuthor().getId().equals(access.loginParticipant().getId())) {
            throw new MinutesException(MinutesErrorCode.MINUTES_COMMENT_FORBIDDEN);
        }
    }

    private MinutesCommentResponseDTO toDTO(MinutesComment comment, AccessibleMeeting access,
            List<MinutesComment> replies) {
        return new MinutesCommentResponseDTO(comment.getId(), comment.getAnchorId(), comment.getQuotedText(),
                comment.getDeletedAt() == null ? comment.getContent() : null,
                MinutesParticipants.editor(access.participants(), comment.getAuthor().getId()),
                comment.getCreatedAt(), comment.getUpdatedAt(), comment.getDeletedAt() != null,
                comment.getAuthor().getId().equals(access.loginParticipant().getId()),
                replies.stream().map(reply -> toDTO(reply, access, List.of())).toList());
    }
}
