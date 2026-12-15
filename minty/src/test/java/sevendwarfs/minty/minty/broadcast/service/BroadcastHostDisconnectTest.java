package sevendwarfs.minty.minty.broadcast.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantsResponseDTO;
import sevendwarfs.minty.minty.broadcast.repository.BroadcastMeetingAccessRepository;
import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.session.WebSocketSessionRegistry;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 이슈 #58: 주최자 연결 끊김 유예, 재접속 복구, 중복 접속 교체를 검증한다.
 */
class BroadcastHostDisconnectTest {

    private final BroadcastRoomManagingService roomManager =
        new BroadcastRoomManagingService();
    private final WebSocketSessionRegistry sessionRegistry =
        mock(WebSocketSessionRegistry.class);
    private final WebSocketMessageSender messageSender =
        mock(WebSocketMessageSender.class);
    private final WebSocketMessageCodec codec =
        new WebSocketMessageCodec(JsonMapper.builder().build());
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final JwtTokenProvider jwtTokenProvider =
        new JwtTokenProvider("broadcast-service-test-secret-key-at-least-32-bytes", 60000L);
    private final BroadcastMeetingAccessRepository meetingAccessRepository =
        mock(BroadcastMeetingAccessRepository.class);
    private final BroadcastService broadcastService =
        new BroadcastService(roomManager, sessionRegistry, messageSender, codec, memberRepository,
            jwtTokenProvider, meetingAccessRepository);

    @Test
    @DisplayName("주최자 연결이 끊겨도 유예 중에는 방과 시청자가 유지되고 종료 알림이 가지 않는다")
    void hostDisconnect_keepsRoomDuringGrace() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        stubMembers(Set.of(22L), member(22L, "이시청"));

        // when
        broadcastService.disconnect(host);

