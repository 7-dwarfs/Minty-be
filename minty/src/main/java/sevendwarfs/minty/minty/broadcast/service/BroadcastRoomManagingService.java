package sevendwarfs.minty.minty.broadcast.service;

import org.springframework.stereotype.Service;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;
import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BroadcastRoomManagingService {

    //meetingId로 방송중인 방을 조회하기위해 선언한 HashMap Field
    private final Map<Long, BroadcastRoom> broadcastRooms = new ConcurrentHashMap<>();
    //peerId로 meetingId를 조회하기위해 선언한 HashMap Field
    private final Map<String, Long> meetingIdByPeerId = new ConcurrentHashMap<>();

    /*createRoom 메서드
    - 호스트가 최초 입장시 방을 생성하고 반환한다.
    */
    public synchronized JoinResult createRoom (long meetingId, String hostPeerId) {
        // 동일한 WebSocket 연결이 이미 다른 방에 참여 중인 경우
        if (meetingIdByPeerId.containsKey(hostPeerId)) {
            return JoinResult.failure(BroadcastJoinError.ALREADY_JOINED);
        }

        // 해당 회의의 방송방이 이미 존재하는 경우
        if (broadcastRooms.containsKey(meetingId)) {
            return JoinResult.failure(BroadcastJoinError.ROOM_ALREADY_EXISTS);
        }

        BroadcastRoom room =
            new BroadcastRoom(meetingId);

        boolean joined =
            room.joinHost(hostPeerId);

        if (!joined) {
            return JoinResult.failure(BroadcastJoinError.ROOM_ALREADY_EXISTS);
        }

        broadcastRooms.put(meetingId, room);
        meetingIdByPeerId.put(hostPeerId, meetingId);

        return JoinResult.success(room);
    }
    /*  joinViewer 메서드
     * 호스트가 최초 입장시 방을 생성하고 반환한다.
     */
    public synchronized JoinResult joinViewer(long meetingId, String viewerPeerId) {

        //이미 방송중인 방에 참여중인 경우
        if(meetingIdByPeerId.containsKey(viewerPeerId)) {
            return JoinResult.failure(BroadcastJoinError.ALREADY_JOINED);
        }
        BroadcastRoom room = broadcastRooms.get(meetingId);

        if(room == null) {
            return JoinResult.failure(BroadcastJoinError.ROOM_NOT_FOUND);
        }

        if (room.getViewerPeerIds().size() >= BroadcastRoom.MAX_VIEWER_COUNT) {
            return JoinResult.failure(BroadcastJoinError.ROOM_FULL);
        }

        boolean joined =
            room.joinViewer(viewerPeerId);

        if (!joined) {
            return JoinResult.failure(BroadcastJoinError.ALREADY_JOINED);
        }

        meetingIdByPeerId.put(viewerPeerId, meetingId);
        return JoinResult.success(room);
    }
    /*
     * meetingId로 방송방을 조회한다.
     */
    public Optional<BroadcastRoom> findRoom(
        long meetingId
    ) {
        return Optional.ofNullable(
            broadcastRooms.get(meetingId)
        );
    }

    /*
     * peerId로 방송방을 조회한다.
     */
    public Optional<BroadcastRoom> findRoomByPeerId(
        String peerId
    ) {
        Long meetingId =
            meetingIdByPeerId.get(peerId);

        if (meetingId == null) {
            return Optional.empty();
        }

        return findRoom(meetingId);
    }

    /*
     * Leave 메세지 처리.
     */
    public synchronized Optional<LeaveResult> leave(
        long meetingId,
        String peerId
    ) {
        Long joinedMeetingId =
            meetingIdByPeerId.get(peerId);

        // 요청한 방과 실제 참여 중인 방이 다른 경우
        if (joinedMeetingId == null
            || joinedMeetingId != meetingId) {
            return Optional.empty();
        }

        return leaveInternal(
            meetingId,
            peerId
        );
    }

    /*
     * websocket강제 종료시 peerId로 퇴장 처리한다.
     */
    public synchronized Optional<LeaveResult> leaveByPeerId(
        String peerId
    ) {
        Long meetingId =
            meetingIdByPeerId.get(peerId);

        if (meetingId == null) {
            return Optional.empty();
        }

        return leaveInternal(
            meetingId,
            peerId
        );
    }
    /*
     * 실제 퇴장 및 방 정리를 처리한다.
     */
    private Optional<LeaveResult> leaveInternal(
        long meetingId,
        String peerId
    ) {
        BroadcastRoom room =
            broadcastRooms.get(meetingId);

        if (room == null) {
            meetingIdByPeerId.remove(peerId);
            return Optional.empty();
        }

        boolean host =
            room.isHost(peerId);

        String hostPeerId =
            room.getHostPeerId();

        boolean left =
            room.leave(peerId);

        if (!left) {
            return Optional.empty();
        }

        meetingIdByPeerId.remove(peerId);

        Set<String> remainingViewerPeerIds =
            room.getViewerPeerIds();

        if (host) {
            /*
             * 호스트가 퇴장하면 방송방을 종료한다.
             * 시청자들의 peerId 인덱스도 함께 제거한다.
             */
            broadcastRooms.remove(meetingId);

            for (String viewerPeerId
                : remainingViewerPeerIds) {
                meetingIdByPeerId.remove(viewerPeerId);
            }
        } else if (room.isEmpty()) {
            broadcastRooms.remove(meetingId);
        }

        BroadcastRole role = host
            ? BroadcastRole.HOST
            : BroadcastRole.VIEWER;

        return Optional.of(
            new LeaveResult(
                meetingId,
                peerId,
                role,
                hostPeerId,
                remainingViewerPeerIds
            )
        );
    }

    /*
     * 방송방을 강제로 제거한다.
     */
    public synchronized Optional<BroadcastRoom> removeRoom(
        long meetingId
    ) {
        BroadcastRoom removedRoom =
            broadcastRooms.remove(meetingId);

        if (removedRoom == null) {
            return Optional.empty();
        }

        for (String peerId
            : removedRoom.getAllPeerIds()) {
            meetingIdByPeerId.remove(peerId);
        }

        return Optional.of(removedRoom);
    }

    public int roomCount() {
        return broadcastRooms.size();
    }

    /*
     * 퇴장 처리 결과를 Service에 전달하는 내부 자료형이다.
     *
     * 클라이언트에 전송하는 DTO는 아니다.
     */
    /*
     * 입장 시도 결과를 Service에 전달하는 내부 자료형이다.
     * 실패하면 room은 null이고 error에 거절 사유가 들어간다.
     */
    public record JoinResult(
        BroadcastRoom room,
        BroadcastJoinError error
    ) {
        static JoinResult success(BroadcastRoom room) {
            return new JoinResult(room, null);
        }

        static JoinResult failure(BroadcastJoinError error) {
            return new JoinResult(null, error);
        }

        public boolean isSuccess() {
            return error == null;
        }
    }

    public record LeaveResult(
        long meetingId,
        String leavingPeerId,
        BroadcastRole leavingRole,
        String hostPeerId,
        Set<String> viewerPeerIds
    ) {
    }
}
