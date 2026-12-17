package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MinutesCommentCreateRequestDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesComment;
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

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
class MinutesCommentIntegrationTest {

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
    private MinutesCommentService commentService;
    @Autowired
    private MinutesGenerationService generationService;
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
    @DisplayName("의견 생성은 문서와 의견과 COMMENT 기록을 함께 저장한다")
    void createComment_atomicSuccess() {
        // given
        String anchor = UUID.randomUUID().toString();
        var request = commentRequest(anchor, true);

        // when
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(), request);
        var revision = revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 2, null);

        // then
        assertThat(created.version()).isEqualTo(1);
        assertThat(created.revisionNo()).isEqualTo(2);
        assertThat(created.lastEditor().participantId()).isEqualTo(fixture.participantId());
        assertThat(created.updatedAt()).isNotNull();
        assertThat(created.comment().quotedText()).isEqualTo("핵심 요약");
        assertThat(created.comment().mine()).isTrue();
        assertThat(revision.changeType()).isEqualTo(RevisionChangeType.COMMENT);
        assertThat(storedContent()).isEqualTo(request.getContent());
    }

    @Test
    @DisplayName("글 일부에 표시를 달아 글 노드가 쪼개져도 본문 수정이 아니므로 EDIT 기록을 만들지 않는다")
    void createComment_splitTextIsNotEdit() {
        // given
        String anchor = UUID.randomUUID().toString();
        var request = commentRequest(anchor, false);
        request.setContent(mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"핵심 "},
                  {"type":"text","text":"요약","marks":[{"type":"comment","attrs":{"commentId":"%s"}}]}]}]}
                """.formatted(anchor)));

        // when
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(), request);

        // then
        assertThat(created.version()).isEqualTo(1);
        assertThat(created.revisionNo()).isEqualTo(2);
        assertThat(revisionService.findRevision(fixture.meetingId(), fixture.memberId(), 2, null).changeType())
                .isEqualTo(RevisionChangeType.COMMENT);
        assertThat(created.comment().quotedText()).isEqualTo("요약");
    }

    @Test
    @DisplayName("문서에 새 의견 표시가 없으면 문서와 기록과 의견 모두 저장하지 않는다")
    void createComment_missingMarkRollsBack() {
        // given
        var request = commentRequest(UUID.randomUUID().toString(), false);

        // when & then
        assertError(() -> commentService.createComment(fixture.meetingId(), fixture.memberId(), request),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertThat(storedContent()).isEqualTo(mapper.readTree(minutesDocument("핵심 요약")));
        assertThat(comments.findAnchorIds(fixture.minutesId())).isEmpty();
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isZero();
    }

    @Test
    @DisplayName("다른 회의의 의견 번호는 답글과 삭제에서 찾을 수 없다")
    void comment_otherMeeting() {
        // given
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true));
        Fixture other = createFixture(MinutesStatus.COMPLETED);
        Long id = created.comment().commentId();

        // when & then
        assertError(() -> commentService.createReply(other.meetingId(), other.memberId(), id, "답글"),
                MinutesErrorCode.MINUTES_COMMENT_NOT_FOUND);
        assertError(() -> commentService.deleteComment(other.meetingId(), other.memberId(), id),
                MinutesErrorCode.MINUTES_COMMENT_NOT_FOUND);
    }

    @Test
    @DisplayName("원 의견을 삭제하면 스레드 전체가 목록에서 빠지고 문서의 표시가 지워지며 version이 오른다")
    void deleteComment_rootRemovesThreadAndMark() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글");
        int before = storedVersion();

        // when
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), root.commentId());

        // then
        assertThat(commentService.findComments(fixture.meetingId(), fixture.memberId())).isEmpty();
        assertThat(validatorAnchor(storedContent())).isEmpty();
        assertThat(storedVersion()).isEqualTo(before + 1);
        assertThat(comments.findByMinutesId(fixture.minutesId())).hasSize(2)
                .allSatisfy(comment -> assertThat(comment.getDeletedAt()).isNotNull());
        assertError(() -> commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글"),
                MinutesErrorCode.MINUTES_COMMENT_NOT_FOUND);
    }

    @Test
    @DisplayName("답글을 삭제해도 문서와 version은 그대로이고 다른 사람이 쓴 의견 삭제는 403이다")
    void deleteComment_replyKeepsDocument() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        var reply = commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글");
        int before = storedVersion();

        // when
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), reply.commentId());

        // then
        var listed = commentService.findComments(fixture.meetingId(), fixture.memberId()).getFirst();
        assertThat(listed.replies()).singleElement().satisfies(deleted -> {
            assertThat(deleted.deleted()).isTrue();
            assertThat(deleted.content()).isNull();
        });
        assertThat(storedVersion()).isEqualTo(before);
        assertThat(validatorAnchor(storedContent())).isEqualTo(root.anchorId());
    }

    @Test
    @DisplayName("수정으로 의견 표시가 문서에서 사라지면 그 의견은 답글과 함께 삭제된다")
    void updateContent_removedMarkDeletesComment() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글");

        // when
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), storedVersion(), document("표시 없는 글"));

        // then
        assertThat(commentService.findComments(fixture.meetingId(), fixture.memberId())).isEmpty();
        assertThat(comments.findByMinutesId(fixture.minutesId()))
                .allSatisfy(comment -> assertThat(comment.getDeletedAt()).isNotNull());
    }

    @Test
    @DisplayName("의견이 달리기 전 기록으로 되돌리면 표시가 없는 그 의견은 삭제된다")
    void restore_deletesCommentWithoutMark() {
        // given
        commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true));

        // when
        contentService.restore(fixture.meetingId(), fixture.memberId(), 1, storedVersion());

        // then
        assertThat(commentService.findComments(fixture.meetingId(), fixture.memberId())).isEmpty();
    }

    @Test
    @DisplayName("답글이 달린 살아 있는 의견을 지우는 되돌리기도 version을 정확히 1 올린다")
    void restore_deletesLiveThreadWithExactVersion() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        var reply = commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글");
        int before = storedVersion();

        // when
        var restored = contentService.restore(fixture.meetingId(), fixture.memberId(), 1, before);

        // then
        assertThat(restored.version()).isEqualTo(before + 1);
        assertThat(storedVersion()).isEqualTo(before + 1);
        assertThat(comments.findById(root.commentId()).orElseThrow().getDeletedAt()).isNotNull();
        assertThat(comments.findById(reply.commentId()).orElseThrow().getDeletedAt()).isNotNull();
    }

    @Test
    @DisplayName("기존 의견 표시를 지우며 새 의견을 등록해도 version은 정확히 1 오르고 지운 스레드는 삭제된다")
    void createComment_removingMarkExactVersion() {
        // given
        var first = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        var reply = commentService.createReply(fixture.meetingId(), fixture.memberId(), first.commentId(), "답글");
        int before = storedVersion();
        var request = commentRequest(UUID.randomUUID().toString(), true);
        request.setBaseVersion(before);

        // when
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(), request);

        // then
        assertThat(created.version()).isEqualTo(before + 1);
        assertThat(storedVersion()).isEqualTo(before + 1);
        assertThat(comments.findById(first.commentId()).orElseThrow().getDeletedAt()).isNotNull();
        assertThat(comments.findById(reply.commentId()).orElseThrow().getDeletedAt()).isNotNull();
        assertThat(commentService.findComments(fixture.meetingId(), fixture.memberId()))
                .extracting(comment -> comment.commentId()).containsExactly(created.comment().commentId());
    }

    @Test
    @DisplayName("삭제된 의견의 표시가 든 문서는 저장할 수 없다")
    void updateContent_deletedAnchorRejected() {
        // given
        String anchor = UUID.randomUUID().toString();
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(anchor, true));
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), created.comment().commentId());

        // when & then
        assertError(() -> contentService.updateContent(fixture.meetingId(), fixture.memberId(), storedVersion(),
                commentRequest(anchor, true).getContent()), MinutesErrorCode.INVALID_MINUTES_CONTENT);
    }

    @Test
    @DisplayName("답글에 답글을 등록할 수 없다")
    void comment_replyInvariant() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        var reply = commentService.createReply(fixture.meetingId(), fixture.memberId(), root.commentId(), "답글");

        // when & then
        assertThat(minutesRepository.findById(fixture.minutesId()).orElseThrow().getVersion()).isEqualTo(1);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(2);
        assertThatThrownBy(() -> commentService.createReply(fixture.meetingId(), fixture.memberId(),
                reply.commentId(), "다시 답글")).isInstanceOf(MinutesException.class);
    }

    @Test
    @DisplayName("같은 회의 참여자도 다른 사람이 쓴 의견은 삭제할 수 없다")
    void comment_authorPermission() {
        // given
        var root = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true)).comment();
        Long attendeeId = transaction.execute(status -> {
            var attendee = member("attendee-" + UUID.randomUUID(), "김철수", null, MemberStatus.ACTIVE);
            entityManager.persist(attendee);
            var meeting = entityManager.find(sevendwarfs.minty.minty.meeting.entity.Meeting.class, fixture.meetingId());
            entityManager.persist(participant(meeting, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED));
            return attendee.getId();
        });

        // when & then
        assertError(() -> commentService.deleteComment(fixture.meetingId(), attendeeId, root.commentId()),
                MinutesErrorCode.MINUTES_COMMENT_FORBIDDEN);
    }

    @Test
    @DisplayName("의견과 답글 수가 늘어도 목록 SQL 수는 일정하다")
    void findComments_constantQueryCount() {
        // given
        Fixture large = createFixture(MinutesStatus.COMPLETED);
        createThreads(fixture, 2);
        createThreads(large, 6);
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        statistics.clear();
        var smallComments = commentService.findComments(fixture.meetingId(), fixture.memberId());
        long smallCount = statistics.getPrepareStatementCount();
        statistics.clear();
        var largeComments = commentService.findComments(large.meetingId(), large.memberId());
        long largeCount = statistics.getPrepareStatementCount();

        // then
        assertThat(smallComments).hasSize(2);
        assertThat(largeComments).hasSize(6);
        assertThat(largeComments).allSatisfy(root -> assertThat(root.replies()).hasSize(6));
        assertThat(smallCount).isEqualTo(5);
        assertThat(largeCount).isEqualTo(smallCount);
    }

    @Test
    @DisplayName("같은 문서에 의견 표시가 없어도 의견만 따로 만들 수 없다")
    void createComment_unchangedDocumentWithoutMark() {
        // given
        var request = commentRequest(UUID.randomUUID().toString(), false);
        request.setContent(mapper.readTree(minutesDocument("핵심 요약")));

        // when & then
        assertError(() -> commentService.createComment(fixture.meetingId(), fixture.memberId(), request),
                MinutesErrorCode.INVALID_MINUTES_CONTENT);
        assertThat(comments.findAnchorIds(fixture.minutesId())).isEmpty();
    }

    @Test
    @DisplayName("문서와 기록을 flush한 뒤 의견 생성이 실패해도 모두 롤백된다")
    void createComment_lateFailureRollsBack() {
        // given
        var request = commentRequest(UUID.randomUUID().toString(), true);
        request.setBody(" ");

        // when & then
        assertThatThrownBy(() -> commentService.createComment(fixture.meetingId(), fixture.memberId(), request))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(storedContent()).isEqualTo(mapper.readTree(minutesDocument("핵심 요약")));
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isZero();
        assertThat(comments.findAnchorIds(fixture.minutesId())).isEmpty();
        assertThat(minutesRepository.findById(fixture.minutesId()).orElseThrow().getVersion()).isZero();
    }

    @Test
    @DisplayName("같은 고정점의 의견은 중복 생성할 수 없다")
    void createComment_duplicateAnchor() {
        // given
        var request = commentRequest(UUID.randomUUID().toString(), true);
        commentService.createComment(fixture.meetingId(), fixture.memberId(), request);

        // when & then
        assertError(() -> commentService.createComment(fixture.meetingId(), fixture.memberId(), request),
                MinutesErrorCode.MINUTES_COMMENT_DUPLICATED);
        assertThat(comments.findAnchorIds(fixture.minutesId())).hasSize(1);
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(2);
    }

    @Test
    @DisplayName("삭제한 의견의 표시는 되돌리기로 돌아오지 않는다")
    void comment_deletedAnchorNotRestored() {
        // given
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(UUID.randomUUID().toString(), true));
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), created.comment().commentId());
        JsonNode withoutAnchor = document("고정점 없는 글");
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), storedVersion(), withoutAnchor);
        int before = storedVersion();

        // when
        var restored = contentService.restore(fixture.meetingId(), fixture.memberId(), 2, before);

        // then
        assertThat(restored.version()).isEqualTo(before + 1);
        assertThat(validatorAnchor(restored.content())).isEmpty();
        assertThat(commentService.findComments(fixture.meetingId(), fixture.memberId())).isEmpty();
    }

    private int storedVersion() {
        return minutesRepository.findById(fixture.minutesId()).orElseThrow().getVersion();
    }

    private String validatorAnchor(JsonNode document) {
        return document.path("content").path(0).path("content").path(0)
                .path("marks").path(0).path("attrs").path("commentId").asString();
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
                    minutesStatus == MinutesStatus.COMPLETED ? minutesDocument("핵심 요약") : null, null);
            entityManager.persist(minutes);
            entityManager.flush();
            return new Fixture(meeting.getId(), member.getId(), participant.getId(), minutes.getId());
        });
    }

    private void createThreads(Fixture target, int count) {
        transaction.executeWithoutResult(status -> {
            var minutes = entityManager.find(Minutes.class, target.minutesId());
            var author = entityManager.find(sevendwarfs.minty.minty.meeting.entity.MeetingParticipant.class,
                    target.participantId());
            for (int i = 0; i < count; i++) {
                var root = MinutesComment.root(minutes, author, UUID.randomUUID().toString(), "원문", "의견");
                entityManager.persist(root);
                for (int j = 0; j < count; j++) {
                    entityManager.persist(MinutesComment.reply(minutes, author, root, "답글"));
                }
            }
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

    private MinutesCommentCreateRequestDTO commentRequest(String anchor, boolean withMark) {
        var request = new MinutesCommentCreateRequestDTO();
        request.setBaseVersion(0);
        request.setAnchorId(anchor);
        request.setBody("의견 내용");
        JsonNode doc = document("핵심 요약");
        if (withMark) {
            doc.path("content").path(0).path("content").path(0).asObject().putArray("marks").addObject()
                    .put("type", "comment").putObject("attrs").put("commentId", anchor);
        }
        request.setContent(doc);
        return request;
    }

    private void assertError(Runnable action, MinutesErrorCode error) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(MinutesException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(error));
    }

    private record Fixture(Long meetingId, Long memberId, Long participantId, Long minutesId) {
    }
}
