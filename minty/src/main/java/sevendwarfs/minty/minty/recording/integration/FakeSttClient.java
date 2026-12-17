package sevendwarfs.minty.minty.recording.integration;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 워커 없이 변환 흐름을 끝까지 돌려 보는 가짜 STT입니다(stt.client=fake, 기본값).
 * 맡긴 작업은 다음 조회에서 바로 끝나고, 정해진 문장 하나를 돌려줍니다.
 */
@Component
@ConditionalOnProperty(name = "stt.client", havingValue = "fake", matchIfMissing = true)
public class FakeSttClient implements SttClient {

    private static final SttSegment FAKE_SEGMENT =
        new SttSegment(0.0, 1.0, "가짜 STT 결과입니다. 실제 변환은 STT_CLIENT=whisper로 확인합니다.");

    private final Set<String> jobIds = ConcurrentHashMap.newKeySet();

    @Override
    public String submit(Path file) {
        String jobId = UUID.randomUUID().toString();
        jobIds.add(jobId);
        return jobId;
    }

    // 워커처럼 서버가 다시 켜지면 작업을 잊는다(메모리에만 둠). 그래서 404 경로도 로컬에서 볼 수 있다.
    @Override
    public SttJobResult fetch(String sttJobId) {
        if (!jobIds.remove(sttJobId)) {
            return SttJobResult.of(SttJobStatus.NOT_FOUND);
        }
        return SttJobResult.done(List.of(FAKE_SEGMENT));
    }
}
