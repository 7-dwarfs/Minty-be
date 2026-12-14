package sevendwarfs.minty.minty.broadcast.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.session.WebSocketSessionRegistry;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;

import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BroadcastServiceTest {

    private final BroadcastRoomManagingService roomManager =
        new BroadcastRoomManagingService();
    private final WebSocketSessionRegistry sessionRegistry =
        mock(WebSocketSessionRegistry.class);
    private final WebSocketMessageSender messageSender =
        mock(WebSocketMessageSender.class);
    private final WebSocketMessageCodec codec =
        mock(WebSocketMessageCodec.class);
    private final BroadcastService broadcastService =
        new BroadcastService(roomManager, sessionRegistry, messageSender, codec);

    @Test
    @DisplayName("role이 없으면 ERROR 응답을 보낸다")
    void join_invalidRole() throws IOException {
        // given
        ClientSession sender = mock(ClientSession.class);
        when(sender.getPeerId()).thenReturn("peer-1");

        // when
        broadcastService.join(sender, "request-1",
            new BroadcastJoinRequest(1L, null));

        // then
        ArgumentCaptor<WebsocketEnvelope> captor =
            ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender).send(eq(sender), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo("ERROR");
        assertThat(captor.getValue().requestId()).isEqualTo("request-1");
    }

    @Test
    @DisplayName("한 시청자에게 종료 알림 전송이 실패해도 나머지 시청자에게는 보낸다")
    void disconnect_notifyFailureIsIsolated() throws IOException {
        // given
        long meetingId = 1L;
        roomManager.createRoom(meetingId, "host");
        roomManager.joinViewer(meetingId, "viewer-1");
        roomManager.joinViewer(meetingId, "viewer-2");

        ClientSession host = mock(ClientSession.class);
        when(host.getPeerId()).thenReturn("host");
        ClientSession viewer1 = mock(ClientSession.class);
        ClientSession viewer2 = mock(ClientSession.class);
        when(sessionRegistry.findByPeerId("viewer-1"))
            .thenReturn(Optional.of(viewer1));
        when(sessionRegistry.findByPeerId("viewer-2"))
            .thenReturn(Optional.of(viewer2));
        doThrow(new IOException("send failed"))
            .when(messageSender).send(eq(viewer1), any());

        // when
        broadcastService.disconnect(host);

        // then
        verify(messageSender, times(1)).send(eq(viewer1), any());
        verify(messageSender, times(1)).send(eq(viewer2), any());
    }
}
