package sevendwarfs.minty.minty.common.websocket.message;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebSocketMessageRouterTest {

    private static final String BINARY_DOMAIN = "RECORDING";
    private static final String TEXT_ONLY_DOMAIN = "BROADCAST";

    private final RecordingBinaryHandler binaryHandler = new RecordingBinaryHandler();
    private final TextOnlyHandler textOnlyHandler = new TextOnlyHandler();
    private final WebSocketMessageRouter router =
        new WebSocketMessageRouter(List.of(binaryHandler, textOnlyHandler));

    @Test
    @DisplayName("바이너리 담당으로 등록된 연결의 바이너리는 그 도메인 핸들러에 받은 순서대로 전달된다")
    void routeBinary_assignedDomain() throws IOException {
        // given
        ClientSession session = clientSession();
        session.assignBinaryDomain(BINARY_DOMAIN);

        // when
        router.routeBinary(session, bytes("first"));
        router.routeBinary(session, bytes("second"));
        router.routeBinary(session, bytes("third"));

        // then
        assertThat(binaryHandler.received).containsExactly("first", "second", "third");
        verify(session.getWebsocketSession(), never()).close(CloseStatus.NOT_ACCEPTABLE);
    }

    @Test
    @DisplayName("바이너리 담당이 없는 연결에 바이너리를 보내면 1003으로 닫힌다")
    void routeBinary_noAssignedDomain() throws IOException {
        // given
        ClientSession session = clientSession();

        // when
        router.routeBinary(session, bytes("chunk"));

        // then
        verify(session.getWebsocketSession()).close(CloseStatus.NOT_ACCEPTABLE);
        assertThat(binaryHandler.received).isEmpty();
    }

    @Test
    @DisplayName("바이너리를 구현하지 않은 도메인이 담당이면 기본 동작으로 1003으로 닫힌다")
    void routeBinary_textOnlyDomain() throws IOException {
        // given
        ClientSession session = clientSession();
        session.assignBinaryDomain(TEXT_ONLY_DOMAIN);

        // when
        router.routeBinary(session, bytes("chunk"));

        // then
        verify(session.getWebsocketSession()).close(CloseStatus.NOT_ACCEPTABLE);
    }

    @Test
    @DisplayName("한 연결의 바이너리 담당은 처음 등록한 도메인만 될 수 있다")
    void assignBinaryDomain_onlyOnce() {
        // given
        ClientSession session = clientSession();

        // when
        boolean first = session.assignBinaryDomain(BINARY_DOMAIN);
        boolean same = session.assignBinaryDomain(BINARY_DOMAIN);
        boolean other = session.assignBinaryDomain(TEXT_ONLY_DOMAIN);

        // then
        assertThat(first).isTrue();
        assertThat(same).isTrue();
        assertThat(other).isFalse();
        assertThat(session.getBinaryDomain()).isEqualTo(BINARY_DOMAIN);
    }

    @Test
    @DisplayName("텍스트 메시지는 지금처럼 봉투의 domain으로 전달된다")
    void route_textMessage() throws IOException {
        // given
        ClientSession session = clientSession();
        WebsocketEnvelope envelope = new WebsocketEnvelope(TEXT_ONLY_DOMAIN, "JOIN", "request-1", null);

        // when
        router.route(session, envelope);

        // then
        assertThat(textOnlyHandler.handled).containsExactly(envelope);
    }

    private ClientSession clientSession() {
        WebSocketSession webSocketSession = mock(WebSocketSession.class);
        when(webSocketSession.getId()).thenReturn("session-1");
        return new ClientSession(webSocketSession);
    }

    private ByteBuffer bytes(String value) {
        return ByteBuffer.wrap(value.getBytes(StandardCharsets.UTF_8));
    }

    private static class RecordingBinaryHandler implements WebSocketDomainHandler {

        private final List<String> received = new ArrayList<>();

        @Override
        public String getDomain() {
            return BINARY_DOMAIN;
        }

        @Override
        public void handle(ClientSession sender, WebsocketEnvelope envelope) {
        }

        @Override
        public void handleBinary(ClientSession sender, ByteBuffer payload) {
            received.add(StandardCharsets.UTF_8.decode(payload).toString());
        }
    }

    private static class TextOnlyHandler implements WebSocketDomainHandler {

        private final List<WebsocketEnvelope> handled = new ArrayList<>();

        @Override
        public String getDomain() {
            return TEXT_ONLY_DOMAIN;
        }

        @Override
        public void handle(ClientSession sender, WebsocketEnvelope envelope) {
            handled.add(envelope);
        }
    }
}
