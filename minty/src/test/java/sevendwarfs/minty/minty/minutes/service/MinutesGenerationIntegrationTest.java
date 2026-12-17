package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.generationResponse;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.generationResponseJson;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.with;

/**
 * 생성 측이 회의록을 DB에 직접 완료한 뒤의 최초 기록 보충과 같은 생성 결과의 재수신을 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class MinutesGenerationIntegrationTest {

    private static final String ONE_LINE_SUMMARY = "자료 보관 절차 점검 회의";
    private static final String ALREADY_COMPLETED = "이미 요약이 완료된 회의록입니다.";

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private MinutesGenerationService generationService;
    @Autowired
    private MinutesContentService contentService;
    @Autowired
    private MinutesRevisionService revisionService;
    @Autowired
    private MeetingMinutesService queryService;
    @Autowired
    private MinutesRevisionRepository revisions;
    @Autowired
    private ObjectMapper mapper;

    private TransactionTemplate transaction;
    private JsonNode response;
    private JsonNode generated;
    // 생성 측이 직접 저장한 원문. 다시 직렬화한 입력과 구별하려고 키 순서를 바꾼다.
    private String directRaw;

    @BeforeEach
    void setUp() throws IOException {
        transaction = new TransactionTemplate(transactionManager);
        response = generationResponse(mapper);
        generated = response.path("data").path("content");
        directRaw = "{\"content\":" + mapper.writeValueAsString(generated.path("content")) + ",\"type\":\"doc\"}";
    }

    @Test
    @DisplayName("직접 저장된 완료 문서는 조회만으로 기록을 만들지 않고 첫 편집 직전에 DB 원문을 최초 기록으로 한 번만 남긴다")
    void directSave_firstEditSeedsOriginalOnce() {
        // given
        Fixture direct = directSaved();
        State saved = state(direct);

        // when
        var query = queryService.findMeetingMinutes(direct.meetingId(), direct.memberId());
        var history = revisionService.findRevisions(direct.meetingId(), direct.memberId(), null, 30);

        // then
        assertThat(state(direct)).isEqualTo(saved);
        assertThat(query.getMinutes().getContent()).isEqualTo(generated);
        assertThat(query.getMinutes().getVersion()).isZero();
        assertThat(query.getViewer().isCanEdit()).isTrue();
        assertThat(history.items()).isEmpty();
        assertError(() -> revisionService.findRevision(direct.meetingId(), direct.memberId(), 1, null),
                MinutesErrorCode.MINUTES_REVISION_NOT_FOUND);

        // when
        var first = contentService.updateContent(direct.meetingId(), direct.memberId(), 0, document("첫 편집"));
        State afterFirst = state(direct);
        var second = contentService.updateContent(direct.meetingId(), direct.memberId(), 1, document("두 번째 편집"));
        var finished = contentService.saveEditHistory(direct.meetingId(), direct.memberId());
        State afterSecond = state(direct);

        // then
        assertThat(first.version()).isEqualTo(1);
        assertThat(first.revisionNo()).isEqualTo(1);
        assertThat(afterFirst.revisions()).hasSize(1);
        RevisionRow initial = afterFirst.revisions().getFirst();
        assertThat(initial.changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(initial.editorId()).isNull();
        assertThat(initial.content()).isEqualTo(directRaw);
        assertThat(afterFirst.document().oneLineSummary()).isEqualTo(ONE_LINE_SUMMARY);
        assertThat(second.version()).isEqualTo(2);
        assertThat(second.revisionNo()).isEqualTo(1);
        assertThat(finished.revisionNo()).isEqualTo(2);
        assertThat(afterSecond.revisions()).extracting(RevisionRow::changeType)
                .containsExactly(RevisionChangeType.AI_GENERATED, RevisionChangeType.EDIT);
        assertThat(afterSecond.revisions().getFirst()).isEqualTo(initial);
        assertThat(afterSecond.document().oneLineSummary()).isEqualTo(ONE_LINE_SUMMARY);
        assertThat(revisionService.findRevision(direct.meetingId(), direct.memberId(), 1, null).content())
                .isEqualTo(generated);
    }

    @ParameterizedTest
    @ValueSource(strings = {"response-node", "response-json", "doc-node", "doc-json"})
    @DisplayName("직접 저장된 원본과 같은 생성 결과가 오면 문서는 그대로 두고 DB 원문으로 최초 기록 하나만 보충한다")
    void complete_afterDirectSaveSeedsInitialRevision(String mode) {
        // given
        Fixture direct = directSaved();
        State saved = state(direct);

        // when
        completeWith(direct, mode);
        State seeded = state(direct);
        completeWith(direct, mode);
        State repeated = state(direct);
        var edited = contentService.updateContent(direct.meetingId(), direct.memberId(), 0, document("편집"));

        // then
        assertThat(seeded.document()).isEqualTo(saved.document());
        assertThat(seeded.revisions()).hasSize(1);
        RevisionRow initial = seeded.revisions().getFirst();
        assertThat(initial.revisionNo()).isEqualTo(1);
        assertThat(initial.changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(initial.editorId()).isNull();
        assertThat(initial.content()).isEqualTo(directRaw).isNotEqualTo(mapper.writeValueAsString(generated));
        assertThat(repeated).isEqualTo(seeded);
        assertThat(edited.version()).isEqualTo(1);
        assertThat(edited.revisionNo()).isEqualTo(1);
        assertThat(state(direct).revisions()).containsExactly(initial);
    }

    @Test
    @DisplayName("#50이 먼저 저장한 뒤 같은 성공 응답을 다시 받으면 본문·버전·수정 시각·최초 기록을 바꾸지 않고 무시한다")
    void complete_repeatedSuccessResponseIsIgnored() throws IOException {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING, null, null);
        generationService.complete(generating.meetingId(), response);
        State completed = state(generating);

        // when
        generationService.complete(generating.meetingId(), response);
        generationService.completeJson(generating.meetingId(), generationResponseJson());
        generationService.complete(generating.meetingId(), generated);

        // then
        assertThat(completed.document().status()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(completed.document().version()).isZero();
        assertThat(completed.document().lastEditorId()).isNull();
        assertThat(completed.revisions()).hasSize(1);
        assertThat(completed.revisions().getFirst().content()).isEqualTo(completed.document().content());
        assertThat(state(generating)).isEqualTo(completed);
    }

    @ParameterizedTest
    @ValueSource(strings = {"different-after-own-save", "different-after-direct-save", "edited", "edited-back",
            "history-saved", "published", "direct-save-editor", "direct-save-failed-at",
            "history-edit-type", "history-different-content", "history-extra"})
    @DisplayName("다른 결과, 편집·배포된 문서, 비정상 이력에 생성 결과가 오면 기존처럼 거절하고 아무것도 바꾸지 않는다")
    void complete_rejectsChangedOrAbnormal(String scenario) {
        // given
        Fixture target = prepare(scenario);
        JsonNode input = scenario.startsWith("different") ? document("다른 생성 결과") : response;
        State before = state(target);

        // when & then
        assertThatThrownBy(() -> generationService.complete(target.meetingId(), input))
                .isInstanceOf(IllegalStateException.class).hasMessage(ALREADY_COMPLETED);
        assertThat(state(target)).isEqualTo(before);
    }

    @Test
    @DisplayName("완료 문서의 실패 처리는 #50 저장과 직접 저장 모두 거절하고 상태·본문·한 줄 요약을 유지한다")
    void fail_keepsCompletedMinutes() {
        // given
        Fixture own = createFixture(MinutesStatus.PROCESSING, null, null);
        generationService.complete(own.meetingId(), response);
        Fixture direct = directSaved();
        State ownBefore = state(own);
        State directBefore = state(direct);

        // when & then
        assertThatThrownBy(() -> generationService.fail(own.meetingId()))
                .isInstanceOf(IllegalStateException.class).hasMessage(ALREADY_COMPLETED);
        assertThatThrownBy(() -> generationService.fail(direct.meetingId()))
                .isInstanceOf(IllegalStateException.class).hasMessage(ALREADY_COMPLETED);
        assertThat(state(own)).isEqualTo(ownBefore);
        assertThat(state(direct)).isEqualTo(directBefore);
        assertThat(directBefore.document().oneLineSummary()).isEqualTo(ONE_LINE_SUMMARY);
    }

    @Test
    @DisplayName("직접 저장된 문서에 같은 결과가 동시에 여러 번 와도 최초 기록은 하나만 생기고 문서는 그대로다")
    void complete_concurrentRepeatsAfterDirectSave() throws InterruptedException {
        // given
        Fixture direct = directSaved();
        State saved = state(direct);
        List<Runnable> actions = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            actions.add(() -> generationService.complete(direct.meetingId(), response));
        }

        // when
        List<Throwable> errors = concurrently(actions);

        // then
        assertThat(errors).isEmpty();
        State after = state(direct);
        assertThat(after.document()).isEqualTo(saved.document());
        assertThat(after.revisions()).hasSize(1);
        assertThat(after.revisions().getFirst().changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(after.revisions().getFirst().content()).isEqualTo(directRaw);
    }

    @Test
    @DisplayName("처리 중 문서에 같은 결과가 동시에 오면 하나만 완료·최초 기록을 저장하고 나머지는 무시한다")
    void complete_concurrentFirstSave() throws InterruptedException {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING, null, null);
        List<Runnable> actions = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            actions.add(() -> generationService.complete(generating.meetingId(), response));
        }

        // when
        List<Throwable> errors = concurrently(actions);

        // then
        assertThat(errors).isEmpty();
        State after = state(generating);
        assertThat(after.document().status()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(after.document().version()).isZero();
        assertThat(mapper.readTree(after.document().content())).isEqualTo(generated);
        assertThat(after.revisions()).hasSize(1);
        assertThat(after.revisions().getFirst().content()).isEqualTo(after.document().content());
    }

    @Test
    @DisplayName("직접 저장된 문서에 생성 결과와 첫 편집이 동시에 와도 DB 원문의 최초 기록은 하나이고 편집은 보존된다")
    void complete_concurrentWithFirstEdit() throws InterruptedException {
        // given
        Fixture direct = directSaved();
        JsonNode edited = document("동시에 들어온 편집");
        List<Runnable> actions = List.of(
                () -> generationService.complete(direct.meetingId(), response),
                () -> contentService.updateContent(direct.meetingId(), direct.memberId(), 0, edited));

        // when
        List<Throwable> errors = concurrently(actions);

        // then
        // 편집이 먼저 끝나면 버전 1 문서가 되어 생성 결과를 기존 정책대로 거절한다.
        assertThat(errors).allSatisfy(error -> assertThat(error)
                .isInstanceOf(IllegalStateException.class).hasMessage(ALREADY_COMPLETED));
        assertThat(errors).hasSizeLessThanOrEqualTo(1);
        State after = state(direct);
        assertThat(mapper.readTree(after.document().content())).isEqualTo(edited);
        assertThat(after.document().version()).isEqualTo(1);
        assertThat(after.document().oneLineSummary()).isEqualTo(ONE_LINE_SUMMARY);
        assertThat(after.revisions()).hasSize(1);
        assertThat(after.revisions().getFirst().changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(after.revisions().getFirst().content()).isEqualTo(directRaw);
    }

    private void completeWith(Fixture target, String mode) {
        switch (mode) {
            case "response-node" -> generationService.complete(target.meetingId(), response);
            case "response-json" -> generationService.completeJson(target.meetingId(), response.toString());
            case "doc-node" -> generationService.complete(target.meetingId(), generated);
            case "doc-json" -> generationService.completeJson(target.meetingId(), generated.toString());
            default -> throw new IllegalArgumentException("알 수 없는 입력 형식");
        }
    }

    private Fixture prepare(String scenario) {
        switch (scenario) {
            case "different-after-direct-save", "direct-save-editor", "direct-save-failed-at", "history-edit-type",
                    "history-different-content", "history-extra" -> {
                Fixture direct = directSaved();
                transaction.executeWithoutResult(status -> breakDirectSave(direct, scenario));
                return direct;
            }
            default -> {
                Fixture own = createFixture(MinutesStatus.PROCESSING, null, null);
                generationService.complete(own.meetingId(), response);
                editOwnSave(own, scenario);
                return own;
            }
        }
    }

    private void editOwnSave(Fixture own, String scenario) {
        switch (scenario) {
            case "edited", "edited-back" -> {
                contentService.updateContent(own.meetingId(), own.memberId(), 0, document("편집"));
                if (scenario.equals("edited-back")) {
                    contentService.updateContent(own.meetingId(), own.memberId(), 1, generated);
                }
            }
            case "history-saved" -> {
                contentService.updateContent(own.meetingId(), own.memberId(), 0, document("편집"));
                contentService.saveEditHistory(own.meetingId(), own.memberId());
            }
            case "published" -> contentService.publish(own.meetingId(), own.memberId(), 0);
            default -> {
            }
        }
    }

    // 직접 저장 경로에서 생길 수 있는 사람의 흔적이나 어긋난 기록을 테스트용으로 만든다.
    private void breakDirectSave(Fixture direct, String scenario) {
        Minutes minutes = entityManager.find(Minutes.class, direct.minutesId());
        MeetingParticipant editor = entityManager.find(MeetingParticipant.class, direct.participantId());
        switch (scenario) {
            case "direct-save-editor" -> with(minutes, "lastEditor", editor);
            case "direct-save-failed-at" -> with(minutes, "failedAt", LocalDateTime.of(2026, 12, 14, 10, 0));
            case "history-edit-type" -> entityManager.persist(MinutesRevision.edit(minutes, 1, directRaw, editor));
            case "history-different-content" -> entityManager.persist(
                    MinutesRevision.aiGenerated(minutes, mapper.writeValueAsString(document("다른 원본"))));
            case "history-extra" -> {
                entityManager.persist(MinutesRevision.aiGenerated(minutes, directRaw));
                entityManager.persist(MinutesRevision.edit(minutes, 2, directRaw, editor));
            }
            default -> {
            }
        }
    }

    private List<Throwable> concurrently(List<Runnable> actions) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(actions.size());
        CountDownLatch ready = new CountDownLatch(actions.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (Runnable action : actions) {
                Callable<Void> task = () -> {
                    ready.countDown();
                    start.await();
                    action.run();
                    return null;
                };
                futures.add(executor.submit(task));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Throwable> errors = new ArrayList<>();
            for (Future<Void> future : futures) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (ExecutionException exception) {
                    errors.add(exception.getCause());
                } catch (TimeoutException exception) {
                    errors.add(exception);
                }
            }
            return errors;
        } finally {
            executor.shutdownNow();
        }
    }

    // #72의 생성 서비스처럼 본문·한 줄 요약을 채워 완료 상태로 바로 저장하고 수정 기록은 남기지 않는다.
    private Fixture directSaved() {
        return createFixture(MinutesStatus.COMPLETED, directRaw, ONE_LINE_SUMMARY);
    }

    private Fixture createFixture(MinutesStatus minutesStatus, String content, String oneLineSummary) {
        return transaction.execute(status -> {
            String code = UUID.randomUUID().toString();
            var member = member(code, "홍길동", null, MemberStatus.ACTIVE);
            entityManager.persist(member);
            var meeting = meeting(member, code.substring(0, 12));
            entityManager.persist(meeting);
            var participant = participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED);
            entityManager.persist(participant);
            var minutes = with(minutes(meeting, minutesStatus, content, null), "oneLineSummary", oneLineSummary);
            entityManager.persist(minutes);
            entityManager.flush();
            return new Fixture(meeting.getId(), member.getId(), participant.getId(), minutes.getId());
        });
    }

    private State state(Fixture target) {
        return transaction.execute(status -> {
            entityManager.clear();
            Minutes minutes = entityManager.find(Minutes.class, target.minutesId());
            var document = new DocumentRow(minutes.getStatus(), minutes.getContent(), minutes.getOneLineSummary(),
                    minutes.getVersion(), minutes.getUpdatedAt(), id(minutes.getLastEditor()),
                    minutes.getPendingHistorySince(), minutes.getPublishedAt(), id(minutes.getPublishedBy()),
                    minutes.getFailedAt());
            List<RevisionRow> rows = entityManager.createQuery(
                            "select r from MinutesRevision r where r.minutes.id = :minutesId order by r.revisionNo",
                            MinutesRevision.class)
                    .setParameter("minutesId", target.minutesId())
                    .getResultStream()
                    .map(revision -> new RevisionRow(revision.getId(), revision.getRevisionNo(),
                            revision.getChangeType(), id(revision.getEditor()), revision.getContent(),
                            revision.getCreatedAt()))
                    .toList();
            assertThat(revisions.findLatestRevisionNo(target.minutesId())).isEqualTo(rows.size());
            return new State(document, rows);
        });
    }

    private Long id(MeetingParticipant participant) {
        return participant == null ? null : participant.getId();
    }

    private JsonNode document(String text) {
        var doc = mapper.createObjectNode().put("type", "doc");
        doc.putArray("content").addObject().put("type", "paragraph")
                .putArray("content").addObject().put("type", "text").put("text", text);
        return doc;
    }

    private void assertError(Runnable action, MinutesErrorCode error) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(MinutesException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(error));
    }

    private record Fixture(Long meetingId, Long memberId, Long participantId, Long minutesId) {
    }

    private record State(DocumentRow document, List<RevisionRow> revisions) {
    }

    private record DocumentRow(MinutesStatus status, String content, String oneLineSummary, Integer version,
            LocalDateTime updatedAt, Long lastEditorId, LocalDateTime pendingHistorySince,
            LocalDateTime publishedAt, Long publishedById, LocalDateTime failedAt) {
    }

    private record RevisionRow(Long id, Integer revisionNo, RevisionChangeType changeType, Long editorId,
            String content, LocalDateTime createdAt) {
    }
}
