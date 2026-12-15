package sevendwarfs.minty.minty.broadcast.room;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class BroadcastRoom {

    public static final int MAX_VIEWER_COUNT = 15;

    private final long meetingId;
    private String hostPeerId;
    // 주최자 연결이 끊겨 유예 중인 상태. 방과 시청자는 유지하고
    // 유예 안에 주최자가 다시 JOIN하면 새 세션으로 교체한다.
    private boolean hostDisconnected;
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
            hostDisconnected = false;
            return true;
        }

        // 시청자가 나간 경우
        return viewerPeerIds.remove(peerId);
    }

    /*
     * 주최자 연결이 끊겼을 때 방을 바로 닫지 않고 유예 상태로 둔다.
     * 이미 유예 중이거나 주최자가 아니면 false를 반환한다.
     */
    public synchronized boolean markHostDisconnected(String peerId) {
        if (!Objects.equals(hostPeerId, peerId) || hostDisconnected) {
            return false;
        }
        hostDisconnected = true;
        // 끊긴 주최자의 송출은 더 이상 유효하지 않으므로 상태를 초기화한다.
        // 재접속한 주최자가 다시 송출을 시작하면 MEDIA_STATE로 공유된다.
        mediaState = new MediaState(false, false);
        return true;
    }

    public synchronized boolean isHostDisconnected() {
        return hostDisconnected;
    }

    /*
     * 유예 중이거나 기존 세션이 살아 있는 주최자를 새 peer로 교체한다.
     * 교체된 이전 hostPeerId를 반환하고, 교체할 수 없으면 null을 반환한다.
     * 호출 전에 주최자 본인임이 검증돼 있어야 한다.
     */
    public synchronized String replaceHost(String newPeerId) {
        if (hostPeerId == null
            || Objects.equals(hostPeerId, newPeerId)
            || viewerPeerIds.contains(newPeerId)) {
            return null;
        }
        String previousHostPeerId = hostPeerId;
        hostPeerId = newPeerId;
        hostDisconnected = false;
        mediaState = new MediaState(false, false);
        return previousHostPeerId;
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
