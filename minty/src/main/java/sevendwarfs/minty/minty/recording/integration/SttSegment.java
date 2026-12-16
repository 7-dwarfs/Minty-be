package sevendwarfs.minty.minty.recording.integration;

/**
 * 변환 결과의 구간 하나입니다. start·end는 녹음 시작부터 지난 초입니다.
 * 필드 이름이 워커 응답과 transcripts.content JSON의 키가 되므로 stt-worker/API.md와 같게 둡니다.
 */
public record SttSegment(double start, double end, String text) {
}
