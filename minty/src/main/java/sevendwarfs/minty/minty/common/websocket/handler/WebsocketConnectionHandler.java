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
        log.info("New websocket connection established. memberId: {}, session: {}", memberId, session);

    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        WebsocketEnvelope envelope = codec.decode(message);
        log.info("Received websocket message. envelope: {}", envelope);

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
    //라우터구현

}
