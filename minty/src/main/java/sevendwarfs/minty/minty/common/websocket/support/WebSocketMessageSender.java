package sevendwarfs.minty.minty.common.websocket.support;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class WebSocketMessageSender {

    private final WebSocketMessageCodec codec;

    public void send(ClientSession target, WebsocketEnvelope envelope) throws IOException {
        WebSocketSession webSocketSession = target.getWebsocketSession();

        // 세션이 열려 있는지 확인
        if(!target.isOpen()) {

            return;
        }
        TextMessage message = codec.encode(envelope);
        //같은 세션에 여러 메세지가 전송될수 있으므로 싱크를 걸어준다
        synchronized (webSocketSession) {
            webSocketSession.sendMessage(message);
        }
    }
}
