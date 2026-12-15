package sevendwarfs.minty.minty.broadcast.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;

import static org.assertj.core.api.Assertions.assertThat;

class BroadcastRoomManagingServiceTest {

    private final BroadcastRoomManagingService roomManager =
        new BroadcastRoomManagingService();

    @Test
    @DisplayName("호스트가 입장하면 방송방이 생성된다")
    void createRoom_success() {
        // given
        long meetingId = 1L;

        // when
        var result = roomManager.createRoom(meetingId, "host");

        // then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.room().getHostPeerId()).isEqualTo("host");
    }

    @Test
    @DisplayName("송출 중인 방이 없으면 시청자 입장은 ROOM_NOT_FOUND로 거절된다")
    void joinViewer_roomNotFound() {
        // given
        long meetingId = 1L;

        // when
        var result = roomManager.joinViewer(meetingId, "viewer");

        // then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.error()).isEqualTo(BroadcastJoinError.ROOM_NOT_FOUND);
    }

    @Test
    @DisplayName("시청자가 정원을 채우면 다음 시청자는 ROOM_FULL로 거절된다")
    void joinViewer_roomFull() {
        // given
        long meetingId = 1L;
        roomManager.createRoom(meetingId, "host");
        for (int i = 0; i < BroadcastRoom.MAX_VIEWER_COUNT; i++) {
            roomManager.joinViewer(meetingId, "viewer-" + i);
        }

        // when
        var result = roomManager.joinViewer(meetingId, "viewer-overflow");

        // then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.error()).isEqualTo(BroadcastJoinError.ROOM_FULL);
    }
}
