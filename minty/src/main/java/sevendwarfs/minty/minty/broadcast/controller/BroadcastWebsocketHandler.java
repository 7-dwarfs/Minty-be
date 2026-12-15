package sevendwarfs.minty.minty.broadcast.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastLeaveRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMediaStateRequestDTO;
import sevendwarfs.minty.minty.broadcast.dto.SignalRequest;
import sevendwarfs.minty.minty.broadcast.service.BroadcastService;
import sevendwarfs.minty.minty.broadcast.type.SignalMsgTypeForBroadcast;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebSocketDomainHandler;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class BroadcastWebsocketHandler implements WebSocketDomainHandler {

    private final BroadcastService broadcastService;
    private final WebSocketMessageCodec codec;

    @Override
    public String getDomain() {
        return "BROADCAST";
    }

    @Override
    public void handle(ClientSession sender, WebsocketEnvelope envelope) throws IOException {

        SignalMsgTypeForBroadcast type;

        try {
            type = SignalMsgTypeForBroadcast.valueOf(
                envelope.type()
            );
        } catch (IllegalArgumentException exception) {
            // 지원하지 않는 메시지 타입
            return;
        }
        if (!sender.isAuthenticated()
            && type != SignalMsgTypeForBroadcast.JOIN) {
            sender.getWebsocketSession().close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        switch (type) {
            case JOIN -> handleJoin(
                sender,
                envelope
            );

            case LEAVE -> handleLeave(
                sender,
                envelope
            );

            case MEDIA_STATE -> handleMediaState(sender, envelope);

            case OFFER, ANSWER, ICE ->
                handleSignal(
                    sender,
                    envelope,
                    type
                );

            default -> {
                // JOINED, PEER_JOINED 등의 서버 전송용 타입은 처리하지 않음
            }
        }

    }
    @Override
    public void onDisconnect(ClientSession session) throws IOException {
        broadcastService.disconnect(session);
    }

    private void handleJoin(
        ClientSession sender,
        WebsocketEnvelope envelope
    ) throws IOException {
        BroadcastJoinRequest request =
            codec.convertPayload(
                envelope,
                BroadcastJoinRequest.class
            );

        broadcastService.join(
            sender,
            envelope.requestId(),
            request
        );
    }
    private void handleLeave(
        ClientSession sender,
        WebsocketEnvelope envelope
    ) throws IOException {
        BroadcastLeaveRequest request =
            codec.convertPayload(
                envelope,
                BroadcastLeaveRequest.class
            );

        broadcastService.leave(
            sender,
            request
        );
    }
    private void handleSignal(
        ClientSession sender,
        WebsocketEnvelope envelope,
        SignalMsgTypeForBroadcast type
    ) throws IOException {
        SignalRequest request =
            codec.convertPayload(
                envelope,
                SignalRequest.class
            );

        broadcastService.relaySignal(
            sender,
            envelope.requestId(),
            type,
            request
        );
    }

    private void handleMediaState(
        ClientSession sender,
        WebsocketEnvelope envelope
    ) throws IOException {
        BroadcastMediaStateRequestDTO request = codec.convertPayload(
            envelope,
            BroadcastMediaStateRequestDTO.class
        );

        broadcastService.updateMediaState(sender, envelope.requestId(), request);
    }
}
