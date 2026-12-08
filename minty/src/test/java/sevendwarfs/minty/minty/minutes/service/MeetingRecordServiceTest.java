package sevendwarfs.minty.minty.minutes.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sevendwarfs.minty.minty.common.error.BusinessException;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.error.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.service.MeetingAccessService;
import sevendwarfs.minty.minty.meeting.service.MeetingAccessService.AccessibleMeeting;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesActionItem;
import sevendwarfs.minty.minty.minutes.entity.MinutesDecision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesActionItemRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesDecisionRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.transcript.entity.Transcript;
import sevendwarfs.minty.minty.transcript.entity.TranscriptSegment;
import sevendwarfs.minty.minty.transcript.entity.TranscriptStatus;
import sevendwarfs.minty.minty.transcript.repository.TranscriptRepository;
import sevendwarfs.minty.minty.transcript.repository.TranscriptSegmentRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.START_AT;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.meeting;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.participant;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MeetingRecordServiceTest {

    @Mock
    private MeetingAccessService meetingAccessService;

    @Mock
    private TranscriptRepository transcriptRepository;

    @Mock
    private TranscriptSegmentRepository transcriptSegmentRepository;

    @Mock
    private MinutesRepository minutesRepository;

    @Mock
    private MinutesDecisionRepository minutesDecisionRepository;

    @Mock
    private MinutesActionItemRepository minutesActionItemRepository;

    @InjectMocks
    private MeetingRecordService meetingRecordService;

    private Meeting meeting;
    private MeetingParticipant host;

    @BeforeEach
    void setUp() {
        Member member = withId(member("host", "홍길동", null, MemberStatus.ACTIVE), 1L);
        meeting = withId(meeting(member, "service-test"), 10L);
        host = withId(participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED), 100L);
    }

    @Test
    @DisplayName("호스트가 회의 정보와 발화와 회의록을 조회한다")
    void findMeetingRecord_success() {
        // given
        givenAccess(List.of(host));
        Recording recording = withId(Recording.create(meeting, "recording/test.wav", 60), 20L);
        Transcript transcript = withId(Transcript.create(recording, TranscriptStatus.DONE), 30L);
        TranscriptSegment segment = withId(
                TranscriptSegment.create(transcript, host, "SPEAKER_1", 0, 1000, "진행 상황 공유"), 40L);
        Minutes minutes = withId(Minutes.create(meeting, MinutesStatus.DONE, "핵심 요약", host), 50L);
        MinutesDecision decision = withId(MinutesDecision.create(minutes, "일정 확정", 1), 60L);
        LocalDate dueDate = LocalDate.of(2026, 12, 20);
        MinutesActionItem action = withId(
                MinutesActionItem.create(minutes, "자료 정리", host, "AI 이름", dueDate, 1), 70L);
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of(transcript));
        given(transcriptSegmentRepository.findRecordSegments(List.of(30L))).willReturn(List.of(segment));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.of(minutes));
        given(minutesDecisionRepository.findAllByMinutesIdOrderBySortOrderAscIdAsc(50L))
                .willReturn(List.of(decision));
        given(minutesActionItemRepository.findAllByMinutesIdOrderBySortOrderAscIdAsc(50L))
                .willReturn(List.of(action));

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getMeeting().getMeetingId()).isEqualTo(10L);
        assertThat(response.getMeeting().getTitle()).isEqualTo("주간 회의");
        assertThat(response.getMeeting().getStartAt()).isEqualTo(START_AT);
        assertThat(response.getMeeting().getRoomName()).isNull();
        assertThat(response.getMeeting().getHost().getParticipantId()).isEqualTo(100L);
        assertThat(response.getMeeting().getHost().getName()).isEqualTo("홍길동");
        assertThat(response.getMeeting().getParticipants()).hasSize(1);
        assertThat(response.getTranscript().getStatus()).isEqualTo(TranscriptStatus.DONE);
        assertThat(response.getTranscript().getSegments()).singleElement().satisfies(result -> {
            assertThat(result.getSegmentId()).isEqualTo(40L);
            assertThat(result.getRecordingId()).isEqualTo(20L);
            assertThat(result.getSpeakerParticipantId()).isEqualTo(100L);
            assertThat(result.getSpeakerName()).isEqualTo("홍길동");
            assertThat(result.getStartMs()).isZero();
            assertThat(result.getEndMs()).isEqualTo(1000);
            assertThat(result.getContent()).isEqualTo("진행 상황 공유");
        });
        assertThat(response.getMinutes().getSummary()).isEqualTo("핵심 요약");
        assertThat(response.getMinutes().getStatus()).isEqualTo(MinutesStatus.DONE);
        assertThat(response.getMinutes().getVersion()).isZero();
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("홍길동");
        assertThat(response.getMinutes().getDecisions()).singleElement().satisfies(result -> {
            assertThat(result.getDecisionId()).isEqualTo(60L);
            assertThat(result.getContent()).isEqualTo("일정 확정");
            assertThat(result.getSortOrder()).isEqualTo(1);
        });
        assertThat(response.getMinutes().getActionItems()).singleElement().satisfies(result -> {
            assertThat(result.getActionItemId()).isEqualTo(70L);
            assertThat(result.getContent()).isEqualTo("자료 정리");
            assertThat(result.getAssigneeParticipantId()).isEqualTo(100L);
            assertThat(result.getAssigneeName()).isEqualTo("홍길동");
            assertThat(result.getDueDate()).isEqualTo(dueDate);
        });
    }

    @ParameterizedTest
    @EnumSource(value = MeetingErrorCode.class, names = {"MEETING_NOT_FOUND", "MEETING_ACCESS_DENIED"})
    @DisplayName("회의가 없거나 참여자가 아니면 권한 서비스의 예외를 전달한다")
    void findMeetingRecord_accessFailure(MeetingErrorCode code) {
        // given
        given(meetingAccessService.findAccessibleMeeting(10L, 1L)).willThrow(new BusinessException(code));

        // when & then
        assertThatThrownBy(() -> meetingRecordService.findMeetingRecord(10L, 1L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
        verifyNoInteractions(transcriptRepository, transcriptSegmentRepository, minutesRepository,
                minutesDecisionRepository, minutesActionItemRepository);
    }

    @ParameterizedTest
    @EnumSource(value = MinutesStatus.class, names = {"GENERATING", "FAILED"})
    @DisplayName("회의록이 완료되지 않았으면 상태 외의 필드는 모두 null이다")
    void findMeetingRecord_minutesNotDone(MinutesStatus status) {
        // given
        givenAccess(List.of(host));
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(Minutes.create(meeting, status, "공개하지 않을 요약", host)));

        // when
        MinutesDTO response = meetingRecordService.findMeetingRecord(10L, 1L).getMinutes();

        // then
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getSummary()).isNull();
        assertThat(response.getDecisions()).isNull();
        assertThat(response.getActionItems()).isNull();
        assertThat(response.getVersion()).isNull();
        assertThat(response.getLastEditor()).isNull();
        assertThat(response.getUpdatedAt()).isNull();
        verifyNoInteractions(minutesDecisionRepository, minutesActionItemRepository);
    }

    @Test
    @DisplayName("회의 내용과 회의록이 없으면 상태와 본문이 null이다")
    void findMeetingRecord_noContent() {
        // given
        givenAccess(List.of(host));
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isNull();
        assertThat(response.getTranscript().getSegments()).isNull();
        assertThat(response.getMinutes().getStatus()).isNull();
        assertThat(response.getMinutes().getSummary()).isNull();
        verifyNoInteractions(transcriptSegmentRepository, minutesDecisionRepository, minutesActionItemRepository);
    }

    @ParameterizedTest
    @EnumSource(value = TranscriptStatus.class, names = {"PROCESSING", "FAILED"})
    @DisplayName("여러 녹음 중 완료되지 않은 회의 내용이 있으면 발화를 반환하지 않는다")
    void findMeetingRecord_transcriptNotDone(TranscriptStatus status) {
        // given
        givenAccess(List.of(host));
        Recording first = withId(Recording.create(meeting, "recording/first.wav", 60), 20L);
        Recording second = withId(Recording.create(meeting, "recording/second.wav", 60), 21L);
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of(
                withId(Transcript.create(first, TranscriptStatus.DONE), 30L),
                withId(Transcript.create(second, status), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo(status);
        assertThat(response.getTranscript().getSegments()).isNull();
        verify(transcriptSegmentRepository, never()).findRecordSegments(anyList());
    }

    @Test
    @DisplayName("실패와 처리 중이 섞여 있으면 처리 중 상태가 우선이다")
    void findMeetingRecord_processingPrecedesFailed() {
        // given
        givenAccess(List.of(host));
        Recording first = withId(Recording.create(meeting, "recording/first.wav", 60), 20L);
        Recording second = withId(Recording.create(meeting, "recording/second.wav", 60), 21L);
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of(
                withId(Transcript.create(first, TranscriptStatus.FAILED), 30L),
                withId(Transcript.create(second, TranscriptStatus.PROCESSING), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo(TranscriptStatus.PROCESSING);
        assertThat(response.getTranscript().getSegments()).isNull();
    }

    @Test
    @DisplayName("참여자 목록은 호스트와 수락자만 담고 이름과 탈퇴 상태를 반영한다")
    void findMeetingRecord_participantNames() {
        // given
        Member nickname = withId(member("nickname", " ", "김철수", MemberStatus.ACTIVE), 2L);
        Member unknown = withId(member("unknown", null, " ", MemberStatus.ACTIVE), 3L);
        Member withdrawn = withId(member("withdrawn", "이영희", "박민수", MemberStatus.WITHDRAWN), 4L);
        Member pending = withId(member("pending", "박민수", null, MemberStatus.ACTIVE), 5L);
        givenAccess(List.of(host,
                withId(participant(meeting, nickname, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L),
                withId(participant(meeting, unknown, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 102L),
                withId(participant(meeting, withdrawn, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 103L),
                withId(participant(meeting, pending, ParticipantRole.ATTENDEE, InviteStatus.PENDING), 104L)));
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getMeeting().getParticipants())
                .extracting(participant -> participant.getName())
                .containsExactly("홍길동", "김철수", "이름 없음", "탈퇴한 회원");
    }

    @Test
    @DisplayName("연결된 화자와 담당자는 탈퇴 이름을 쓰고 연결이 없으면 원문 이름을 쓴다")
    void findMeetingRecord_speakerAndAssigneeNames() {
        // given
        Member withdrawn = withId(member("withdrawn", "이영희", null, MemberStatus.WITHDRAWN), 2L);
        MeetingParticipant attendee = withId(
                participant(meeting, withdrawn, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L);
        givenAccess(List.of(host, attendee));
        Recording recording = withId(Recording.create(meeting, "recording/test.wav", 60), 20L);
        Transcript transcript = withId(Transcript.create(recording, TranscriptStatus.DONE), 30L);
        given(transcriptRepository.findRecordTranscripts(10L)).willReturn(List.of(transcript));
        given(transcriptSegmentRepository.findRecordSegments(List.of(30L))).willReturn(List.of(
                withId(TranscriptSegment.create(transcript, attendee, "SPEAKER_1", 0, 1000, "발화"), 40L),
                withId(TranscriptSegment.create(transcript, null, "SPEAKER_2", 1000, 2000, "발화"), 41L)));
        Minutes minutes = withId(Minutes.create(meeting, MinutesStatus.DONE, "요약", attendee), 50L);
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.of(minutes));
        given(minutesDecisionRepository.findAllByMinutesIdOrderBySortOrderAscIdAsc(50L)).willReturn(List.of());
        given(minutesActionItemRepository.findAllByMinutesIdOrderBySortOrderAscIdAsc(50L)).willReturn(List.of(
                withId(MinutesActionItem.create(minutes, "자료 정리", attendee, "이영희", null, 1), 70L),
                withId(MinutesActionItem.create(minutes, "자료 정리", null, "김철수", null, 2), 71L)));

        // when
        MeetingRecordResponseDTO response = meetingRecordService.findMeetingRecord(10L, 1L);

        // then
        assertThat(response.getTranscript().getSegments()).extracting(segment -> segment.getSpeakerName())
                .containsExactly("탈퇴한 회원", "SPEAKER_2");
        assertThat(response.getMinutes().getActionItems()).extracting(item -> item.getAssigneeName())
                .containsExactly("탈퇴한 회원", "김철수");
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("탈퇴한 회원");
    }

    private void givenAccess(List<MeetingParticipant> participants) {
        given(meetingAccessService.findAccessibleMeeting(10L, 1L))
                .willReturn(new AccessibleMeeting(meeting, participants, host));
    }
}

