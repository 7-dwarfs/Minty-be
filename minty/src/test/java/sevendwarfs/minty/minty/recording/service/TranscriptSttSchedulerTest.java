package sevendwarfs.minty.minty.recording.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.recording.integration.SttClient;
import sevendwarfs.minty.minty.recording.integration.SttJobResult;
import sevendwarfs.minty.minty.recording.integration.SttJobStatus;
import sevendwarfs.minty.minty.recording.integration.SttWorkerUnavailableException;

class TranscriptSttSchedulerTest {

    private static final Long TRANSCRIPT_ID = 300L;
    private static final Path FILE = Path.of("meeting-12/a.webm");

    private final TranscriptService transcriptService = mock(TranscriptService.class);
    private final SttClient sttClient = mock(SttClient.class);
    private final TranscriptSttScheduler scheduler = new TranscriptSttScheduler(transcriptService, sttClient);

    @Test
    @DisplayName("PENDING을 워커에 맡기면 받은 작업 번호로 PROCESSING을 기록한다")
    void run_submitsPending() {
        // given
        when(transcriptService.findProcessingJobs()).thenReturn(List.of());
        when(transcriptService.prepareNextSubmit())
            .thenReturn(Optional.of(new TranscriptSubmitTarget(TRANSCRIPT_ID, 1L, FILE)));
        when(sttClient.submit(FILE)).thenReturn("job-1");

        // when
        scheduler.run();

        // then
        verify(transcriptService).createPendingTranscripts();
        verify(transcriptService).startProcessing(TRANSCRIPT_ID, "job-1");
    }

    @Test
    @DisplayName("워커가 꺼져 맡기지 못하면 PENDING 그대로 두고 횟수를 세지 않는다")
    void run_submitWorkerUnavailable() {
        // given
        when(transcriptService.findProcessingJobs()).thenReturn(List.of());
        when(transcriptService.prepareNextSubmit())
            .thenReturn(Optional.of(new TranscriptSubmitTarget(TRANSCRIPT_ID, 1L, FILE)));
        when(sttClient.submit(FILE)).thenThrow(new SttWorkerUnavailableException("connection refused"));

        // when
        scheduler.run();

        // then
        verify(transcriptService, never()).startProcessing(any(), anyString());
        verify(transcriptService, never()).applyResult(any(), any());
    }

    @Test
    @DisplayName("작업 조회 결과를 서비스에 넘기고, 조회 중 워커가 꺼져 있으면 새 작업도 보내지 않는다")
    void run_pollThenStopWhenUnavailable() {
        // given
        when(transcriptService.findProcessingJobs())
            .thenReturn(List.of(new TranscriptPollTarget(TRANSCRIPT_ID, "job-1")));
        SttJobResult running = SttJobResult.of(SttJobStatus.PROCESSING);
        when(sttClient.fetch("job-1")).thenReturn(running).thenThrow(new SttWorkerUnavailableException("timeout"));

        // when
        scheduler.run();
        scheduler.run();

        // then
        verify(transcriptService).applyResult(TRANSCRIPT_ID, running);
        verify(transcriptService, times(1)).prepareNextSubmit();
    }
}
