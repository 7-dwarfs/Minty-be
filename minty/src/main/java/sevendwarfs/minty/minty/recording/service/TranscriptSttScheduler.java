package sevendwarfs.minty.minty.recording.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.recording.integration.SttClient;
import sevendwarfs.minty.minty.recording.integration.SttJobResult;
import sevendwarfs.minty.minty.recording.integration.SttWorkerUnavailableException;

/**
 * 끝난 녹음을 STT 워커에 보내고 결과를 받아 오는 주기 작업입니다.
 * 한 번 돌 때 ① 끝난 녹음의 전사를 PENDING으로 만들고 ② 워커에 맡긴 작업의 결과를 묻고 ③ 다음 PENDING 하나를 보냅니다.
 * 워커 호출(HTTP)은 DB 트랜잭션 밖에서 해서, 워커가 느려도 DB 연결을 붙잡지 않습니다.
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class TranscriptSttScheduler {

    private static final long INITIAL_DELAY_MILLIS = 10_000;
    // 녹음 1분 변환에 몇 초가 걸리므로(RTF 약 0.05) 5초마다 물어도 결과를 늦게 알게 되는 시간이 짧다.
    private static final long RUN_INTERVAL_MILLIS = 5_000;

    private final TranscriptService transcriptService;
    private final SttClient sttClient;

    // fixedDelay라 앞 실행이 끝난 뒤 5초를 센다. 실행이 겹치지 않아 같은 PENDING을 두 번 보내지 않는다.
    @Scheduled(initialDelay = INITIAL_DELAY_MILLIS, fixedDelay = RUN_INTERVAL_MILLIS)
    public void run() {
        transcriptService.createPendingTranscripts();
        // 결과를 먼저 받아야 이번 차례에 다음 녹음을 바로 보낼 수 있다. 워커가 꺼져 있으면 보내지 않는다.
        if (pollProcessingJobs()) {
            submitNextPending();
        }
    }

    // 워커에 닿지 못하면 false. 남은 작업도 같은 워커라 더 묻지 않는다.
    boolean pollProcessingJobs() {
        for (TranscriptPollTarget target : transcriptService.findProcessingJobs()) {
            SttJobResult result;
            try {
                result = sttClient.fetch(target.sttJobId());
            } catch (SttWorkerUnavailableException exception) {
                log.warn("STT worker is unavailable while polling. transcriptId={}, reason={}",
                    target.transcriptId(), exception.getMessage());
                return false;
            }
            transcriptService.applyResult(target.transcriptId(), result);
        }
        return true;
    }

    // 맡기지 못하면 PENDING 그대로 두고 다시 시도 횟수를 세지 않는다. 다음 차례에 같은 전사를 다시 보낸다.
    void submitNextPending() {
        Optional<TranscriptSubmitTarget> target = transcriptService.prepareNextSubmit();
        if (target.isEmpty()) {
            return;
        }
        String sttJobId;
        try {
            sttJobId = sttClient.submit(target.get().file());
        } catch (SttWorkerUnavailableException exception) {
            log.warn("STT worker is unavailable while submitting. transcriptId={}, reason={}",
                target.get().transcriptId(), exception.getMessage());
            return;
        }
        transcriptService.startProcessing(target.get().transcriptId(), sttJobId);
    }
}
