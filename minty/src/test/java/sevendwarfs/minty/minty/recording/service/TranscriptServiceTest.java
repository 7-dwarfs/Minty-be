package sevendwarfs.minty.minty.recording.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import sevendwarfs.minty.minty.recording.integration.SttJobResult;
import sevendwarfs.minty.minty.recording.integration.SttJobStatus;
import sevendwarfs.minty.minty.recording.integration.SttSegment;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;
import sevendwarfs.minty.minty.recording.repository.TranscriptRepository;

class TranscriptServiceTest {

    private static final Long MEETING_ID = 12L;
    private static final Long HOST_ID = 1L;
    private static final Long OTHER_MEMBER_ID = 2L;
    private static final Long TRANSCRIPT_ID = 300L;

    @TempDir
    Path storageDir;

    private final TranscriptRepository transcriptRepository = mock(TranscriptRepository.class);
    private final RecordingRepository recordingRepository = mock(RecordingRepository.class);
    private final RecordingMeetingAccessRepository meetingAccessRepository =
        mock(RecordingMeetingAccessRepository.class);

    private TranscriptService transcriptService() {
        return new TranscriptService(transcriptRepository, recordingRepository, meetingAccessRepository,
            new RecordingFileStorage(storageDir.toString()));
    }

    @Test
    @DisplayName("끝난 녹음마다 전사를 만든다: 내용이 있으면 PENDING, 0바이트면 DONE([]), 파일이 없으면 FAILED")
    void createPendingTranscripts_byFileState() throws IOException {
        // given
        Recording normal = recording(1L, "meeting-12/normal.webm", new byte[] {1, 2, 3});
        Recording empty = recording(2L, "meeting-12/empty.webm", new byte[0]);
        Recording missing = recording(3L, "meeting-12/missing.webm", null);
        when(recordingRepository.findAllEndedWithoutTranscript()).thenReturn(List.of(normal, empty, missing));
        List<Transcript> saved = captureSaved();

        // when
        int created = transcriptService().createPendingTranscripts();

        // then
        assertThat(created).isEqualTo(3);
        assertThat(saved).extracting(Transcript::getStatus)
            .containsExactly(TranscriptStatus.PENDING, TranscriptStatus.DONE, TranscriptStatus.FAILED);
        assertThat(saved.get(1).getContent()).isEqualTo("[]");
        assertThat(saved.get(2).getFailedAt()).isNotNull();
    }

    @Test
    @DisplayName("워커에 맡긴 작업이 있으면 다음 PENDING을 보내지 않는다(한 번에 하나)")
    void prepareNextSubmit_waitsWhileProcessing() {
        // given
        when(transcriptRepository.existsByStatus(TranscriptStatus.PROCESSING)).thenReturn(true);

        // when
        Optional<TranscriptSubmitTarget> target = transcriptService().prepareNextSubmit();

        // then
        assertThat(target).isEmpty();
        verify(transcriptRepository, never()).findFirstByStatusOrderByIdAsc(any());
    }

