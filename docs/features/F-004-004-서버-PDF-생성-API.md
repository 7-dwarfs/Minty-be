# 서버 PDF 생성 API (F-004-004)

이 문서는 기능을 그대로 구현하고 검증하기 위한 명세다. 설계 이유와 흐름 설명은 [기술 노트](F-004-004-서버-PDF-생성-API-기술-노트.md)에 있다.

| 항목 | 내용 |
|---|---|
| 기능 ID | F-004-004 |
| 백엔드 이슈 | [Minty-be #51](https://github.com/7-dwarfs/Minty-be/issues/51) |
| 짝 화면 | [Minty-fe #19](https://github.com/7-dwarfs/Minty-fe/issues/19) 회의 기록 열람 화면, [Minty-fe #13](https://github.com/7-dwarfs/Minty-fe/issues/13) PDF 내려받기 |
| 하는 일 | 참여자가 배포된 회의록 한 장을 회의 정보와 함께 PDF 파일로 내려받는다. |

## 1. 범위

범위:

- `GET /api/meetings/{meetingId}/minutes/export?format=pdf` 한 개 (`MeetingMinutesPdfController`)
- 회의록 문서 JSON → 출력 블록 변환 (`MinutesPdfBlockConverter`)
- 출력 블록 → XHTML(Thymeleaf) → PDF(openhtmltopdf) 렌더링과 파일 이름 (`MeetingMinutesPdfService`)
- 외부 자원 차단 정책 (`PdfResourcePolicy`)
- 오류 코드 `MINUTES_NOT_PUBLISHED`

main에 이미 있는 것을 쓴다:

- 템플릿 `minty/src/main/resources/templates/pdf/meeting-minutes.html`
- 글꼴 `minty/src/main/resources/fonts/NanumGothic-Regular.ttf`와 고지 `fonts/OFL.txt`
- 의존성 `spring-boot-starter-thymeleaf`, `io.github.openhtmltopdf:openhtmltopdf-pdfbox:1.2.4`

범위 밖:

- PDF 저장, DB 쓰기. 요청마다 새로 만든다.
- 회의 전문, 하이라이트 색, 의견 표시·의견 목록, 수정 기록, 배포 정보 출력
- 회의 목록 행의 PDF 버튼, 브라우저 인쇄(FE #13의 다른 경로)
- 회의록 편집·의견·배포 API와 회의록 생성 인계. 그 계약은 [회의록 수정 API](F-004-005-회의록-수정-API.md)(#50)를 따른다. 이 기능은 배포가 채운 `publishedAt`만 읽는다.

## 2. API

### 2.1. 요청

`GET /api/meetings/{meetingId}/minutes/export?format=pdf`

| 입력 | 타입 | 필수 | 규칙 |
|---|---|---|---|
| 경로 `meetingId` | Long | 예 | 숫자로 바꿀 수 없으면 400 `INVALID_INPUT` |
| 쿼리 `format` | String | 예 | 소문자 `pdf`와 정확히 같아야 한다. 없음·빈 값·`PDF`·다른 값은 400 `INVALID_INPUT` |
| 헤더 `Authorization` | `Bearer {액세스 토큰}` | 예 | 공통 보안 체인의 `JwtAuthenticationFilter`가 검증한다. 컨트롤러는 토큰의 회원 ID를 `@AuthenticationPrincipal Long loginMemberId`로 받는다 |
| 헤더 `Accept` | - | 아니오 | 생략하거나 `*/*`로 보낸다. 실패 응답이 JSON이기 때문이다 |

- 요청 본문은 없다.
- `X-Member-Id` 헤더는 읽지 않는다. 이 헤더만 보내면 401이고, 올바른 토큰과 함께 보내도 토큰의 회원 ID만 쓴다.

```http
GET /api/meetings/10/minutes/export?format=pdf
Authorization: Bearer {액세스 토큰}
```

### 2.2. 성공 응답 (HTTP 200)

본문은 PDF 바이트다. 공통 JSON 봉투로 감싸지 않는다.

| 헤더 | 값 |
|---|---|
| `Content-Type` | `application/pdf` |
| `Content-Disposition` | `attachment`와 `filename*=UTF-8''{퍼센트 인코딩한 파일 이름}`. Spring `ContentDisposition`이 만들며 다른 `filename` 매개변수가 함께 붙을 수 있다 |
| `Cache-Control` | `no-store` |

예: 파일 이름이 `주간 회의_2026-12-15.pdf`이면 `Content-Disposition`에 `filename*=UTF-8''%EC%A3%BC%EA%B0%84%20%ED%9A%8C%EC%9D%98_2026-12-15.pdf`가 들어간다.

### 2.3. 실패 응답

실패는 `{status, data, message}` 순서의 공통 JSON이다. `message`는 항상 `요청 처리에 실패했습니다.`이므로 오류 구분은 `data.code`로 한다.

```json
{
  "status": 409,
  "data": { "code": "MINUTES_NOT_PUBLISHED", "detail": null },
  "message": "요청 처리에 실패했습니다."
}
```

| HTTP | `data.code` | `detail` | 조건 | 응답하는 곳 |
|---|---|---|---|---|
| 400 | `INVALID_INPUT` | null | `format`이 `pdf`가 아님, `meetingId` 타입 불일치 | `MinutesExceptionHandler` |
| 401 | `UNAUTHORIZED` | `""` | 토큰 없음, `Bearer ` 형식 아님, `X-Member-Id`만 보냄 | 공통 보안 체인(인증 진입점) |
| 401 | `INVALID_TOKEN` | `""` | 서명·형식·회원 ID·발급과 만료 시각 클레임이 잘못된 토큰 | `JwtAuthenticationFilter` |
| 401 | `TOKEN_EXPIRED` | `""` | 만료된 토큰 | `JwtAuthenticationFilter` |
| 403 | `MEETING_ACCESS_DENIED` | null | 참여자가 아님, 초대를 수락하지 않은 참석자, 탈퇴 회원 | `MinutesExceptionHandler` |
| 404 | `MEETING_NOT_FOUND` | null | 회의가 없음 | `MinutesExceptionHandler` |
| 409 | `MINUTES_NOT_READY` | null | 회의록 행이 없음, `COMPLETED`가 아님(`PENDING`·`PROCESSING`·`FAILED`) | `MinutesExceptionHandler` |
| 409 | `MINUTES_NOT_PUBLISHED` | null | `COMPLETED`이지만 `publishedAt`이 null | `MinutesExceptionHandler` |
| 500 | `INTERNAL_ERROR` | null | 완료 회의록 본문이 비었거나 JSON이 아님(`MinutesContentException`), PDF로 바꿀 수 없는 노드·표시, 글꼴·렌더링 실패 | `MinutesExceptionHandler`(원인은 error 로그) |

401은 컨트롤러보다 먼저 보안 체인이 돌려주므로 `format` 검사와 서비스가 실행되지 않는다.

## 3. 확인 순서와 상태 조건

1. 인증. 실패하면 401.
2. `format` 검사(컨트롤러). 실패하면 400이고 조회하지 않는다.
3. `MeetingMinutesService.findMeetingMinutes` 호출. 회의 조회(404) → 참여자 권한(403) → 회의록·전사 조회. 이 단계는 읽기 전용 트랜잭션이다. `COMPLETED`인데 본문이 비었거나 JSON이 아니면 여기서 `MinutesContentException`으로 500이다.
4. 회의록 행이 없거나 `COMPLETED`가 아니면 409 `MINUTES_NOT_READY`. 회의록 행이 없어도 404가 아니라 409다.
5. `publishedAt`이 null이면 409 `MINUTES_NOT_PUBLISHED`.
6. 문서 변환과 렌더링. 트랜잭션 밖에서 한다. 실패하면 500.

- 열람할 수 있는 참여자면 누구나 받을 수 있다. 호스트 전용이 아니다.
- 회의 상태(`ENDED` 등)는 보지 않는다.
- 배포 뒤의 현재 문서를 출력한다. 배포 뒤에는 쓰기가 막히므로 배포 시점의 문서와 같다.

## 4. PDF 내용

### 4.1. 지면과 머리 정보

| 항목 | 규칙 |
|---|---|
| 용지 | A4, 여백 20mm, 글꼴 나눔고딕 10.5pt |
| 쪽 번호 | 각 쪽 오른쪽 아래 `현재 쪽 / 전체 쪽` |
| 제목 | 회의명. null이거나 공백이면 `회의록` |
| 일시 | `yyyy년 M월 d일 (요일) HH:mm`. 종료 시각이 있으면 ` ~ `를 붙인다. 같은 날 종료면 `HH:mm`만, 다른 날이면 날짜까지 쓴다. 시작 시각이 null이면 `-`, 종료 시각이 null이면 시작만 |
| 장소 | `roomName`이 null이 아니면 그 값, null이면 `location`. 고른 값이 null이거나 공백이면 `-` |
| 호스트 | 조회 응답 `meeting.host.name`. 호스트가 없으면 `-` |
| 참석자 | 조회 응답 `meeting.participants`의 이름을 `, `로 이은 값(호스트와 초대 수락자, 실제 입장 여부와 무관). 비었으면 `-` |
| 본문 제목 | `회의록` |
| 수정 정보 | `lastEditor`가 있으면 본문 아래에 `수정됨 ({이름}) yyyy년 M월 d일 HH:mm`. `updatedAt`이 null이면 시각을 뺀다. `lastEditor`가 없으면 줄 자체가 없다 |
| 푸터 | `Minty 회의록 · 만든 시각 yyyy년 M월 d일 HH:mm`. 시각은 `Asia/Seoul` 기준 현재 시각 |

저장된 `LocalDateTime`(회의 일시, 수정 시각)은 한국 시간으로 보고 그대로 표시한다. 시간대를 바꾸지 않는다.

### 4.2. 본문 변환

본문은 회의록 문서 JSON(`minutes.content`)이다. 문서 순서를 그대로 따르고 내용을 다시 뽑거나 요약하지 않는다.

| 문서 노드·표시 | PDF 출력 |
|---|---|
| `paragraph` | 문단. 글이 없으면 빈 줄 |
| `heading` | 제목. `attrs.level` 1~3만 허용(16pt, 14pt, 12pt) |
| `bulletList` / `listItem` | 글머리 목록 |
| `orderedList` / `listItem` | 번호 목록. `attrs.start`가 없거나 null이면 1, 1 이상 정수만 허용 |
| `taskList` / `taskItem` | `■`(체크됨) 또는 `□`(안 됨) 뒤에 글. `attrs.checked`는 boolean이어야 한다 |
| `blockquote` | 왼쪽 선이 있는 인용 |
| `horizontalRule` | 가로선 |
| `table` / `tableRow` / `tableHeader`·`tableCell` | 테두리 표. `tableHeader`는 굵은 머리 칸. `colspan`·`rowspan`은 없거나 null이면 1, 1~100 정수만 허용. `colwidth`는 쓰지 않고 칸 너비를 똑같이 나눈다 |
| `text` | 글 |
| `hardBreak` | 줄바꿈 |
| `bold`, `italic`, `underline`, `strike` | 굵게, 기울임, 밑줄, 취소선 |
| `highlight`, `comment` | 표시는 버리고 글만 남긴다. `attrs` 값은 보지 않는다 |
| 그 밖의 노드·표시 | 변환을 멈추고 500 `INTERNAL_ERROR` |

- 목록 항목, 인용, 표 칸 안의 블록도 같은 규칙으로 바꾼다.
- 글은 공백·줄바꿈을 그대로 보존한다(`white-space: pre-wrap`).
- 긴 문단과 표는 여러 쪽으로 이어질 수 있다. 한 항목이 한 쪽에 머문다고 보장하지 않는다.

## 5. 파일 이름

1. 형식은 `{제목}_{yyyy-MM-dd}.pdf`다. 날짜는 회의 시작일이다. 시작 시각이 null이면 `_{날짜}`를 뺀 `{제목}.pdf`다.
2. 제목은 회의명이다. null이거나 공백이면 `회의록`이다.
3. `\ / : * ? " < > |`, 제어 문자(`\p{Cc}`), 형식 문자(`\p{Cf}`), 줄·문단 구분 문자(U+2028, U+2029)를 `_`로 바꾸고 앞뒤 공백을 지운다. 남은 값이 비면 `회의록`이다.
4. 날짜와 `.pdf`까지 포함해 100 유니코드 코드 포인트 이하로 맞춘다. 넘으면 제목 부분만 코드 포인트 단위로 자른다. 서로게이트 쌍 가운데를 자르지 않는다.

예: 제목 `주간/회의`, 시작일 2026-12-15 → `주간_회의_2026-12-15.pdf`

## 6. 보안 규칙

- 변환기는 4.2절 표의 노드·표시만 받는다. 모르는 것은 건너뛰지 않고 `IllegalStateException`으로 멈춘다. 예외 메시지에는 영문 40자 이하의 종류 이름 또는 `unknown`만 넣고 문서 글은 넣지 않는다.
- `xmlSafe`가 XML 1.0에서 쓸 수 없는 문자와 짝 없는 서로게이트를 지운다. 본문 글, 제목, 장소, 호스트, 참석자, 수정 정보에 적용한다.
- 템플릿은 사용자 문자열을 `th:text`로만 넣는다. `th:utext`는 쓰지 않는다. 태그와 서식 클래스(`b`, `i`, `u`, `s`)는 코드가 고른다.
- `PdfResourcePolicy.RESOLVER`는 모든 주소에 null을 돌려준다. `http`, `https`, `file`, 상대 주소 모두 읽지 않는다. 기본 URI도 주지 않는다(`withHtmlContent(html, null)`).
- 글꼴은 URI가 아니라 클래스패스 스트림(`/fonts/NanumGothic-Regular.ttf`)으로 넣는다. 파일이 없으면 500이다.
- 성공 응답은 `Cache-Control: no-store`다.
- 성공 로그에는 `meetingId`와 PDF 바이트 수만 남긴다. 제목·본문·이름은 넣지 않는다.

## 7. 관련 파일

경로의 앞부분 `minty/src/main/java/sevendwarfs/minty/minty/minutes/`는 생략한다.

| 계층 | 파일 | 역할 |
|---|---|---|
| Controller | `controller/MeetingMinutesPdfController.java` | `format` 검사, PDF 바이트와 응답 헤더. Swagger 태그는 조회 API와 같은 `회의록` |
| Service | `service/MeetingMinutesPdfService.java` | 조회 호출, 상태 검사, 렌더링, 파일 이름. 결과 record `PdfFile` |
| Service | `service/MeetingMinutesService.java`, `service/MinutesAccessService.java` | 조회 응답 조립과 열람 권한(조회 API와 같은 코드) |
| Service | `service/MinutesPdfBlock.java` | 출력 블록·글 조각·목록 항목·표 행과 칸 record. 템플릿에만 넘기고 API 응답에는 쓰지 않는다 |
| Service | `service/MinutesPdfBlockConverter.java` | 문서 JSON → 출력 블록, `xmlSafe` |
| Service | `service/PdfResourcePolicy.java` | 외부 주소 거절 |
| 예외 | `exception/MinutesErrorCode.java` | `MINUTES_NOT_PUBLISHED`(409) 포함 |
| 예외 | `exception/MinutesExceptionHandler.java` | `minutes` 패키지 컨트롤러의 실패 JSON |
| 리소스 | `minty/src/main/resources/templates/pdf/meeting-minutes.html` | XHTML 템플릿, `@page` 설정, 블록 fragment |
| 리소스 | `minty/src/main/resources/fonts/NanumGothic-Regular.ttf`, `fonts/OFL.txt` | 한글 글꼴과 라이선스 고지 |

## 8. 테스트와 완료 기준

테스트 위치는 `minty/src/test/java/sevendwarfs/minty/minty/minutes/`다.

| 테스트 | 확인하는 시나리오 |
|---|---|
| `controller/MeetingMinutesPdfControllerTest` | 200 `application/pdf`·한글 `filename*`·`no-store`, 403·404·409 JSON, `format` 없음·`docx`·`PDF`·빈 값 400과 조회 안 함, 토큰 없음·`X-Member-Id`만 401 `UNAUTHORIZED`, 형식 오류·다른 키 서명 401 `INVALID_TOKEN`, 만료 401 `TOKEN_EXPIRED`, 토큰과 다른 `X-Member-Id`가 와도 토큰 회원 ID 사용. 실제 보안 필터와 `JwtTokenProvider` 토큰을 쓰고 서비스만 mock |
| `service/MeetingMinutesPdfServiceTest` | 실제 PDF 생성과 한글 글 추출, 변환기 문서(제목·줄바꿈·목록·표) 보존, XML 금지 문자 제거, HTML이 글자로 나옴, 하이라이트·의견 표시 제거와 글 보존, 미완료·미배포 거절, 긴 표의 글 순서·여백·쪽마다 테두리, 파일 이름, `http`·`https`·`file` 자원을 열지 않음 |
| `service/MinutesPdfBlockConverterTest` | 노드별 블록, 서식 클래스, 번호 목록 시작 번호, 할 일 체크, 줄바꿈, 표 머리 칸·병합, 모르는 노드·표시·잘못된 병합 값 예외 |
| `service/PdfResourcePolicyTest` | 모든 주소를 풀지 않음 |

`MeetingMinutesPdfServiceTest`와 `MinutesPdfBlockConverterTest`는 `support/MinutesSamples.DOCUMENT_JSON`(문서 검사 테스트와 같은 예시 문서)을 쓰고, `MeetingMinutesPdfServiceTest`는 `support/MeetingMinutesFixtures`의 시각·문서도 쓴다.

`MeetingMinutesPdfServiceTest`의 샘플 PDF 작성 테스트 2개는 환경 변수 `MINTY_PDF_SAMPLE_DIR`가 있을 때만 실행되고, 그 폴더에 사람이 볼 PDF를 쓴다. 없으면 건너뛴다.

완료 기준:

- [ ] `format=pdf`가 아니면 400 `INVALID_INPUT`이고 서비스가 호출되지 않는다.
- [ ] 토큰 없음·잘못됨·만료가 각각 401 `UNAUTHORIZED`·`INVALID_TOKEN`·`TOKEN_EXPIRED`다.
- [ ] 비참여자는 403, 없는 회의는 404다.
- [ ] 회의록이 없거나 미완료면 409 `MINUTES_NOT_READY`, 완료·미배포면 409 `MINUTES_NOT_PUBLISHED`다.
- [ ] 배포된 회의록이면 200 `application/pdf`, `attachment`, `filename*=UTF-8''…`, `no-store`다.
- [ ] PDF에서 한글 제목·본문 글을 뽑을 수 있다.
- [ ] 하이라이트·의견 표시가 붙은 글이 PDF에 남는다.
- [ ] 글 속 HTML이 태그로 해석되지 않는다.
- [ ] 외부 주소를 하나도 열지 않는다.
- [ ] 모르는 노드·표시는 500이고 오류 메시지에 문서 글이 없다.
- [ ] 파일 이름이 5절 규칙을 따른다.

## 9. 열린 문제

| 항목 | 현재 코드 동작 | 미정인 점 |
|---|---|---|
| #72 생성 문서와 허용 노드 | 편집 저장과 생성 인계(`MinutesGenerationService`)는 `MinutesContentValidator`로 4.2절과 같은 노드·표시만 받는다. #72 `MinutesService.generate`는 `MinutesTiptapConverter` 결과를 문서 검사 없이 저장한다. 지금 변환기 출력(제목, 문단, 줄바꿈, 글머리 목록, 표)은 4.2절 안에 들고 PDF로 바뀐다(`createPdf_generatedDocument`). 4.2절 밖의 노드·표시가 저장되면 PDF는 500이다 | #72 변환기를 바꿀 때 출력이 허용 노드 안에 드는지 생성 담당과 맞춘다 |
| 표 칸 너비 | `colwidth`를 읽지 않고 칸 너비를 똑같이 나눈다 | 편집 화면의 칸 너비를 PDF에도 반영할지 |
| 반복 요청 비용 | 요청마다 PDF를 새로 만든다. 동시 실행 수나 요청 빈도 제한이 없다 | 지금 제한을 둘지, 공통 요청 빈도 제한에 넣을지 |
| 라이브러리 로그 | openhtmltopdf의 로그 수준은 따로 설정하지 않는다. 라이브러리 경고 로그에 문서 글이 섞이는지는 이 저장소 코드만으로 알 수 없다 | 배포 전 라이브러리 로그를 끌지 |
| 다른 출처의 파일 이름 | main `SecurityConfig`의 CORS 설정에 노출 헤더가 없다. FE가 다른 출처면 `Content-Disposition`을 읽지 못한다 | 환경 담당이 `Content-Disposition`을 노출할지 |
| 배포 정보 출력 | 배포 시각·배포자는 PDF에 나오지 않는다 | 출력할지 |
| 시간대 | 푸터 시각만 `Asia/Seoul`로 구한다. 저장된 일시는 그대로 표시한다 | 서버·DB 시간대 |
| 재요약 권한 | #72 `POST /retry`는 로그인만 확인하고 참여자 확인이 없다 | #72 담당과 권한 확인 |
| 회의 목록 버튼 | 목록 행에서 PDF를 받는 경로는 없다. `MinutesOverviewService.findByMeetingIds`가 회의별 배포 여부(`minutesPublished`)를 주지만 overview 목록 응답은 아직 쓰지 않는다 | 목록에도 버튼을 둘지, 목록 응답에 배포 여부를 넣을지 |
