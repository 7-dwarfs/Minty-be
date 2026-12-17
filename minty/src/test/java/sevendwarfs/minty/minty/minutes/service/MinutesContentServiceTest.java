package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import sevendwarfs.minty.minty.minutes.repository.MinutesCommentRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MinutesContentServiceTest {

    @Mock
    private MinutesAccessService access;
    @Mock
    private MinutesRepository minutesRepository;
    @Mock
    private MinutesRevisionRepository revisions;
    @Mock
    private MinutesCommentRepository comments;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private MinutesContentService service;
    private Minutes minutes;
    private MeetingParticipant editor;

    @BeforeEach
    void setUp() {
        var member = withId(member("editor", "홍길동", null, MemberStatus.ACTIVE), 1L);
        var meeting = withId(meeting(member, "content-unit"), 10L);
        editor = withId(participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED), 100L);
        minutes = withId(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(), null), 20L);
        service = new MinutesContentService(access, minutesRepository, revisions, comments,
                new MinutesContentValidator(mapper), mapper, Clock.fixed(Instant.parse("2026-12-15T05:00:00Z"),
                        ZoneId.of("Asia/Seoul")));
    }

    @Test
    @DisplayName("문서가 바뀐 저장은 문서와 마지막 수정자만 바꾸고 기록 전 수정 시각을 남긴다")
    void updateContent_success() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(1);

        // when
        var response = service.updateContent(10L, 1L, 0, changedDocument());

        // then
        assertThat(response.revisionNo()).isEqualTo(1);
        assertThat(response.lastEditor().participantId()).isEqualTo(100L);
        assertThat(mapper.readTree(minutes.getContent())).isEqualTo(changedDocument());
        assertThat(minutes.getPendingHistorySince()).isEqualTo(LocalDateTime.of(2026, 12, 15, 14, 0));
        verify(revisions, never()).save(any(MinutesRevision.class));
        verify(minutesRepository).flush();
    }

    @Test
    @DisplayName("권한이 없으면 회의록을 읽기 전에 403으로 거절한다")
    void updateContent_forbidden() {
        // given
        given(access.getAccessibleParticipant(10L, 1L))
                .willThrow(new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));

        // when & then
        assertError(() -> service.updateContent(10L, 1L, 0, changedDocument()),
                MinutesErrorCode.MEETING_ACCESS_DENIED);
        verifyNoInteractions(minutesRepository, revisions);
    }

    @Test
    @DisplayName("버전이 다르면 기록과 내용을 바꾸지 않는다")
    void updateContent_conflict() {
        // given
        givenAccess();
        String original = minutes.getContent();

        // when & then
        assertError(() -> service.updateContent(10L, 1L, 5, changedDocument()),
                MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        assertThat(minutes.getContent()).isEqualTo(original);
        verifyNoInteractions(revisions, comments);
    }

    @Test
    @DisplayName("생성 중인 회의록은 409로 거절한다")
    void updateContent_notReady() {
        // given
        given(access.getAccessibleParticipant(10L, 1L)).willReturn(editor);
        given(minutesRepository.findLockedByMeetingId(10L))
                .willReturn(Optional.of(minutes(minutes.getMeeting(), MinutesStatus.PROCESSING, null, null)));

        // when & then
        assertError(() -> service.updateContent(10L, 1L, 0, changedDocument()), MinutesErrorCode.MINUTES_NOT_READY);
        verifyNoInteractions(revisions, comments);
    }

    @Test
    @DisplayName("같은 문서는 오래된 버전으로 다시 보내도 기록과 버전을 바꾸지 않는다")
    void updateContent_identicalBeforeVersion() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(3);

        // when
        var response = service.updateContent(10L, 1L, -1, mapper.readTree(minutes.getContent()));

        // then
        assertThat(response.version()).isZero();
        assertThat(response.revisionNo()).isEqualTo(3);
        verify(revisions, never()).save(any());
        verify(minutesRepository, never()).flush();
        verify(comments).findByMinutesIdAndParentIsNullAndDeletedAtIsNull(20L);
    }

    @Test
    @DisplayName("같은 참여자의 연속 저장은 기록을 늘리지 않고 첫 저장 시각을 유지한다")
    void updateContent_sameEditorKeepsPendingHistory() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(1);

        // when
        var first = service.updateContent(10L, 1L, 0, changedDocument());
        var second = service.updateContent(10L, 1L, 1, mapper.readTree(minutesDocument()));

        // then
        assertThat(first.revisionNo()).isEqualTo(1);
        assertThat(second.revisionNo()).isEqualTo(1);
        assertThat(minutes.getPendingHistorySince()).isNotNull();
        verify(revisions, never()).save(any(MinutesRevision.class));
    }

    @Test
    @DisplayName("모르는 의견 고정점은 저장할 수 없다")
    void updateContent_unknownAnchor() {
        // given
        givenAccess();
        JsonNode doc = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"의견",
                "marks":[{"type":"comment","attrs":{"commentId":"11111111-1111-4111-8111-111111111111"}}]}]}]}
                """);

        // when & then
        assertError(() -> service.updateContent(10L, 1L, 0, doc), MinutesErrorCode.INVALID_MINUTES_CONTENT);
        verifyNoInteractions(revisions);
    }

    @Test
    @DisplayName("다른 참여자가 이어서 저장하면 앞 참여자의 기록 전 수정을 앞 참여자 이름으로 먼저 기록한다")
    void updateContent_differentEditorSavesPreviousHistory() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(1);
        given(revisions.findByMinutesIdAndRevisionNo(20L, 1))
                .willReturn(Optional.of(MinutesRevision.aiGenerated(minutes, minutesDocument())));
        service.updateContent(10L, 1L, 0, changedDocument());
        var other = attendee();
        given(access.getAccessibleParticipant(10L, 2L)).willReturn(other);
        var captor = ArgumentCaptor.forClass(MinutesRevision.class);

        // when
        var response = service.updateContent(10L, 2L, 1, mapper.readTree(minutesDocument()));

        // then
        verify(revisions).save(captor.capture());
        assertThat(captor.getValue().getRevisionNo()).isEqualTo(2);
        assertThat(captor.getValue().getChangeType()).isEqualTo(RevisionChangeType.EDIT);
        assertThat(captor.getValue().getEditor()).isSameAs(editor);
        assertThat(mapper.readTree(captor.getValue().getContent())).isEqualTo(changedDocument());
        assertThat(response.revisionNo()).isEqualTo(2);
        assertThat(response.lastEditor().participantId()).isEqualTo(200L);
        assertThat(minutes.getLastEditor()).isSameAs(other);
        assertThat(minutes.getPendingHistorySince()).isNotNull();
    }

    @Test
    @DisplayName("편집을 마치면 내 기록 전 수정을 한 번만 기록하고, 남의 편집 마침은 내 수정을 건드리지 않는다")
    void saveEditHistory_ownPendingHistoryOnly() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(1);
        given(revisions.findByMinutesIdAndRevisionNo(20L, 1))
                .willReturn(Optional.of(MinutesRevision.aiGenerated(minutes, minutesDocument())));
        service.updateContent(10L, 1L, 0, changedDocument());
        given(access.getAccessibleParticipant(10L, 2L)).willReturn(attendee());

        // when
        var byOther = service.saveEditHistory(10L, 2L);
        var mine = service.saveEditHistory(10L, 1L);

        // then
        assertThat(byOther.historySaved()).isFalse();
        assertThat(mine.historySaved()).isTrue();
        assertThat(mine.revisionNo()).isEqualTo(2);
        verify(revisions).save(any(MinutesRevision.class));
        verify(minutesRepository).clearPendingHistory(20L);
    }

    @Test
    @DisplayName("호스트가 아니면 회의록을 잠그기 전에 403으로 배포를 거절한다")
    void publish_hostOnly() {
        // given
        given(access.getAccessibleParticipant(10L, 2L)).willReturn(attendee());

        // when & then
        assertError(() -> service.publish(10L, 2L, 0), MinutesErrorCode.MINUTES_PUBLISH_FORBIDDEN);
        verifyNoInteractions(minutesRepository, revisions);
    }

    @Test
    @DisplayName("배포는 기록 전 수정을 먼저 기록하고, 배포된 회의록의 저장은 409로 거절한다")
    void publish_savesHistoryThenLocks() {
        // given
        givenAccess();
        given(revisions.findLatestRevisionNo(20L)).willReturn(1);
        given(revisions.findByMinutesIdAndRevisionNo(20L, 1))
                .willReturn(Optional.of(MinutesRevision.aiGenerated(minutes, minutesDocument())));
        service.updateContent(10L, 1L, 0, changedDocument());

        // when
        var published = service.publish(10L, 1L, 1);

        // then
        assertThat(published.publishedBy().participantId()).isEqualTo(100L);
        assertThat(minutes.isPublished()).isTrue();
        assertThat(minutes.getPendingHistorySince()).isNull();
        verify(revisions).save(any(MinutesRevision.class));
        assertError(() -> service.updateContent(10L, 1L, 0, mapper.readTree(minutesDocument())),
                MinutesErrorCode.MINUTES_PUBLISHED);
        assertError(() -> service.publish(10L, 1L, 0), MinutesErrorCode.MINUTES_PUBLISHED);
    }

    @Test
    @DisplayName("호스트가 본 버전이 아니면 배포하지 않는다")
    void publish_staleVersion() {
        // given
        givenAccess();

        // when & then
        assertError(() -> service.publish(10L, 1L, 3), MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        assertThat(minutes.isPublished()).isFalse();
    }

    private MeetingParticipant attendee() {
        var member = withId(member("other", "김철수", null, MemberStatus.ACTIVE), 2L);
        return withId(participant(minutes.getMeeting(), member, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED),
                200L);
    }

    private void givenAccess() {
        given(access.getAccessibleParticipant(10L, 1L)).willReturn(editor);
        given(minutesRepository.findLockedByMeetingId(10L)).willReturn(Optional.of(minutes));
    }

    private JsonNode changedDocument() {
        return mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}");
    }

    private void assertError(Runnable action, MinutesErrorCode error) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(MinutesException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(error));
    }
}
