package sevendwarfs.minty.minty.common.websocket.codec;


import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketMessageCodec {
    //JSON 형태를 JAVA객체로 변환해주는 클래스
    public final ObjectMapper objectMapper;

    public WebsocketEnvelope decode(TextMessage message) throws JsonProcessingException {

        //Websocket통신시 유실확인
        String payload = message.getPayload();
        log.info("Received payload: {}", payload);

        return objectMapper.readValue(message.getPayload(), WebsocketEnvelope.class);
    }

    public TextMessage encode(WebsocketEnvelope envelope) throws JsonProcessingException {
        return new TextMessage(objectMapper.writeValueAsString(envelope));
    }
    public <T> T convertPayload(WebsocketEnvelope envelope, Class<T> payloadType) throws JsonProcessingException {
        return objectMapper.treeToValue(envelope.payload(), payloadType);
    }
    public JsonNode convertToPayload(Object payload) {
        return objectMapper.valueToTree(payload);
    }
}
