package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesGenerationService {

    private final MinutesRepository minutesRepository;
    private final MinutesRevisionRepository revisions;
    private final MinutesGenerationInput generationInput;
    private final MinutesContentValidator validator;
    private final ObjectMapper objectMapper;
    private final Clock koreaClock;

    /** 일반 항목·doc 본문 또는 검증 가능한 생성 성공 응답 객체를 전달한다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void complete(Long meetingId, JsonNode body) {
        saveCompleted(meetingId, generationInput.document(body));
    }

    /** JSON 문자열 전용 진입점. 파싱에 실패하면 INVALID_MINUTES_CONTENT로 거절한다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void completeJson(Long meetingId, String json) {
        complete(meetingId, generationInput.parseJson(json));
    }

    private void saveCompleted(Long meetingId, JsonNode document) {
        if (!validator.validate(document).isEmpty()) {
            // 최초 생성에는 연결할 의견이 없으므로 유효한 UUID라도 고아 앵커를 저장할 수 없다.
            throw new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "comment");
        }
        Minutes minutes = lockedMinutes(meetingId);
        if (minutes.getStatus() == MinutesStatus.COMPLETED) {
            acceptRepeatedResult(minutes, document);
            return;
        }
        String content = objectMapper.writeValueAsString(document);
        if (minutes.getStatus() == MinutesStatus.FAILED) {
            minutes.retryGeneration();
        }
        if (minutes.getStatus() == MinutesStatus.PENDING) {
            minutes.startProcessing();
        }
        minutes.completeGeneration(content);
        revisions.save(MinutesRevision.aiGenerated(minutes, content));
        minutesRepository.flush();
    }

    // 완료 문서는 다시 쓰지 않는다. 생성 측이 DB에 직접 완료한 원본과 같은 결과만 받아 최초 기록이 없을 때 DB 원문으로 보충한다.
    // 잠금 대기 중 다른 요청이 남긴 최초 기록을 읽어야 하므로 완료 진입점은 READ COMMITTED를 쓴다.
    private void acceptRepeatedResult(Minutes minutes, JsonNode document) {
        if (!isUntouchedOriginal(minutes) || !sameDocument(minutes.getContent(), document)) {
            throw alreadyCompleted();
        }
        int latest = revisions.findLatestRevisionNo(minutes.getId());
        if (latest == 0) {
            revisions.saveAndFlush(MinutesRevision.aiGenerated(minutes, minutes.getContent()));
            return;
        }
        MinutesRevision initial = latest == 1
                ? revisions.findByMinutesIdAndRevisionNo(minutes.getId(), 1).orElse(null) : null;
        if (initial == null || initial.getChangeType() != RevisionChangeType.AI_GENERATED
                || initial.getEditor() != null || !sameDocument(initial.getContent(), document)) {
            throw alreadyCompleted();
        }
    }

    // 버전·수정자·기록 전 수정·배포·실패 시각 중 하나라도 있으면 이미 사람이 바꾸었거나 비정상인 문서로 본다.
    private boolean isUntouchedOriginal(Minutes minutes) {
        return Objects.equals(minutes.getVersion(), 0) && minutes.getLastEditor() == null
                && minutes.getPendingHistorySince() == null && !minutes.isPublished()
                && minutes.getPublishedBy() == null && minutes.getFailedAt() == null;
    }

    private boolean sameDocument(String stored, JsonNode document) {
        if (stored == null || stored.isBlank()) {
            return false;
        }
        try {
            return objectMapper.readTree(stored).equals(document);
        } catch (JacksonException exception) {
            return false;
        }
    }

    @Transactional
    public void fail(Long meetingId) {
        Minutes minutes = lockedMinutes(meetingId);
        if (minutes.getStatus() == MinutesStatus.COMPLETED) {
            throw alreadyCompleted();
        }
        minutes.failGeneration(LocalDateTime.now(koreaClock).truncatedTo(ChronoUnit.MICROS));
        minutesRepository.flush();
    }

    private Minutes lockedMinutes(Long meetingId) {
        return minutesRepository.findLockedByMeetingId(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND));
    }

    private IllegalStateException alreadyCompleted() {
        return new IllegalStateException("이미 요약이 완료된 회의록입니다.");
    }
}
