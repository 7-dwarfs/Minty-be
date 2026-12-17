# [기술 노트] 서버 PDF 생성 API (F-004-004)

이 기능을 리뷰하거나 이어 받을 팀원을 위한 설명이다. 요청·응답 헤더, 오류표, 출력 규칙 같은 정확한 계약은 [기능 스펙](F-004-004-서버-PDF-생성-API.md)에 있고 여기서는 구조와 이유를 설명한다.

## 1. 이 기능이 하는 일

`GET /api/meetings/{meetingId}/minutes/export?format=pdf` 한 번으로 배포된 회의록을 PDF 파일로 내려준다. 한 장에 회의 정보(제목, 일시, 장소, 호스트, 참석자), 회의록 본문, 마지막 수정 정보, 만든 시각이 들어간다.

하지 않는 일:

- PDF를 저장하지 않는다. 요청마다 DB의 현재 문서로 새로 만든다. DB에 쓰지 않는다.
- 회의 전문(STT 결과), 하이라이트 색, 의견, 수정 기록, 배포 정보는 넣지 않는다.
- 브라우저 인쇄(FE #13의 다른 경로)와 회의 목록의 PDF 버튼은 다루지 않는다.

## 2. 요청부터 응답까지

```mermaid
sequenceDiagram
    participant FE
    participant F as JwtAuthenticationFilter
    participant C as MeetingMinutesPdfController
    participant P as MeetingMinutesPdfService
    participant S as MeetingMinutesService
    participant B as MinutesPdfBlockConverter
    participant T as Thymeleaf
    participant R as openhtmltopdf
    FE->>F: GET …/minutes/export?format=pdf (Bearer 토큰)
    F->>C: 토큰의 회원 ID를 인증 주체로 등록
    C->>C: format == "pdf" 확인
    C->>P: createPdf(meetingId, loginMemberId)
    P->>S: findMeetingMinutes (권한 확인, 읽기 전용 조회)
    S-->>P: MeetingMinutesResponseDTO
    P->>P: COMPLETED·배포 확인
    P->>B: 문서 JSON → 출력 블록
    P->>T: 템플릿에 회의 정보·블록 넣기 → XHTML
    P->>R: XHTML → PDF 바이트 (외부 자원 차단, 나눔고딕)
    P-->>C: PdfFile(파일 이름, 바이트)
    C-->>FE: 200 application/pdf, Content-Disposition, no-store
```

1. **인증**: main의 `SecurityConfig`는 공개 경로를 뺀 모든 요청을 인증 필수로 둔다. `JwtAuthenticationFilter`가 토큰을 검증하고 회원 ID(`Long`)를 인증 주체로 넣는다. 컨트롤러는 `@AuthenticationPrincipal Long loginMemberId`로 받는다.
2. **형식 확인**: 컨트롤러가 `format`이 소문자 `pdf`인지 본다. 아니면 조회 없이 400이다.
3. **권한과 조회**: `MeetingMinutesService.findMeetingMinutes`가 회의 기록 조회 API와 같은 코드로 권한을 확인하고 응답 DTO를 만든다.
4. **상태 확인**: 회의록이 `COMPLETED`이고 배포됐는지 본다. 아니면 409다.
5. **변환**: `MinutesPdfBlockConverter`가 Tiptap 문서 JSON을 출력 블록(`MinutesPdfBlock`)으로 바꾼다.
6. **템플릿**: Thymeleaf가 `templates/pdf/meeting-minutes.html`에 값을 넣어 XHTML을 만든다.
7. **렌더링**: openhtmltopdf가 XHTML과 CSS로 PDF 바이트를 만든다.
8. **응답**: 컨트롤러가 `ResponseEntity<byte[]>`에 PDF와 헤더를 담아 돌려준다.

## 3. 어디부터 읽을까

경로의 앞부분 `minty/src/main/java/sevendwarfs/minty/minty/minutes/`는 생략한다. 전체 목록은 [스펙 7절](F-004-004-서버-PDF-생성-API.md#7-관련-파일)에 있다.

| 순서 | 파일 | 볼 것 |
|---|---|---|
| 1 | `controller/MeetingMinutesPdfController.java` | `format` 검사, `ContentDisposition`, `CacheControl.noStore()` |
| 2 | `service/MeetingMinutesPdfService.java` | `createPdf`의 순서, `configuredBuilder`, `fileName` |
| 3 | `service/MinutesPdfBlockConverter.java` | 노드별 `switch`, 모르는 노드에서 멈추기, `xmlSafe` |
| 4 | `service/MinutesPdfBlock.java` | 템플릿에 넘기는 record들 |
| 5 | `minty/src/main/resources/templates/pdf/meeting-minutes.html` | `@page`, `blocks`·`runs` fragment |
| 6 | `service/PdfResourcePolicy.java` | 모든 주소를 거절하는 resolver |

PDF 전용 클래스도 `minutes`의 다른 서비스 보조 클래스(`MinutesTiptapConverter`, `MinutesContentValidator`)처럼 `service` 패키지에 둔다. `MinutesPdfBlock`은 데이터만 담지만 API 요청·응답이 아니라 템플릿에 넘기는 내부 값이라 `dto`에 두지 않는다.

## 4. 핵심 설계와 이유

### 4-1. 조회 코드를 그대로 다시 쓴다

PDF는 회의 기록 화면과 같은 데이터를 보여 준다. 그래서 권한 검사와 조회를 새로 만들지 않고 `MeetingMinutesService.findMeetingMinutes`를 부른다. 이렇게 하면 "누가 볼 수 있는가", "이름을 어떻게 보여 주는가", "완료 본문이 깨졌을 때 어떻게 하는가"가 화면과 PDF에서 어긋나지 않는다.

트랜잭션도 나뉜다. `MeetingMinutesService`는 `@Transactional(readOnly = true)`라 조회가 끝나면 트랜잭션도 끝난다. `MeetingMinutesPdfService`에는 `@Transactional`이 없다. 시간이 걸리는 렌더링을 DB 연결 없이 한다. 렌더링은 완성된 DTO만 쓰므로 지연 로딩도 일어나지 않는다.

### 4-2. 409가 두 가지인 이유

```java
if (minutes == null || minutes.getStatus() != MinutesStatus.COMPLETED || minutes.getContent() == null) {
    throw new MinutesException(MinutesErrorCode.MINUTES_NOT_READY);
}
if (minutes.getPublishedAt() == null) {
    throw new MinutesException(MinutesErrorCode.MINUTES_NOT_PUBLISHED);
}
```

화면이 사용자에게 다른 안내를 해야 해서 코드를 나눈다. `MINUTES_NOT_READY`는 "회의록이 아직 만들어지는 중", `MINUTES_NOT_PUBLISHED`는 "호스트가 아직 확정하지 않음"이다. 회의록 행이 없을 때도 404가 아니라 `MINUTES_NOT_READY`다. 회의는 있고 회의록만 아직 없는 상태라 "기다리면 된다"는 뜻이 맞기 때문이다.

배포된 것만 내보내는 이유는 PDF가 밖으로 돌려 보는 확정본이기 때문이다. 배포 뒤에는 쓰기가 막히므로, 현재 문서가 곧 배포한 문서다.

`COMPLETED`인데 본문이 비었거나 깨진 경우는 위 검사까지 오지 않는다. 조회 단계의 완료 본문 검사가 먼저 500을 낸다.

### 4-3. JSON을 바로 HTML로 바꾸지 않고 출력 블록을 거친다

Tiptap 문서 JSON은 HTML이 아니다. 노드(문단, 목록, 표)와 표시(굵게, 하이라이트, 의견)로 된 트리다. 이 트리를 문자열 이어 붙이기로 HTML로 만들면, 글 속의 `<script>` 같은 값이 태그가 될 위험이 있고 편집용 표시도 섞인다.

그래서 변환을 두 단계로 나눈다.

1. `MinutesPdfBlockConverter`가 JSON을 `MinutesPdfBlock` record 트리로 바꾼다. 여기서 허용한 노드만 받고, 하이라이트·의견 표시는 버리고, 서식은 boolean 네 개(굵게, 기울임, 밑줄, 취소선)로만 남긴다.
2. 템플릿이 블록의 `Kind`에 따라 고정 태그(`p`, `h1`~`h3`, `ul`, `ol`, `blockquote`, `hr`, `table`)를 고른다. 서식은 코드가 정한 클래스 `b`, `i`, `u`, `s`만 붙는다.

모르는 노드나 표시는 건너뛰지 않고 예외로 멈춘다. 조용히 빼면 PDF에서 내용이 사라져도 아무도 모르기 때문이다. 편집 저장과 생성 인계가 쓰는 문서 검사기 `MinutesContentValidator`가 같은 노드·표시 목록만 허용하므로, 그 경로로 저장된 문서는 여기서 멈추지 않는다. 검사 없이 저장하는 #72 경로는 [스펙 9절](F-004-004-서버-PDF-생성-API.md#9-열린-문제)에 있다.

```java
return switch (type) {
    case "paragraph" -> new MinutesPdfBlock(Kind.PARAGRAPH, 0, 0, runs(node.path("content")), null, null, null);
    ...
    default -> throw unsupported(type);
};
```

### 4-4. 템플릿은 fragment를 재귀로 부른다

목록 항목, 인용, 표 칸 안에는 다시 블록 목록이 들어간다. 템플릿의 `blocks(list)` fragment는 블록마다 `th:switch`로 태그를 고르고, 안쪽 블록 목록을 만나면 자기 자신(`~{this :: blocks(...)}`)을 다시 부른다. 글 조각은 `runs(list)` fragment가 그린다. 조각 사이에 공백이 생기지 않게 한 줄로 쓰여 있다.

사용자 값은 모두 `th:text`로 넣어 `<`, `&` 같은 문자를 이스케이프한다. HTML을 그대로 넣는 `th:utext`는 쓰지 않는다. 그래서 글에 HTML이 들어 있어도 PDF에는 글자로 나온다.

openhtmltopdf는 XML 파서로 읽으므로 템플릿은 모든 태그를 닫는 XHTML로 쓴다(`<br/>`, `<hr/>`).

### 4-5. XML 금지 문자 지우기와 이스케이프는 다른 일이다

이스케이프는 `<`를 `&lt;`로 바꿔 글자로 보이게 하는 일이다. 그런데 XML 1.0에는 이스케이프해도 쓸 수 없는 문자(NUL 같은 제어 문자, 짝 없는 서로게이트)가 있다. 이런 문자가 하나만 있어도 XHTML 파싱이 실패해 PDF 전체가 만들어지지 않는다. `MinutesPdfBlockConverter.xmlSafe`가 이 문자들만 지운다. 본문 글, 제목, 장소, 호스트, 참석자, 수정 정보에 모두 적용한다.

### 4-6. 렌더러가 외부 주소를 읽지 못하게 한다

HTML 렌더러는 `<img src>`나 CSS `url()`을 만나면 그 주소를 읽으러 간다. 문서에 주소가 섞이면 서버가 내부망이나 외부로 요청을 보내게 된다(SSRF). 그래서 두 가지를 한다.

- `builder.useUriResolver(PdfResourcePolicy.RESOLVER)`: 어떤 주소든 null로 풀어 읽지 않는다.
- `builder.withHtmlContent(html, null)`: 기본 URI를 주지 않아 상대 주소도 어디로도 풀리지 않는다.

글꼴은 주소가 아니라 `getResourceAsStream("/fonts/NanumGothic-Regular.ttf")` 스트림으로 넣는다. 그래서 주소를 모두 막아도 한글 글꼴은 들어간다. 테스트는 resolver를 뺀 같은 HTML이 실제로 외부 자원을 열려고 한다는 것도 확인해, 차단 검증이 의미 있음을 보인다.

### 4-7. openhtmltopdf와 CSS Paged Media

`PdfRendererBuilder`(openhtmltopdf, 내부에서 Apache PDFBox 사용)가 XHTML과 CSS를 PDF로 그린다. 종이 규칙은 템플릿의 CSS에 있다.

```css
@page {
    size: A4;
    margin: 20mm;
    @bottom-right { content: counter(page) " / " counter(pages); }
}
```

- `useFont(..., "NanumGothic")`로 등록한 이름을 CSS `font-family`에서 쓴다. 글꼴이 PDF에 들어가므로 받는 쪽에 글꼴이 없어도 한글이 보인다. 라이선스 고지 `fonts/OFL.txt`가 글꼴과 함께 있다.
- 표는 `table-layout: fixed`라 칸 너비를 똑같이 나눈다. 편집기의 `colwidth`는 쓰지 않는다.
- 긴 문단과 표는 다음 쪽으로 이어진다. 제목 뒤(`page-break-after: avoid`), 목록 항목과 인용(`page-break-inside: avoid`)은 가능하면 쪽을 나누지 않는다.

### 4-8. 응답 헤더

- 본문이 JSON이 아니라 바이트라서 `ResponseEntity<byte[]>`를 쓴다. 성공은 공통 봉투로 감싸지 않는다. 실패는 `MinutesExceptionHandler`가 공통 JSON으로 바꾼다.
- 한글 파일 이름은 `ContentDisposition.attachment().filename(fileName, UTF_8)`로 만든다. Spring이 `filename*=UTF-8''…`(RFC 5987 인코딩)을 붙인다. 헤더 문자열을 직접 이어 붙이지 않는다.
- 회의 내용은 개인 자료라 `Cache-Control: no-store`로 브라우저·중간 캐시에 남기지 않는다.
- 실패 응답이 JSON이므로 클라이언트는 `Accept`를 생략하거나 `*/*`로 보낸다.

### 4-9. 로그에 회의 내용을 남기지 않는다

- 성공 로그는 `meetingId`와 바이트 수만 남긴다.
- 변환기 예외 메시지는 영문 종류 이름(40자 이하) 또는 `unknown`만 넣는다. 변환기 예외와 그 밖의 예상하지 못한 예외는 `MinutesExceptionHandler`가 error 로그를 남기고 500 `INTERNAL_ERROR`로 바꾼다.

## 5. 다른 기능과 맞닿는 곳

| 상대 | 맞닿는 점 |
|---|---|
| 회의 기록 조회 | 같은 `MeetingMinutesService`·`MinutesAccessService`를 쓴다. 권한·이름·완료 본문 검사 규칙이 바뀌면 PDF도 바뀐다 |
| 회의록 편집·배포 | 호스트의 배포(`POST /api/meetings/{meetingId}/minutes/publish`, `MinutesContentService.publish`)가 `publishedAt`을 채워야 PDF가 열린다. 배포 뒤에는 편집·의견 쓰기가 409 `MINUTES_PUBLISHED`로 막힌다. 계약은 [회의록 수정 API](F-004-005-회의록-수정-API.md)에 있다 |
| #72 회의록 생성 | #72 `MinutesService.generate`는 문서 검사 없이 `MinutesTiptapConverter` 결과를 저장한다. 지금 변환기 출력은 허용 노드 안에 들지만, 변환기가 허용 밖의 노드를 만들면 PDF가 500이다 |
| 회의 목록 | `MinutesOverviewService`가 회의별 배포 여부(`minutesPublished`)를 주지만 overview 목록 응답은 아직 쓰지 않는다. 목록에서 PDF를 받는 경로는 없다 |
| 인증 | main의 `SecurityConfig`·`JwtAuthenticationFilter`가 만든 `Long` 인증 주체를 쓴다. 401 세 코드는 보안 체인이 낸다 |
| 리소스 | 템플릿, 나눔고딕, `OFL.txt`, Thymeleaf·openhtmltopdf 의존성은 main에 있다([PR #93](https://github.com/7-dwarfs/Minty-be/pull/93)) |
| FE #13 | Minty-fe의 PDF 내려받기 브랜치는 `src/api/meetingMinutesApi.js`에서 `responseType: 'blob'`으로 받는다. `Content-Type`이 `application/pdf`가 아니거나 빈 응답이면 파일로 저장하지 않고, `Content-Disposition`에서 파일 이름을 읽는다 |
| FE #19 | 회의 기록 화면에서 배포 전에 호출하면 409다. 조회 응답(`GET /api/meetings/{meetingId}/minutes`)의 `minutes.publishedAt`으로 내려받기 버튼 상태를 미리 정할 수 있다 |
| 환경·CORS | main CORS 설정에 노출 헤더가 없다. FE가 다른 출처면 `Content-Disposition`을 읽지 못한다 |

FE가 서버에 맞춰야 할 것:

- 오류도 Blob으로 올 수 있다. 상태 코드나 `Content-Type`을 먼저 보고, JSON이면 텍스트로 읽어 `data.code`를 꺼낸다. 오류 Blob을 `.pdf`로 저장하지 않는다.
- `MINUTES_NOT_READY`는 생성 대기, `MINUTES_NOT_PUBLISHED`는 배포 대기로 안내한다.

## 6. 로컬에서 확인하기

테스트(H2 `test` 프로필, DB 준비 필요 없음):

```bash
cd minty
sh gradlew test --tests 'sevendwarfs.minty.minty.minutes.*'
```

| 테스트 | 볼 것 |
|---|---|
| `controller/MeetingMinutesPdfControllerTest` | 실제 보안 체인을 거친 헤더·오류 응답 |
| `service/MeetingMinutesPdfServiceTest` | 실제 PDF에서 한글 글 추출, 긴 표, 외부 자원 차단, 파일 이름 |
| `service/MinutesPdfBlockConverterTest` | 노드·표시별 변환과 예외 |
| `service/PdfResourcePolicyTest` | 주소 차단 |

사람이 PDF를 눈으로 보고 싶으면 환경 변수 `MINTY_PDF_SAMPLE_DIR`에 빈 폴더를 지정하고 `MeetingMinutesPdfServiceTest`를 실행한다. 샘플 PDF 2개가 그 폴더에 생긴다. 변수가 없으면 이 두 테스트는 건너뛴다.

직접 호출할 때는 앱을 로컬 DB로 띄우고 로그인으로 받은 액세스 토큰을 넣는다. 배포된 회의록이 있는 회의 ID를 쓴다. Swagger UI(`/swagger-ui.html`)의 "회의록" 태그(조회 API와 같은 태그)에서도 호출할 수 있다.

```bash
curl -H "Authorization: Bearer <액세스 토큰>" -o minutes.pdf \
  "http://localhost:8080/api/meetings/10/minutes/export?format=pdf"
```

포트는 Spring Boot 기본값(8080) 기준이다. 로컬 설정에서 바꿨다면 그 값을 쓴다. 실패하면 `minutes.pdf` 안에 JSON 오류가 저장되므로 `-i`로 상태 코드를 같이 본다.

## 7. 팀과 정하지 않은 점

자세한 현재 동작은 [스펙 9절](F-004-004-서버-PDF-생성-API.md#9-열린-문제)에 있다.

- #72 변환기를 바꿀 때 생성 문서가 PDF 허용 노드 안에 드는지 생성 담당과 맞추기
- 표 칸 너비(`colwidth`) 반영 여부
- PDF 반복 요청의 동시 실행·빈도 제한
- openhtmltopdf 라이브러리 로그를 끌지
- CORS 노출 헤더에 `Content-Disposition` 넣기
- PDF에 배포 정보를 넣을지
- 서버·DB 시간대
- #72 `POST /retry`의 참여자 확인
- 회의 목록의 PDF 버튼

## 8. 용어

| 용어 | 뜻 |
|---|---|
| Tiptap 문서 JSON | 편집기 Tiptap이 쓰는 `{"type":"doc","content":[…]}` 모양의 문서 |
| 노드(node) | 문단·제목·목록·표·글자 같은 문서의 구성 단위 |
| 표시(mark) | 글에 붙는 굵게·하이라이트·의견 같은 꾸밈 |
| 출력 블록 | 문서 JSON을 PDF용으로 바꾼 서버 안의 `MinutesPdfBlock` record |
| XHTML | 모든 태그를 닫는 등 XML 규칙을 지킨 HTML |
| 이스케이프 | `<` 같은 문자를 태그가 아닌 글자로 보이게 바꾸는 처리 |
| fragment | Thymeleaf 템플릿에서 이름을 붙여 다시 부를 수 있는 조각 |
| 글꼴 임베딩 | PDF 안에 글꼴 데이터를 넣는 것 |
| URI resolver | 렌더러가 이미지·스타일 주소를 풀 때 부르는 지점 |
| SSRF | 서버가 입력에 따라 원치 않는 주소로 요청을 보내는 문제 |
| CSS Paged Media | 종이 크기·여백·쪽 번호 같은 인쇄 지면 규칙 |
| Blob | FE에서 파일처럼 다루는 바이트 데이터 |
| `no-store` | 응답을 어떤 캐시에도 저장하지 말라는 지시 |
| 코드 포인트 | 유니코드 문자 하나를 세는 단위. Java `char` 수와 다를 수 있다 |
| 배포 | 호스트가 회의록을 확정해 이후 쓰기를 막은 상태. 서버 배포와 다르다 |
