package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import java.util.UUID;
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
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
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

@SpringBootTest
@ActiveProfiles("test")
class MinutesPublishIntegrationTest {

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private MinutesContentService contentService;
    @Autowired
    private MinutesRevisionService revisionService;
    @Autowired
    private MinutesCommentService commentService;
    @Autowired
    private MeetingMinutesService meetingMinutesService;
    @Autowired
    private MinutesRepository minutesRepository;
    @Autowired
    private MinutesRevisionRepository revisions;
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
    @DisplayName("자동 저장은 문서만 바꾸고, 편집을 마치면 그때까지의 수정을 기록 하나로 남긴다")
    void saveEditHistory_onceAfterSaves() {
        // given
        var first = contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), 0, document("첫 입력"));
        contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), first.version(), document("이어 쓴 입력"));

        // when
        var savedHistory = contentService.saveEditHistory(fixture.meetingId(), fixture.hostMemberId());
        var again = contentService.saveEditHistory(fixture.meetingId(), fixture.hostMemberId());

        // then
        assertThat(savedHistory.historySaved()).isTrue();
        assertThat(savedHistory.revisionNo()).isEqualTo(2);
        assertThat(again.historySaved()).isFalse();
        var revision = revisionService.findRevision(fixture.meetingId(), fixture.hostMemberId(), 2, null);
        assertThat(revision.changeType()).isEqualTo(RevisionChangeType.EDIT);
        assertThat(revision.editor().participantId()).isEqualTo(fixture.hostParticipantId());
        assertThat(revision.content()).isEqualTo(document("이어 쓴 입력"));
        assertThat(stored().getVersion()).isEqualTo(2);
        assertThat(stored().getPendingHistorySince()).isNull();
    }

    @Test
    @DisplayName("편집을 마치면 기록 전 수정의 시작 시각을 비우고 버전은 그대로 둔다")
    void saveEditHistory_clearsPendingHistorySince() {
        // given
        contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), 0, document("첫 입력"));
        var before = stored();

        // when
        contentService.saveEditHistory(fixture.meetingId(), fixture.hostMemberId());
        var after = stored();

        // then
        assertThat(before.getPendingHistorySince()).isNotNull();
        assertThat(after.getPendingHistorySince()).isNull();
        assertThat(after.getVersion()).isEqualTo(before.getVersion());
    }

    @Test
    @DisplayName("다른 참여자가 이어서 저장하면 앞 참여자의 수정이 앞 참여자 이름으로 먼저 기록된다")
    void updateContent_nextEditorSavesPreviousHistory() {
        // given
        var saved = contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), 0, document("호스트 입력"));

        // when
        var byOther = contentService.saveEditHistory(fixture.meetingId(), fixture.attendeeMemberId());
        contentService.updateContent(fixture.meetingId(), fixture.attendeeMemberId(), saved.version(),
                document("참석자 입력"));

        // then
        assertThat(byOther.historySaved()).isFalse();
        var hostRevision = revisionService.findRevision(fixture.meetingId(), fixture.hostMemberId(), 2, null);
        assertThat(hostRevision.editor().participantId()).isEqualTo(fixture.hostParticipantId());
        assertThat(hostRevision.content()).isEqualTo(document("호스트 입력"));
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(2);
        assertThat(stored().getLastEditor().getId()).isEqualTo(fixture.attendeeParticipantId());
        assertThat(stored().getPendingHistorySince()).isNotNull();
    }

    @Test
    @DisplayName("저장 뒤 원래대로 되돌려 쓴 수정은 빈 기록을 만들지 않는다")
    void saveEditHistory_unchangedSkipsEmptyRevision() {
        // given
        var saved = contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), 0, document("잠깐 쓴 글"));
        contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(), saved.version(),
                mapper.readTree(minutesDocument("핵심 요약")));

        // when
        var savedHistory = contentService.saveEditHistory(fixture.meetingId(), fixture.hostMemberId());

        // then
        assertThat(savedHistory.historySaved()).isFalse();
        assertThat(revisions.findLatestRevisionNo(fixture.minutesId())).isEqualTo(1);
        assertThat(stored().getPendingHistorySince()).isNull();
    }

    @Test
    @DisplayName("호스트가 배포하면 기록 전 수정을 먼저 기록하고 배포 정보와 읽기 전용 권한을 돌려준다")
    void publish_hostSavesHistoryAndLocks() {
        // given
        var saved = contentService.updateContent(fixture.meetingId(), fixture.attendeeMemberId(), 0,
                document("마지막 수정"));
        var before = meetingMinutesService.findMeetingMinutes(fixture.meetingId(), fixture.hostMemberId());

        // when
        var published = contentService.publish(fixture.meetingId(), fixture.hostMemberId(), saved.version());

        // then
        assertThat(before.getViewer().isCanPublish()).isTrue();
        assertThat(published.version()).isEqualTo(saved.version() + 1);
        assertThat(published.publishedAt()).isNotNull();
        assertThat(published.publishedBy().participantId()).isEqualTo(fixture.hostParticipantId());
        var last = revisionService.findRevision(fixture.meetingId(), fixture.hostMemberId(), 2, null);
        assertThat(last.editor().participantId()).isEqualTo(fixture.attendeeParticipantId());
        assertThat(last.content()).isEqualTo(document("마지막 수정"));
        assertThat(stored().getPublishedAt()).isEqualTo(published.publishedAt());
        assertThat(stored().getPublishedBy().getId()).isEqualTo(fixture.hostParticipantId());
        var minutesView = meetingMinutesService.findMeetingMinutes(fixture.meetingId(), fixture.attendeeMemberId());
        assertThat(minutesView.getViewer().isCanEdit()).isFalse();
        assertThat(minutesView.getViewer().isCanPublish()).isFalse();
        assertThat(minutesView.getMinutes().getPublishedBy().getParticipantId()).isEqualTo(fixture.hostParticipantId());
    }

    @Test
    @DisplayName("참석자 배포는 403, 오래된 버전 배포는 409이고 두 번째 배포는 MINUTES_PUBLISHED다")
    void publish_rejections() {
        // given
        var attendeeMinutesView = meetingMinutesService.findMeetingMinutes(
                fixture.meetingId(), fixture.attendeeMemberId());

        // when & then
        assertThat(attendeeMinutesView.getViewer().isCanEdit()).isTrue();
        assertThat(attendeeMinutesView.getViewer().isCanPublish()).isFalse();
        assertError(() -> contentService.publish(fixture.meetingId(), fixture.attendeeMemberId(), 0),
                MinutesErrorCode.MINUTES_PUBLISH_FORBIDDEN);
        contentService.updateContent(fixture.meetingId(), fixture.attendeeMemberId(), 0, document("호스트가 못 본 수정"));
        assertError(() -> contentService.publish(fixture.meetingId(), fixture.hostMemberId(), 0),
                MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        assertThat(stored().isPublished()).isFalse();
        contentService.publish(fixture.meetingId(), fixture.hostMemberId(), 1);
        assertError(() -> contentService.publish(fixture.meetingId(), fixture.hostMemberId(), 2),
                MinutesErrorCode.MINUTES_PUBLISHED);
    }

    @Test
    @DisplayName("배포 뒤에는 저장·되돌리기·편집 마침·의견·답글·삭제를 모두 409로 막고 기록은 계속 볼 수 있다")
    void publish_blocksEveryWrite() {
        // given
        String anchor = UUID.randomUUID().toString();
        var created = commentService.createComment(fixture.meetingId(), fixture.attendeeMemberId(),
                commentRequest(anchor, 0));
        var published = contentService.publish(fixture.meetingId(), fixture.hostMemberId(), created.version());
        Long commentId = created.comment().commentId();

        // when & then
        assertError(() -> contentService.updateContent(fixture.meetingId(), fixture.hostMemberId(),
                published.version(), document("배포 뒤 수정")), MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> contentService.restore(fixture.meetingId(), fixture.hostMemberId(), 1, published.version()),
                MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> contentService.saveEditHistory(fixture.meetingId(), fixture.hostMemberId()),
                MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> commentService.createComment(fixture.meetingId(), fixture.hostMemberId(),
                commentRequest(UUID.randomUUID().toString(), published.version())), MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> commentService.createReply(fixture.meetingId(), fixture.hostMemberId(), commentId, "답글"),
                MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> commentService.deleteComment(fixture.meetingId(), fixture.attendeeMemberId(), commentId),
                MinutesErrorCode.MINUTES_PUBLISHED);
        assertThat(revisionService.findRevisions(fixture.meetingId(), fixture.attendeeMemberId(), null, 30).items())
                .hasSize(3);
        assertThat(commentService.findComments(fixture.meetingId(), fixture.attendeeMemberId())).hasSize(1);
    }

    @Test
    @DisplayName("본문 수정과 의견 등록을 한 요청으로 보낸 뒤 배포하면 히스토리의 현재 버전이 수정한 본문을 가리킨다")
    void createCommentWithEdit_thenPublish() {
        // given
        String anchor = UUID.randomUUID().toString();
        var request = commentRequest(anchor, 0, "고친 본문");

        // when
        var created = commentService.createComment(fixture.meetingId(), fixture.attendeeMemberId(), request);
        var published = contentService.publish(fixture.meetingId(), fixture.hostMemberId(), created.version());
        var items = revisionService.findRevisions(fixture.meetingId(), fixture.hostMemberId(), null, 30).items();
        var current = items.stream().filter(item -> Boolean.TRUE.equals(item.current())).findFirst().orElseThrow();
        var currentRevision = revisionService.findRevision(fixture.meetingId(), fixture.hostMemberId(),
                current.revisionNo(), null);

        // then
        assertThat(created.version()).isEqualTo(1);
        assertThat(published.version()).isEqualTo(2);
        assertThat(created.revisionNo()).isEqualTo(3);
        assertThat(current.revisionNo()).isEqualTo(2);
        assertThat(current.changeType()).isEqualTo(RevisionChangeType.EDIT);
        assertThat(current.actor().participantId()).isEqualTo(fixture.attendeeParticipantId());
        assertThat(current.summary()).isEqualTo("본문 1건 수정");
        assertThat(currentRevision.content()).isEqualTo(document("고친 본문"));
        assertThat(mapper.readTree(minutesRepository.findById(fixture.minutesId()).orElseThrow().getContent()))
                .isEqualTo(request.getContent());
        assertThat(items).extracting(item -> item.kind().name())
                .containsExactlyInAnyOrder("PUBLISH", "COMMENT", "VERSION", "VERSION");
        assertThat(items.getFirst().versionNo()).isEqualTo(2);
    }

    private Fixture createFixture() {
        return transaction.execute(status -> {
            String code = UUID.randomUUID().toString();
            var hostMember = member(code, "홍길동", null, MemberStatus.ACTIVE);
            entityManager.persist(hostMember);
            var attendeeMember = member(code + "-a", "김철수", null, MemberStatus.ACTIVE);
            entityManager.persist(attendeeMember);
            var meeting = meeting(hostMember, code.substring(0, 12));
            entityManager.persist(meeting);
            var host = participant(meeting, hostMember, ParticipantRole.HOST, InviteStatus.ACCEPTED);
            entityManager.persist(host);
            var attendee = participant(meeting, attendeeMember, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED);
            entityManager.persist(attendee);
            var minutes = minutes(meeting, MinutesStatus.COMPLETED, minutesDocument("핵심 요약"), null);
            entityManager.persist(minutes);
            entityManager.flush();
            return new Fixture(meeting.getId(), hostMember.getId(), host.getId(), attendeeMember.getId(),
                    attendee.getId(), minutes.getId());
        });
    }

    private Minutes stored() {
        return minutesRepository.findById(fixture.minutesId()).orElseThrow();
    }

    private JsonNode document(String text) {
        var doc = mapper.createObjectNode().put("type", "doc");
        doc.putArray("content").addObject().put("type", "paragraph")
                .putArray("content").addObject().put("type", "text").put("text", text);
        return doc;
    }

    private MinutesCommentCreateRequestDTO commentRequest(String anchor, int baseVersion) {
        return commentRequest(anchor, baseVersion, "핵심 요약");
    }

    private MinutesCommentCreateRequestDTO commentRequest(String anchor, int baseVersion, String text) {
        var request = new MinutesCommentCreateRequestDTO();
        request.setBaseVersion(baseVersion);
        request.setAnchorId(anchor);
        request.setBody("의견 내용");
        JsonNode doc = document(text);
        doc.path("content").path(0).path("content").path(0).asObject().putArray("marks").addObject()
                .put("type", "comment").putObject("attrs").put("commentId", anchor);
        request.setContent(doc);
        return request;
    }

    private void assertError(Runnable action, MinutesErrorCode error) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(MinutesException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(error));
    }

    private record Fixture(Long meetingId, Long hostMemberId, Long hostParticipantId, Long attendeeMemberId,
            Long attendeeParticipantId, Long minutesId) {
    }
}
