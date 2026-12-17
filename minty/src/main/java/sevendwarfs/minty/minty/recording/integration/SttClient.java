package sevendwarfs.minty.minty.recording.integration;

import java.nio.file.Path;

/**
 * 녹음 파일을 텍스트로 바꾸는(STT) 외부 서비스입니다.
 * 실제 구현은 STT 워커(stt-worker/)를 부릅니다. 계약은 stt-worker/API.md입니다.
 * 워커가 꺼져 있거나 응답이 이상하면 SttWorkerUnavailableException을 던집니다. 실패 횟수를 셀지는 서비스가 정합니다.
 */
public interface SttClient {

    // 변환이 완료될 때까지 기다린 뒤 결과를 반환한다.
    SttJobResult transcribe(Path file);
}