    @Test
    @DisplayName("보낼 PENDING의 녹음 파일이 사라졌으면 FAILED로 끝내고 보내지 않는다")
    void prepareNextSubmit_missingFile() throws IOException {
        // given
        Transcript transcript = transcript(recording(1L, "meeting-12/gone.webm", null));
        when(transcriptRepository.findFirstByStatusOrderByIdAsc(TranscriptStatus.PENDING))
            .thenReturn(Optional.of(transcript));

        // when
        Optional<TranscriptSubmitTarget> target = transcriptService().prepareNextSubmit();

        // then
        assertThat(target).isEmpty();
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.FAILED);
    }

    @Test
    @DisplayName("워커가 done이면 DONE이 되고 segments를 구간 JSON 그대로 content에 저장한다")
    void applyResult_done() throws IOException {
        // given
        Transcript transcript = processingTranscript();
        SttJobResult result = SttJobResult.done(List.of(new SttSegment(0.0, 3.52, "오늘 회의를 시작하겠습니다.")));

        // when
        transcriptService().applyResult(TRANSCRIPT_ID, result);

        // then
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.DONE);
        assertThat(transcript.getContent())
            .isEqualTo("[{\"start\":0.0,\"end\":3.52,\"text\":\"오늘 회의를 시작하겠습니다.\"}]");
    }

    @Test
    @DisplayName("워커가 failed이거나 작업을 모르면(404) 다시 시도 횟수를 세고 PENDING으로 되돌린다")
    void applyResult_failedAndNotFound() throws IOException {
        // given
        Transcript failed = processingTranscript();

        // when
        transcriptService().applyResult(TRANSCRIPT_ID, SttJobResult.of(SttJobStatus.FAILED));
        failed.startProcessing("job-2");
        transcriptService().applyResult(TRANSCRIPT_ID, SttJobResult.of(SttJobStatus.NOT_FOUND));

        // then
        assertThat(failed.getStatus()).isEqualTo(TranscriptStatus.PENDING);
        assertThat(failed.getRetryCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("워커가 아직 변환 중이면(queued, processing) 상태를 바꾸지 않는다")
    void applyResult_stillRunning() throws IOException {
        // given
        Transcript transcript = processingTranscript();

        // when
        transcriptService().applyResult(TRANSCRIPT_ID, SttJobResult.of(SttJobStatus.QUEUED));
        transcriptService().applyResult(TRANSCRIPT_ID, SttJobResult.of(SttJobStatus.PROCESSING));

        // then
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.PROCESSING);
        assertThat(transcript.getRetryCount()).isZero();
    }

    @Test
    @DisplayName("호스트가 다시 변환하면 그 회의의 FAILED 전사가 PENDING으로 돌아간다")
    void retryFailedTranscripts_success() throws IOException {
        // given
        Meeting meeting = meeting();
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.of(meeting));
        Transcript failed = transcript(recording(1L, "meeting-12/a.webm", new byte[] {1}));
        failed.fail(LocalDateTime.now());
        when(transcriptRepository.findAllByMeetingIdAndStatus(MEETING_ID, TranscriptStatus.FAILED))
            .thenReturn(List.of(failed));

        // when
        transcriptService().retryFailedTranscripts(MEETING_ID, HOST_ID);

        // then
        assertThat(failed.getStatus()).isEqualTo(TranscriptStatus.PENDING);
        assertThat(failed.getFailedAt()).isNull();
    }

    @Test
    @DisplayName("다시 변환: 없는 회의 404, 주최자가 아니면 403, FAILED 전사가 없으면 409")
    void retryFailedTranscripts_rejected() {
        // given
        Meeting meeting = meeting();
        when(meetingAccessRepository.findMeetingWithHost(99L)).thenReturn(Optional.empty());
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.of(meeting));
        when(transcriptRepository.findAllByMeetingIdAndStatus(MEETING_ID, TranscriptStatus.FAILED))
            .thenReturn(List.of());

        // when & then
        assertStatus(() -> transcriptService().retryFailedTranscripts(99L, HOST_ID), HttpStatus.NOT_FOUND);
        assertStatus(() -> transcriptService().retryFailedTranscripts(MEETING_ID, OTHER_MEMBER_ID),
            HttpStatus.FORBIDDEN);
        assertStatus(() -> transcriptService().retryFailedTranscripts(MEETING_ID, HOST_ID), HttpStatus.CONFLICT);
    }

    private void assertStatus(Runnable call, HttpStatus expected) {
        assertThatThrownBy(call::run)
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(expected);
    }

    private List<Transcript> captureSaved() {
        List<Transcript> saved = new ArrayList<>();
        when(transcriptRepository.save(any(Transcript.class))).thenAnswer(invocation -> {
            saved.add(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        return saved;
    }

    private Transcript processingTranscript() throws IOException {
        Transcript transcript = transcript(recording(1L, "meeting-12/a.webm", new byte[] {1}));
        ReflectionTestUtils.setField(transcript, "id", TRANSCRIPT_ID);
        transcript.startProcessing("job-1");
        when(transcriptRepository.findById(TRANSCRIPT_ID)).thenReturn(Optional.of(transcript));
        return transcript;
    }

    private Transcript transcript(Recording recording) {
        return Transcript.builder().recording(recording).build();
    }

    // content가 null이면 파일을 만들지 않는다(파일이 사라진 녹음).
    private Recording recording(Long id, String filePath, byte[] content) throws IOException {
        if (content != null) {
            Path file = storageDir.resolve(filePath);
            Files.createDirectories(file.getParent());
            Files.write(file, content);
        }
        Recording recording = mock(Recording.class);
        when(recording.getId()).thenReturn(id);
        when(recording.getFilePath()).thenReturn(filePath);
        return recording;
    }

    private Meeting meeting() {
        Member host = mock(Member.class);
        when(host.getId()).thenReturn(HOST_ID);
        Meeting meeting = mock(Meeting.class);
        when(meeting.getHost()).thenReturn(host);
        return meeting;
    }
}
