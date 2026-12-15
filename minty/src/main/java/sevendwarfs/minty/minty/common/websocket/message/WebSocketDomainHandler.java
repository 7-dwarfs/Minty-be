package sevendwarfs.minty.minty.common.websocket.message;

import org.springframework.web.socket.CloseStatus;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;
import java.nio.ByteBuffer;

public interface WebSocketDomainHandler {

    //도메인 이름을 반환 추상 메서드
    String getDomain();

    //해당 도메인의 메서지를 처리하는 추상 메서드
    void handle(ClientSession sender, WebsocketEnvelope envelope) throws IOException;

    // 바이너리 담당으로 등록된 연결의 바이너리 메시지를 처리한다.
    // 바이너리를 받지 않는 도메인(송출 등)은 구현하지 않아도 되고, 잘못 들어오면 1003으로 닫는다.
    default void handleBinary(ClientSession sender, ByteBuffer payload) throws IOException {
        sender.getWebsocketSession().close(CloseStatus.NOT_ACCEPTABLE);
    }

    //연결이 끊길경우 강제 종료처리를 하는 추상 메서드
    default void onDisconnect(ClientSession session) throws IOException {
    }
}
