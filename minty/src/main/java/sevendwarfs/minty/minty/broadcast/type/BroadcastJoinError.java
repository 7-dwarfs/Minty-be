package sevendwarfs.minty.minty.broadcast.type;

/**
 * 방송방 입장 요청이 거절된 이유입니다.
 */
public enum BroadcastJoinError {
    INVALID_ROLE("입장 역할이 필요합니다."),
    ALREADY_JOINED("이미 방송방에 참여 중입니다."),
    ROOM_ALREADY_EXISTS("이미 송출 중인 방송방이 있습니다."),
    ROOM_NOT_FOUND("송출 중인 방송방이 없습니다."),
    ROOM_FULL("시청자 정원이 가득 찼습니다."),
    /*media-state 관련*/
    BROADCAST_INVALID_INPUT("회의 ID와 마이크·화면 상태가 필요합니다."),
    BROADCAST_ACCESS_DENIED("송출 상태는 주최자만 변경할 수 있습니다."),
    BROADCAST_INVALID_JOIN("회의 ID가 올바르지 않습니다."),
    /*로그인 관련*/
    BROADCAST_TOKEN_REQUIRED("로그인 토큰이 필요합니다."),
    BROADCAST_TOKEN_EXPIRED("로그인 토큰이 만료되었습니다."),
    BROADCAST_INVALID_TOKEN("인증 정보가 올바르지 않습니다."),

    /*회의관련*/
    BROADCAST_MEETING_NOT_FOUND("회의를 찾을 수 없습니다."),
    BROADCAST_MEETING_UNAVAILABLE("종료되거나 취소된 회의에는 입장할 수 없습니다."),
    BROADCAST_JOIN_ACCESS_DENIED("회의 입장 권한이 없습니다.");

    private final String message;

    BroadcastJoinError(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
