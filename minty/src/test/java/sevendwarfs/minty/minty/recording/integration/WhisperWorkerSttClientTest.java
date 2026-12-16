package sevendwarfs.minty.minty.recording.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 가짜 HTTP 서버로 stt-worker/API.md의 응답을 흉내 내어, 클라이언트가 계약대로 보내고 읽는지 확인합니다.
 * 실제 워커(GPU)는 부르지 않습니다.
 */
class WhisperWorkerSttClientTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    @TempDir
    Path tempDir;

    private HttpServer server;
    private WhisperWorkerSttClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        client = new WhisperWorkerSttClient("http://127.0.0.1:" + server.getAddress().getPort(), TIMEOUT);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    @DisplayName("POST /transcriptions에 file 파트로 녹음을 보내고 202 응답의 jobId를 돌려준다")
    void submit_sendsMultipartFile() throws IOException {
        // given
        Path file = tempDir.resolve("a.webm");
        Files.writeString(file, "webm-bytes");
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        server.createContext("/transcriptions", exchange -> {
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.getResponseHeaders().add("Location", "/transcriptions/job-1");
            respond(exchange, 202, "{\"jobId\":\"job-1\",\"status\":\"queued\"}");
        });

        // when
        String jobId = client.submit(file);

        // then
        assertThat(jobId).isEqualTo("job-1");
        assertThat(contentType.get()).startsWith("multipart/form-data");
        assertThat(requestBody.get()).contains("name=\"file\"").contains("filename=\"a.webm\"").contains("webm-bytes");
    }

    @Test
    @DisplayName("done 응답의 segments를 그대로 읽고, 말소리가 없으면 빈 목록이다")
    void fetch_done() {
        // given
        server.createContext("/transcriptions/job-1", exchange -> respond(exchange, 200, """
            {"jobId":"job-1","status":"done",
             "segments":[{"start":0.0,"end":3.52,"text":"오늘 회의를 시작하겠습니다."}],"error":null}
            """));
        server.createContext("/transcriptions/job-silent", exchange -> respond(exchange, 200,
            "{\"jobId\":\"job-silent\",\"status\":\"done\",\"segments\":[],\"error\":null}"));

        // when
        SttJobResult result = client.fetch("job-1");
        SttJobResult silent = client.fetch("job-silent");

        // then
        assertThat(result.status()).isEqualTo(SttJobStatus.DONE);
        assertThat(result.segments()).containsExactly(new SttSegment(0.0, 3.52, "오늘 회의를 시작하겠습니다."));
        assertThat(silent.status()).isEqualTo(SttJobStatus.DONE);
        assertThat(silent.segments()).isEmpty();
    }

    @Test
    @DisplayName("queued·processing·failed는 상태만, 404는 예외가 아니라 NOT_FOUND 결과로 돌려준다")
    void fetch_otherStatuses() {
        // given
        server.createContext("/transcriptions/queued", exchange -> respond(exchange, 200,
            "{\"jobId\":\"queued\",\"status\":\"queued\",\"segments\":null,\"error\":null}"));
        server.createContext("/transcriptions/failed", exchange -> respond(exchange, 200,
            "{\"jobId\":\"failed\",\"status\":\"failed\",\"segments\":null,\"error\":\"decode error\"}"));
        server.createContext("/transcriptions/lost", exchange -> respond(exchange, 404,
            "{\"detail\":\"Not Found\"}"));

        // when & then
        assertThat(client.fetch("queued").status()).isEqualTo(SttJobStatus.QUEUED);
        assertThat(client.fetch("failed").status()).isEqualTo(SttJobStatus.FAILED);
        assertThat(client.fetch("lost").status()).isEqualTo(SttJobStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("워커 오류(500)와 꺼진 워커(연결 거부)는 SttWorkerUnavailableException이다")
    void workerUnavailable() throws IOException {
        // given
        server.createContext("/transcriptions/broken", exchange -> respond(exchange, 500, "error"));
        WhisperWorkerSttClient offline = new WhisperWorkerSttClient("http://127.0.0.1:" + unusedPort(), TIMEOUT);
        Path file = tempDir.resolve("b.webm");
        Files.writeString(file, "webm-bytes");

        // when & then
        assertThatThrownBy(() -> client.fetch("broken")).isInstanceOf(SttWorkerUnavailableException.class);
        assertThatThrownBy(() -> offline.submit(file)).isInstanceOf(SttWorkerUnavailableException.class);
        assertThatThrownBy(() -> offline.fetch("job-1")).isInstanceOf(SttWorkerUnavailableException.class);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static int unusedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
