package sevendwarfs.minty.minty.notification.service;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;
import sevendwarfs.minty.minty.notification.entity.Notification;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.exception.NotificationAccessDeniedException;
import sevendwarfs.minty.minty.notification.exception.NotificationNotFoundException;
import sevendwarfs.minty.minty.notification.repository.NotificationRepository;

/**
 * 알림 생성, 발송과 읽음 상태 관리를 처리합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class NotificationService {

    private static final long SSE_TIMEOUT_MILLIS = 60 * 60 * 1000L;
    private static final long SSE_RETRY_MILLIS = 3000L;

    private final NotificationRepository notificationRepository;
    private final ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public List<NotificationResponse> findNotifications(Long memberId, boolean unreadOnly) {
        List<Notification> notifications = unreadOnly
                ? notificationRepository.findByReceiverIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(memberId)
                : notificationRepository.findByReceiverIdOrderByCreatedAtDescIdDesc(memberId);
        return notifications.stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional
    public void markAsRead(Long notificationId, Long memberId) {
        Notification notification = notificationRepository.findForReadUpdate(notificationId)
                .orElseThrow(NotificationNotFoundException::new);
        if (!notification.getReceiver().getId().equals(memberId)) {
            throw new NotificationAccessDeniedException();
        }
        notification.markAsRead();
    }

    @Transactional
    public NotificationResponse createNotification(Member receiver, Meeting meeting, Member actor,
            NotificationType type, String message) {
        Notification notification = notificationRepository.save(Notification.builder()
                .receiver(receiver)
                .meeting(meeting)
                .actor(actor)
                .type(type)
                .message(message)
                .build());
        return new NotificationResponse(notification.getId(), meeting == null ? null : meeting.getId(),
                notification.getType(), notification.getMessage(), notification.getCreatedAt());
    }

    public SseEmitter subscribeNotifications(Long memberId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitter.onCompletion(() -> removeEmitter(memberId, emitter));
        emitter.onTimeout(() -> {
            removeEmitter(memberId, emitter);
            emitter.complete();
        });
        emitter.onError(error -> removeEmitter(memberId, emitter));

        emitters.compute(memberId, (id, connections) -> {
            if (connections == null) {
                connections = new CopyOnWriteArrayList<>();
            }
            connections.add(emitter);
            return connections;
        });

        // 초기 connect 이벤트 즉시 전송
        try {
            emitter.send(SseEmitter.event().name("connect").reconnectTime(SSE_RETRY_MILLIS)
                    .data(ApiResponse.of(HttpStatus.OK, null, ResponseMessage.SUCCESS), MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException exception) {
            removeEmitter(memberId, emitter);
            log.warn("초기 connect 이벤트 전송에 실패하여 emitter 제거: memberId={}",
                    memberId, exception);
            emitter.completeWithError(exception);
        }

        return emitter;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void sendHeartbeats() {
        emitters.forEach((memberId, connections) -> {
            for (SseEmitter emitter : connections) {
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (IOException | IllegalStateException exception) {
                    removeEmitter(memberId, emitter);
                    log.debug("하트비트 전송 실패로 연결 제거: memberId={}", memberId, exception);
                }
            }
        });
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
