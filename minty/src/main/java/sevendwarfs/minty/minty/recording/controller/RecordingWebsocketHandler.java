package sevendwarfs.minty.minty.recording.controller;

import java.io.IOException;
import java.nio.ByteBuffer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebSocketDomainHandler;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamStartRequestDTO;
import sevendwarfs.minty.minty.recording.service.RecordingStreamService;
import sevendwarfs.minty.minty.recording.type.RecordingMessageType;
import tools.jackson.core.JacksonException;

/**
 * /ws로 들어오는 녹음 메시지(domain: RECORDING)를 받습니다.
 * 텍스트는 START 하나뿐이고, START가 받아들여진 연결의 바이너리는 모두 녹음 조각입니다.
 */
@Component
@RequiredArgsConstructor
public class RecordingWebsocketHandler implements WebSocketDomainHandler {

    private final RecordingStreamService recordingStreamService;
    private final WebSocketMessageCodec codec;

    @Override
    public String getDomain() {
        return RecordingStreamService.DOMAIN;
    }

    @Override
    public void handle(ClientSession sender, WebsocketEnvelope envelope) throws IOException {
        if (!RecordingMessageType.START.name().equals(envelope.type())) {
            // STARTED, ERROR는 서버가 보내는 타입이라 받지 않는다.
            return;
        }
        recordingStreamService.start(sender, envelope.requestId(), readStartRequest(envelope));
    }

    @Override
    public void handleBinary(ClientSession sender, ByteBuffer payload) throws IOException {
        recordingStreamService.append(sender, payload);
    }

    // 녹음과 상관없는 연결(송출 등)이 끊겨도 불리지만, 그 연결에는 열린 녹음이 없어 아무 일도 하지 않는다.
    @Override
    public void onDisconnect(ClientSession session) {
        recordingStreamService.finish(session);
    }

    // payload 모양이 틀리면 입장권이 없는 것과 같게 거절한다.
    private RecordingStreamStartRequestDTO readStartRequest(WebsocketEnvelope envelope) throws IOException {
        if (envelope.payload() == null) {
            return null;
        }
        try {
            return codec.convertPayload(envelope, RecordingStreamStartRequestDTO.class);
        } catch (JacksonException exception) {
            return null;
        }
    }
}