        // then
        var room = roomManager.findRoom(1L).orElseThrow();
        assertThat(room.isHostDisconnected()).isTrue();
        assertThat(room.getViewerPeerIds()).containsExactly("viewer");
        List<WebsocketEnvelope> messages = sentTo(viewer, 3);
        assertThat(messages).extracting(WebsocketEnvelope::type)
            .containsExactly("PEER_LEFT", "MEDIA_STATE", "PARTICIPANTS");
        assertThat(participantsPayload(messages.get(2))).isEqualTo(
            new BroadcastParticipantsResponseDTO(1L, 1, List.of(
                new BroadcastParticipantResponseDTO("viewer", "이시청", BroadcastRole.VIEWER))));
    }

    @Test
    @DisplayName("유예 중 주최자가 재접속하면 세션이 교체되고 시청자마다 PEER_JOINED가 다시 간다")
    void hostRejoinWithinGrace_restoresViewers() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        stubMembers(Set.of(22L), member(22L, "이시청"));
        broadcastService.disconnect(host);
        clearInvocations(messageSender);

        ClientSession newHost = registerMemberSession("host-2", 11L);
        stubMeeting(1L, 11L);
        stubMembers(Set.of(11L, 22L), member(11L, "김주최"), member(22L, "이시청"));

        // when
        broadcastService.join(newHost, "rejoin-host",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(11L)));

        // then
        var room = roomManager.findRoom(1L).orElseThrow();
        assertThat(room.getHostPeerId()).isEqualTo("host-2");
        assertThat(room.isHostDisconnected()).isFalse();
        List<WebsocketEnvelope> hostMessages = sentTo(newHost, 4);
        assertThat(hostMessages).extracting(WebsocketEnvelope::type)
            .containsExactly("JOINED", "PARTICIPANTS", "MEDIA_STATE", "PEER_JOINED");
        assertThat(sentTo(viewer, 2)).extracting(WebsocketEnvelope::type)
            .containsExactly("PARTICIPANTS", "MEDIA_STATE");

        // 이전 유예 타이머가 뒤늦게 만료돼도 방은 닫히지 않는다.
        broadcastService.expireHostGrace(1L, "host");
        assertThat(roomManager.findRoom(1L)).isPresent();
    }

    @Test
    @DisplayName("유예 안에 주최자가 돌아오지 않으면 시청자에게 BROADCAST_ENDED를 보내고 방을 닫는다")
    void hostGraceExpiry_endsBroadcast() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        stubMembers(Set.of(22L), member(22L, "이시청"));
        broadcastService.disconnect(host);
        clearInvocations(messageSender);

        // when
        broadcastService.expireHostGrace(1L, "host");

        // then
        List<WebsocketEnvelope> messages = sentTo(viewer, 2);
        assertThat(messages).extracting(WebsocketEnvelope::type)
            .containsExactly("PARTICIPANTS", "BROADCAST_ENDED");
        assertThat(participantsPayload(messages.get(0)))
            .isEqualTo(new BroadcastParticipantsResponseDTO(1L, 0, List.of()));
        assertThat(roomManager.findRoom(1L)).isEmpty();
    }

    @Test
    @DisplayName("유예 타이머가 실제로 만료되면 방이 자동으로 종료된다")
    void hostGraceTimer_expiresAutomatically() throws Exception {
        // given
        broadcastService.hostGracePeriod = Duration.ofMillis(50);
        ClientSession host = registerMemberSession("host", 11L);
        registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");

        // when
        broadcastService.disconnect(host);

        // then
        long deadline = System.currentTimeMillis() + 2000;
        while (roomManager.findRoom(1L).isPresent()
            && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertThat(roomManager.findRoom(1L)).isEmpty();
    }

    @Test
    @DisplayName("같은 주최자가 중복 접속하면 이전 세션을 닫고 교체한다")
    void duplicateHostJoin_replacesPreviousSession() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        ClientSession newHost = registerMemberSession("host-2", 11L);
        stubMeeting(1L, 11L);
        stubMembers(Set.of(11L, 22L), member(11L, "김주최"), member(22L, "이시청"));

        // when
        broadcastService.join(newHost, "join-host-2",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(11L)));

        // then
        verify(host.getWebsocketSession()).close(CloseStatus.NORMAL);
        assertThat(roomManager.findRoom(1L).orElseThrow().getHostPeerId())
            .isEqualTo("host-2");
        assertThat(sentTo(newHost, 4)).extracting(WebsocketEnvelope::type)
            .containsExactly("JOINED", "PARTICIPANTS", "MEDIA_STATE", "PEER_JOINED");

        // 교체된 이전 세션의 늦은 disconnect는 새 주최자를 건드리지 않는다.
        broadcastService.disconnect(host);
        assertThat(roomManager.findRoom(1L).orElseThrow().isHostDisconnected())
            .isFalse();
    }

    @Test
    @DisplayName("같은 시청자가 중복 접속하면 이전 세션을 닫고 교체한다")
    void duplicateViewerJoin_replacesPreviousSession() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        ClientSession newViewer = registerMemberSession("viewer-2", 22L);
        stubMeeting(1L, 11L);
        stubAcceptedParticipant(1L, 22L);
        stubMembers(Set.of(11L, 22L), member(11L, "김주최"), member(22L, "이시청"));

        // when
        broadcastService.join(newViewer, "join-viewer-2",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(22L)));

        // then
        verify(viewer.getWebsocketSession()).close(CloseStatus.NORMAL);
        assertThat(roomManager.findRoom(1L).orElseThrow().getViewerPeerIds())
            .containsExactly("viewer-2");
        assertThat(sentTo(host, 3)).extracting(WebsocketEnvelope::type)
            .containsExactly("PARTICIPANTS", "PEER_LEFT", "PEER_JOINED");
    }

    @Test
    @DisplayName("유예 중 시청자가 입장하면 주최자 재접속 때 그 시청자에게도 PEER_JOINED가 간다")
    void viewerJoinDuringHostGrace() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        broadcastService.disconnect(host);

        ClientSession lateViewer = registerMemberSession("viewer-2", 33L);
        stubMeeting(1L, 11L);
        stubAcceptedParticipant(1L, 33L);
        stubMembers(Set.of(22L, 33L), member(22L, "이시청"), member(33L, "박시청"));

        // when
        broadcastService.join(lateViewer, "join-late",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(33L)));

        // then
        assertThat(sentTo(lateViewer, 3)).extracting(WebsocketEnvelope::type)
            .containsExactly("JOINED", "MEDIA_STATE", "PARTICIPANTS");
        assertThat(roomManager.findRoom(1L).orElseThrow().getViewerPeerIds())
            .containsExactlyInAnyOrder("viewer", "viewer-2");
    }

    private void stubMembers(Set<Long> memberIds, Member... members) {
        when(memberRepository.findAllById(memberIds)).thenReturn(List.of(members));
    }

    private ClientSession registerMemberSession(String peerId, long memberId) {
        ClientSession session = mock(ClientSession.class);
        WebSocketSession websocketSession = mock(WebSocketSession.class);
        when(session.getPeerId()).thenReturn(peerId);
        when(session.getMemberId()).thenReturn(memberId);
        when(session.authenticate(memberId)).thenReturn(true);
        when(session.getWebsocketSession()).thenReturn(websocketSession);
        when(sessionRegistry.findByPeerId(peerId)).thenReturn(Optional.of(session));
        return session;
    }

    private Member member(long memberId, String name) {
        Member member = mock(Member.class);
        when(member.getId()).thenReturn(memberId);
        when(member.getName()).thenReturn(name);
        when(member.getStatus()).thenReturn(MemberStatus.ACTIVE);
        return member;
    }

    private void stubMeeting(long meetingId, long hostMemberId) {
        Member host = member(hostMemberId, "주최자");
        Meeting meeting = mock(Meeting.class);
        when(meeting.getHost()).thenReturn(host);
        when(meeting.getStatus()).thenReturn(MeetingStatus.SCHEDULED);
        when(meetingAccessRepository.findMeetingWithHost(meetingId))
            .thenReturn(Optional.of(meeting));
    }

    private void stubAcceptedParticipant(long meetingId, long memberId) {
        Member member = member(memberId, "시청자");
        MeetingParticipant participant = mock(MeetingParticipant.class);
        when(participant.getMember()).thenReturn(member);
        when(participant.getInviteStatus()).thenReturn(InviteStatus.ACCEPTED);
        when(meetingAccessRepository.findParticipant(meetingId, memberId))
            .thenReturn(Optional.of(participant));
    }

    private List<WebsocketEnvelope> sentTo(ClientSession target, int count) throws IOException {
        ArgumentCaptor<WebsocketEnvelope> captor =
            ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender, times(count)).send(eq(target), captor.capture());
        return captor.getAllValues();
    }

    private BroadcastParticipantsResponseDTO participantsPayload(WebsocketEnvelope envelope) {
        assertThat(envelope.domain()).isEqualTo("BROADCAST");
        assertThat(envelope.type()).isEqualTo("PARTICIPANTS");
        return codec.objectMapper.treeToValue(
            envelope.payload(), BroadcastParticipantsResponseDTO.class);
    }
}
