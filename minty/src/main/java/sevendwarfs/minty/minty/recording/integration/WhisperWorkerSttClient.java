package sevendwarfs.minty.minty.recording.integration;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** STT 워커에 파일을 보내고 변환이 끝날 때까지 응답을 기다립니다. */
@Component
public class WhisperWorkerSttClient implements SttClient {

    private final RestClient client;

    public WhisperWorkerSttClient(
        @Value("${stt.worker.url:http://localhost:9000}") String workerUrl,
        @Value("${stt.worker.timeout:5s}") Duration connectTimeout,
        @Value("${stt.worker.transcription-timeout:1h}") Duration transcriptionTimeout
    ) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(transcriptionTimeout);
        this.client = RestClient.builder().baseUrl(workerUrl).requestFactory(requestFactory).build();
    }

    @Override
    public SttJobResult transcribe(Path file) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("file", new FileSystemResource(file));
        try {
            WorkerResponse response = client.post().uri("/transcriptions")
                .contentType(MediaType.MULTIPART_FORM_DATA).body(parts).retrieve().body(WorkerResponse.class);
            if (response == null || response.segments() == null) {
                throw new SttWorkerUnavailableException("STT 워커 응답에 변환 결과가 없습니다.");
            }
            return SttJobResult.done(response.segments());
        } catch (RestClientException exception) {
            throw new SttWorkerUnavailableException("STT 워커 변환 요청에 실패했습니다.", exception);
        }
    }

    private record WorkerResponse(List<SttSegment> segments) {
    }
}
