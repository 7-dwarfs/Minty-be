package sevendwarfs.minty.minty.broadcast.type;

/**
 * 방송방 입장 요청이 거절된 이유입니다.
 */
public enum BroadcastJoinError {
    INVALID_ROLE("입장 역할이 필요합니다."),
    ALREADY_JOINED("이미 방송방에 참여 중입니다."),
    ROOM_ALREADY_EXISTS("이미 송출 중인 방송방이 있습니다."),
    ROOM_NOT_FOUND("송출 중인 방송방이 없습니다."),
    ROOM_FULL("시청자 정원이 가득 찼습니다.");

    private final String message;

    BroadcastJoinError(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
