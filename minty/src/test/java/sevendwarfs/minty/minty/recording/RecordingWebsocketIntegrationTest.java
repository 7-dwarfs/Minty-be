package sevendwarfs.minty.minty.recording;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 서버를 띄워 FE 녹음 훅과 같은 순서(시작 API → /ws START → STARTED → 바이너리 조각 → 닫기)로 확인합니다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RecordingWebsocketIntegrationTest {

    private static final String ALLOWED_ORIGIN = "http://localhost:5173";
    private static final int CHUNK_SIZE = 4_000;
    private static final int CHUNK_COUNT = 10;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void recordingStorage(DynamicPropertyRegistry registry) {
        registry.add("recording.storage-dir", () -> storageDir.toString());
        // 브라우저처럼 Origin을 보내므로, CORS가 FE 주소를 허용하도록 맞춘다(test 프로필에는 값이 없다).
        registry.add("frontend.origin", () -> ALLOWED_ORIGIN);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RecordingMeetingAccessRepository meetingRepository;

    @Autowired
    private RecordingRepository recordingRepository;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("시작 API로 받은 입장권으로 /ws에 START하고 보낸 조각이 원본과 같은 파일 하나가 되고, 정상 종료하면 ended_at이 채워진다")
    void recordAndCloseNormally() throws Exception {
        // given
        Member host = saveHost("normal");
        Meeting meeting = saveMeeting(host);
        byte[] original = randomBytes(CHUNK_SIZE * CHUNK_COUNT + 77);
        JsonNode started = startRecordingApi(meeting.getId(), host.getId());

        try (HttpClient client = HttpClient.newHttpClient()) {
            Listener listener = new Listener();
            WebSocket socket = openSocket(client, listener);

            // when
            sendStart(socket, started.get("ticket").asText());
            JsonNode startedMessage = jsonMapper.readTree(listener.firstText.get(5, TimeUnit.SECONDS));
            for (int offset = 0; offset < original.length; offset += CHUNK_SIZE) {
                byte[] chunk = Arrays.copyOfRange(original, offset, Math.min(offset + CHUNK_SIZE, original.length));
                socket.sendBinary(ByteBuffer.wrap(chunk), true).get(5, TimeUnit.SECONDS);
            }
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "").get(5, TimeUnit.SECONDS);
            listener.closed.get(5, TimeUnit.SECONDS);

            // then
            assertThat(startedMessage.get("type").asText()).isEqualTo("STARTED");
            assertThat(startedMessage.get("requestId").asText()).isEqualTo("request-1");
            Long recordingId = started.get("recordingId").asLong();
            assertThat(startedMessage.get("payload").get("recordingId").asLong()).isEqualTo(recordingId);
            Recording recording = awaitEnded(recordingId);
            assertThat(Files.readAllBytes(storageDir.resolve(recording.getFilePath()))).isEqualTo(original);
        }
    }

    @Test
    @DisplayName("연결이 갑자기 끊겨도(1006) 그때까지 받은 조각이 파일로 남고 ended_at이 채워진다")
    void recordAndAbort() throws Exception {
        // given
        Member host = saveHost("abort");
        Meeting meeting = saveMeeting(host);
        byte[] firstChunk = randomBytes(CHUNK_SIZE);
        JsonNode started = startRecordingApi(meeting.getId(), host.getId());

        try (HttpClient client = HttpClient.newHttpClient()) {
            Listener listener = new Listener();
            WebSocket socket = openSocket(client, listener);
            sendStart(socket, started.get("ticket").asText());
            listener.firstText.get(5, TimeUnit.SECONDS);
            socket.sendBinary(ByteBuffer.wrap(firstChunk), true).get(5, TimeUnit.SECONDS);

            // when
            socket.abort();

            // then
            Recording recording = awaitEnded(started.get("recordingId").asLong());
            assertThat(Files.readAllBytes(storageDir.resolve(recording.getFilePath()))).isEqualTo(firstChunk);
        }
    }

    @Test
    @DisplayName("주최자가 아니면 녹음 시작 API가 403을 준다")
    void startRecording_notHost() throws Exception {
        // given
        Member host = saveHost("owner");
        Member other = saveHost("other");
        Meeting meeting = saveMeeting(host);

        // when
        HttpResponse<String> response = postStart(meeting.getId(), other.getId());

        // then
        assertThat(response.statusCode()).isEqualTo(403);
    }

    private JsonNode startRecordingApi(Long meetingId, Long memberId) throws Exception {
        HttpResponse<String> response = postStart(meetingId, memberId);
        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = jsonMapper.readTree(response.body());
        assertThat(body.get("status").asInt()).isEqualTo(201);
        return body.get("data");
    }

    private HttpResponse<String> postStart(Long meetingId, Long memberId) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/api/meetings/" + meetingId + "/recordings"))
            .header(HttpHeaders.AUTHORIZATION,
                JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(memberId))
            .POST(HttpRequest.BodyPublishers.noBody())
            .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private WebSocket openSocket(HttpClient client, Listener listener) throws Exception {
        return client.newWebSocketBuilder()
            .header("Origin", ALLOWED_ORIGIN)
            .buildAsync(URI.create("ws://localhost:" + port + "/ws"), listener)
            .get(5, TimeUnit.SECONDS);
    }

    private void sendStart(WebSocket socket, String ticket) throws Exception {
        String start = """
            {"domain":"RECORDING","type":"START","requestId":"request-1","payload":{"ticket":"%s"}}
            """.formatted(ticket);
        socket.sendText(start, true).get(5, TimeUnit.SECONDS);
    }

    private Recording awaitEnded(Long recordingId) throws InterruptedException {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            Recording recording = recordingRepository.findById(recordingId).orElseThrow();
            if (recording.getEndedAt() != null) {
                return recording;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("ended_at이 채워지지 않았습니다. recordingId=" + recordingId);
    }

    private Member saveHost(String suffix) {
        return memberRepository.save(Member.builder()
            .provider(AuthProvider.GITHUB)
            .providerId("recording-test-" + suffix + "-" + System.nanoTime())
            .name("host-" + suffix)
            .email(suffix + "@example.com")
            .build());
    }

    private Meeting saveMeeting(Member host) {
        LocalDateTime startAt = LocalDateTime.now().plusMinutes(1);
        return meetingRepository.save(Meeting.builder()
            .host(host)
            .title("녹음 테스트")
            .location("온라인")
            .maxParticipants(5)
            .startAt(startAt)
            .endAt(startAt.plusHours(1))
            .build());
    }

    private byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        new Random(7).nextBytes(bytes);
        return bytes;
    }

    private static final class Listener implements WebSocket.Listener {

        private final CompletableFuture<String> firstText = new CompletableFuture<>();
        private final CompletableFuture<Integer> closed = new CompletableFuture<>();
        private final StringBuilder text = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                firstText.complete(text.toString());
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            closed.complete(statusCode);
            return null;
        }
    }
}
