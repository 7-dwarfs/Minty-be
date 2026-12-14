package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesTranscriptRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.START_AT;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.recording;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.transcript;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MeetingMinutesServiceTest {

    @Mock
    private MinutesAccessService minutesAccessService;

    @Mock
    private MeetingMinutesTranscriptRepository transcriptRepository;

    @Mock
    private MinutesRepository minutesRepository;

    private MeetingMinutesService meetingMinutesService;

    private Meeting meeting;
    private MeetingParticipant host;

    @BeforeEach
    void setUp() {
        meetingMinutesService = new MeetingMinutesService(minutesAccessService, transcriptRepository,
                minutesRepository, JsonMapper.builder().build());
        Member member = withId(member("host", "홍길동", null, MemberStatus.ACTIVE), 1L);
        meeting = withId(meeting(member, null, MeetingStatus.ENDED), 10L);
        host = withId(participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED), 100L);
    }

    @Test
    @DisplayName("호스트가 회의 정보와 회의 전문과 회의록을 조회한다")
    void findMeetingMinutes_success() {
        // given
        givenAccess(List.of(host));
        Recording recording = withId(recording(meeting, "recording/test.wav"), 20L);
        Transcript transcript = withId(transcript(recording, TranscriptStatus.DONE, "진행 상황 공유"), 30L);
        Minutes saved = withId(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(), host), 50L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(transcript));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.of(saved));

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getMeeting().getMeetingId()).isEqualTo(10L);
        assertThat(response.getMeeting().getTitle()).isEqualTo("주간 회의");
        assertThat(response.getMeeting().getStartAt()).isEqualTo(START_AT);
        assertThat(response.getMeeting().getRoomName()).isNull();
        assertThat(response.getMeeting().getHost().getParticipantId()).isEqualTo(100L);
        assertThat(response.getMeeting().getHost().getName()).isEqualTo("홍길동");
        assertThat(response.getMeeting().getParticipants()).hasSize(1);
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
        assertThat(response.getTranscript().getContent()).isEqualTo("진행 상황 공유");
        assertThat(response.getMinutes().getContent().isObject()).isTrue();
        assertThat(response.getMinutes().getContent().path("type").asString()).isEqualTo("doc");
        assertThat(response.getMinutes().getContent())
                .isEqualTo(JsonMapper.builder().build().readTree(minutesDocument()));
        assertThat(response.getMinutes().getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(response.getMinutes().getVersion()).isZero();
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("홍길동");
        assertThat(response.getViewer().getParticipantId()).isEqualTo(100L);
        assertThat(response.getViewer().getName()).isEqualTo("홍길동");
        assertThat(response.getViewer().isCanEdit()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = MinutesErrorCode.class, names = {"MEETING_NOT_FOUND", "MEETING_ACCESS_DENIED"})
    @DisplayName("회의가 없거나 참여자가 아니면 권한 서비스의 예외를 전달한다")
    void findMeetingMinutes_accessFailure(MinutesErrorCode code) {
        // given
        given(minutesAccessService.findAccessibleMeeting(10L, 1L)).willThrow(new MinutesException(code));

        // when & then
        assertThatThrownBy(() -> meetingMinutesService.findMeetingMinutes(10L, 1L))
                .isInstanceOfSatisfying(MinutesException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
        verifyNoInteractions(transcriptRepository, minutesRepository);
    }

    @ParameterizedTest
    @EnumSource(value = MinutesStatus.class, names = {"PENDING", "PROCESSING", "FAILED"})
    @DisplayName("회의록이 완료되지 않았으면 상태 외의 필드는 모두 null이다")
    void findMeetingMinutes_minutesNotDone(MinutesStatus status) {
        // given
        givenAccess(List.of(host));
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(minutes(meeting, status, minutesDocument(), host)));

        // when
        MeetingMinutesResponseDTO minutesView = meetingMinutesService.findMeetingMinutes(10L, 1L);
        MinutesDTO response = minutesView.getMinutes();

        // then
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getContent()).isNull();
        assertThat(response.getVersion()).isNull();
        assertThat(response.getLastEditor()).isNull();
        assertThat(response.getUpdatedAt()).isNull();
        assertThat(minutesView.getViewer().isCanEdit()).isFalse();
    }

    @Test
    @DisplayName("회의 내용과 회의록이 없으면 상태와 본문이 null이다")
    void findMeetingMinutes_noContent() {
        // given
        givenAccess(List.of(host));
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isNull();
        assertThat(response.getTranscript().getContent()).isNull();
        assertThat(response.getMinutes().getStatus()).isNull();
        assertThat(response.getMinutes().getContent()).isNull();
        assertThat(response.getViewer().isCanEdit()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = TranscriptStatus.class, names = {"PROCESSING", "FAILED"})
    @DisplayName("단일 녹음의 회의 내용이 완료되지 않았으면 전문을 반환하지 않는다")
    void findMeetingMinutes_singleTranscriptNotDone(TranscriptStatus status) {
        // given
        givenAccess(List.of(host));
        Recording recording = withId(recording(meeting, "recording/test.wav"), 20L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(recording, status, "변환 중 저장된 전문"), 30L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo(status.name());
        assertThat(response.getTranscript().getContent()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = TranscriptStatus.class, names = {"PROCESSING", "FAILED"})
    @DisplayName("여러 녹음 중 완료되지 않은 회의 내용이 있으면 완료된 전문도 반환하지 않는다")
    void findMeetingMinutes_transcriptNotDone(TranscriptStatus status) {
        // given
        givenAccess(List.of(host));
        Recording first = withId(recording(meeting, "recording/first.wav"), 20L);
        Recording second = withId(recording(meeting, "recording/second.wav"), 21L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(first, TranscriptStatus.DONE, "첫 녹음 전문"), 30L),
                withId(transcript(second, status), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo(status.name());
        assertThat(response.getTranscript().getContent()).isNull();
    }

    @Test
    @DisplayName("임시안: 여러 녹음의 전문은 조회 순서대로 빠짐없이 개행으로 잇는다")
    void findMeetingMinutes_joinTranscriptContents() {
        // given
        givenAccess(List.of(host));
        Recording first = withId(recording(meeting, "recording/first.wav"), 20L);
        Recording second = withId(recording(meeting, "recording/second.wav"), 21L);
        Recording third = withId(recording(meeting, "recording/third.wav"), 22L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(first, TranscriptStatus.DONE, "첫 녹음 전문"), 32L),
                withId(transcript(second, TranscriptStatus.DONE, "두 번째 녹음 전문"), 30L),
                withId(transcript(third, TranscriptStatus.DONE, "세 번째 녹음 전문"), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
        assertThat(response.getTranscript().getContent())
                .isEqualTo("첫 녹음 전문\n두 번째 녹음 전문\n세 번째 녹음 전문");
    }

    @Test
    @DisplayName("임시안: 완료됐지만 전문이 없는 행은 건너뛴다")
    void findMeetingMinutes_skipMissingTranscriptContent() {
        // given
        givenAccess(List.of(host));
        Recording first = withId(recording(meeting, "recording/first.wav"), 20L);
        Recording second = withId(recording(meeting, "recording/second.wav"), 21L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(first, TranscriptStatus.DONE), 30L),
                withId(transcript(second, TranscriptStatus.DONE, "두 번째 녹음 전문"), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
        assertThat(response.getTranscript().getContent()).isEqualTo("두 번째 녹음 전문");
    }

    @Test
    @DisplayName("완료됐지만 저장된 전문이 없으면 전문은 null이다")
    void findMeetingMinutes_doneWithoutContent() {
        // given
        givenAccess(List.of(host));
        Recording recording = withId(recording(meeting, "recording/test.wav"), 20L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(recording, TranscriptStatus.DONE), 30L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
        assertThat(response.getTranscript().getContent()).isNull();
    }

    @Test
    @DisplayName("실패와 처리 중이 섞여 있으면 처리 중 상태가 우선이다")
    void findMeetingMinutes_processingPrecedesFailed() {
        // given
        givenAccess(List.of(host));
        Recording first = withId(recording(meeting, "recording/first.wav"), 20L);
        Recording second = withId(recording(meeting, "recording/second.wav"), 21L);
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of(
                withId(transcript(first, TranscriptStatus.FAILED), 30L),
                withId(transcript(second, TranscriptStatus.PROCESSING), 31L)));
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getTranscript().getStatus()).isEqualTo("PROCESSING");
        assertThat(response.getTranscript().getContent()).isNull();
    }

    @Test
    @DisplayName("참여자 목록은 호스트와 수락자만 담고 이름과 탈퇴 상태를 반영한다")
    void findMeetingMinutes_participantNames() {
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
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of());
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getMeeting().getParticipants())
                .extracting(participant -> participant.getName())
                .containsExactly("홍길동", "김철수", "이름 없음", "탈퇴한 회원");
    }

    @Test
    @DisplayName("탈퇴한 수정자는 탈퇴한 회원으로 표시한다")
    void findMeetingMinutes_withdrawnEditorName() {
        // given
        Member withdrawn = withId(member("withdrawn", "이영희", null, MemberStatus.WITHDRAWN), 2L);
        MeetingParticipant attendee = withId(
                participant(meeting, withdrawn, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L);
        givenAccess(List.of(host, attendee));
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of());
        Minutes saved = withId(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(), attendee), 50L);
        given(minutesRepository.findByMeetingId(10L)).willReturn(Optional.of(saved));

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 1L);

        // then
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("탈퇴한 회원");
    }

    @Test
    @DisplayName("초대를 수락한 참석자는 완료된 회의록을 편집할 수 있다")
    void findMeetingMinutes_acceptedViewer() {
        // given
        Member member = withId(member("attendee", null, "김철수", MemberStatus.ACTIVE), 2L);
        MeetingParticipant attendee = withId(
                participant(meeting, member, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L);
        given(minutesAccessService.findAccessibleMeeting(10L, 2L))
                .willReturn(new AccessibleMeeting(meeting, List.of(host, attendee), attendee));
        given(minutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(), null)));
        given(transcriptRepository.findAllWithRecordingByMeetingId(10L)).willReturn(List.of());

        // when
        MeetingMinutesResponseDTO response = meetingMinutesService.findMeetingMinutes(10L, 2L);

        // then
        assertThat(response.getViewer().getParticipantId()).isEqualTo(101L);
        assertThat(response.getViewer().getName()).isEqualTo("김철수");
        assertThat(response.getViewer().isCanEdit()).isTrue();
        assertThat(response.getMinutes().getLastEditor()).isNull();
    }

    private void givenAccess(List<MeetingParticipant> participants) {
        given(minutesAccessService.findAccessibleMeeting(10L, 1L))
                .willReturn(new AccessibleMeeting(meeting, participants, host));
    }
}
