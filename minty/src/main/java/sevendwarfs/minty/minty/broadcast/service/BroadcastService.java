package sevendwarfs.minty.minty.broadcast.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastEndedResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastErrorResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastLeaveRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMediaStateRequestDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastMediaStateResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastParticipantsResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastRoomInfoResponseDTO;
import sevendwarfs.minty.minty.broadcast.dto.PeerEventResponse;
import sevendwarfs.minty.minty.broadcast.dto.SignalRequest;
import sevendwarfs.minty.minty.broadcast.dto.SignalResponse;
import sevendwarfs.minty.minty.broadcast.repository.BroadcastMeetingAccessRepository;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;
import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;
import sevendwarfs.minty.minty.broadcast.type.SignalMsgTypeForBroadcast;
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
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 호스트의 송출 상태와 시청 세션을 관리합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BroadcastService {

    private static final String DOMAIN = "BROADCAST";

    private final BroadcastRoomManagingService roomManager;
    private final WebSocketSessionRegistry sessionRegistry;
    private final WebSocketMessageSender messageSender;
    private final WebSocketMessageCodec codec;
    private final MemberRepository memberRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final BroadcastMeetingAccessRepository meetingAccessRepository;

    /*
    * 입장시 처리 메서드
    * 호스트와 시청자를 분기하여 처리한다.
    * */
    public void join(
        ClientSession sender,
        String requestId,
        BroadcastJoinRequest request
    ) throws IOException {
        if (!authenticateJoin(sender, requestId, request)) {
            return;
        }

        Long meetingId = request.meetingId();
        Long memberId = sender.getMemberId();

        Meeting meeting = meetingAccessRepository
            .findMeetingWithHost(meetingId)
            .orElse(null);

        if (meeting == null) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_MEETING_NOT_FOUND);
            return;
        }

        if (meeting.getStatus() == MeetingStatus.ENDED
            || meeting.getStatus() == MeetingStatus.CANCELED) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_MEETING_UNAVAILABLE);
            return;
        }

        if (meeting.getHost().getId().equals(memberId)) {
            if (meeting.getHost().getStatus() != MemberStatus.ACTIVE) {
                sendError(sender, requestId, meetingId,
                    BroadcastJoinError.BROADCAST_JOIN_ACCESS_DENIED);
                return;
            }

            joinHost(sender, requestId, request);
            return;
        }

        MeetingParticipant participant = meetingAccessRepository
            .findParticipant(meetingId, memberId)
            .orElse(null);

        if (participant == null
            || participant.getInviteStatus() != InviteStatus.ACCEPTED
            || participant.getMember().getStatus() != MemberStatus.ACTIVE) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_JOIN_ACCESS_DENIED);
            return;
        }

        joinViewer(sender, requestId, request);
    }
    /*
     * 실시간 회의실 입장 정보를 조회한다. 조회만 하며 방을 만들거나
     * 시작 시각을 기록하지 않는다.
     * 참석자가 아니면 403, 취소·종료된 회의와 주최자가 아직 시작하지
     * 않은 회의의 시청자 조회는 409다.
     */
    @Transactional(readOnly = true)
    public BroadcastRoomInfoResponseDTO findRoomInfo(Long meetingId, Long memberId) {
        Meeting meeting = meetingAccessRepository
            .findMeetingWithHost(meetingId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        BroadcastRole role = resolveRoomRole(meeting, meetingId, memberId);

        if (meeting.getStatus() == MeetingStatus.ENDED
            || meeting.getStatus() == MeetingStatus.CANCELED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }

        if (role == BroadcastRole.VIEWER && meeting.getBroadcastStartedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }

        long attendeeCount = meetingAccessRepository
            .countParticipantsByInviteStatus(meetingId, InviteStatus.ACCEPTED);

        BroadcastRoomInfoResponseDTO.MediaState mediaState = roomManager.findRoom(meetingId)
            .map(room -> {
                BroadcastRoom.MediaState state = room.getMediaState();
                return new BroadcastRoomInfoResponseDTO.MediaState(
                    state.micEnabled(), state.screenEnabled());
            })
            .orElse(null);

        return new BroadcastRoomInfoResponseDTO(
            role,
            meeting.getTitle(),
            meeting.getHost().getName(),
            attendeeCount,
            meeting.getBroadcastStartedAt(),
            LocalDateTime.now(),
            mediaState
        );
    }

    // JOIN 권한 검증과 같은 기준으로 역할을 정한다.
    // 주최자는 회의 host 본인, 시청자는 초대 수락한 참석자만 허용한다.
    private BroadcastRole resolveRoomRole(Meeting meeting, Long meetingId, Long memberId) {
        if (meeting.getHost().getId().equals(memberId)) {
            if (meeting.getHost().getStatus() != MemberStatus.ACTIVE) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            return BroadcastRole.HOST;
        }

        MeetingParticipant participant = meetingAccessRepository
            .findParticipant(meetingId, memberId)
            .orElse(null);

        if (participant == null
            || participant.getInviteStatus() != InviteStatus.ACCEPTED
            || participant.getMember().getStatus() != MemberStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return BroadcastRole.VIEWER;
    }

    /*
    * 호스트 입장시 처리 메서드
    * */
    private void joinHost(ClientSession sender, String requestId , BroadcastJoinRequest request) throws IOException {
        var result = roomManager.createRoom(request.meetingId(),sender.getPeerId());
        if(!result.isSuccess()) {
            sendError(sender, requestId, request.meetingId(), result.error());
            return;
        }
        // 주최자의 최초 입장 시각을 회의 시작 시각으로 기록한다.
        // 이미 기록된 회의는 쿼리 조건(broadcastStartedAt is null) 때문에 바뀌지 않는다.
        meetingAccessRepository.recordBroadcastStartedAtIfAbsent(request.meetingId(), LocalDateTime.now());
        // 방송 송출 응답 DTO 구성 - 호스트
        BroadcastJoinResponse response = new BroadcastJoinResponse(request.meetingId(),sender.getPeerId(),sender.getPeerId(),BroadcastRole.HOST);
        send(sender, SignalMsgTypeForBroadcast.JOINED,requestId,response);
        broadcastParticipants(result.room());
    }
    /*
     * 시청자 입장시 처리 메서드
     */
    private void joinViewer(ClientSession sender, String requestId , BroadcastJoinRequest request) throws IOException {
        var result = roomManager.joinViewer(request.meetingId(),sender.getPeerId());
        if(!result.isSuccess()) {
            sendError(sender, requestId, request.meetingId(), result.error());
            return;
        }
        BroadcastRoom room = result.room();
        BroadcastJoinResponse response = new BroadcastJoinResponse(request.meetingId(),sender.getPeerId(), room.getHostPeerId(),BroadcastRole.VIEWER);
        synchronized (room) {
            send(sender, SignalMsgTypeForBroadcast.JOINED,requestId,response);

            BroadcastRoom.MediaState state = room.getMediaState();
            BroadcastMediaStateResponseDTO mediaStateResponse = new BroadcastMediaStateResponseDTO(
                room.getMeetingId(), state.micEnabled(), state.screenEnabled()
            );
            send(sender, SignalMsgTypeForBroadcast.MEDIA_STATE, null, mediaStateResponse);
            broadcastParticipants(room);
        }

        /*
        * 시청자 입장시 송출방에다 해당 사용자가 입장했다는 이벤트를 전송한다.
        * */
        ClientSession hostSession  = sessionRegistry.findByPeerId(room.getHostPeerId()).orElse(null);
        if(hostSession == null) {
            return;
        }
        PeerEventResponse peerJoinResponse =  new PeerEventResponse(request.meetingId(), sender.getPeerId(),BroadcastRole.VIEWER);
        send(hostSession, SignalMsgTypeForBroadcast.PEER_JOINED,null,peerJoinResponse);
    }
    /*
    * 방송 송출 응답 DTO를 websocket 공통 모듈의 envelope로 wrapping하여 전송한다
    * */
    private void sendError(
        ClientSession target,
        String requestId,
        Long meetingId,
        BroadcastJoinError error
    ) throws IOException {
        send(target, SignalMsgTypeForBroadcast.ERROR, requestId,
            BroadcastErrorResponse.of(meetingId, error));
    }
    private void send(ClientSession target, SignalMsgTypeForBroadcast type, String requestId, Object payload) throws IOException {
        WebsocketEnvelope envelope = new WebsocketEnvelope(DOMAIN,type.name(),requestId,codec.convertToPayload(payload));
        messageSender.send(target,envelope);
    }
    /*
    * 방송 종료 응답을
    * */
    public void leave(
        ClientSession sender,
        BroadcastLeaveRequest request
    ) throws IOException {
        var result =
            roomManager.leave(
                    request.meetingId(),
                    sender.getPeerId()
                )
                .orElse(null);

        processLeaveResult(result);
    }
    private void notifyBroadcastEnded(BroadcastRoomManagingService.LeaveResult result) {
        BroadcastEndedResponse response = new BroadcastEndedResponse(result.meetingId());
        for(String viewerPeerId : result.viewerPeerIds()) {
            ClientSession viewerSession = sessionRegistry.findByPeerId(viewerPeerId).orElse(null);
            if(viewerSession == null) {
                continue;
            }
            // 한 시청자에게 보내다 실패해도 나머지 시청자에게는 계속 알린다.
            try {
                send(viewerSession, SignalMsgTypeForBroadcast.BROADCAST_ENDED,null,response);
            } catch (IOException exception) {
                log.warn("Failed to send BROADCAST_ENDED. meetingId={}, viewerPeerId={}",
                    result.meetingId(), viewerPeerId, exception);
            }
        }
    }
    private void notifyViewerLeft(
        BroadcastRoomManagingService.LeaveResult result
    ) throws IOException {
        ClientSession hostSession = sessionRegistry
                .findByPeerId(result.hostPeerId())
                .orElse(null);

        if (hostSession == null) {
            log.warn("host session not found. meetingId={}, hostPeerId={}", result.meetingId(), result.hostPeerId());
            return;
        }

        PeerEventResponse response =
            new PeerEventResponse(
                result.meetingId(),
                result.leavingPeerId(),
                BroadcastRole.VIEWER
            );

        send(
            hostSession,
            SignalMsgTypeForBroadcast.PEER_LEFT,
            null,
            response
        );
    }
    public void relaySignal(
        ClientSession sender,
        String requestId,
        SignalMsgTypeForBroadcast type,
        SignalRequest request
    ) throws IOException {
        BroadcastRoom room =
            roomManager.findRoom(request.meetingId())
                .orElse(null);

        if (room == null) {
            return;
        }

        String sourcePeerId =
            sender.getPeerId();

        String targetPeerId =
            request.targetPeerId();

        // 송신자가 해당 방송방의 참여자인지 확인
        if (!room.contains(sourcePeerId)) {
            return;
        }

        // 수신자가 같은 방송방의 참여자인지 확인
        if (!room.contains(targetPeerId)) {
            return;
        }

        // 자신에게 시그널 전송 불가
        if (sourcePeerId.equals(targetPeerId)) {
            return;
        }

        // 메시지별 전송 방향 확인
        if (!isAllowedSignalDirection(
            room,
            type,
            sourcePeerId,
            targetPeerId
        )) {
            return;
        }

        ClientSession targetSession =
            sessionRegistry
                .findByPeerId(targetPeerId)
                .orElse(null);

        if (targetSession == null) {
            return;
        }

        SignalResponse response =
            new SignalResponse(
                request.meetingId(),
                sourcePeerId,
                request.signal()
            );

        send(
            targetSession,
            type,
            requestId,
            response
        );
    }
    private boolean isAllowedSignalDirection(
        BroadcastRoom room,
        SignalMsgTypeForBroadcast type,
        String sourcePeerId,
        String targetPeerId
    ) {
        boolean sourceIsHost =
            room.isHost(sourcePeerId);

        boolean targetIsHost =
            room.isHost(targetPeerId);

        return switch (type) {
            // 호스트 → 시청자
            case OFFER ->
                sourceIsHost && !targetIsHost;

            // 시청자 → 호스트
            case ANSWER ->
                !sourceIsHost && targetIsHost;

            // 호스트 ↔ 시청자
            case ICE ->
                sourceIsHost != targetIsHost;

            default -> false;
        };
    }
    private void processLeaveResult(
        BroadcastRoomManagingService.LeaveResult result
    ) throws IOException {
        if (result == null) {
            return;
        }

        if (result.leavingRole() == BroadcastRole.HOST) {
            sendParticipants(result.viewerPeerIds(),
                new BroadcastParticipantsResponseDTO(result.meetingId(), 0, List.of()));
            notifyBroadcastEnded(result);
            return;
        }

        roomManager.findRoom(result.meetingId()).ifPresent(this::broadcastParticipants);
        notifyViewerLeft(result);
    }
    public void disconnect(
        ClientSession sender
    ) throws IOException {
        var result =
            roomManager
                .leaveByPeerId(sender.getPeerId())
                .orElse(null);

        processLeaveResult(result);
    }
    public void updateMediaState( ClientSession sender,
                                  String requestId,
                                  BroadcastMediaStateRequestDTO request) throws IOException {
        Long meetingId = request ==null ? null : request.meetingId();

        if(request ==null
            || meetingId == null
            || meetingId <= 0
            || request.micEnabled() == null
            || request.screenEnabled() == null
            ) {
                sendError(sender, requestId, meetingId,
                    BroadcastJoinError.BROADCAST_INVALID_INPUT);
                return;
        }

        BroadcastRoom room = roomManager.findRoom(meetingId).orElse(null);

        if(room == null) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.ROOM_NOT_FOUND);
            return;
        }

        BroadcastMediaStateResponseDTO response;
        Set<String> peerIds;

        synchronized (room) {
            if (!room.isHost(sender.getPeerId())) {
                sendError(sender, requestId, meetingId,
                    BroadcastJoinError.BROADCAST_ACCESS_DENIED);
                return;
            }
            room.updateMediaState(
                request.micEnabled(),
                request.screenEnabled()
            );

            BroadcastRoom.MediaState state = room.getMediaState();

            response = new BroadcastMediaStateResponseDTO(
                room.getMeetingId(),
                state.micEnabled(),
                state.screenEnabled()
            );

            peerIds = room.getAllPeerIds();
        }
        for (String peerId : peerIds) {
            ClientSession target = sessionRegistry.findByPeerId(peerId)
                .orElse(null);

            if (target == null) {
                continue;
            }

            try {
                send(target, SignalMsgTypeForBroadcast.MEDIA_STATE,
                    null, response);
            } catch (IOException exception) {
                log.warn(
                    "Failed to send MEDIA_STATE. meetingId={}, peerId={}",
                    meetingId, peerId, exception
                );
            }
        }

    }
    private void broadcastParticipants(BroadcastRoom room) {
        // 같은 방의 목록 알림이 앞뒤로 바뀌지 않도록 조회부터 전송까지 묶는다.
        synchronized (room) {
            if (room.getHostPeerId() == null) {
                return;
            }

            Set<String> peerIds = room.getAllPeerIds();
            Map<String, ClientSession> sessionsByPeerId = new HashMap<>();
            Set<Long> memberIds = new HashSet<>();
            for (String peerId : peerIds) {
                sessionRegistry.findByPeerId(peerId).ifPresent(session -> {
                    sessionsByPeerId.put(peerId, session);
                    memberIds.add(session.getMemberId());
                });
            }

            Map<Long, String> memberNamesById = new HashMap<>();
            memberRepository.findAllById(memberIds).forEach(member ->
                memberNamesById.put(member.getId(), member.getName())
            );

            List<BroadcastParticipantResponseDTO> participants = peerIds.stream()
                .map(peerId -> {
                    ClientSession session = sessionsByPeerId.get(peerId);
                    String name = session == null ? null : memberNamesById.get(session.getMemberId());
                    BroadcastRole role = room.isHost(peerId) ? BroadcastRole.HOST : BroadcastRole.VIEWER;
                    return new BroadcastParticipantResponseDTO(peerId, name, role);
                })
                .toList();

            sendParticipants(peerIds, new BroadcastParticipantsResponseDTO(
                room.getMeetingId(), participants.size(), participants
            ));
        }
    }

    private void sendParticipants(Set<String> peerIds, BroadcastParticipantsResponseDTO response) {
        for (String peerId : peerIds) {
            ClientSession target = sessionRegistry.findByPeerId(peerId).orElse(null);
            if (target == null) {
                continue;
            }

            try {
                send(target, SignalMsgTypeForBroadcast.PARTICIPANTS, null, response);
            } catch (IOException exception) {
                log.warn("Failed to send PARTICIPANTS. meetingId={}, peerId={}",
                    response.meetingId(), peerId, exception);
            }
        }
    }

    private boolean authenticateJoin(
        ClientSession sender,
        String requestId,
        BroadcastJoinRequest request
    ) throws IOException {
        Long meetingId = request == null ? null : request.meetingId();

        if (meetingId == null || meetingId <= 0) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_INVALID_JOIN);
            return false;
        }

        String accessToken = request.accessToken();

        if (accessToken == null || accessToken.isBlank()) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_TOKEN_REQUIRED);
            return false;
        }

        try {
            Claims claims = jwtTokenProvider.parseClaims(accessToken);
            jwtTokenProvider.validateClaims(claims);
            Long memberId = jwtTokenProvider.getMemberId(claims);

            if (!sender.authenticate(memberId)) {
                sendError(sender, requestId, meetingId,
                    BroadcastJoinError.BROADCAST_INVALID_TOKEN);
                return false;
            }

            return true;
        } catch (ExpiredJwtException exception) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_TOKEN_EXPIRED);
            return false;
        } catch (JwtException | IllegalArgumentException exception) {
            sendError(sender, requestId, meetingId,
                BroadcastJoinError.BROADCAST_INVALID_TOKEN);
            return false;
        }
    }
}
