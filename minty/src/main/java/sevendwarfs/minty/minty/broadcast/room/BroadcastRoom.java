package sevendwarfs.minty.minty.broadcast.room;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class BroadcastRoom {

    public static final int MAX_VIEWER_COUNT = 15;

    private final long meetingId;
    private String hostPeerId;
    private MediaState mediaState = new MediaState(false, false);

    private final Set<String> viewerPeerIds =
        ConcurrentHashMap.newKeySet();

    public BroadcastRoom(long meetingId) {
        this.meetingId = meetingId;
    }

    public synchronized boolean joinHost(String peerId) {
        // 이미 호스트가 있으면 입장 불가
        if (hostPeerId != null) {
            return false;
        }

        // 이미 시청자로 입장한 peer는 호스트로 중복 입장 불가
        if (viewerPeerIds.contains(peerId)) {
            return false;
        }

        hostPeerId = peerId;
        return true;
    }

    public synchronized boolean joinViewer(String peerId) {
        // 호스트가 아직 입장하지 않은 방에는 시청자 입장 불가
        if (hostPeerId == null) {
            return false;
        }

        // 호스트가 시청자로 중복 입장하는 것을 방지
        if (Objects.equals(hostPeerId, peerId)) {
            return false;
        }

        // 중복 시청자 입장 방지
        if (viewerPeerIds.contains(peerId)) {
            return false;
        }

        // 최대 시청자 수 확인
        if (viewerPeerIds.size() >= MAX_VIEWER_COUNT) {
            return false;
        }

        return viewerPeerIds.add(peerId);
    }

    public synchronized boolean leave(String peerId) {
        // 호스트가 나간 경우
        if (Objects.equals(hostPeerId, peerId)) {
            hostPeerId = null;
            return true;
        }

        // 시청자가 나간 경우
        return viewerPeerIds.remove(peerId);
    }

    public synchronized boolean isHost(String peerId) {
        return Objects.equals(hostPeerId, peerId);
    }

    public synchronized boolean contains(String peerId) {
        return Objects.equals(hostPeerId, peerId)
            || viewerPeerIds.contains(peerId);
    }

    public synchronized Set<String> getViewerPeerIds() {
        // 내부 Set이 외부에서 수정되지 않도록 복사본 반환
        return Set.copyOf(viewerPeerIds);
    }

    public synchronized Set<String> getAllPeerIds() {
        Set<String> peerIds =
            new HashSet<>(viewerPeerIds);

        if (hostPeerId != null) {
            peerIds.add(hostPeerId);
        }

        return Set.copyOf(peerIds);
    }

    public synchronized boolean isEmpty() {
        return hostPeerId == null
            && viewerPeerIds.isEmpty();
    }

    public long getMeetingId() {

        return meetingId;
    }

    /* 호스트의 media-state(음성송출, 화면송출)을 관리하고 시청자에게 보여준다*/
    public synchronized void updateMediaState(
        boolean micEnabled,
        boolean screenEnabled
    ) {
        this.mediaState = new MediaState(micEnabled, screenEnabled);
    }

    public synchronized MediaState getMediaState() {
        return mediaState;
    }

    public synchronized String getHostPeerId() {
        return hostPeerId;
    }

    public record MediaState(
        boolean micEnabled,
        boolean screenEnabled
    ) {
    }
}
