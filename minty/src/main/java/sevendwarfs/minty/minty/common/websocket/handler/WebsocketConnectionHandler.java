package sevendwarfs.minty.minty.common.websocket.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebSocketMessageRouter;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.session.WebSocketSessionRegistry;

import org.springframework.web.socket.CloseStatus;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebsocketConnectionHandler extends TextWebSocketHandler {

    private final WebSocketSessionRegistry sessionRegistry;
    private final WebSocketMessageCodec codec;
    private final WebSocketMessageRouter messageRouter;

    // 인증 구현 전까지 사용할 임시 memberId
    private final AtomicLong memberIdGenerator =
        new AtomicLong(1L);

    //연결후 세션에 저장
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        long memberId = memberIdGenerator.getAndIncrement();

        ClientSession clientSession = new ClientSession(session, memberId);
        sessionRegistry.registerSession(clientSession);
        log.info("New websocket connection established. memberId: {}", memberId);

    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // envelope payload에는 SDP의 ICE 비밀번호가 들어 있어 로그에 남기지 않는다.
        WebsocketEnvelope envelope = codec.decode(message);

        Optional<ClientSession> sender =
            sessionRegistry.findBySessionId(session.getId());

        if (sender.isEmpty()) {
            return;
        }

        messageRouter.route(
            sender.get(),
            envelope
        );

    }

    // LEAVE 없이 연결이 끊겨도 방과 세션을 정리한다.
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        try {
            sessionRegistry.findBySessionId(session.getId())
                .ifPresent(clientSession -> {
                    try {
                        messageRouter.onDisconnect(clientSession);
                    } catch (IOException exception) {
                        log.warn("Failed to clean up disconnected session. sessionId: {}",
                            session.getId(), exception);
                    }
                });
        } finally {
            sessionRegistry.remove(session.getId());
        }
    }
}
