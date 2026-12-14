package sevendwarfs.minty.minty.broadcast.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastEndedResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastErrorResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinRequest;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastJoinResponse;
import sevendwarfs.minty.minty.broadcast.dto.BroadcastLeaveRequest;
import sevendwarfs.minty.minty.broadcast.dto.PeerEventResponse;
import sevendwarfs.minty.minty.broadcast.dto.SignalRequest;
import sevendwarfs.minty.minty.broadcast.dto.SignalResponse;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;
import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;
import sevendwarfs.minty.minty.broadcast.type.SignalMsgTypeForBroadcast;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.session.WebSocketSessionRegistry;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;

import java.io.IOException;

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

    /*
    * 입장시 처리 메서드
    * 호스트와 시청자를 분기하여 처리한다.
    * */
    public void join(ClientSession sender, String requestId, BroadcastJoinRequest request) throws IOException {
        if (request.role() == null) {
            sendError(sender, requestId, request.meetingId(),
                BroadcastJoinError.INVALID_ROLE);
            return;
        }
        if(request.role() == BroadcastRole.HOST) {
            joinHost(sender, requestId, request);
            return;
        }
        joinViewer(sender, requestId, request);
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
        // 방송 송출 응답 DTO 구성 - 호스트
        BroadcastJoinResponse response = new BroadcastJoinResponse(request.meetingId(),sender.getPeerId(),sender.getPeerId(),BroadcastRole.HOST);
        send(sender, SignalMsgTypeForBroadcast.JOINED,requestId,response);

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
        send(sender, SignalMsgTypeForBroadcast.JOINED,requestId,response);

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
        long meetingId,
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
            notifyBroadcastEnded(result);
            return;
        }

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
}
