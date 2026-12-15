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

    // 이 연결의 바이너리 메시지를 받을 도메인. 녹음처럼 바이너리를 보내는 연결만 값이 있다.
    // 연결이 끊기면 ClientSession과 함께 사라지므로 따로 지우지 않는다.
    private volatile String binaryDomain;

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

    // 한 연결의 바이너리는 한 도메인만 받는다. 다른 도메인이 이미 맡았으면 false를 돌려준다.
    public synchronized boolean assignBinaryDomain(String domain) {
        if (domain == null || domain.isBlank()) {
            return false;
        }

        if (binaryDomain != null) {
            return binaryDomain.equals(domain);
        }

        binaryDomain = domain;
        return true;
    }

}
