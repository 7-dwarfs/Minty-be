package sevendwarfs.minty.minty.broadcast.type;

public enum SignalMsgTypeForBroadcast {
    /* 클라이언트가 서버에 보내는 메시지 */
    JOIN,  // 클라이언트가 서버에 참가하겟다
    LEAVE, // 클라이언트가 회의를 나갔다
    OFFER, // 클라이언트가 offer(연결을 먼저 시작하는 쪽이 만든 SDP(내가 보낼 영상/음성 종류, 코덱 등 미디어 정보))를 보낸다
    ANSWER,// OFFER에 대한 응답
    ICE,   // ICE candidate, 즉 "나한테 연결할 수 있는 네트워크 주소 후보"(공인 IP, 내부 IP, TURN 릴레이 주소 등)

    /* 서버가 클라이언트에게 보내는 메시지 */
    JOINED,      // JOIN 요청에 대한 서버의 응답(내가 쓸 id와 방에 이미 있는 참가자 목록, 또는 현재 송출 중인지 여부)
    PEER_JOINED, // 다른 클라이언트가 서버에 참가했다
    PEER_LEFT,   // 다른 클라이언트가 서버에서 나갔다
    PARTICIPANTS, // 현재 접속한 참여자 수와 이름 목록
    BROADCAST_ENDED, // 회의가 종료되었다(송출자 퇴장)
    ERROR, // 요청이 거절됐다(사유는 payload의 code 참고)

    /* 양방향 메세지 */
    MEDIA_STATE
}
