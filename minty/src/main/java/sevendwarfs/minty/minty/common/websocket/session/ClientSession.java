package sevendwarfs.minty.minty.common.websocket.session;

import lombok.Getter;
import org.springframework.web.socket.WebSocketSession;

import java.util.Objects;
import java.util.UUID;

@Getter
public class ClientSession {

    // Spring이 생성한 WebSocket 연결 식별자
    private final String sessionId;

    // WebRTC 통신에서 사용할 참가자 식별자
    private final String peerId;

    //요청한 사용자
    private volatile Long memberId;

    //연결한 websocket객체
    private final WebSocketSession websocketSession;

    public ClientSession(WebSocketSession websocketSession) {
        this.websocketSession = Objects.requireNonNull(websocketSession);
        this.sessionId = websocketSession.getId();
        this.peerId = UUID.randomUUID().toString();
    }
    public synchronized boolean authenticate(Long authenticatedMemberId) {
        if (authenticatedMemberId == null || authenticatedMemberId <= 0) {
            return false;
        }

        if (memberId != null) {
            return memberId.equals(authenticatedMemberId);
        }

        memberId = authenticatedMemberId;
        return true;
    }
    public boolean isAuthenticated() {
        return memberId != null;
    }
    public boolean isOpen() {
        return websocketSession.isOpen();
    }

}
