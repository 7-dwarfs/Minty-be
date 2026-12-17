# STT 워커 변환 API

Spring이 호출하는 내부 API입니다. 워커가 변환을 마칠 때까지 POST 응답을 유지합니다.

## POST /transcriptions

`multipart/form-data`의 `file` 필드로 WebM/Opus 녹음 하나를 전송합니다. 변환에 성공하면 `200 OK`와 함께 결과를 반환합니다.

```json
{ "segments": [{ "start": 0.0, "end": 3.52, "text": "오늘 회의를 시작하겠습니다." }] }
```

각 시간은 녹음 시작부터 지난 초이며 소수 둘째 자리까지입니다. 음성이 없으면 `segments`는 빈 배열입니다.
파일이 없으면 `422`, 변환에 실패하면 `500`입니다. 처리 중 연결이 종료되면 Spring에서 해당 전사를 실패로 기록합니다.

Spring은 요청 전 전사를 `PROCESSING`으로 기록하고, 성공 응답을 받으면 구간을 JSON으로 저장해 `DONE`으로 바꿉니다.
실패하면 `FAILED`로 기록하며 호스트는 기존 전사 재시도 API로 다시 요청할 수 있습니다.
서버 재시작으로 중단된 `PROCESSING` 전사도 `FAILED`로 표시합니다.

Spring의 연결 제한 시간은 `stt.worker.timeout`(기본 5초), 변환 응답 제한 시간은
`stt.worker.transcription-timeout`(기본 1시간)입니다. 워커에 동시에 요청이 들어오면 모델 접근은 직렬화됩니다.

## GET /health

모델이 준비되면 `200 OK`와 `ok`, `model`, `device`, `compute`를 반환합니다.
