package sevendwarfs.minty.minty.broadcast.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastErrorResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastLeaveRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMeetingEndResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMediaStateRequestDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMediaStateResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantsResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastRoomInfoResponseDTO;
import sevendwarfs.minty.minty.broadcast.repository.BroadcastMeetingAccessRepository;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class BroadcastServiceTest {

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
    @DisplayName("입장 토큰이 없으면 오류를 보내고 회의 권한을 조회하지 않는다")
    void join_missingToken() throws IOException {
        // given
        ClientSession sender = mock(ClientSession.class);

        // when
        broadcastService.join(sender, "request-1",
            new BroadcastJoinRequest(1L, null));

        // then
        assertError(sender, "request-1", 1L, BroadcastJoinError.BROADCAST_TOKEN_REQUIRED);
        verifyNoInteractions(meetingAccessRepository, memberRepository);
    }

    @Test
    @DisplayName("한 시청자에게 주최자 연결 끊김 알림 전송이 실패해도 나머지 시청자에게는 보낸다")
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
        // PEER_LEFT, MEDIA_STATE, PARTICIPANTS를 각 시청자에게 시도하고
        // 유예 중이라 방은 닫히지 않는다.
        verify(messageSender, times(3)).send(eq(viewer1), any());
        verify(messageSender, times(3)).send(eq(viewer2), any());
        assertThat(roomManager.findRoom(meetingId)).isPresent();
    }

    @Test
    @DisplayName("주최자가 변경한 송출 상태를 주최자와 같은 방의 모든 시청자에게 전달한다")
    void updateMediaState_hostBroadcastsToRoom() throws IOException {
        // given
        ClientSession host = registerSession("host");
        ClientSession viewer1 = registerSession("viewer-1");
        ClientSession viewer2 = registerSession("viewer-2");
        registerSession("other-host");
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer-1");
        roomManager.joinViewer(1L, "viewer-2");
        roomManager.createRoom(2L, "other-host");

        // when
        broadcastService.updateMediaState(host, "media-1",
            new BroadcastMediaStateRequestDTO(1L, true, false));

        // then
        assertThat(roomManager.findRoom(1L).orElseThrow().getMediaState())
            .isEqualTo(new BroadcastRoom.MediaState(true, false));
        for (ClientSession recipient : List.of(host, viewer1, viewer2)) {
            ArgumentCaptor<WebsocketEnvelope> captor = ArgumentCaptor.forClass(WebsocketEnvelope.class);
            verify(messageSender).send(eq(recipient), captor.capture());
            assertThat(captor.getValue().domain()).isEqualTo("BROADCAST");
            assertThat(captor.getValue().type()).isEqualTo("MEDIA_STATE");
            assertThat(captor.getValue().requestId()).isNull();
            assertThat(captor.getValue().payload())
                .isEqualTo(codec.convertToPayload(new BroadcastMediaStateResponseDTO(1L, true, false)));
        }
        verifyNoMoreInteractions(messageSender);
    }

    @Test
    @DisplayName("시청자가 송출 상태 변경을 요청하면 권한 오류를 보내고 현재 상태를 유지한다")
    void updateMediaState_viewerIsDenied() throws IOException {
        // given
        ClientSession viewer = registerSession("viewer");
        BroadcastRoom room = roomManager.createRoom(1L, "host").room();
        roomManager.joinViewer(1L, "viewer");
        room.updateMediaState(true, false);

        // when
        broadcastService.updateMediaState(viewer, "media-viewer",
            new BroadcastMediaStateRequestDTO(1L, false, true));

        // then
        assertError(viewer, "media-viewer", 1L, BroadcastJoinError.BROADCAST_ACCESS_DENIED);
        assertThat(room.getMediaState()).isEqualTo(new BroadcastRoom.MediaState(true, false));
    }

    @Test
    @DisplayName("다른 방의 주최자는 대상 방의 송출 상태를 변경할 수 없다")
    void updateMediaState_otherRoomHostIsDenied() throws IOException {
        // given
        ClientSession otherHost = registerSession("other-host");
        BroadcastRoom room = roomManager.createRoom(1L, "host").room();
        roomManager.createRoom(2L, "other-host");

        // when
        broadcastService.updateMediaState(otherHost, "media-other-room",
            new BroadcastMediaStateRequestDTO(1L, true, true));

        // then
        assertError(otherHost, "media-other-room", 1L, BroadcastJoinError.BROADCAST_ACCESS_DENIED);
        assertThat(room.getMediaState()).isEqualTo(new BroadcastRoom.MediaState(false, false));
    }

    @ParameterizedTest
    @MethodSource("invalidMediaStateRequests")
    @DisplayName("송출 상태의 필수 값이 없거나 회의 ID가 잘못되면 입력 오류를 보낸다")
    void updateMediaState_invalidInput(BroadcastMediaStateRequestDTO request) throws IOException {
        // given
        ClientSession host = registerSession("host");
        BroadcastRoom room = roomManager.createRoom(1L, "host").room();

        // when
        broadcastService.updateMediaState(host, "media-invalid", request);

        // then
        Long meetingId = request == null ? null : request.meetingId();
        assertError(host, "media-invalid", meetingId, BroadcastJoinError.BROADCAST_INVALID_INPUT);
        assertThat(room.getMediaState()).isEqualTo(new BroadcastRoom.MediaState(false, false));
    }

    private static Stream<BroadcastMediaStateRequestDTO> invalidMediaStateRequests() {
        return Stream.of(
            null,
            new BroadcastMediaStateRequestDTO(null, true, false),
            new BroadcastMediaStateRequestDTO(1L, null, false),
            new BroadcastMediaStateRequestDTO(1L, true, null),
            new BroadcastMediaStateRequestDTO(0L, true, false),
            new BroadcastMediaStateRequestDTO(-1L, true, false)
        );
    }

    @Test
    @DisplayName("송출 중인 방이 없으면 상태 변경 요청에 방 없음 오류를 보낸다")
    void updateMediaState_roomNotFound() throws IOException {
        // given
        ClientSession host = registerSession("host");

        // when
        broadcastService.updateMediaState(host, "media-missing",
            new BroadcastMediaStateRequestDTO(1L, true, false));

        // then
        assertError(host, "media-missing", 1L, BroadcastJoinError.ROOM_NOT_FOUND);
    }

    @Test
    @DisplayName("늦게 입장한 시청자에게 입장 응답 다음에 현재 송출 상태를 한 번 전달한다")
    void joinViewer_receivesCurrentMediaState() throws IOException {
        // given
        ClientSession host = registerSession("host");
        ClientSession viewer = registerMemberSession("viewer", 22L);
        stubMeeting(1L, 11L);
        stubAcceptedParticipant(1L, 22L);
        roomManager.createRoom(1L, "host");
        broadcastService.updateMediaState(host, "media-1",
            new BroadcastMediaStateRequestDTO(1L, false, true));
        clearInvocations(messageSender);

        // when
        broadcastService.join(viewer, "join-viewer",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(22L)));

        // then
        ArgumentCaptor<WebsocketEnvelope> captor = ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender, times(3)).send(eq(viewer), captor.capture());
        assertThat(captor.getAllValues()).extracting(WebsocketEnvelope::type)
            .containsExactly("JOINED", "MEDIA_STATE", "PARTICIPANTS");
        assertThat(captor.getAllValues().get(1).payload())
            .isEqualTo(codec.convertToPayload(new BroadcastMediaStateResponseDTO(1L, false, true)));
    }

    @Test
    @DisplayName("한 시청자에게 상태 전송이 실패해도 나머지 참여자에게는 전달한다")
    void updateMediaState_notifyFailureIsIsolated() throws IOException {
        // given
        ClientSession host = registerSession("host");
        ClientSession viewer1 = registerSession("viewer-1");
        ClientSession viewer2 = registerSession("viewer-2");
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer-1");
        roomManager.joinViewer(1L, "viewer-2");
        doThrow(new IOException("send failed"))
            .when(messageSender).send(eq(viewer1), any());

        // when
        broadcastService.updateMediaState(host, "media-1",
            new BroadcastMediaStateRequestDTO(1L, true, true));

        // then
        verify(messageSender).send(eq(host), any());
        verify(messageSender).send(eq(viewer1), any());
        verify(messageSender).send(eq(viewer2), any());
        assertThat(roomManager.findRoom(1L).orElseThrow().getMediaState())
            .isEqualTo(new BroadcastRoom.MediaState(true, true));
    }

    @Test
    @DisplayName("주최자가 입장하면 회원 이름을 포함한 참여자 한 명의 목록을 전달한다")
    void joinHost_broadcastsMemberName() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        stubMeeting(1L, 11L);
        stubMembers(Set.of(11L), member(11L, "김주최"));

        // when
        broadcastService.join(host, "join-host",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(11L)));

        // then
        List<WebsocketEnvelope> messages = sentTo(host, 2);
        assertThat(messages).extracting(WebsocketEnvelope::type).containsExactly("JOINED", "PARTICIPANTS");
        assertThat(participantsPayload(messages.get(1))).isEqualTo(new BroadcastParticipantsResponseDTO(
            1L, 1, List.of(new BroadcastParticipantResponseDTO("host", "김주최", BroadcastRole.HOST))
        ));
        verify(memberRepository).findAllById(Set.of(11L));
        verifyNoMoreInteractions(memberRepository);
    }

    @Test
    @DisplayName("시청자 입장 시 같은 방 전체에 회원 ID에 맞는 이름과 참여자 수를 전달한다")
    void joinViewer_broadcastsMemberNamesToRoom() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        ClientSession otherHost = registerMemberSession("other-host", 33L);
        stubMeeting(1L, 11L);
        stubAcceptedParticipant(1L, 22L);
        roomManager.createRoom(1L, "host");
        roomManager.createRoom(2L, "other-host");
        stubMembers(Set.of(11L, 22L), member(22L, "이시청"), member(11L, "김주최"));

        // when
        broadcastService.join(viewer, "join-viewer",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(22L)));

        // then
        List<WebsocketEnvelope> viewerMessages = sentTo(viewer, 3);
        List<WebsocketEnvelope> hostMessages = sentTo(host, 2);
        assertThat(viewerMessages).extracting(WebsocketEnvelope::type)
            .containsExactly("JOINED", "MEDIA_STATE", "PARTICIPANTS");
        BroadcastParticipantsResponseDTO response = participantsPayload(viewerMessages.get(2));
        assertThat(response.meetingId()).isEqualTo(1L);
        assertThat(response.count()).isEqualTo(2);
        assertThat(response.participants()).containsExactlyInAnyOrder(
            new BroadcastParticipantResponseDTO("host", "김주최", BroadcastRole.HOST),
            new BroadcastParticipantResponseDTO("viewer", "이시청", BroadcastRole.VIEWER)
        );
        assertThat(hostMessages).extracting(WebsocketEnvelope::type)
            .containsExactly("PARTICIPANTS", "PEER_JOINED");
        assertThat(participantsPayload(hostMessages.get(0))).isEqualTo(response);
        verify(messageSender, never()).send(eq(otherHost), any());
        verify(memberRepository).findAllById(Set.of(11L, 22L));
        verifyNoMoreInteractions(memberRepository);
    }

    @Test
    @DisplayName("시청자가 퇴장하면 남은 참여자에게 퇴장자를 제외한 이름 목록과 인원수를 전달한다")
    void leaveViewer_broadcastsRemainingParticipants() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession leavingViewer = registerMemberSession("leaving", 22L);
        ClientSession remainingViewer = registerMemberSession("remaining", 33L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "leaving");
        roomManager.joinViewer(1L, "remaining");
        stubMembers(Set.of(11L, 33L), member(11L, "김주최"), member(33L, "박시청"));

        // when
        broadcastService.leave(leavingViewer, new BroadcastLeaveRequest(1L));

        // then
        BroadcastParticipantsResponseDTO response = participantsPayload(sentTo(remainingViewer, 1).get(0));
        assertThat(response.count()).isEqualTo(2);
        assertThat(response.participants()).containsExactlyInAnyOrder(
            new BroadcastParticipantResponseDTO("host", "김주최", BroadcastRole.HOST),
            new BroadcastParticipantResponseDTO("remaining", "박시청", BroadcastRole.VIEWER)
        );
        List<WebsocketEnvelope> hostMessages = sentTo(host, 2);
        assertThat(hostMessages).extracting(WebsocketEnvelope::type).containsExactly("PARTICIPANTS", "PEER_LEFT");
        assertThat(participantsPayload(hostMessages.get(0))).isEqualTo(response);
        verify(messageSender, never()).send(eq(leavingViewer), any());
        verify(memberRepository).findAllById(Set.of(11L, 33L));
        verifyNoMoreInteractions(memberRepository);
    }

    @Test
    @DisplayName("시청자의 연결이 끊겨도 남은 참여자 수와 이름 목록을 갱신한다")
    void disconnectViewer_broadcastsRemainingParticipants() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession viewer = registerMemberSession("viewer", 22L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");
        stubMembers(Set.of(11L), member(11L, "김주최"));

        // when
        broadcastService.disconnect(viewer);

        // then
        assertThat(participantsPayload(sentTo(host, 2).get(0))).isEqualTo(new BroadcastParticipantsResponseDTO(
            1L, 1, List.of(new BroadcastParticipantResponseDTO("host", "김주최", BroadcastRole.HOST))
        ));
        verify(messageSender, never()).send(eq(viewer), any());
        verify(memberRepository).findAllById(Set.of(11L));
    }

    @Test
    @DisplayName("주최자가 명시적으로 나가면 남은 시청자에게 빈 목록과 0명을 전달한 뒤 방송 종료를 알린다")
    void leaveHost_clearsParticipantsBeforeEnding() throws IOException {
        // given
        ClientSession host = registerSession("host");
        ClientSession viewer = registerSession("viewer");
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "viewer");

        // when
        broadcastService.leave(host, new BroadcastLeaveRequest(1L));

        // then
        List<WebsocketEnvelope> messages = sentTo(viewer, 2);
        assertThat(messages).extracting(WebsocketEnvelope::type).containsExactly("PARTICIPANTS", "BROADCAST_ENDED");
        assertThat(participantsPayload(messages.get(0)))
            .isEqualTo(new BroadcastParticipantsResponseDTO(1L, 0, List.of()));
        assertThat(roomManager.findRoom(1L)).isEmpty();
        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("일부 시청자에게 목록 전송이 실패해도 다른 참여자는 이름 목록을 받는다")
    void joinViewer_participantsSendFailureIsIsolated() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        ClientSession failingViewer = registerMemberSession("failing", 22L);
        ClientSession newViewer = registerMemberSession("new-viewer", 33L);
        stubMeeting(1L, 11L);
        stubAcceptedParticipant(1L, 33L);
        roomManager.createRoom(1L, "host");
        roomManager.joinViewer(1L, "failing");
        stubMembers(Set.of(11L, 22L, 33L), member(11L, "김주최"), member(22L, "이시청"), member(33L, "박시청"));
        doThrow(new IOException("send failed")).when(messageSender).send(eq(failingViewer), any());

        // when
        broadcastService.join(newViewer, "join-new",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(33L)));

        // then
        BroadcastParticipantsResponseDTO response = participantsPayload(sentTo(newViewer, 3).get(2));
        assertThat(response.count()).isEqualTo(3);
        assertThat(response.participants()).extracting(BroadcastParticipantResponseDTO::name)
            .containsExactlyInAnyOrder("김주최", "이시청", "박시청");
        assertThat(participantsPayload(sentTo(host, 2).get(0))).isEqualTo(response);
        verify(messageSender).send(eq(failingViewer), any());
    }


    @Test
    @DisplayName("주최자는 회의 시작 전에도 입장 정보를 조회할 수 있고 조회는 시작 시각을 기록하지 않는다")
    void findRoomInfo_hostBeforeStart() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.SCHEDULED, null);
        when(meetingAccessRepository.countParticipantsByInviteStatus(1L, InviteStatus.ACCEPTED))
            .thenReturn(3L);

        // when
        BroadcastRoomInfoResponseDTO response = broadcastService.findRoomInfo(1L, 11L);

        // then
        assertThat(response.role()).isEqualTo(BroadcastRole.HOST);
        assertThat(response.title()).isEqualTo("주간 회의");
        assertThat(response.organizer()).isEqualTo("김주최");
        assertThat(response.attendeeCount()).isEqualTo(3L);
        assertThat(response.startedAt()).isNull();
        assertThat(response.serverTime()).isNotNull();
        assertThat(response.mediaState()).isNull();
        verify(meetingAccessRepository, never()).recordBroadcastStartedAtIfAbsent(any(), any());
    }

    @Test
    @DisplayName("시청자는 주최자가 시작한 뒤 현재 송출 상태와 함께 입장 정보를 조회한다")
    void findRoomInfo_viewerAfterStart() {
        // given
        LocalDateTime startedAt = LocalDateTime.of(2026, 12, 15, 9, 0);
        stubRoomMeeting(1L, 11L, MeetingStatus.IN_PROGRESS, startedAt);
        stubAcceptedParticipant(1L, 22L);
        when(meetingAccessRepository.countParticipantsByInviteStatus(1L, InviteStatus.ACCEPTED))
            .thenReturn(3L);
        roomManager.createRoom(1L, "host");
        roomManager.findRoom(1L).orElseThrow().updateMediaState(true, false);

        // when
        BroadcastRoomInfoResponseDTO response = broadcastService.findRoomInfo(1L, 22L);

        // then
        assertThat(response.role()).isEqualTo(BroadcastRole.VIEWER);
        assertThat(response.startedAt()).isEqualTo(startedAt);
        assertThat(response.mediaState())
            .isEqualTo(new BroadcastRoomInfoResponseDTO.MediaState(true, false));
    }

    @Test
    @DisplayName("참석자가 아니면 입장 정보 조회에서 403을 받는다")
    void findRoomInfo_nonParticipantForbidden() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.SCHEDULED, null);
        when(meetingAccessRepository.findParticipant(1L, 99L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> broadcastService.findRoomInfo(1L, 99L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @ParameterizedTest
    @MethodSource("unavailableStatuses")
    @DisplayName("취소되거나 종료된 회의는 입장 정보 조회에서 409를 받는다")
    void findRoomInfo_unavailableMeetingConflict(MeetingStatus status) {
        // given
        stubRoomMeeting(1L, 11L, status, LocalDateTime.of(2026, 12, 15, 9, 0));

        // when & then
        assertThatThrownBy(() -> broadcastService.findRoomInfo(1L, 11L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    private static Stream<MeetingStatus> unavailableStatuses() {
        return Stream.of(MeetingStatus.CANCELED, MeetingStatus.ENDED);
    }

    @Test
    @DisplayName("주최자가 아직 시작하지 않았으면 시청자 조회는 409를 받는다")
    void findRoomInfo_viewerBeforeStartConflict() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.SCHEDULED, null);
        stubAcceptedParticipant(1L, 22L);

        // when & then
        assertThatThrownBy(() -> broadcastService.findRoomInfo(1L, 22L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("없는 회의는 입장 정보 조회에서 404를 받는다")
    void findRoomInfo_meetingNotFound() {
        // given
        when(meetingAccessRepository.findMeetingWithHost(1L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> broadcastService.findRoomInfo(1L, 11L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("주최자가 입장하면 시작 시각 기록을 시도한다")
    void joinHost_recordsBroadcastStartedAt() throws IOException {
        // given
        ClientSession host = registerMemberSession("host", 11L);
        stubMeeting(1L, 11L);
        stubMembers(Set.of(11L), member(11L, "김주최"));

        // when
        broadcastService.join(host, "join-host",
            new BroadcastJoinRequest(1L, jwtTokenProvider.createAccessToken(11L)));

        // then
        verify(meetingAccessRepository).recordBroadcastStartedAtIfAbsent(eq(1L), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("주최자가 진행 중인 회의를 종료하면 종료 시각과 ENDED 상태를 반환한다")
    void endMeeting_hostEndsStartedMeeting() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.IN_PROGRESS,
            LocalDateTime.of(2026, 12, 15, 9, 0));
        when(meetingAccessRepository.recordBroadcastEndedAtIfAbsent(
            eq(1L), any(LocalDateTime.class), eq(MeetingStatus.ENDED)))
            .thenReturn(1);

        // when
        BroadcastMeetingEndResponseDTO response = broadcastService.endMeeting(1L, 11L);

        // then
        assertThat(response.meetingId()).isEqualTo(1L);
        assertThat(response.endedAt()).isNotNull();
        assertThat(response.status()).isEqualTo(MeetingStatus.ENDED);
        verify(meetingAccessRepository).recordBroadcastEndedAtIfAbsent(
            eq(1L), any(LocalDateTime.class), eq(MeetingStatus.ENDED));
    }

    @Test
    @DisplayName("주최자가 아니면 회의 종료에서 403을 받고 종료를 기록하지 않는다")
    void endMeeting_nonHostForbidden() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.IN_PROGRESS,
            LocalDateTime.of(2026, 12, 15, 9, 0));

        // when & then
        assertThatThrownBy(() -> broadcastService.endMeeting(1L, 22L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        verify(meetingAccessRepository, never())
            .recordBroadcastEndedAtIfAbsent(any(), any(), any());
    }

    @Test
    @DisplayName("아직 시작하지 않은 회의는 종료에서 409를 받는다")
    void endMeeting_beforeStartConflict() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.SCHEDULED, null);
        when(meetingAccessRepository.recordBroadcastEndedAtIfAbsent(
            eq(1L), any(LocalDateTime.class), eq(MeetingStatus.ENDED)))
            .thenReturn(0);

        // when & then
        assertThatThrownBy(() -> broadcastService.endMeeting(1L, 11L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("이미 종료된 회의는 종료에서 409를 받는다")
    void endMeeting_alreadyEndedConflict() {
        // given
        stubRoomMeeting(1L, 11L, MeetingStatus.ENDED,
            LocalDateTime.of(2026, 12, 15, 9, 0));
        when(meetingAccessRepository.recordBroadcastEndedAtIfAbsent(
            eq(1L), any(LocalDateTime.class), eq(MeetingStatus.ENDED)))
            .thenReturn(0);

        // when & then
        assertThatThrownBy(() -> broadcastService.endMeeting(1L, 11L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("없는 회의는 종료에서 404를 받는다")
    void endMeeting_meetingNotFound() {
        // given
        when(meetingAccessRepository.findMeetingWithHost(1L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> broadcastService.endMeeting(1L, 11L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
        verify(meetingAccessRepository, never())
            .recordBroadcastEndedAtIfAbsent(any(), any(), any());
    }

    private void stubMembers(Set<Long> memberIds, Member... members) {
        when(memberRepository.findAllById(memberIds)).thenReturn(List.of(members));
    }

    private ClientSession registerMemberSession(String peerId, long memberId) {
        ClientSession session = registerSession(peerId);
        when(session.getMemberId()).thenReturn(memberId);
        when(session.authenticate(memberId)).thenReturn(true);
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
        when(meetingAccessRepository.findMeetingWithHost(meetingId)).thenReturn(Optional.of(meeting));
    }


    private void stubRoomMeeting(long meetingId, long hostMemberId, MeetingStatus status,
                                 LocalDateTime startedAt) {
        Member host = member(hostMemberId, "김주최");
        Meeting meeting = mock(Meeting.class);
        when(meeting.getHost()).thenReturn(host);
        when(meeting.getTitle()).thenReturn("주간 회의");
        when(meeting.getStatus()).thenReturn(status);
        when(meeting.getBroadcastStartedAt()).thenReturn(startedAt);
        when(meetingAccessRepository.findMeetingWithHost(meetingId)).thenReturn(Optional.of(meeting));
    }

    private void stubAcceptedParticipant(long meetingId, long memberId) {
        Member member = member(memberId, "시청자");
        MeetingParticipant participant = mock(MeetingParticipant.class);
        when(participant.getMember()).thenReturn(member);
        when(participant.getInviteStatus()).thenReturn(InviteStatus.ACCEPTED);
        when(meetingAccessRepository.findParticipant(meetingId, memberId)).thenReturn(Optional.of(participant));
    }

    private List<WebsocketEnvelope> sentTo(ClientSession target, int count) throws IOException {
        ArgumentCaptor<WebsocketEnvelope> captor = ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender, times(count)).send(eq(target), captor.capture());
        return captor.getAllValues();
    }

    private BroadcastParticipantsResponseDTO participantsPayload(WebsocketEnvelope envelope) {
        assertThat(envelope.domain()).isEqualTo("BROADCAST");
        assertThat(envelope.type()).isEqualTo("PARTICIPANTS");
        return codec.objectMapper.treeToValue(envelope.payload(), BroadcastParticipantsResponseDTO.class);
    }

    private ClientSession registerSession(String peerId) {
        ClientSession session = mock(ClientSession.class);
        when(session.getPeerId()).thenReturn(peerId);
        when(sessionRegistry.findByPeerId(peerId)).thenReturn(Optional.of(session));
        return session;
    }

    private void assertError(
        ClientSession target,
        String requestId,
        Long meetingId,
        BroadcastJoinError error
    ) throws IOException {
        ArgumentCaptor<WebsocketEnvelope> captor = ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender).send(eq(target), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo("ERROR");
        assertThat(captor.getValue().requestId()).isEqualTo(requestId);
        assertThat(captor.getValue().payload())
            .isEqualTo(codec.convertToPayload(BroadcastErrorResponse.of(meetingId, error)));
        verifyNoMoreInteractions(messageSender);
    }
}
