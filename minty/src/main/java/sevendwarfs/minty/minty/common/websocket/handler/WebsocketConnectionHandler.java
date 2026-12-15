package sevendwarfs.minty.minty.common.websocket.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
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
// 텍스트(JSON 봉투)와 바이너리(녹음 조각 등)를 모두 받기 위해 AbstractWebSocketHandler를 상속한다.
// TextWebSocketHandler는 바이너리가 오면 연결을 1003으로 닫는다.
public class WebsocketConnectionHandler extends AbstractWebSocketHandler {

    private final WebSocketSessionRegistry sessionRegistry;
    private final WebSocketMessageCodec codec;
    private final WebSocketMessageRouter messageRouter;


    //연결후 세션에 저장
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {

        ClientSession clientSession = new ClientSession(session);
        sessionRegistry.registerSession(clientSession);
        log.info("New websocket connection established. peerId: {}",
            clientSession.getPeerId());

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

    // 한 연결의 메시지는 컨테이너가 받은 순서대로 하나씩 넘겨 주므로, 도메인 핸들러는 순서를 다시 맞추지 않아도 된다.
    // 바이너리 내용(회의 음성 등)은 로그에 남기지 않는다.
    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
        Optional<ClientSession> sender =
            sessionRegistry.findBySessionId(session.getId());

        if (sender.isEmpty()) {
            return;
        }

        messageRouter.routeBinary(sender.get(), message.getPayload());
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
