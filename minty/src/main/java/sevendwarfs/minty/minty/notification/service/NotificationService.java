package sevendwarfs.minty.minty.notification.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 알림 생성, 발송과 읽음 상태 관리를 처리합니다.
 */
@Service
@RequiredArgsConstructor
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

    private void removeEmitter(Long memberId, SseEmitter emitter) {
        emitters.computeIfPresent(memberId, (id, connections) -> {
            connections.remove(emitter);
            return connections.isEmpty() ? null : connections;
        });
    }
}
