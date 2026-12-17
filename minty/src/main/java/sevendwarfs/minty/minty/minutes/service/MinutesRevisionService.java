package sevendwarfs.minty.minty.minutes.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.CompareDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryItemDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryKind;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.RevisionDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesComment;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesCommentRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository.RevisionMeta;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesRevisionService {

    // 시각 구간의 열린 끝. MySQL DATETIME 범위 안의 값이다.
    private static final LocalDateTime EARLIEST = LocalDateTime.of(1000, 1, 1, 0, 0);
    private static final LocalDateTime LATEST = LocalDateTime.of(9999, 12, 31, 23, 59, 59);

    private final MinutesAccessService accessService;
    private final MinutesRepository minutesRepository;
    private final MinutesRevisionRepository revisions;
    private final MinutesCommentRepository comments;
    private final ObjectMapper objectMapper;

    public HistoryDTO findRevisions(Long meetingId, Long memberId, Integer before, int size) {
        var access = accessService.findAccessibleMeeting(meetingId, memberId);
        Minutes minutes = findMinutes(meetingId);
        if (size < 1 || size > 100 || (before != null && before < 1)) {
            throw new MinutesException(MinutesErrorCode.INVALID_INPUT);
        }
        List<RevisionMeta> all = revisions.findMetas(minutes.getId());
        List<Version> versions = new ArrayList<>();
        int versionNo = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).changeType() != RevisionChangeType.COMMENT) {
                versions.add(new Version(all.get(i), ++versionNo, i));
            }
        }
        versions.sort(Comparator.comparing((Version version) -> version.meta().createdAt()).reversed()
                .thenComparing(Comparator.comparingInt((Version version) -> version.meta().revisionNo()).reversed()));
        Integer current = versions.isEmpty() ? null : versions.getFirst().meta().revisionNo();

        int start = 0;
        LocalDateTime until = LATEST;
        if (before != null) {
            start = -1;
            for (int i = 0; i < versions.size() && start < 0; i++) {
                RevisionMeta meta = versions.get(i).meta();
                if (meta.revisionNo().equals(before) || meta.revisionNo() < before) {
                    start = meta.revisionNo().equals(before) ? i + 1 : i;
                    until = meta.createdAt();
                }
            }
            if (start < 0) {
                return new HistoryDTO(List.of(), false);
            }
        }
        List<Version> page = versions.subList(start, Math.min(start + size, versions.size()));
        boolean full = page.size() == size;
        LocalDateTime after = full ? page.getLast().meta().createdAt() : EARLIEST;
        LocalDateTime publishedAt = minutes.getPublishedAt();

        Map<Integer, String> bodies = bodies(minutes.getId(), all, page);
        List<MeetingParticipant> participants = access.participants();
        List<Entry> entries = new ArrayList<>();
        for (Version version : page) {
            RevisionMeta meta = version.meta();
            entries.add(new Entry(new HistoryItemDTO(HistoryKind.VERSION, version.versionNo(), meta.revisionNo(),
                    meta.revisionNo().equals(current), meta.changeType(), null, null,
                    MinutesParticipants.editor(participants, meta.editorId()), meta.createdAt(),
                    summary(all, version.index(), bodies)), meta.createdAt(), 1, meta.revisionNo()));
        }
        addCommentEntries(entries, comments.findCreatedBetween(minutes.getId(), after, until), participants);
        if (publishedAt != null && publishedAt.isBefore(until) && !publishedAt.isBefore(after)) {
            entries.add(new Entry(new HistoryItemDTO(HistoryKind.PUBLISH, versionNo, null, null, null, null, null,
                    MinutesParticipants.editor(participants, minutes.getPublishedBy().getId()), publishedAt, null),
                    publishedAt, 0, 0));
        }
        entries.sort(Comparator.comparing(Entry::at).reversed().thenComparingInt(Entry::rank)
                .thenComparing(Comparator.comparingLong(Entry::order).reversed()));
        boolean hasMore = full && (start + size < versions.size()
                || comments.existsByMinutesIdAndCreatedAtLessThanEqual(minutes.getId(), after)
                || publishedAt != null && publishedAt.isBefore(after));
        return new HistoryDTO(entries.stream().map(Entry::item).toList(), hasMore);
    }

    private Map<Integer, String> bodies(Long minutesId, List<RevisionMeta> all, List<Version> page) {
        Set<Integer> numbers = new HashSet<>();
        for (Version version : page) {
            if (version.meta().changeType() != RevisionChangeType.AI_GENERATED && version.index() > 0) {
                numbers.add(version.meta().revisionNo());
                numbers.add(all.get(version.index() - 1).revisionNo());
            }
        }
        if (numbers.isEmpty()) {
            return Map.of();
        }
        Map<Integer, String> bodies = new HashMap<>();
        revisions.findByMinutesIdAndRevisionNoIn(minutesId, numbers)
                .forEach(revision -> bodies.put(revision.getRevisionNo(), revision.getContent()));
        return bodies;
    }

    private void addCommentEntries(List<Entry> entries, List<MinutesComment> comments,
            List<MeetingParticipant> participants) {
        for (MinutesComment comment : comments) {
            boolean root = comment.getParent() == null;
            MinutesComment origin = root ? comment : comment.getParent();
            boolean quoted = comment.getDeletedAt() == null && origin.getDeletedAt() == null;
            entries.add(new Entry(new HistoryItemDTO(root ? HistoryKind.COMMENT : HistoryKind.REPLY, null, null, null,
                    null, comment.getId(), quoted ? origin.getQuotedText() : null,
                    MinutesParticipants.editor(participants, comment.getAuthor().getId()), comment.getCreatedAt(),
                    null), comment.getCreatedAt(), 2, comment.getId()));
        }
    }

    private String summary(List<RevisionMeta> all, int index, Map<Integer, String> bodies) {
        if (all.get(index).changeType() == RevisionChangeType.AI_GENERATED || index == 0) {
            return null;
        }
        return MinutesChangeSummarizer.summarize(objectMapper.readTree(bodies.get(all.get(index - 1).revisionNo())),
                objectMapper.readTree(bodies.get(all.get(index).revisionNo())));
    }

    private record Version(RevisionMeta meta, int versionNo, int index) {
    }

    private record Entry(HistoryItemDTO item, LocalDateTime at, int rank, long order) {
    }

    public RevisionDTO findRevision(Long meetingId, Long memberId, Integer revisionNo, Integer compareTo) {
        var access = accessService.findAccessibleMeeting(meetingId, memberId);
        Long minutesId = findMinutes(meetingId).getId();
        MinutesRevision revision = findRevision(minutesId, revisionNo);
        if (compareTo != null && (compareTo < 1 || compareTo >= revisionNo)) {
            throw new MinutesException(MinutesErrorCode.INVALID_INPUT);
        }
        Integer comparisonNo = compareTo == null ? revisionNo > 1 ? revisionNo - 1 : null : compareTo;
        CompareDTO comparison = null;
        if (comparisonNo != null) {
            MinutesRevision previous = findRevision(minutesId, comparisonNo);
            comparison = new CompareDTO(previous.getRevisionNo(), objectMapper.readTree(previous.getContent()));
        }
        Long editorId = revision.getEditor() == null ? null : revision.getEditor().getId();
        return new RevisionDTO(revision.getRevisionNo(), revision.getChangeType(),
                MinutesParticipants.editor(access.participants(), editorId), revision.getCreatedAt(),
                objectMapper.readTree(revision.getContent()), comparison);
    }

    private Minutes findMinutes(Long meetingId) {
        return minutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND));
    }

    private MinutesRevision findRevision(Long minutesId, Integer revisionNo) {
        return revisions.findByMinutesIdAndRevisionNo(minutesId, revisionNo)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_REVISION_NOT_FOUND));
    }
}
