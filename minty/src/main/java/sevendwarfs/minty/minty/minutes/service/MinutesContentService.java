package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PublishDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditHistoryDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.RestoreDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.SaveDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesComment;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesCommentRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesContentService {

    private final MinutesAccessService accessService;
    private final MinutesRepository minutesRepository;
    private final MinutesRevisionRepository revisions;
    private final MinutesCommentRepository comments;
    private final MinutesContentValidator validator;
    private final ObjectMapper objectMapper;
    private final Clock koreaClock;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SaveDTO updateContent(Long meetingId, Long memberId, Integer baseVersion, JsonNode content) {
        try {
            MeetingParticipant editor = accessService.getAccessibleParticipant(meetingId, memberId);
            Minutes minutes = writableMinutes(meetingId);
            return saveDocument(minutes, editor, baseVersion, content, RevisionChangeType.EDIT, null, null);
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RestoreDTO restore(Long meetingId, Long memberId, Integer revisionNo, Integer baseVersion) {
        try {
            MeetingParticipant editor = accessService.getAccessibleParticipant(meetingId, memberId);
            Minutes minutes = writableMinutes(meetingId);
            MinutesRevision revision = revisions.findByMinutesIdAndRevisionNo(minutes.getId(), revisionNo)
                    .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_REVISION_NOT_FOUND));
            JsonNode content = validator.withoutCommentMarks(objectMapper.readTree(revision.getContent()),
                    Set.copyOf(comments.findDeletedAnchorIds(minutes.getId())));
            SaveDTO saved = saveDocument(minutes, editor, baseVersion, content, RevisionChangeType.RESTORE,
                    revisionNo, null);
            return new RestoreDTO(saved.version(), saved.revisionNo(), saved.lastEditor(), saved.updatedAt(), content);
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EditHistoryDTO saveEditHistory(Long meetingId, Long memberId) {
        try {
            MeetingParticipant editor = accessService.getAccessibleParticipant(meetingId, memberId);
            Minutes minutes = writableMinutes(meetingId);
            int latest = ensureInitialRevision(minutes);
            if (minutes.getPendingHistorySince() == null || !sameParticipant(minutes.getLastEditor(), editor)) {
                return new EditHistoryDTO(latest, false);
            }
            int savedRevisionNo = savePendingHistoryRevision(minutes, latest);
            minutesRepository.clearPendingHistory(minutes.getId());
            return new EditHistoryDTO(savedRevisionNo, savedRevisionNo != latest);
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PublishDTO publish(Long meetingId, Long memberId, Integer baseVersion) {
        try {
            MeetingParticipant publisher = accessService.getAccessibleParticipant(meetingId, memberId);
            if (publisher.getRole() != ParticipantRole.HOST) {
                throw new MinutesException(MinutesErrorCode.MINUTES_PUBLISH_FORBIDDEN);
            }
            Minutes minutes = writableMinutes(meetingId);
            if (!Objects.equals(minutes.getVersion(), baseVersion)) {
                throw new MinutesException(MinutesErrorCode.MINUTES_EDIT_CONFLICT);
            }
            int latest = ensureInitialRevision(minutes);
            savePendingHistory(minutes, latest);
            minutes.publish(publisher, now());
            minutesRepository.flush();
            return new PublishDTO(minutes.getVersion(), minutes.getPublishedAt(),
                    MinutesParticipants.editor(minutes.getPublishedBy()));
        } catch (DataIntegrityViolationException exception) {
            throw MinutesConstraintErrors.translate(exception);
        }
    }

    // 접근 제어자를 package-private (private/public의 접근 제어자를 안 쓰는 형태)로 등록하여 같은 패키지(minutes.service)에서만 접근가능하게 한다.
    // 즉 회의록 서비스끼리만 쓰는 내부 도구로 둔다.
    // writableMinutes와 saveDocument는 같은 패키지(minutes.service)의 MinutesCommentService가 부른다.
    // 의견 등록도 "회의록을 잠가서 읽고, 저장하고, 기록을 남기는" 일이라서, 같은 코드를 두 번 쓰지 않고 MinutesContentService의 것을 빌려 쓴다.
    // 잠금 대기 중 끝난 편집 마침 기록 번호를 읽으려면 REPEATABLE READ가 아닌 READ COMMITTED여야 한다.
    Minutes writableMinutes(Long meetingId) {
        Minutes minutes = minutesRepository.findLockedByMeetingId(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND));
        requireReady(minutes);
        if (minutes.isPublished()) {
            throw new MinutesException(MinutesErrorCode.MINUTES_PUBLISHED);
        }
        return minutes;
    }

    SaveDTO saveDocument(Minutes minutes, MeetingParticipant editor, Integer baseVersion, JsonNode content,
            RevisionChangeType type, Integer restoredFrom, String newAnchor) {
        requireReady(minutes);
        JsonNode current = objectMapper.readTree(minutes.getContent());
        if (current.equals(content)) {
            validateAnchors(content, newAnchor, liveRoots(minutes));
            return response(minutes, ensureInitialRevision(minutes));
        }
        if (!Objects.equals(minutes.getVersion(), baseVersion)) {
            throw new MinutesException(MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        }
        List<MinutesComment> liveRoots = liveRoots(minutes);
        Set<String> anchors = validateAnchors(content, newAnchor, liveRoots);
        List<MinutesComment> unmarked = comments.findLiveThreads(liveRoots.stream()
                .filter(root -> !anchors.contains(root.getAnchorId())).toList());
        int latest = ensureInitialRevision(minutes);
        if (type != RevisionChangeType.EDIT || !sameParticipant(minutes.getLastEditor(), editor)) {
            latest = savePendingHistory(minutes, latest);
        }
        String json = objectMapper.writeValueAsString(content);
        LocalDateTime savedAt = now();
        minutes.revise(json, editor, savedAt);
        unmarked.forEach(comment -> comment.delete(savedAt));
        if (type == RevisionChangeType.EDIT) {
            minutesRepository.flush();
            return response(minutes, latest);
        }
        int revisionNo = latest + 1;
        if (type == RevisionChangeType.COMMENT) {
            JsonNode body = validator.withMergedText(validator.withoutCommentMarks(content, Set.of(newAnchor)));
            if (!body.equals(validator.withMergedText(current))) {
                revisions.save(MinutesRevision.edit(minutes, revisionNo, objectMapper.writeValueAsString(body),
                        editor));
                revisionNo++;
            }
        }
        MinutesRevision revision = type == RevisionChangeType.RESTORE
                ? MinutesRevision.restore(minutes, revisionNo, json, editor, restoredFrom)
                : MinutesRevision.comment(minutes, revisionNo, json, editor);
        revisions.save(revision);
        minutes.markHistorySaved();
        minutesRepository.flush();
        return response(minutes, revisionNo);
    }

    private int ensureInitialRevision(Minutes minutes) {
        int latest = revisions.findLatestRevisionNo(minutes.getId());
        if (latest > 0) {
            return latest;
        }
        minutes.markHistorySaved();
        revisions.saveAndFlush(MinutesRevision.aiGenerated(minutes, minutes.getContent()));
        return 1;
    }

    private int savePendingHistory(Minutes minutes, int latest) {
        if (minutes.getPendingHistorySince() == null) {
            return latest;
        }
        int savedRevisionNo = savePendingHistoryRevision(minutes, latest);
        minutes.markHistorySaved();
        return savedRevisionNo;
    }

    // 마지막 기록을 읽은 뒤에 기록을 넣는다. 회의록을 먼저 바꾸면 읽기 전 자동 flush로 버전이 두 번 오를 수 있다.
    private int savePendingHistoryRevision(Minutes minutes, int latest) {
        String historyContent = revisions.findByMinutesIdAndRevisionNo(minutes.getId(), latest)
                .map(MinutesRevision::getContent).orElse(null);
        if (historyContent != null
                && objectMapper.readTree(historyContent).equals(objectMapper.readTree(minutes.getContent()))) {
            return latest;
        }
        revisions.save(MinutesRevision.edit(minutes, latest + 1, minutes.getContent(), minutes.getLastEditor()));
        return latest + 1;
    }

    private boolean sameParticipant(MeetingParticipant left, MeetingParticipant right) {
        return left != null && right != null && Objects.equals(left.getId(), right.getId());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(koreaClock).truncatedTo(ChronoUnit.MICROS);
    }

    private List<MinutesComment> liveRoots(Minutes minutes) {
        return comments.findByMinutesIdAndParentIsNullAndDeletedAtIsNull(minutes.getId());
    }

    private Set<String> validateAnchors(JsonNode content, String newAnchor, List<MinutesComment> liveRoots) {
        Set<String> anchors = validator.validate(content);
        Set<String> allowed = new HashSet<>(liveRoots.stream().map(MinutesComment::getAnchorId).toList());
        if (newAnchor != null) {
            allowed.add(newAnchor);
            if (!anchors.contains(newAnchor)) {
                throw new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "comment");
            }
        }
        if (!allowed.containsAll(anchors)) {
            throw new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "comment");
        }
        return anchors;
    }

    private void requireReady(Minutes minutes) {
        if (minutes.getStatus() != MinutesStatus.COMPLETED) {
            throw new MinutesException(MinutesErrorCode.MINUTES_NOT_READY);
        }
    }

    private SaveDTO response(Minutes minutes, int revisionNo) {
        return new SaveDTO(minutes.getVersion(), revisionNo, MinutesParticipants.editor(minutes.getLastEditor()),
                minutes.getUpdatedAt());
    }
}
