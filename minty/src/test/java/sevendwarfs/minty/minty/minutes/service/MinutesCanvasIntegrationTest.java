package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.io.IOException;
import java.util.UUID;
import org.hibernate.SessionFactory;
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
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.DOC;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.ITEMS;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.generationResponse;
import static sevendwarfs.minty.minty.minutes.support.GeneratedMinutesSamples.generationResponseJson;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
class MinutesCanvasIntegrationTest {

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private MinutesContentService contentService;
    @Autowired
    private MinutesRevisionService revisionService;
    @Autowired
    private MinutesGenerationService generationService;
    @Autowired
    private MeetingMinutesService queryService;
    @Autowired
    private MinutesRepository minutesRepository;
    @Autowired
    private MinutesRevisionRepository revisions;
    @Autowired
    private MinutesCommentRepository comments;
    @Autowired
    private ObjectMapper mapper;

    private TransactionTemplate transaction;
    private Fixture fixture;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        fixture = createFixture(MinutesStatus.COMPLETED);
    }

    @Test
    @DisplayName("저장마다 버전은 정확히 한 번 증가하고, 저장은 기록을 늘리지 않으며 기록 0개인 문서는 첫 AI 기록을 보존한다")
    void updateContent_exactVersionAndInitialSnapshot() {
        // given
        JsonNode first = document("첫 수정");
        JsonNode second = document("두 번째 수정");

        // when
        var saved = contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, first);
        var savedAgain = contentService.updateContent(fixture.meetingId(), fixture.memberId(), saved.version(), second);

        // then
        assertThat(saved.version()).isEqualTo(1);
        assertThat(savedAgain.version()).isEqualTo(2);
        assertThat(saved.revisionNo()).isEqualTo(1);
        assertThat(savedAgain.revisionNo()).isEqualTo(1);
        var initial = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 1, null);
        assertThat(initial.changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(initial.editor()).isNull();
        assertThat(initial.content()).isEqualTo(mapper.readTree(minutesDocument()));
    }

    @Test
    @DisplayName("같은 기준 버전의 두 번째 저장은 충돌하고 첫 번째 내용이 유지된다")
    void updateContent_staleVersionRollsBack() {
        // given
        JsonNode first = document("먼저 저장한 내용");
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, first);

        // when & then
        assertError(() -> contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, document("뒤의 내용")),
                MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        assertThat(storedContent()).isEqualTo(first);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 내용을 오래된 기준 버전으로 재전송해도 버전과 기록을 늘리지 않는다")
    void updateContent_retryIdentical() {
        // given
        JsonNode first = document("같은 내용");
        var saved = contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, first);

        // when
        var retried = contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, first);

        // then
        assertThat(retried).isEqualTo(saved);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(1);
    }

    @Test
    @DisplayName("되돌리기는 기록 전 수정을 먼저 기록하고 과거 내용을 새로운 RESTORE 기록으로 남긴다")
    void restore_preservesHistory() {
        // given
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, document("수정한 내용"));

        // when
        var restored = contentService.restore(fixture.meetingId(), fixture.memberId(), 1, 1);
        var revision = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 3, 1);
        var edit = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 2, null);

        // then
        assertThat(edit.changeType()).isEqualTo(RevisionChangeType.EDIT);
        assertThat(edit.content()).isEqualTo(document("수정한 내용"));
        assertThat(restored.version()).isEqualTo(2);
        assertThat(restored.revisionNo()).isEqualTo(3);
        assertThat(restored.content()).isEqualTo(mapper.readTree(minutesDocument()));
        assertThat(revision.changeType()).isEqualTo(RevisionChangeType.RESTORE);
        assertThat(revision.compareTo().revisionNo()).isEqualTo(1);
        assertThat(revision.content()).isEqualTo(revision.compareTo().content());
    }

    @Test
    @DisplayName("기록 비교 기본값은 바로 앞 기록이며 잘못된 비교 번호는 거절한다")
    void findRevision_comparison() {
        // given
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, document("수정한 내용"));
        contentService.saveEditHistory(fixture.meetingId(), fixture.memberId());

        // when
        var first = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 1, null);
        var second = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 2, null);

        // then
        assertThat(first.compareTo()).isNull();
        assertThat(second.compareTo().revisionNo()).isEqualTo(1);
        assertThatThrownBy(() -> revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 2, 2))
                .isInstanceOf(MinutesException.class);
        assertError(() -> revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 99, 1),
                MinutesErrorCode.MINUTES_REVISION_NOT_FOUND);
    }

    @Test
    @DisplayName("일반 저장은 모르는 의견 고정점을 거절한다")
    void updateContent_unknownAnchor() {
        // given
        JsonNode doc = document("의견 고정점");
        doc.path("content").path(0).path("content").path(0).asObject().putArray("marks").addObject()
                .put("type", "comment").putObject("attrs").put("commentId", UUID.randomUUID().toString());

        // when & then
        assertError(() -> contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, doc),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertThat(storedContent()).isEqualTo(mapper.readTree(minutesDocument()));
    }

    @Test
    @DisplayName("확정된 세 하이라이트 색은 저장되고 이전 색이 든 문서는 INVALID_MINUTES_CONTENT로 거절된다")
    void updateContent_highlightColors() {
        // given
        JsonNode allowed = document("주황");
        var paragraph = allowed.path("content").path(0).path("content").asArray();
        for (String color : new String[]{"orange", "blue", "teal"}) {
            paragraph.addObject().put("type", "text").put("text", " " + color).putArray("marks").addObject()
                    .put("type", "highlight").putObject("attrs").put("color", color);
        }
        JsonNode old = mapper.readTree(allowed.toString().replace("\"teal\"}", "\"yellow\"}"));

        // when
        var saved = contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, allowed);

        // then
        assertThat(saved.version()).isEqualTo(1);
        assertThat(storedContent()).isEqualTo(allowed);
        assertError(() -> contentService.updateContent(fixture.meetingId(), fixture.memberId(), 1, old),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertThat(storedContent()).isEqualTo(allowed);
    }

    @Test
    @DisplayName("AI 생성 완료는 doc 문서를 첫 기록과 함께 저장하고, 같은 결과 재수신은 무시하며 다른 재생성·실패 전환은 막는다")
    void completeGeneration_firstRevision() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        JsonNode document = mapper.readTree(DOC);

        // when
        generationService.complete(generating.meetingId(), document);
        var first = revisionService.findRevision(generating.meetingId(), generating.memberId(), 1, null);
        Minutes completed = minutesRepository.findById(generating.minutesId()).orElseThrow();
        generationService.complete(generating.meetingId(), document);

        // then
        assertThat(first.changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(first.content().path("content").path(1).path("type").asString()).isEqualTo("table");
        Minutes stored = minutesRepository.findById(generating.minutesId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(mapper.readTree(stored.getContent())).isEqualTo(first.content());
        assertThat(stored.getContent()).isEqualTo(completed.getContent());
        assertThat(stored.getUpdatedAt()).isEqualTo(completed.getUpdatedAt());
        assertThat(stored.getVersion()).isZero();
        assertThat(revisions.findLatestRevisionNo(generating.minutesId())).isEqualTo(1);
        assertThatThrownBy(() -> generationService.complete(generating.meetingId(), mapper.readTree(ITEMS)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> generationService.fail(generating.meetingId()))
                .isInstanceOf(IllegalStateException.class);
        Minutes rejected = minutesRepository.findById(generating.minutesId()).orElseThrow();
        assertThat(rejected.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(rejected.getFailedAt()).isNull();
        assertThat(rejected.getContent()).isEqualTo(completed.getContent());
        assertThat(rejected.getUpdatedAt()).isEqualTo(completed.getUpdatedAt());
        assertThat(revisions.findLatestRevisionNo(generating.minutesId())).isEqualTo(1);
    }

    @Test
    @DisplayName("요약 실패는 실패 시각을 남기고, 다시 요약한 결과로 완료하면 실패 시각을 비운다")
    void failThenCompleteGeneration() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);

        // when
        generationService.fail(generating.meetingId());
        Minutes failed = minutesRepository.findById(generating.minutesId()).orElseThrow();
        generationService.complete(generating.meetingId(), mapper.readTree(DOC));
        Minutes completed = minutesRepository.findById(generating.minutesId()).orElseThrow();

        // then
        assertThat(failed.getStatus()).isEqualTo(MinutesStatus.FAILED);
        assertThat(failed.getFailedAt()).isNotNull();
        assertThat(failed.getContent()).isNull();
        assertThat(completed.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(completed.getFailedAt()).isNull();
        assertThat(revisions.findLatestRevisionNo(generating.minutesId())).isEqualTo(1);
    }

    @Test
    @DisplayName("null 본문은 오버로드 모호성 없이 거절하고 이중 인코딩 JSON도 저장하지 않는다")
    void completeGeneration_nullAndDoubleEncoded() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);

        // when & then
        assertError(() -> generationService.complete(generating.meetingId(), null),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        for (String source : new String[]{ITEMS, DOC}) {
            assertError(() -> generationService.completeJson(generating.meetingId(), mapper.writeValueAsString(source)),
                    MinutesErrorCode.INVALID_MINUTES_CONTENT);
        }
        assertError(() -> generationService.completeJson(generating.meetingId(), null),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
    }

    @ParameterizedTest
    @ValueSource(strings = {"items-node", "doc-node", "items-json", "doc-json"})
    @DisplayName("두 생성 형식은 DB와 최초 기록에 같은 doc으로 저장되고 조회 후 편집할 수 있다")
    void completeGeneration_jsonToQueryAndEdit(String mode) {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        String source = mode.startsWith("items") ? ITEMS : DOC;
        JsonNode body = mapper.readTree(source);

        // when
        if (mode.endsWith("node")) {
            generationService.complete(generating.meetingId(), body);
        } else {
            generationService.completeJson(generating.meetingId(), source);
        }
        var initial = revisionService.findRevision(generating.meetingId(), generating.memberId(), 1, null);
        Minutes stored = minutesRepository.findById(generating.minutesId()).orElseThrow();
        var query = queryService.findMeetingMinutes(generating.meetingId(), generating.memberId());

        // then
        assertThat(stored.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(stored.getFailedAt()).isNull();
        assertThat(stored.getLastEditor()).isNull();
        assertThat(stored.getVersion()).isZero();
        assertThat(initial.changeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(initial.editor()).isNull();
        assertThat(initial.content()).isEqualTo(mapper.readTree(stored.getContent()));
        assertThat(revisions.findByMinutesIdAndRevisionNo(generating.minutesId(), 1).orElseThrow().getContent())
                .isEqualTo(stored.getContent());
        assertThat(query.getMinutes().getContent()).isEqualTo(initial.content());
        assertThat(query.getMinutes().getContent().path("type").asString()).isEqualTo("doc");
        assertThat(query.getViewer().isCanEdit()).isTrue();
        if (mode.startsWith("doc")) {
            assertThat(initial.content()).isEqualTo(body);
        } else {
            assertThat(initial.content().path("content").size()).isEqualTo(14);
            assertThat(initial.content().path("content").path(11).path("type").asString()).isEqualTo("table");
        }
        var saved = contentService.updateContent(generating.meetingId(), generating.memberId(),
                query.getMinutes().getVersion(), document("참여자가 편집한 내용"));
        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.lastEditor().participantId()).isEqualTo(generating.participantId());
        assertThat(revisionService.findRevision(generating.meetingId(), generating.memberId(), 1, null).content())
                .isEqualTo(initial.content());
        assertThatThrownBy(() -> generationService.complete(generating.meetingId(), body))
                .isInstanceOf(IllegalStateException.class);
        assertThat(revisions.findLatestRevisionNo(generating.minutesId())).isEqualTo(1);
        assertThat(mapper.readTree(minutesRepository.findById(generating.minutesId()).orElseThrow().getContent()))
                .isEqualTo(document("참여자가 편집한 내용"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @DisplayName("성공 응답 자료는 두 진입점에서 본문만 DB·최초 기록·조회에 보존하고 편집할 수 있다")
    void completeGeneration_responseFixtureToQueryAndEdit(boolean jsonString) throws IOException {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        String responseJson = generationResponseJson();
        JsonNode response = mapper.readTree(responseJson);
        JsonNode before = response.deepCopy();
        JsonNode expected = response.path("data").path("content").deepCopy();

        // when
        if (jsonString) {
            generationService.completeJson(generating.meetingId(), responseJson);
        } else {
            generationService.complete(generating.meetingId(), response);
        }
        Minutes stored = minutesRepository.findById(generating.minutesId()).orElseThrow();
        var initial = revisions.findByMinutesIdAndRevisionNo(generating.minutesId(), 1).orElseThrow();
        var query = queryService.findMeetingMinutes(generating.meetingId(), generating.memberId());

        // then
        assertThat(response).isEqualTo(before);
        assertThat(stored.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(stored.getFailedAt()).isNull();
        assertThat(stored.getLastEditor()).isNull();
        assertThat(stored.getVersion()).isZero();
        assertThat(initial.getChangeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(initial.getEditor()).isNull();
        assertThat(initial.getContent()).isEqualTo(stored.getContent());
        assertThat(mapper.readTree(stored.getContent())).isEqualTo(expected);
        assertThat(mapper.readTree(initial.getContent())).isEqualTo(expected);
        assertThat(query.getMinutes().getContent()).isEqualTo(expected);
        assertThat(query.getViewer().isCanEdit()).isTrue();
        var saved = contentService.updateContent(generating.meetingId(), generating.memberId(),
                query.getMinutes().getVersion(), document("편집한 내용"));
        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.lastEditor().participantId()).isEqualTo(generating.participantId());
        assertThat(revisionService.findRevision(generating.meetingId(), generating.memberId(), 1, null).content())
                .isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-status", "string-status", "decimal-status", "wrong-status", "large-status",
            "missing-message", "null-message", "object-message", "missing-data", "null-data", "array-data",
            "string-data", "missing-data-status", "processing", "failed", "lowercase-status", "number-data-status",
            "missing-content", "null-content", "array-content", "string-content", "items-content", "nested-content",
            "mixed-response", "mixed-data", "mixed-document", "invalid-node", "orphan-comment", "encoded-response",
            "oversized-response", "processing-without-content", "failed-without-content", "nested-response"})
    @DisplayName("잘못된 생성 응답은 두 진입점에서 거절하고 상태·본문·기록을 바꾸지 않는다")
    void completeGeneration_invalidResponseRollsBack(String mutation) throws IOException {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        JsonNode response = invalidGenerationResponse(mutation);

        // when & then
        assertError(() -> generationService.complete(generating.meetingId(), response),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
        assertError(() -> generationService.completeJson(generating.meetingId(), mapper.writeValueAsString(response)),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
    }

    private JsonNode invalidGenerationResponse(String mutation) throws IOException {
        var response = generationResponse(mapper).asObject();
        var data = response.path("data").asObject();
        switch (mutation) {
            case "missing-status" -> response.remove("status");
            case "string-status" -> response.put("status", "200");
            case "decimal-status" -> response.put("status", 200.0);
            case "wrong-status" -> response.put("status", 202);
            case "large-status" -> response.put("status", 4294967496L);
            case "missing-message" -> response.remove("message");
            case "null-message" -> response.putNull("message");
            case "object-message" -> response.putObject("message");
            case "missing-data" -> response.remove("data");
            case "null-data" -> response.putNull("data");
            case "array-data" -> response.putArray("data");
            case "string-data" -> response.put("data", data.toString());
            case "missing-data-status" -> data.remove("status");
            case "processing" -> data.put("status", "PROCESSING");
            case "failed" -> data.put("status", "FAILED");
            case "processing-without-content", "failed-without-content" -> {
                data.put("status", mutation.startsWith("failed") ? "FAILED" : "PROCESSING");
                data.remove("content");
            }
            case "nested-response" -> response.set("data", response.deepCopy());
            case "lowercase-status" -> data.put("status", "completed");
            case "number-data-status" -> data.put("status", 200);
            case "missing-content" -> data.remove("content");
            case "null-content" -> data.putNull("content");
            case "array-content" -> data.putArray("content");
            case "string-content" -> data.put("content", data.path("content").toString());
            case "items-content" -> data.set("content", mapper.readTree(ITEMS));
            case "nested-content" -> data.set("content", response.deepCopy());
            case "mixed-response" -> response.put("summary", "혼합");
            case "mixed-data" -> data.put("summary", "혼합");
            case "mixed-document" -> data.path("content").asObject().put("summary", "혼합");
            case "invalid-node" -> data.set("content", mapper.readTree("""
                    {"type":"doc","content":[{"type":"unknown"}]}
                    """));
            case "orphan-comment" -> {
                var doc = document("의견");
                doc.path("content").path(0).path("content").path(0).asObject().putArray("marks").addObject()
                        .put("type", "comment").putObject("attrs").put("commentId", UUID.randomUUID().toString());
                data.set("content", doc);
            }
            case "encoded-response" -> {
                return mapper.readTree(mapper.writeValueAsString(response.toString()));
            }
            case "oversized-response" -> response.put("message", "가".repeat(180000));
            default -> throw new IllegalArgumentException("알 수 없는 테스트 변형");
        }
        return response;
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "[]", "null", "\"이중 인코딩\"", "{broken}", "{} {}",
            "{\"type\":\"doc\",\"content\":[]}",
            "{\"type\":\"doc\",\"content\":[{\"type\":\"text\",\"text\":\"잘못된 위치\"}]}"})
    @DisplayName("잘못된 생성 JSON은 처리 중 상태와 본문 및 최초 기록을 바꾸지 않는다")
    void completeGeneration_invalidJsonRollsBack(String source) {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);

        // when & then
        assertError(() -> generationService.completeJson(generating.meetingId(), source),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
    }

    @Test
    @DisplayName("고아 의견 앵커와 혼합 및 잘못된 중첩과 과도한 입력은 최초 저장 전에 거절한다")
    void completeGeneration_invalidNodes() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        var anchor = document("의견");
        anchor.path("content").path(0).path("content").path(0).asObject().putArray("marks").addObject()
                .put("type", "comment").putObject("attrs").put("commentId", UUID.randomUUID().toString());
        var mixed = mapper.readTree(ITEMS).asObject().put("type", "doc");
        mixed.set("content", mapper.readTree(DOC).path("content"));
        var nested = mapper.readTree(ITEMS).asObject();
        nested.path("actionItems").path(0).asObject().remove("dueDate");
        var large = mapper.readTree(ITEMS).asObject().put("summary", "가".repeat(180000));
        var expanded = mapper.readTree(ITEMS).asObject();
        var purposes = expanded.putArray("purposes");
        for (int i = 0; i < 2000; i++) {
            purposes.add("항목");
        }

        // when & then
        for (JsonNode body : new JsonNode[]{anchor, mixed, nested, large, expanded}) {
            assertError(() -> generationService.complete(generating.meetingId(), body),
                    MinutesErrorCode.INVALID_MINUTES_CONTENT);
            assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
        }
        assertError(() -> generationService.completeJson(generating.meetingId(), mapper.writeValueAsString(large)),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.PROCESSING);
    }

    @Test
    @DisplayName("실패 상태에서 잘못된 생성 입력은 실패 시각도 유지한다")
    void completeGeneration_invalidAfterFailure() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        generationService.fail(generating.meetingId());
        var failedAt = minutesRepository.findById(generating.minutesId()).orElseThrow().getFailedAt();

        // when & then
        assertError(() -> generationService.complete(generating.meetingId(), mapper.createObjectNode()),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertUnchangedGeneration(generating, MinutesStatus.FAILED);
        assertThat(minutesRepository.findById(generating.minutesId()).orElseThrow().getFailedAt()).isEqualTo(failedAt);
    }

    @Test
    @DisplayName("최초 기록 저장이 실패하면 회의록 완료도 함께 롤백한다")
    void completeGeneration_revisionFailureRollsBackDocument() {
        // given
        Fixture generating = createFixture(MinutesStatus.PROCESSING);
        String existing = DOC;
        transaction.executeWithoutResult(status -> {
            Minutes minutes = entityManager.find(Minutes.class, generating.minutesId());
            entityManager.persist(MinutesRevision.aiGenerated(minutes, existing));
        });

        // when & then
        assertThatThrownBy(() -> generationService.complete(generating.meetingId(), mapper.readTree(ITEMS)))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        Minutes stored = minutesRepository.findById(generating.minutesId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
        assertThat(stored.getContent()).isNull();
        assertThat(stored.getVersion()).isZero();
        assertThat(revisions.findLatestRevisionNo(generating.minutesId())).isEqualTo(1);
        assertThat(revisionService.findRevision(generating.meetingId(), generating.memberId(), 1, null).content())
                .isEqualTo(mapper.readTree(existing));
    }

    private void assertUnchangedGeneration(Fixture target, MinutesStatus status) {
        Minutes stored = minutesRepository.findById(target.minutesId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(status);
        assertThat(stored.getContent()).isNull();
        assertThat(stored.getVersion()).isZero();
        assertThat(stored.getLastEditor()).isNull();
        assertThat(revisions.findLatestRevisionNo(target.minutesId())).isZero();
    }

    @Test
    @DisplayName("히스토리 목록은 기록 수와 관계없이 조회 여섯 번으로 만든다")
    void findRevisions_constantQueries() {
        // given
        Fixture large = createFixture(MinutesStatus.COMPLETED);
        createRevisions(fixture, 2);
        createRevisions(large, 6);
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        statistics.clear();
        var small = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 30);
        long smallCount = statistics.getPrepareStatementCount();
        statistics.clear();
        var larger = revisionService.findRevisions(large.meetingId(), large.memberId(), null, 30);
        long largeCount = statistics.getPrepareStatementCount();

        // then
        assertThat(small.items()).hasSize(2);
        assertThat(larger.items()).hasSize(6);
        // 권한 2 + 회의록 1 + 기록 메타데이터 1 + 이 쪽 본문 1 + 이 쪽 의견 1
        assertThat(smallCount).isEqualTo(6);
        assertThat(largeCount).isEqualTo(smallCount);
    }

    @Test
    @DisplayName("긴 이력에서 작은 쪽을 읽으면 그 쪽의 버전과 바로 앞 기록의 본문만 읽는다")
    void findRevisions_loadsPageBodiesOnly() {
        // given
        createRevisions(fixture, 40);
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        statistics.clear();
        var first = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 3);
        long firstBodies = statistics.getEntityStatistics(MinutesRevision.class.getName()).getLoadCount();
        statistics.clear();
        var second = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(),
                first.items().getLast().revisionNo(), 3);
        long secondBodies = statistics.getEntityStatistics(MinutesRevision.class.getName()).getLoadCount();

        // then
        assertThat(first.items()).extracting(item -> item.revisionNo()).containsExactly(40, 39, 38);
        assertThat(second.items()).extracting(item -> item.revisionNo()).containsExactly(37, 36, 35);
        assertThat(first.hasMore()).isTrue();
        assertThat(firstBodies).isEqualTo(4);
        assertThat(secondBodies).isEqualTo(4);
    }

    @Test
    @DisplayName("같은 내용으로 되돌리면 오래된 버전이어도 새 기록을 만들지 않는다")
    void restore_identicalBeforeVersion() {
        // given
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), 0, document("수정한 내용"));
        contentService.saveEditHistory(fixture.meetingId(), fixture.memberId());

        // when
        var restored = contentService.restore(fixture.meetingId(), fixture.memberId(), 2, 0);

        // then
        assertThat(restored.version()).isEqualTo(1);
        assertThat(restored.revisionNo()).isEqualTo(2);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(2);
    }

    @Test
    @DisplayName("기록 없는 기존 DONE 문서는 같은 내용 저장에서도 AI 원본만 보충하고 버전은 유지한다")
    void updateContent_identicalLegacyDocumentSeedsInitialRevision() {
        // given
        JsonNode original = mapper.readTree(minutesDocument());

        // when
        var saved = contentService.updateContent(fixture.meetingId(), fixture.memberId(), -1, original);
        var retried = contentService.updateContent(fixture.meetingId(), fixture.memberId(), -1, original);

        // then
        assertThat(saved.version()).isZero();
        assertThat(saved.revisionNo()).isEqualTo(1);
        assertThat(retried).isEqualTo(saved);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(1);
        assertThat(revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 1, null).changeType())
                .isEqualTo(RevisionChangeType.AI_GENERATED);
    }

    private void createRevisions(Fixture target, int count) {
        transaction.executeWithoutResult(status -> {
            Minutes minutes = entityManager.find(Minutes.class, target.minutesId());
            var editor = entityManager.find(sevendwarfs.minty.minty.meeting.entity.MeetingParticipant.class,
                    target.participantId());
            entityManager.persist(MinutesRevision.aiGenerated(minutes, minutes.getContent()));
            for (int no = 2; no <= count; no++) {
                entityManager.persist(MinutesRevision.edit(minutes, no, minutes.getContent(), editor));
            }
        });
    }

    private Fixture createFixture(MinutesStatus minutesStatus) {
        return transaction.execute(status -> {
            String code = UUID.randomUUID().toString();
            var member = member(code, "홍길동", null, MemberStatus.ACTIVE);
            entityManager.persist(member);
            var meeting = meeting(member, code.substring(0, 12));
            entityManager.persist(meeting);
            var participant = participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED);
            entityManager.persist(participant);
            var minutes = minutes(meeting, minutesStatus,
                    minutesStatus == MinutesStatus.COMPLETED ? minutesDocument() : null, null);
            entityManager.persist(minutes);
            entityManager.flush();
            return new Fixture(meeting.getId(), member.getId(), participant.getId(), minutes.getId());
        });
    }

    private JsonNode storedContent() {
        return mapper.readTree(minutesRepository.findById(fixture.minutesId()).orElseThrow().getContent());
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
}
