package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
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
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryItemDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.HistoryKind;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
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
class MinutesHistoryIntegrationTest {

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
    private MinutesRepository minutesRepository;
    @Autowired
    private ObjectMapper mapper;

    private TransactionTemplate transaction;
    private Fixture fixture;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        fixture = createFixture();
    }

    @Test
    @DisplayName("버전 번호는 문서를 바꾼 기록에만 붙고 의견·답글·배포는 번호 없는 사건으로 시각 순서에 끼어든다")
    void findRevisions_versionsAndEvents() {
        // given
        String anchor = UUID.randomUUID().toString();
        saveWithHistory(document("요약", "첫 글", null));
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(anchor, version()));
        commentService.createReply(fixture.meetingId(), fixture.memberId(), created.comment().commentId(), "답글");
        saveWithHistory(document("요약", "고친 글", anchor));
        contentService.publish(fixture.meetingId(), fixture.memberId(), version());

        // when
        var history = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 30);

        // then
        var items = history.items();
        assertThat(items).extracting(HistoryItemDTO::kind).containsExactly(HistoryKind.PUBLISH, HistoryKind.VERSION,
                HistoryKind.REPLY, HistoryKind.COMMENT, HistoryKind.VERSION, HistoryKind.VERSION);
        assertThat(items.get(0).versionNo()).isEqualTo(3);
        assertThat(items.get(1)).satisfies(item -> {
            assertThat(item.versionNo()).isEqualTo(3);
            assertThat(item.revisionNo()).isEqualTo(4);
            assertThat(item.current()).isTrue();
            assertThat(item.summary()).isEqualTo("요약 1건 수정");
        });
        assertThat(items.get(2).quotedText()).isEqualTo("첫 글");
        assertThat(items.get(3).quotedText()).isEqualTo("첫 글");
        assertThat(items.get(4)).satisfies(item -> {
            assertThat(item.versionNo()).isEqualTo(2);
            assertThat(item.current()).isFalse();
            assertThat(item.summary()).isNotNull();
        });
        assertThat(items.get(5).versionNo()).isEqualTo(1);
        assertThat(items.get(5).actor()).isNull();
        assertThat(items.get(5).summary()).isNull();
        assertThat(history.hasMore()).isFalse();
    }

    @Test
    @DisplayName("삭제된 의견의 사건은 인용 없이 남는다")
    void findRevisions_deletedCommentKeepsEventWithoutQuote() {
        // given
        String anchor = UUID.randomUUID().toString();
        saveWithHistory(document("요약", "첫 글", null));
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(anchor, version()));
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), created.comment().commentId());

        // when
        var items = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 30).items();

        // then
        assertThat(items).filteredOn(item -> item.kind() == HistoryKind.COMMENT)
                .singleElement().satisfies(item -> assertThat(item.quotedText()).isNull());
    }

    @Test
    @DisplayName("size는 버전 수이고 다음 쪽은 앞 쪽 마지막 버전의 기록 번호를 before로 이어 받는다")
    void findRevisions_paging() {
        // given
        saveWithHistory(document("요약", "하나", null));
        saveWithHistory(document("요약", "둘", null));
        saveWithHistory(document("요약", "셋", null));

        // when
        var first = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 2);
        var second = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(),
                first.items().getLast().revisionNo(), 2);

        // then
        assertThat(first.items()).extracting(HistoryItemDTO::versionNo).containsExactly(4, 3);
        assertThat(first.hasMore()).isTrue();
        assertThat(second.items()).extracting(HistoryItemDTO::versionNo).containsExactly(2, 1);
        assertThat(second.hasMore()).isFalse();
    }

    @Test
    @DisplayName("의견이 섞인 이력을 쪽으로 나눠 이어 읽으면 한 번에 읽은 목록과 같고 쪽마다 본문은 쪽 크기만큼만 읽는다")
    void findRevisions_pagesMatchWholeList() {
        // given
        for (int i = 0; i < 5; i++) {
            saveWithHistory(document("요약", "글" + i, null));
            String anchor = UUID.randomUUID().toString();
            var request = commentRequest(anchor, version());
            request.setContent(document("요약", "글" + i, anchor));
            var created = commentService.createComment(fixture.meetingId(), fixture.memberId(), request);
            commentService.createReply(fixture.meetingId(), fixture.memberId(), created.comment().commentId(), "답글");
        }
        contentService.publish(fixture.meetingId(), fixture.memberId(), version());
        var whole = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 100);
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        List<HistoryItemDTO> paged = new ArrayList<>();
        Integer before = null;
        boolean more = true;
        while (more) {
            statistics.clear();
            var page = revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), before, 2);
            assertThat(statistics.getEntityStatistics(MinutesRevision.class.getName()).getLoadCount())
                    .isLessThanOrEqualTo(4);
            paged.addAll(page.items());
            more = page.hasMore();
            before = page.items().getLast().revisionNo();
        }

        // then
        assertThat(whole.hasMore()).isFalse();
        assertThat(whole.items()).filteredOn(item -> item.kind() == HistoryKind.VERSION).hasSize(6);
        assertThat(paged).isEqualTo(whole.items());
    }

    @Test
    @DisplayName("범위를 벗어난 size와 before는 거절한다")
    void findRevisions_invalidParameters() {
        assertThatThrownBy(() -> revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 0))
                .isInstanceOf(MinutesException.class);
        assertThatThrownBy(() -> revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), 0, 30))
                .isInstanceOf(MinutesException.class);
    }

    @Test
    @DisplayName("의견·답글이 있어도 히스토리의 SQL 수는 기록 수와 관계없이 일정하다")
    void findRevisions_constantQueryCount() {
        // given
        saveWithHistory(document("요약", "하나", null));
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 30);
        long small = statistics.getPrepareStatementCount();
        for (int i = 0; i < 4; i++) {
            String anchor = UUID.randomUUID().toString();
            var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                    commentRequest(anchor, version()));
            commentService.createReply(fixture.meetingId(), fixture.memberId(), created.comment().commentId(), "답글");
            saveWithHistory(document("요약", "글" + i, null));
        }

        // when
        statistics.clear();
        revisionService.findRevisions(fixture.meetingId(), fixture.memberId(), null, 30);

        // then
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(small);
    }

    @Test
    @DisplayName("삭제된 의견의 표시가 든 기록으로 되돌려도 표시와 의견이 돌아오지 않는다")
    void restore_doesNotBringBackDeletedComment() {
        // given
        String anchor = UUID.randomUUID().toString();
        saveWithHistory(document("요약", "첫 글", null));
        var created = commentService.createComment(fixture.meetingId(), fixture.memberId(),
                commentRequest(anchor, version()));
        commentService.deleteComment(fixture.meetingId(), fixture.memberId(), created.comment().commentId());
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), version(), document("요약", "다른 글", null));

        // when
        var restored = contentService.restore(fixture.meetingId(), fixture.memberId(), 3, version());

        // then
        assertThat(restored.content()).isEqualTo(document("요약", "첫 글", null));
        assertThat(minutesRepository.findById(fixture.minutesId()).orElseThrow().getContent())
                .isEqualTo(restored.content().toString());
    }

    private void saveWithHistory(JsonNode content) {
        contentService.updateContent(fixture.meetingId(), fixture.memberId(), version(), content);
        contentService.saveEditHistory(fixture.meetingId(), fixture.memberId());
    }

    private int version() {
        return minutesRepository.findById(fixture.minutesId()).orElseThrow().getVersion();
    }

    private JsonNode document(String heading, String text, String anchor) {
        var doc = mapper.createObjectNode().put("type", "doc");
        var content = doc.putArray("content");
        content.addObject().put("type", "heading").putObject("attrs").put("level", 2);
        content.get(0).withArray("content").addObject().put("type", "text").put("text", heading);
        var paragraph = content.addObject().put("type", "paragraph");
        var textNode = paragraph.putArray("content").addObject().put("type", "text").put("text", text);
        if (anchor != null) {
            textNode.putArray("marks").addObject().put("type", "comment").putObject("attrs").put("commentId", anchor);
        }
        return doc;
    }

    private MinutesCommentCreateRequestDTO commentRequest(String anchor, int baseVersion) {
        var request = new MinutesCommentCreateRequestDTO();
        request.setBaseVersion(baseVersion);
        request.setAnchorId(anchor);
        request.setBody("의견 내용");
        request.setContent(document("요약", "첫 글", anchor));
        return request;
    }

    private Fixture createFixture() {
        return transaction.execute(status -> {
            String code = UUID.randomUUID().toString();
            var member = member(code, "홍길동", null, MemberStatus.ACTIVE);
            entityManager.persist(member);
            var meeting = meeting(member, code.substring(0, 12));
            entityManager.persist(meeting);
            var participant = participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED);
            entityManager.persist(participant);
            var minutes = minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(), null);
            entityManager.persist(minutes);
            entityManager.flush();
            return new Fixture(meeting.getId(), member.getId(), minutes.getId());
        });
    }

    private record Fixture(Long meetingId, Long memberId, Long minutesId) {
    }
}
