package sevendwarfs.minty.minty.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.service.NotificationService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NotificationSseIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("HTTP 클라이언트가 SSE 구독 후 공통 응답 형식의 알림을 수신한다")
    void clientReceivesNotification() throws Exception {
        // given
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/notifications/stream"))
                .header(HttpHeaders.AUTHORIZATION,
                        JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(1L))
                .header("Accept", MediaType.TEXT_EVENT_STREAM_VALUE)
                .GET()
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            CompletableFuture<HttpResponse<java.util.stream.Stream<String>>> responseFuture =
                    client.sendAsync(request, HttpResponse.BodyHandlers.ofLines());
            SseEmitter emitter = awaitSubscription();

            // when
            notificationService.sendNotification(1L, new NotificationResponse(10L, 20L,
                    NotificationType.MEETING_INVITED, "회의에 초대되었습니다.", LocalDateTime.of(2026, 12, 13, 12, 0)));
            emitter.complete();

            // then
            HttpResponse<java.util.stream.Stream<String>> response = responseFuture.get(5, TimeUnit.SECONDS);
            try (java.util.stream.Stream<String> lines = response.body()) {
                List<String> event = lines.takeWhile(line -> !line.isEmpty()).toList();
                assertThat(response.statusCode()).isEqualTo(200);
                assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                        value -> assertThat(value).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE));
                assertThat(event).contains("event:notification");
                assertThat(event).anySatisfy(line -> assertThat(line)
                        .startsWith("data:")
                        .contains("\"status\":200", "\"notificationId\":10", "\"meetingId\":20",
                                "\"type\":\"MEETING_INVITED\"", "회의에 초대되었습니다.", "\"message\""));
            }
        }
    }

    private SseEmitter awaitSubscription() throws InterruptedException {
        ConcurrentMap<?, ?> emitters = (ConcurrentMap<?, ?>) ReflectionTestUtils.getField(notificationService, "emitters");
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!emitters.containsKey(1L) && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertThat(emitters.containsKey(1L)).isTrue();
        CopyOnWriteArrayList<?> connections = (CopyOnWriteArrayList<?>) emitters.get(1L);
        return (SseEmitter) connections.getFirst();
    }
}
