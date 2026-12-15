package sevendwarfs.minty.minty.common.websocket.session;

import org.hibernate.mapping.Map;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionRegistry {

    //websocket 연결 종료시 세션을 찾기위해
    private final ConcurrentHashMap<String, ClientSession> sessionsBySessionId  = new ConcurrentHashMap<>();
    // 연결할 상대방을 찾기 위해
    private final ConcurrentHashMap<String, ClientSession> sessionsByPeerId  = new ConcurrentHashMap<>();

    // 세션registry에 등록
    public void registerSession(ClientSession session) {
        sessionsBySessionId.put(session.getSessionId(), session);
        sessionsByPeerId.put(session.getPeerId(), session);
    }
    // 세션아이디로 세션을 찾음 - optional변수형을 넣은것은 세션이 없을수도 있기때문에 명시적으로 처리ㅏ
    public Optional<ClientSession> findBySessionId(String sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                sessionsBySessionId.get(sessionId)
        );
    }
    //peer아이디로 세션을 찾음 - optional변수형을 넣은것은 세션이 없을수도 있기때문에 명시적으로 처리ㅏ
    public Optional<ClientSession> findByPeerId(String peerId) {
        if (peerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                sessionsByPeerId.get(peerId)
        );
    }
    // 세션registry에 제거
    public void remove(String sessionId) {
        ClientSession removedSession =
                sessionsBySessionId.remove(sessionId);

        if (removedSession != null) {
            sessionsByPeerId.remove(
                    removedSession.getPeerId()
            );
        }
    }

    public int size() {
        return sessionsBySessionId.size();
    }
}
