package sevendwarfs.minty.minty.recording.service;

import jakarta.annotation.PreDestroy;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import sevendwarfs.minty.minty.recording.integration.SttClient;

/** HTTP 변환은 별도 스레드에서 기다려 WebSocket 종료 처리를 막지 않습니다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class TranscriptSubmissionService {

    private final TranscriptService transcriptService;
    private final SttClient sttClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public synchronized void submitRecording(Long recordingId) {
        Optional<TranscriptSubmitTarget> target = transcriptService.prepareRecordingSubmit(recordingId);
        if (target.isEmpty()) {
            return;
        }
        TranscriptSubmitTarget task = target.get();
        transcriptService.startSynchronousProcessing(task.transcriptId());
        try {
            executor.execute(() -> transcribe(task));
        } catch (RejectedExecutionException exception) {
            transcriptService.failSynchronousProcessing(task.transcriptId());
            log.warn("STT execution unavailable. transcriptId={}", task.transcriptId(), exception);
        }
    }

    private void transcribe(TranscriptSubmitTarget task) {
        try {
            transcriptService.applyResult(task.transcriptId(), sttClient.transcribe(task.file()));
        } catch (RuntimeException exception) {
            log.warn("STT transcription failed. transcriptId={}", task.transcriptId(), exception);
            transcriptService.failSynchronousProcessing(task.transcriptId());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterRestart() {
        transcriptService.failInterruptedTranscripts();
        transcriptService.createPendingTranscripts();
        for (Long recordingId : transcriptService.findPendingRecordingIds()) {
            submitRecording(recordingId);
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
