package sevendwarfs.minty.minty.recording.integration;

import java.nio.file.Path;

/**
 * 녹음 파일을 텍스트로 바꾸는(STT) 외부 서비스입니다. stt.client 설정으로 구현을 고릅니다.
 * - whisper: STT 워커(stt-worker/)를 부릅니다. 계약은 stt-worker/API.md입니다.
 * - fake: 워커 없이 가짜 결과를 돌려줍니다(기본값). 로컬 개발과 테스트용입니다.
 * 워커가 꺼져 있거나 응답이 이상하면 SttWorkerUnavailableException을 던집니다. 실패 횟수를 셀지는 서비스가 정합니다.
 */
public interface SttClient {

    // 변환 작업을 맡기고 작업 번호를 돌려준다. 변환이 끝나기를 기다리지 않는다.
    String submit(Path file);

    // 작업의 상태와, 끝났으면 결과를 돌려준다. 워커가 모르는 작업이면 NOT_FOUND 결과다(예외가 아님).
    SttJobResult fetch(String sttJobId);
}
