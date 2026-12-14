package sevendwarfs.minty.minty.common.websocket.message;

import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;

public interface WebSocketDomainHandler {

    //도메인 이름을 반환 추상 메서드
    String getDomain();

    //해당 도메인의 메서지를 처리하는 추상 메서드
    void handle(ClientSession sender, WebsocketEnvelope envelope) throws IOException;

    //연결이 끊길경우 강제 종료처리를 하는 추상 메서드
    default void onDisconnect(ClientSession session) throws IOException {
    }
}
