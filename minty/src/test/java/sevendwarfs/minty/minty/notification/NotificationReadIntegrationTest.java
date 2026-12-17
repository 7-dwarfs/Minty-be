//package sevendwarfs.minty.minty.notification;
//
//import static org.assertj.core.api.Assertions.assertThat;
//
//import jakarta.persistence.EntityManager;
//import java.net.URI;
//import java.net.http.HttpClient;
//import java.net.http.HttpRequest;
//import java.net.http.HttpResponse;
//import java.time.LocalDateTime;
//import java.util.UUID;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.test.web.server.LocalServerPort;
//import org.springframework.http.HttpHeaders;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.support.TransactionTemplate;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.member.entity.AuthProvider;
//import sevendwarfs.minty.minty.member.entity.Member;
//import sevendwarfs.minty.minty.notification.entity.Notification;
//import sevendwarfs.minty.minty.notification.entity.NotificationType;
//import sevendwarfs.minty.minty.notification.repository.NotificationRepository;
//
//@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
//@ActiveProfiles("test")
//class NotificationReadIntegrationTest {
//
//    @LocalServerPort
//    private int port;
//
//    @Autowired
//    private EntityManager entityManager;
//
//    @Autowired
//    private PlatformTransactionManager transactionManager;
//
//    @Autowired
//    private NotificationRepository repository;
//
//    @Autowired
//    private JwtTokenProvider jwtTokenProvider;
//
//    @Test
//    @DisplayName("본인 알림 읽음 처리와 반복 요청은 최초 읽은 시각을 유지한다")
//    void readOwnNotification() throws Exception {
//        // given
//        long[] ids = createNotification();
//        // when
//        HttpResponse<String> first = patch(ids[1], ids[0]);
//        LocalDateTime firstReadAt = repository.findById(ids[1]).orElseThrow().getReadAt();
//        HttpResponse<String> second = patch(ids[1], ids[0]);
//        // then
//        assertThat(first.statusCode()).isEqualTo(200);
//        assertThat(first.body()).contains("\"status\":200");
//        assertThat(firstReadAt).isNotNull();
//        assertThat(second.statusCode()).isEqualTo(200);
//        assertThat(repository.findById(ids[1]).orElseThrow().getReadAt()).isEqualTo(firstReadAt);
//    }
//
//    @Test
//    @DisplayName("다른 회원의 알림과 없는 알림, 인증되지 않은 요청을 거절한다")
//    void rejectInvalidRequests() throws Exception {
//        // given
//        long[] ids = createNotification();
//        // when & then
//        assertThat(patch(ids[1], ids[0] + 100000).statusCode()).isEqualTo(403);
//        assertThat(patch(Long.MAX_VALUE, ids[0]).statusCode()).isEqualTo(404);
//        assertThat(patch(ids[1], null).statusCode()).isEqualTo(401);
//        assertThat(repository.findById(ids[1]).orElseThrow().getReadAt()).isNull();
//    }
//
//    private long[] createNotification() {
//        return new TransactionTemplate(transactionManager).execute(status -> {
//            Member receiver = Member.builder().provider(AuthProvider.KAKAO)
//                    .providerId(UUID.randomUUID().toString()).name("회원").build();
//            entityManager.persist(receiver);
//            Notification notification = Notification.builder().receiver(receiver)
//                    .type(NotificationType.MEETING_INVITED).message("회의에 초대되었습니다.").build();
//            entityManager.persist(notification);
//            return new long[] {receiver.getId(), notification.getId()};
//        });
//    }
//
//    private HttpResponse<String> patch(long notificationId, Long memberId) throws Exception {
//        HttpRequest.Builder request = HttpRequest.newBuilder()
//                .uri(URI.create("http://localhost:" + port + "/api/notifications/" + notificationId + "/read"))
//                .method("PATCH", HttpRequest.BodyPublishers.noBody());
//        if (memberId != null) {
//            request.header(HttpHeaders.AUTHORIZATION,
//                    JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(memberId));
//        }
//        try (HttpClient client = HttpClient.newHttpClient()) {
//            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
//        }
//    }
//}
