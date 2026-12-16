# STT 워커 변환 API

Spring(`minty/`)이 녹음 파일을 텍스트로 바꿀 때 부르는 API의 약속입니다. 워커를 고치는 사람과 Spring에서 워커를 부르는 사람 모두 이 문서를 기준으로 합니다.
설치와 실행은 [README.md](README.md)에 있습니다. 코드의 응답 모델(`response_model`)과 이 문서는 항상 같아야 합니다. 하나를 바꾸면 다른 하나도 같은 PR에서 바꿉니다.

## 한눈에 보기

| 메서드 | 주소 | 하는 일 | 성공 |
|---|---|---|---|
| `POST` | `/transcriptions` | 녹음 파일 하나를 받아 변환 작업을 접수합니다. 변환은 기다리지 않습니다 | `202` |
| `GET` | `/transcriptions/{jobId}` | 작업의 상태와, 끝났으면 결과를 돌려줍니다 | `200` |
| `GET` | `/health` | 워커가 켜져 있고 모델을 불러왔는지 확인합니다 | `200` |

공통 규칙

- JSON 필드 이름은 camelCase입니다(`jobId`). Spring DTO 필드 이름과 그대로 맞춥니다.
- 응답을 `ApiResponse{status, message, data}`로 감싸지 않습니다. 이 API는 FE가 아니라 Spring만 부르는 내부 API이고, 결과는 HTTP 상태와 `status` 필드로 구분합니다.
- 값이 없는 필드는 키를 빼지 않고 `null`로 보냅니다.
- 시간(`start`, `end`)은 녹음 시작부터 지난 초이며, 소수 둘째 자리까지입니다.

## POST /transcriptions

요청: `multipart/form-data`

| 필드 | 형식 | 설명 |
|---|---|---|
| `file` | 파일 | 녹음 파일 하나(WebM/Opus). 녹음(`recordings`) 하나에 요청 하나입니다 |

응답: `202 Accepted`, 헤더 `Location: /transcriptions/{jobId}`

```json
{ "jobId": "3f2b9c1e-8a47-4d2e-9b6a-1c5e7f0a2d34", "status": "queued" }
```

- 변환이 끝날 때까지 기다리지 않고 바로 응답합니다. Spring은 `jobId`를 `transcripts.stt_job_id`에 저장합니다.
- `file`이 없으면 `422`입니다(FastAPI 기본 검증 오류).

## GET /transcriptions/{jobId}

응답: `200 OK`. 모든 상태에서 필드 네 개가 같고, 상태에 따라 값이 채워지는 필드만 다릅니다.

| 필드 | 형식 | 설명 |
|---|---|---|
| `jobId` | 문자열 | 작업 번호 |
| `status` | 문자열 | `queued`, `processing`, `done`, `failed` 중 하나 |
| `segments` | 배열 또는 `null` | `done`일 때만 배열. 항목은 `{start, end, text}` |
| `error` | 문자열 또는 `null` | `failed`일 때만 실패 이유 |

```json
{ "jobId": "3f2b…", "status": "queued", "segments": null, "error": null }
{ "jobId": "3f2b…", "status": "processing", "segments": null, "error": null }
{ "jobId": "3f2b…", "status": "done", "segments": [{ "start": 0.0, "end": 3.52, "text": "오늘 회의를 시작하겠습니다." }], "error": null }
{ "jobId": "3f2b…", "status": "failed", "segments": null, "error": "오디오 파일을 열 수 없습니다" }
```

- `done`인데 `segments`가 `[]`이면 실패가 아니라 **말소리가 없었다**는 뜻입니다.
- `error`는 사람이 읽는 참고용이며 문구는 정해져 있지 않습니다(디코더 원문이 그대로 올 수 있음). Spring은 `error` 내용이 아니라 `status`로만 판단합니다.
- 워커가 모르는 `jobId`이면 `404`입니다. 본문은 FastAPI 기본 형식(`{"detail": "…"}`)입니다.

## 상태의 뜻

| 상태 | 뜻 |
|---|---|
| `queued` | 접수했고, 앞 작업이 끝나기를 기다립니다. GPU가 한 대라 한 번에 하나씩 변환합니다 |
| `processing` | 지금 변환하고 있습니다 |
| `done` | 끝났습니다. `segments`에 결과가 있습니다 |
| `failed` | 변환하다 실패했습니다(파일 손상, 오디오가 아님, GPU 오류 등). Spring이 정해진 횟수만큼 다시 보냅니다 |
| `404` | 워커가 이 작업을 모릅니다. 작업 상태를 메모리에만 두므로 워커가 다시 켜지면 그 전 작업은 사라집니다. **실패가 아니므로 파일을 다시 보내면 됩니다**(횟수는 아래 대응표) |

## Spring 상태와의 대응

`transcripts.status`는 Spring이 관리합니다. 워커 응답에 따라 이렇게 바꿉니다.

| 워커 응답 | `transcripts.status` | Spring이 할 일 |
|---|---|---|
| `POST` 성공(`202`) | `PENDING` → `PROCESSING` | `stt_job_id` 저장 |
| `queued`, `processing` | `PROCESSING` 그대로 | 나중에 다시 조회 |
| `done` | `DONE` | `segments`를 JSON 그대로 `content`에 저장 |
| `failed` | `retry_count`가 3 미만이면 `PENDING`, 3이면 `FAILED` | `PENDING`이면 `stt_job_id`를 비우고 `retry_count` +1 한 뒤 다시 보냄. `FAILED`이면 `failed_at` 기록 |
| `404` | `failed`와 같음 | 파일 잘못은 아니지만, 워커가 계속 다시 켜질 때 끝없이 보내지 않도록 `retry_count`를 똑같이 셈 |
| `POST` 실패(연결 거부, 타임아웃) | `PENDING` 그대로 | 워커가 꺼져 있는 것이라 `retry_count`를 세지 않고 다음 차례에 다시 보냄 |

`PENDING`은 "아직 워커에 보내지 않음"이라서 워커의 `queued`와 뜻이 다릅니다. 다시 보내는 횟수(처음 1번 + 다시 시도 3번)와 규칙은 `docs/ERD.md`의 transcripts 설명을 따르며, 상한은 `Transcript` 엔티티의 상수로 둡니다.

상한을 넘어 `FAILED`가 된 전사는 호스트가 화면에서 직접 다시 변환할 수 있습니다. 이때 쓰는 `POST /api/meetings/{meetingId}/transcripts/retry`는 FE가 부르는 공개 API라서 이 문서가 아니라 노션 API 명세서와 `docs/CODE_CONVENTION.md` 5절(`ApiResponse`, 성공 `200`)을 따릅니다. 그 회의의 `FAILED` 전사만 `PENDING`으로 되돌리고 `failed_at`, `retry_count`, `stt_job_id`를 비우며, `FAILED` 전사가 없으면 `409`입니다.
