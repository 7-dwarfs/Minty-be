package sevendwarfs.minty.minty.recording.type;

/**
 * 녹음 WebSocket 봉투의 type 값입니다.
 * START는 클라이언트가 보내고, STARTED와 ERROR는 서버가 보냅니다.
 */
public enum RecordingMessageType {
    START,
    STARTED,
    ERROR
}
