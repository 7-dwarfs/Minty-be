package sevendwarfs.minty.minty.recording.integration;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * STT 워커(stt-worker/)를 부르는 클라이언트입니다(stt.client=whisper). 계약은 stt-worker/API.md입니다.
 * 워커 응답은 내부 API라 ApiResponse로 감싸지 않으므로, 워커 JSON 모양 그대로 받는 record를 따로 둡니다.
 */
@Component
@ConditionalOnProperty(name = "stt.client", havingValue = "whisper")
public class WhisperWorkerSttClient implements SttClient {

    private static final String TRANSCRIPTIONS_PATH = "/transcriptions";
    private static final String TRANSCRIPTION_PATH = "/transcriptions/{jobId}";
    private static final String FILE_PART_NAME = "file";

    private final RestClient client;

    @Autowired
    public WhisperWorkerSttClient(
        @Value("${stt.worker.url:http://localhost:9000}") String workerUrl,
        @Value("${stt.worker.timeout:5s}") Duration timeout
    ) {
        this.client = createClient(workerUrl, timeout);
    }

    /*
     * 4xx·5xx·연결 실패를 모두 "워커에 맡기지 못함"으로 본다. 어느 쪽이든 작업 번호를 받지 못했으니
     * 녹음은 PENDING 그대로 두고 다음 차례에 다시 보낸다(API.md: POST 실패는 retry_count를 세지 않음).
     */
    @Override
    public String submit(Path file) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add(FILE_PART_NAME, new FileSystemResource(file));
        WorkerSubmitResponse response;
        try {
            response = client.post()
                .uri(TRANSCRIPTIONS_PATH)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .body(WorkerSubmitResponse.class);
        } catch (RestClientException exception) {
            throw new SttWorkerUnavailableException("STT 워커에 변환 작업을 맡기지 못했습니다.", exception);
        }
        if (response == null || !StringUtils.hasText(response.jobId())) {
            throw new SttWorkerUnavailableException("STT 워커가 작업 번호를 돌려주지 않았습니다.");
        }
        return response.jobId();
    }

    // 404는 워커가 다시 켜져 작업을 잊은 것이라 예외가 아니라 NOT_FOUND 결과로 돌려준다.
    @Override
    public SttJobResult fetch(String sttJobId) {
        try {
            return client.get()
                .uri(TRANSCRIPTION_PATH, sttJobId)
                .accept(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                        return SttJobResult.of(SttJobStatus.NOT_FOUND);
                    }
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new SttWorkerUnavailableException(
                            "STT 워커 작업 조회에 실패했습니다. status=" + response.getStatusCode().value());
                    }
                    return toResult(response.bodyTo(WorkerJobResponse.class));
                });
        } catch (RestClientException exception) {
            throw new SttWorkerUnavailableException("STT 워커에 작업 상태를 묻지 못했습니다.", exception);
        }
    }

    /*
     * done인데 segments가 없으면 워커가 약속을 어긴 것이다. 같은 작업을 계속 조회해도 바뀌지 않으므로
     * failed와 같게 다뤄 다시 시도 횟수를 센다. 모르는 status는 워커 버전이 다를 수 있어 조회를 멈추지 않는다.
     */
    private static SttJobResult toResult(WorkerJobResponse response) {
        if (response == null || response.status() == null) {
            throw new SttWorkerUnavailableException("STT 워커 응답에 status가 없습니다.");
        }
        return switch (response.status()) {
            case "queued" -> SttJobResult.of(SttJobStatus.QUEUED);
            case "processing" -> SttJobResult.of(SttJobStatus.PROCESSING);
            case "done" -> response.segments() == null
                ? SttJobResult.of(SttJobStatus.FAILED)
                : SttJobResult.done(response.segments());
            case "failed" -> SttJobResult.of(SttJobStatus.FAILED);
            default -> throw new SttWorkerUnavailableException("알 수 없는 STT 작업 상태입니다. status=" + response.status());
        };
    }

    // 연결과 응답 대기에 같은 제한 시간을 쓴다. 변환 전체 시간이 아니라 요청 한 번의 제한이다(변환은 조회로 기다림).
    private static RestClient createClient(String workerUrl, Duration timeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder()
            .baseUrl(workerUrl)
            .requestFactory(requestFactory)
            .build();
    }

    // POST /transcriptions 응답: {jobId, status}
    private record WorkerSubmitResponse(String jobId, String status) {
    }

    // GET /transcriptions/{jobId} 응답: {jobId, status, segments, error}. error는 참고용이라 판단에 쓰지 않는다.
    private record WorkerJobResponse(String jobId, String status, List<SttSegment> segments, String error) {
    }
}
