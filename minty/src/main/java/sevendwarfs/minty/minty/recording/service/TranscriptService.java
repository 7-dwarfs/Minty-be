package sevendwarfs.minty.minty.recording.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import sevendwarfs.minty.minty.recording.integration.SttJobResult;
import sevendwarfs.minty.minty.recording.integration.SttSegment;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;
import sevendwarfs.minty.minty.recording.repository.TranscriptRepository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 녹음을 텍스트로 바꾸는(STT) 작업의 상태를 DB에 기록합니다.
 * 워커 호출은 TranscriptSttScheduler가 트랜잭션 밖에서 하고, 이 서비스는 그 앞뒤의 짧은 트랜잭션만 맡습니다.
 * 워커 응답과 상태의 대응은 stt-worker/API.md의 "Spring 상태와의 대응"을 따릅니다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TranscriptService {

    private final TranscriptRepository transcriptRepository;
    private final RecordingRepository recordingRepository;
    private final RecordingMeetingAccessRepository meetingAccessRepository;
    private final RecordingFileStorage fileStorage;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    /*
     * 끝난 녹음마다 전사를 PENDING으로 만든다. 파일 상태를 먼저 보고 워커에 보낼 필요가 없는 녹음은 여기서 끝낸다.
     * - 파일이 없음: 다시 보내도 소용없으므로 바로 FAILED
     * - 0바이트(입장권만 받고 조각 없이 끝남): 말소리 없음으로 DONE
     */
    @Transactional
    public int createPendingTranscripts() {
        List<Recording> recordings = recordingRepository.findAllEndedWithoutTranscript();
        for (Recording recording : recordings) {
            Transcript transcript = Transcript.builder().recording(recording).build();
            Path file = fileStorage.resolve(recording.getFilePath());
            if (!Files.isRegularFile(file)) {
                transcript.fail(LocalDateTime.now());
                log.warn("Recording file is missing. recordingId={}", recording.getId());
            } else if (readSize(file) == 0) {
                transcript.completeWithoutSpeech();
            }
            transcriptRepository.save(transcript);
        }
        return recordings.size();
    }

    /*
     * 워커는 GPU 한 대로 한 번에 하나씩 변환한다. 워커에 맡긴 작업(PROCESSING)이 있으면 보내지 않고,
     * 없을 때 가장 오래된 PENDING 하나만 꺼낸다. 워커가 다시 켜져 작업을 잃어도 잃는 작업이 하나뿐이다.
     */
    @Transactional
    public Optional<TranscriptSubmitTarget> prepareNextSubmit() {
        if (transcriptRepository.existsByStatus(TranscriptStatus.PROCESSING)) {
            return Optional.empty();
        }
        Optional<Transcript> pending = transcriptRepository.findFirstByStatusOrderByIdAsc(TranscriptStatus.PENDING);
        if (pending.isEmpty()) {
            return Optional.empty();
        }
        Transcript transcript = pending.get();
        Recording recording = transcript.getRecording();
        Path file = fileStorage.resolve(recording.getFilePath());
        // PENDING이 된 뒤 파일이 지워졌으면 보내지 않는다. 남겨 두면 매번 이 전사에서 막힌다.
        if (!Files.isRegularFile(file)) {
            transcript.fail(LocalDateTime.now());
            log.warn("Recording file is missing. transcriptId={}, recordingId={}",
                transcript.getId(), recording.getId());
            return Optional.empty();
        }
        return Optional.of(new TranscriptSubmitTarget(transcript.getId(), recording.getId(), file));
    }

    @Transactional
    public void startProcessing(Long transcriptId, String sttJobId) {
        Transcript transcript = findTranscript(transcriptId);
        transcript.startProcessing(sttJobId);
        log.info("Transcript submitted to STT worker. transcriptId={}, sttJobId={}", transcriptId, sttJobId);
    }

    public List<TranscriptPollTarget> findProcessingJobs() {
        return transcriptRepository.findAllByStatusOrderByIdAsc(TranscriptStatus.PROCESSING).stream()
            .map(transcript -> new TranscriptPollTarget(transcript.getId(), transcript.getSttJobId()))
            .toList();
    }

    /*
     * 워커 조회 결과를 전사 상태에 반영한다. queued·processing은 그대로 두고 다음에 다시 묻는다.
     * failed와 404는 같은 규칙(다시 시도 횟수를 세고, 상한이면 FAILED)으로 다룬다.
     */
    @Transactional
    public void applyResult(Long transcriptId, SttJobResult result) {
        Transcript transcript = findTranscript(transcriptId);
        if (transcript.getStatus() != TranscriptStatus.PROCESSING) {
            return;
        }
        switch (result.status()) {
            case QUEUED, PROCESSING -> {
            }
            case DONE -> {
                transcript.complete(toContent(result.segments()));
                log.info("Transcript completed. transcriptId={}, segmentCount={}",
                    transcriptId, result.segments().size());
            }
            case FAILED, NOT_FOUND -> {
                transcript.failAttempt(LocalDateTime.now());
                log.warn("STT job did not finish. transcriptId={}, workerStatus={}, retryCount={}, status={}",
                    transcriptId, result.status(), transcript.getRetryCount(), transcript.getStatus());
            }
        }
    }

    /*
     * 상한을 넘어 FAILED가 된 전사를 호스트가 다시 변환한다. 그 회의의 FAILED 전사만 PENDING으로 되돌리고,
     * 실제로 보내는 일은 스케줄러가 한다. 되돌릴 전사가 없으면 지금 상태와 맞지 않는 요청이라 409다.
     */
    @Transactional
    public void retryFailedTranscripts(Long meetingId, Long memberId) {
        Meeting meeting = meetingAccessRepository.findMeetingWithHost(meetingId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."));

        if (!meeting.getHost().getId().equals(memberId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "회의 주최자만 다시 변환할 수 있습니다.");
        }

        List<Transcript> failedTranscripts =
            transcriptRepository.findAllByMeetingIdAndStatus(meetingId, TranscriptStatus.FAILED);
        if (failedTranscripts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "다시 변환할 실패한 전사가 없습니다.");
        }

        failedTranscripts.forEach(Transcript::retryTranscription);
        log.info("Failed transcripts queued again. meetingId={}, count={}", meetingId, failedTranscripts.size());
    }

    private Transcript findTranscript(Long transcriptId) {
        return transcriptRepository.findById(transcriptId)
            .orElseThrow(() -> new IllegalStateException("전사를 찾을 수 없습니다. transcriptId=" + transcriptId));
    }

    // 워커 결과의 segments를 그대로 JSON 배열로 저장한다(구간 JSON: [{start,end,text}]).
    private String toContent(List<SttSegment> segments) {
        return jsonMapper.writeValueAsString(segments);
    }

    private static long readSize(Path file) {
        try {
            return Files.size(file);
        } catch (IOException exception) {
            throw new UncheckedIOException("녹음 파일 크기를 읽지 못했습니다.", exception);
        }
    }
}
