package sevendwarfs.minty.minty.chat.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.chat.dto.ChatSendRequestDTO;
import sevendwarfs.minty.minty.chat.dto.ChatSendResponseDTO;
import sevendwarfs.minty.minty.chat.service.ChatService;
import sevendwarfs.minty.minty.chat.type.SignalMsgTypeForChat;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebSocketDomainHandler;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class ChatWebsocketHandler implements WebSocketDomainHandler {
    private final WebSocketMessageCodec codec;
    private final ChatService chatService;

    @Override
    public String getDomain() {
        return "CHAT";
    }

    @Override
    public void handle(ClientSession sender, WebsocketEnvelope envelope) throws IOException {

        SignalMsgTypeForChat type;

        try {

            type = SignalMsgTypeForChat.valueOf(envelope.type());
        } catch (IllegalArgumentException e) {
            return;
        }

        switch (type) {

            case SEND -> handleSend(sender, envelope);

            case ERROR -> handleErr(sender, envelope);
            default -> throw new IllegalArgumentException("Unknown type: " + type);
        }



    }

    private void handleSend(ClientSession sender, WebsocketEnvelope envelope) throws IOException {

        ChatSendRequestDTO requestDTO = codec.convertPayload(envelope, ChatSendRequestDTO.class);

        chatService.sendMessage(sender,envelope.requestId(),requestDTO);

    }
    private void handleErr(ClientSession sender, WebsocketEnvelope envelope) {

    }
}
