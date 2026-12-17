package sevendwarfs.minty.minty.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.broadcast.service.BroadcastRoomManagingService;
import sevendwarfs.minty.minty.chat.dto.ChatSendRequestDTO;
import sevendwarfs.minty.minty.chat.dto.ChatSendResponseDTO;
import sevendwarfs.minty.minty.chat.entity.ChatMessage;
import sevendwarfs.minty.minty.chat.repository.ChatParticipantRepository;
import sevendwarfs.minty.minty.chat.repository.ChatRepository;
import sevendwarfs.minty.minty.chat.type.SignalMsgTypeForChat;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.session.WebSocketSessionRegistry;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;

import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 채팅 송수신과 연결 종료를 처리합니다.
 */
@Service
@RequiredArgsConstructor
public class ChatService {
    private static final String DOMAIN = "CHAT";

    private final BroadcastRoomManagingService roomManager;
    private final ChatParticipantRepository chatParticipantRepository;
    private final ChatRepository chatRepository;
    private final WebSocketMessageSender messageSender;
    private final WebSocketMessageCodec codec;
    private final WebSocketSessionRegistry sessionRegistry;

    @Transactional
    public void sendMessage(ClientSession sender, String requestId, ChatSendRequestDTO request) throws IOException {

        Long meetingId = request.meetingId();
        Long memberId = sender.getMemberId();
        SignalMsgTypeForChat type = SignalMsgTypeForChat.MESSAGE;

        var room  = roomManager.findRoom(meetingId).orElse(null);
        if (room == null) {
            return;
        }
        if(!room.getAllPeerIds().contains(sender.getPeerId())) {
            return;
        }
        MeetingParticipant participant = chatParticipantRepository.findByMeetingIdAndMemberId(meetingId, memberId).orElse(null);
        if(participant == null) {
            return;
        }
        String content = request.content();
        if (content == null || content.isBlank() || content.length() > 1000) {
            return;
        }
        ChatMessage message = ChatMessage.builder().meeting(participant.getMeeting()).sender(participant)
                .content(request.content())
                .build();
        ChatMessage saveChat = chatRepository.save(message);
        ChatSendResponseDTO responseDTO = new ChatSendResponseDTO(saveChat.getMeeting().getId()
                                                                 ,saveChat.getSender().getMember().getName()
                                                                 ,saveChat.getContent()
                                                                 ,saveChat.getCreatedAt());

            for(String peerId : room.getAllPeerIds()) {

                ClientSession target = sessionRegistry.findByPeerId(peerId).orElse(null);
                if(target == null) {
                    continue;
                }
                WebsocketEnvelope envelope = new WebsocketEnvelope(DOMAIN,type.name(),requestId,codec.convertToPayload(responseDTO));
                messageSender.send(target,envelope);

            }

        }

    @Transactional
    public List<ChatSendResponseDTO> getChatHistory(Long meetingId, Long memberId ) {

        MeetingParticipant participant = chatParticipantRepository.findByMeetingIdAndMemberId(meetingId, memberId).orElse(null);
        if(participant == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        List<ChatSendResponseDTO> history =  chatRepository.findByMeetingIdOrderByCreatedAtAsc(meetingId).stream().map(m->new ChatSendResponseDTO(m.getMeeting().getId()
                                                                 ,m.getSender().getMember().getName()
                                                                 ,m.getContent()
                                                                 ,m.getCreatedAt())).collect(Collectors.toList());
        return history;
    }
}
