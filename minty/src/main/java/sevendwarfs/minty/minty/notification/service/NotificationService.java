package sevendwarfs.minty.minty.notification.service;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;

/**
 * 알림 생성, 발송과 읽음 상태 관리를 처리합니다.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribeNotifications(Long memberId) {
        SseEmitter emitter = new SseEmitter();
        emitter.onCompletion(() -> removeEmitter(memberId, emitter));
        emitter.onTimeout(() -> removeEmitter(memberId, emitter));
        emitter.onError(error -> removeEmitter(memberId, emitter));

        emitters.compute(memberId, (id, connections) -> {
            if (connections == null) {
                connections = new CopyOnWriteArrayList<>();
            }
            connections.add(emitter);
            return connections;
        });
        return emitter;
    }

    public void sendNotification(Long memberId, NotificationResponse notification) {
        CopyOnWriteArrayList<SseEmitter> connections = emitters.get(memberId);
        if (connections == null) {
            return;
        }

        ApiResponse<NotificationResponse> response = ApiResponse.of(HttpStatus.OK, notification, ResponseMessage.SUCCESS);
        for (SseEmitter emitter : connections) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(response, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException exception) {
                removeEmitter(memberId, emitter);
                log.warn("알림 전송에 실패한 emitter 제거:  memberId={}", memberId, exception);
            }
        }
    }

    private void removeEmitter(Long memberId, SseEmitter emitter) {
        emitters.computeIfPresent(memberId, (id, connections) -> {
            connections.remove(emitter);
            return connections.isEmpty() ? null : connections;
        });
    }
}
