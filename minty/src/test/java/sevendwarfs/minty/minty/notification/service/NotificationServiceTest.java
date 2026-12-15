package sevendwarfs.minty.minty.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.repository.NotificationRepository;

class NotificationServiceTest {

    @Test
    @DisplayName("회원의 모든 연결에 공통 응답으로 감싼 알림을 전송한다")
    void sendNotification_sendsToEveryConnection() throws IOException {
        // given
        NotificationService service = new NotificationService(mock(NotificationRepository.class));
        SseEmitter first = mock(SseEmitter.class);
        SseEmitter second = mock(SseEmitter.class);
        addConnections(service, 1L, first, second);
        NotificationResponse notification = new NotificationResponse(1L, 2L, NotificationType.MEETING_INVITED,
                "회의에 초대되었습니다.", null);

        // when
        service.sendNotification(1L, notification);

        // then
        ArgumentCaptor<SseEmitter.SseEventBuilder> event = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(first).send(event.capture());
        verify(second).send(any(SseEmitter.SseEventBuilder.class));
        assertThat(event.getValue().build()).extracting(ResponseBodyEmitter.DataWithMediaType::getData)
                .anySatisfy(data -> {
                    assertThat(data).isInstanceOf(ApiResponse.class);
                    ApiResponse<?> response = (ApiResponse<?>) data;
                    assertThat(response.getStatus()).isEqualTo(200);
                    assertThat(response.getData()).isSameAs(notification);
                });
    }

    @Test
    @DisplayName("전송 실패한 연결을 제거하고 다른 연결에는 전송한다")
    void sendNotification_removesFailedConnection() throws IOException {
        // given
        NotificationService service = new NotificationService(mock(NotificationRepository.class));
        SseEmitter failed = mock(SseEmitter.class);
        SseEmitter active = mock(SseEmitter.class);
        ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emitters = addConnections(service, 1L, failed, active);
        doThrow(new IOException("연결 종료")).when(failed).send(any(SseEmitter.SseEventBuilder.class));

        // when
        service.sendNotification(1L, new NotificationResponse(1L, 2L, NotificationType.MEETING_INVITED,
                "회의에 초대되었습니다.", null));

        // then
        verify(active).send(any(SseEmitter.SseEventBuilder.class));
        assertThat(emitters.get(1L)).containsExactly(active);
    }

    @Test
    @DisplayName("구독 시 emitter를 등록하고 초기 connect 이벤트를 전송한다")
    void subscribeNotifications_registersEmitterAndSendsConnect() throws IOException {
        // given
        NotificationService service = new NotificationService(mock(NotificationRepository.class));

        // when
        try (MockedConstruction<SseEmitter> mocked = mockConstruction(SseEmitter.class)) {
            SseEmitter emitter = service.subscribeNotifications(1L);

            // then
            assertThat(emitter).isSameAs(mocked.constructed().getFirst());
            ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emitters = getEmitters(service);
            assertThat(emitters.get(1L)).containsExactly(emitter);
            ArgumentCaptor<SseEmitter.SseEventBuilder> event =
                    ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
            verify(emitter).send(event.capture());
            assertThat(event.getValue().build()).extracting(ResponseBodyEmitter.DataWithMediaType::getData)
                    .anySatisfy(data -> {
                        assertThat(data).isInstanceOf(ApiResponse.class);
                        ApiResponse<?> response = (ApiResponse<?>) data;
                        assertThat(response.getStatus()).isEqualTo(200);
                        assertThat(response.getData()).isNull();
                        assertThat(response.getMessage()).isEqualTo(ResponseMessage.SUCCESS.getMessage());
                    });
        }
    }

    @Test
    @DisplayName("초기 connect 이벤트 전송에 실패하면 emitter를 제거하고 completeWithError를 호출한다")
    void subscribeNotifications_removesEmitterWhenConnectFails() {
        // given
        NotificationService service = new NotificationService(mock(NotificationRepository.class));
        IOException exception = new IOException("연결 종료");

        // when
        try (MockedConstruction<SseEmitter> mocked = mockConstruction(SseEmitter.class, (mockEmitter, context) -> {
            try {
                doThrow(exception).when(mockEmitter).send(any(SseEmitter.SseEventBuilder.class));
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        })) {
            SseEmitter emitter = service.subscribeNotifications(1L);

            // then
            assertThat(emitter).isSameAs(mocked.constructed().getFirst());
            assertThat(getEmitters(service)).doesNotContainKey(1L);
            verify(emitter).completeWithError(exception);
        }
    }

    @SuppressWarnings("unchecked")
    private ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> getEmitters(NotificationService service) {
        return (ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>>)
                ReflectionTestUtils.getField(service, "emitters");
    }

    @SuppressWarnings("unchecked")
    private ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> addConnections(
            NotificationService service, Long memberId, SseEmitter... connections) {
        ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emitters =
                (ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>>) ReflectionTestUtils.getField(service, "emitters");
        emitters.put(memberId, new CopyOnWriteArrayList<>(connections));
        return emitters;
    }
}
