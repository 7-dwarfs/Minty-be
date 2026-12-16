# Minty 백엔드 코드 컨벤션

> **초안입니다.** 팀장·팀원과 상의한 뒤 확정합니다. 정할 것이 남은 항목은 [11절](#11-논의가-필요한-항목)에 모았습니다.
> 기준 환경은 `README.md`와 `minty/build.gradle`입니다(Java 21, Spring Boot 4.2, Spring Data JPA, MySQL, Spring AI).
> 구조는 팀이 수업에서 함께 써 본 방식(도메인별 패키지, `controller / service / repository / entity / dto`, 공통 응답 `ApiResponse`, `BusinessException`)을 그대로 따르고, 바꾼 곳에는 이유를 적었습니다.
> 이슈·브랜치·커밋·PR 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다.
> AI 도구로 만든 코드도 이 규칙을 똑같이 따릅니다.

---

## 한눈에 보기

| 항목 | 규칙 | 예 |
|---|---|---|
| 형식 | 루트의 `.editorconfig`가 저장할 때 맞춥니다 | UTF-8, LF, 공백 4칸(YAML·JSON 2칸), 한 줄 120자 |
| 이름 | 클래스 PascalCase, 메서드·변수 camelCase, 상수 UPPER_SNAKE_CASE | `MeetingService`, `findMeeting`, `MAX_PARTICIPANTS` |
| 패키지 | 도메인별로 나누고, 그 안을 계층별로 나눕니다 | `meeting.controller`, `meeting.service` |
| 응답 | 모든 API가 `ApiResponse<T>{status, message, data}` | HTTP 상태와 `status`가 같아야 합니다 |
| 예외 | 서비스가 `BusinessException(에러 코드)`를 던지고 한곳에서 응답으로 바꿉니다 | `MeetingErrorCode.MEETING_NOT_FOUND` |
| 엔티티 | setter 없이 의미 있는 메서드로 상태를 바꿉니다 | `meeting.reschedule(startAt)` |
| DTO | 이름 끝에 `DTO`, 엔티티를 API 밖으로 내보내지 않습니다 | `MeetingCreateRequestDTO`, `MeetingResponseDTO` |
| 비밀값 | 코드와 저장소에 넣지 않고 환경 변수로 받습니다 | `${OPENAI_API_KEY}` |

---

## 1. 편집기 설정 — `.editorconfig`

저장소 루트의 `.editorconfig`가 들여쓰기, 줄바꿈, 인코딩을 맞춥니다. 7명이 서로 다른 IDE 설정으로 저장하면, 내용은 같아도 줄바꿈·들여쓰기 차이 때문에 diff가 커지고 충돌이 납니다.

| 설정 | 값 | 이유 |
|---|---|---|
| `charset` | `utf-8` (`.ps1`만 `utf-8-bom`) | 한글 주석과 메시지가 깨지지 않게 합니다. Windows PowerShell 5.1은 BOM이 없는 스크립트를 CP949로 읽어서 `.ps1`에만 BOM을 붙입니다 |
| `end_of_line` | `lf` (`.bat`만 `crlf`) | Windows와 macOS가 섞여도 줄바꿈 차이로 파일 전체가 바뀌지 않게 합니다. `.bat`은 `minty/.gitattributes`와 같게 둡니다 |
| `insert_final_newline` | `true` | 파일 끝 빈 줄이 없으면 GitHub diff에 경고가 뜨고, 다음 사람이 줄을 추가할 때 마지막 줄까지 바뀐 것으로 보입니다 |
| `trim_trailing_whitespace` | `true` (Markdown만 `false`) | 보이지 않는 공백 때문에 생기는 diff를 없앱니다. Markdown은 줄 끝 공백 두 칸이 줄바꿈이라 남깁니다 |
| `indent_style`, `indent_size` | 공백 4칸 (YAML·JSON은 2칸) | 지금 코드(Spring Initializr가 만든 파일)와 IntelliJ 기본값이 4칸입니다. YAML은 2칸이 관례입니다 |
| `max_line_length` (Java) | `120` | IntelliJ 기본 오른쪽 여백과 같습니다. 노트북 화면에서 PR diff를 나란히 볼 수 있는 길이입니다 |
| `ij_java_..._import_on_demand` | `999` | IntelliJ가 import를 `*`로 합치지 않게 합니다. 어떤 클래스를 쓰는지 import만 보고 알 수 있습니다 |

### IDE 준비

| IDE | 할 일 |
|---|---|
| IntelliJ IDEA | 기본으로 켜져 있습니다(**Settings → Editor → Code Style → Enable EditorConfig support**). 오른쪽 아래 상태 표시줄의 들여쓰기 표시를 누르면 `.editorconfig`가 적용 중인지 보입니다 |
| VS Code | **EditorConfig for VS Code** 확장을 설치합니다 |

- `minty/` 폴더만 열었을 때 상태 표시줄에 `.editorconfig`가 보이지 않으면, 저장소 루트(`Minty-be`)를 열어 주세요. `.editorconfig`는 루트에 하나만 둡니다.
- IntelliJ의 **Settings → Tools → Actions on Save**에서 **Reformat code**(Changed lines)와 **Optimize imports**를 켜 두기를 권장합니다. **변경한 줄만** 정리해야 다른 사람의 코드가 PR diff에 섞이지 않습니다.

### `.editorconfig`가 하지 못하는 것

이름 규칙, 중괄호 위치, 계층 책임처럼 형식 밖의 규칙은 이 문서와 리뷰로 지킵니다. #3(PR #7)에서 만든 CI는 빌드와 테스트만 합니다. Checkstyle·Spotless로 형식까지 자동 검사할지는 [11절](#11-논의가-필요한-항목)에서 정합니다.

---

## 2. 이름 규칙

| 대상 | 규칙 | 예 |
|---|---|---|
| 패키지 | 소문자 한 단어 (밑줄·대문자 없음) | `meeting`, `minutes` |
| 클래스·인터페이스·enum | PascalCase, 명사 | `MeetingService`, `MeetingStatus` |
| 메서드 | camelCase, 동사로 시작 | `createMeeting`, `findMinutes` |
| 변수·필드·파라미터 | camelCase, 명사 | `meetingId`, `startAt` |
| 상수 (`static final`) | UPPER_SNAKE_CASE | `MAX_PARTICIPANTS` |
| enum 상수 | UPPER_SNAKE_CASE | `SCHEDULED`, `IN_PROGRESS` |
| boolean | `is`, `has`, `can`으로 시작 | `isHost`, `hasMinutes` |
| 컬렉션 | 복수형 | `participants`, `chatMessages` |
| 약어 | 한 단어처럼 첫 글자만 대문자 | `SttService`, `apiUrl`, `memberId` (`STTService`, `apiURL`, `memberID` ✗) |
| 테스트 클래스 | 대상 클래스 + `Test` | `MeetingServiceTest` |
| DB 테이블 | snake_case 복수형 | `meetings`, `meeting_participants` |
| DB 컬럼 | snake_case | `created_at` (Java 필드 `createdAt`이 Spring Boot 기본 이름 전략으로 바뀝니다) |
| URL 경로 | 소문자 복수 명사, 여러 단어는 kebab-case | `/api/meetings/{meetingId}/chat-messages` |
| JSON 필드 | camelCase | `startAt`, `participantIds` |

### 메서드 이름의 동사

| 하는 일 | Controller·Service | Repository (Spring Data JPA) |
|---|---|---|
| 등록 | `create…` | `save` |
| 하나 조회 | `find…` | `findById`, `findBy…` |
| 목록 조회 | `find…s` (예: `findMeetings`) | `findAllBy…` |
| 수정 | `update…` 또는 의미 있는 동사 (`reschedule…`, `revise…`) | (엔티티 메서드 + 변경 감지) |
| 삭제 | `delete…` | `delete` |
| 있는지 확인 | `exists…` | `existsBy…` |

---

## 3. 패키지 구조

기본 패키지는 `sevendwarfs.minty.minty`입니다(Spring Initializr가 `group`과 프로젝트 이름을 이어 붙여 `minty`가 두 번 들어갔습니다. 바꿀지는 [11절](#11-논의가-필요한-항목)에서 정합니다).

패키지 구조는 README의 "아키텍처"를 따릅니다. 이 문서에는 구조 그림을 따로 두지 않습니다.

README의 구조에 더해 다음을 지킵니다.

- 도메인 패키지에는 필요한 레이어만 둡니다. 엔티티의 enum은 그 엔티티와 같은 `entity`에 둡니다.
- 외부 서비스 연동(지도 API, STT, AI 요약 등)은 필요할 때만 도메인의 `integration`에 둡니다.
- 도메인 에러 코드(예: `MeetingErrorCode`)가 생기면 도메인의 `exception`에 둡니다.
- 이 문서가 정한 공통 클래스 중 `common.dto`의 `ApiResponse`(응답 메시지 enum `ResponseMessage` 포함)와 `common.exception`의 `GlobalExceptionHandler`는 main에 있습니다.
- `PageResponseDTO`, `ErrorCode`, `BusinessException`과 도메인 에러 코드는 아직 main에 없습니다. 처음 만드는 사람이 `common.dto`, `common.exception`, 도메인의 `exception`에 만듭니다.
- 엔티티는 `common`에 두지 않습니다. 모든 엔티티는 자기 도메인 패키지의 `entity`에 둡니다.

### 이슈 하나에서 바꾸는 범위

- 하나의 작업은 하나의 이슈입니다. 이슈 하나의 작업에서는 자기 작업 기능의 패키지 안에서만 코드를 바꿉니다. 예: 회의록 이슈는 `minutes` 패키지만 바꿉니다.
- 여기서 패키지는 README의 "패키지별 기능"에 나열된 패키지 중 `common`을 뺀 것(`auth`, `member`, `meeting`, `notification`, `broadcast`, `chat`, `recording`, `minutes`, `overview`)입니다.
- 공통 작업과 `common` 패키지, 기능 패키지 밖의 설정·리소스 파일(`application.yaml`, `src/main/resources/` 아래 파일 등)은 기능 이슈에서 고치지 않습니다. 꼭 필요하면 `[환경]` 공통 이슈를 따로 등록해 그 이슈에서만 고치고, 기능 이슈는 그 병합을 기다립니다.
- 예외: 기능에 필요한 의존성 추가·수정(`build.gradle`)은 기능 이슈에서 할 수 있습니다. PR 본문의 "범위 밖 변경"에 이유를 적습니다.
- 자세한 작업 범위 규칙은 [`CONTRIBUTING.md`](CONTRIBUTING.md) 3절 "작업 범위"에 있습니다.

### 도메인 패키지

main의 아키텍처 구조(README의 "아키텍처")에 있는 도메인 패키지입니다. 패키지마다 맡는 기능은 README의 "패키지별 기능"을 따릅니다.

| 기능명세서 도메인 | 패키지 | 들어가는 기능 |
|---|---|---|
| 인증/인가 | `auth`, `member` | 로그인·토큰 / 회원 등록·프로필·탈퇴 |
| 회의 생성 | `meeting`, `notification` | 예약·일정·회의 시작과 종료 / 알림 |
| 회의 기록 | `broadcast`, `chat`, `recording` | 화면·음성 송출 / 실시간 채팅 / 음성 녹음 |
| 회의 종료 | `recording`, `minutes` | 회의 내용(STT, 전사 결과) / AI 회의록 생성·열람·수정·PDF 내보내기 |
| 여러 도메인의 조회 | `overview` | 홈과 회의 목록에 필요한 회의·송출·녹음·요약 상태를 각 도메인의 조회 서비스로 모아 제공 |

### 계층 사이의 규칙

- 호출 방향은 **Controller → Service → Repository** 하나입니다. Controller가 Repository를 직접 부르지 않습니다.
- 다른 도메인의 데이터가 필요하면 그 도메인의 Service나 Repository를 주입받아 씁니다. 두 Service가 서로를 주입받는 순환 참조는 만들지 않습니다.
- 도메인 패키지끼리는 서로의 `dto`를 가져다 쓰지 않습니다. 필요한 값은 자기 DTO에 다시 담습니다.

---

## 4. 계층별 규칙

수업에서 쓴 계층별 책임을 그대로 따릅니다.

| 계층 | 책임 | 하지 않는 것 |
|---|---|---|
| Controller | 주소 매핑, 요청 바인딩과 `@Valid`, Service 호출, `ResponseEntity<ApiResponse<T>>` 반환 | 비즈니스 로직, 엔티티 반환, try-catch로 예외 처리 |
| Service | 대상 조회 → 상태·권한 확인 → 엔티티 변경 → 응답 DTO 변환, 트랜잭션 | HTTP 상태·요청 객체(`HttpServletRequest`) 다루기 |
| Repository | 저장·조회, JPQL | 비즈니스 판단 |
| Entity | 컬럼·연관관계 매핑, 상태를 바꾸는 의미 있는 메서드 | setter, API 응답에 그대로 쓰이기 |
| DTO | 요청·응답 필드와 입력값 검증 | 비즈니스 로직 |

### Controller

- `@RestController`, `@RequestMapping("/api/…")`, `@RequiredArgsConstructor`를 붙입니다.
- HTTP 상태와 `ApiResponse.status`를 같게 만듭니다. 등록은 `ResponseEntity.status(HttpStatus.CREATED)`로 201을 돌려줍니다(`ResponseEntity.ok(...)`에 201을 담지 않습니다).
- 로그인한 사용자는 `@AuthenticationPrincipal`로 받습니다. 요청 본문이나 경로의 회원 ID를 로그인 사용자로 믿지 않습니다. (Spring Security는 인증/인가 기능을 만들 때 추가됩니다.)
- Swagger 설명은 클래스에 `@Tag`, 메서드에 `@Operation(summary = "…")`를 붙입니다.

### Service

- 의존성은 `private final` 필드 + `@RequiredArgsConstructor`로 주입합니다. `@Autowired` 필드 주입은 쓰지 않습니다.
- 클래스에 `@Transactional(readOnly = true)`, 데이터를 바꾸는 메서드에만 `@Transactional`을 붙입니다.
- 엔티티를 응답 DTO로 바꾸는 일은 Service에서 끝냅니다. 트랜잭션 안에서 지연 로딩(LAZY)이 끝나야 합니다.
- 실패는 `throw new BusinessException(MeetingErrorCode.MEETING_NOT_FOUND)`처럼 던집니다.
- 구현이 하나뿐인 Service는 인터페이스와 `…Impl`로 나누지 않습니다. 구현을 바꿔 끼울 일이 있을 때만 나눕니다(예: STT 제공 업체 교체).

### Repository

- `JpaRepository<엔티티, Long>`을 상속합니다.
- 조건이 셋 이상이라 메서드 이름이 길어지면 `@Query`로 JPQL을 씁니다.
- 목록을 조회하면서 연관 엔티티를 쓰면 `join fetch`나 `@EntityGraph`로 N+1 쿼리를 막습니다.
- 네이티브 SQL은 꼭 필요할 때만 쓰고, 이유를 주석으로 남깁니다.

### Entity

- `@Entity`, `@Table(name = "복수형")`, `@Getter`, `@NoArgsConstructor(access = AccessLevel.PROTECTED)`를 붙입니다.
- `@Setter`, `@Data`, `@AllArgsConstructor`, 연관관계가 있는 필드를 포함한 `@ToString`은 쓰지 않습니다. `@ToString`은 연관관계를 따라가다 무한 반복이 날 수 있습니다.
- 만들 때는 정적 팩토리 메서드(`Meeting.create(...)`)나 생성자에 붙인 `@Builder`를 씁니다.
- 상태는 의미 있는 메서드로 바꿉니다. 예: `meeting.reschedule(startAt)`, `minutes.revise(content)`.
- ID는 `@Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;`입니다.
- `@ManyToOne`과 `@OneToOne`에는 항상 `fetch = FetchType.LAZY`를 씁니다. `@OneToMany`(양방향)는 꼭 필요할 때만 만듭니다.
- enum 컬럼은 `@Enumerated(EnumType.STRING)`입니다. `ORDINAL`은 enum 순서가 바뀌면 저장된 값의 뜻이 바뀝니다.
- 생성·수정 시각은 엔티티마다 둡니다. `createdAt`에는 `@CreationTimestamp`와 `@Column(nullable = false, updatable = false)`를, `updatedAt`에는 `@UpdateTimestamp`와 `@Column(nullable = false)`를 붙입니다. 시각은 서버 시간대(Asia/Seoul) 기준입니다.
- 시각 필드를 모은 공통 부모 클래스는 만들지 않습니다. 엔티티를 `common`에 두지 않기 때문입니다.

### DTO

| 종류 | 이름 | 형태 |
|---|---|---|
| 요청 | `{대상}{동작}RequestDTO` — `MeetingCreateRequestDTO`, `MinutesUpdateRequestDTO` | `@Getter @Setter @NoArgsConstructor` + 검증 어노테이션 |
| 응답 | `{대상}ResponseDTO`, 필요하면 `{대상}{용도}ResponseDTO` — `MeetingResponseDTO`, `MeetingSummaryResponseDTO` | `@Getter @AllArgsConstructor` + `static from(엔티티)` |

- 이름 끝의 `DTO`는 수업 방식입니다. 대상 이름을 앞에 두어 같은 도메인의 DTO가 파일 목록에서 모여 보이게 했습니다.
- 요청 DTO의 숫자·boolean 필드는 기본형(`int`, `long`, `boolean`) 대신 래퍼형(`Integer`, `Long`, `Boolean`)을 씁니다. Spring Boot 4의 Jackson 3는 기본형 필드에 `null`이 오면 `@Valid` 전에 400을 냅니다.
- 등록용과 수정용 요청 DTO를 나눕니다. 수정(PATCH)에서 `null`인 필드는 "바꾸지 않음"입니다.
- 비밀번호·토큰 필드가 있는 DTO에 `@ToString`을 쓰면 그 필드에 `@ToString.Exclude`를 붙입니다.

---

## 5. API 규칙

각 API의 경로와 필드는 노션 **API 명세서**가 기준입니다. 이 절은 모든 API가 함께 따르는 형식입니다. 구현한 API는 Swagger(`/swagger-ui.html`)로 확인합니다.

내부 API인 STT 워커 변환 API는 노션 명세서가 아니라 [`stt-worker/API.md`](../stt-worker/API.md)가 기준이며, 응답을 `ApiResponse`로 감싸지 않습니다. FE가 아니라 Spring만 부르기 때문입니다.

### 주소와 메서드

- 주소는 `/api/{복수 명사}/{id}/{하위 자원}`입니다. 주소에 동사를 넣지 않습니다(`/api/meetings/create` ✗).
- 자원으로 나타내기 어려운 동작은 `POST`와 명사형 하위 경로로 씁니다. 예: `POST /api/members/{memberId}/withdrawal`

| 메서드 | 용도 | 성공 상태 |
|---|---|---|
| `GET` | 조회 | `200` |
| `POST` | 등록, 동작 | `201` (등록), `200` (동작) |
| `PATCH` | 일부 수정 | `200` |
| `DELETE` | 삭제 | `204` (본문 없음) |

`PUT`(전체 교체)은 쓰지 않습니다. 수정은 모두 `PATCH`입니다.

### 상태 코드와 에러 코드

| 상태 | 언제 | 에러 코드 예 |
|---|---|---|
| `400` | 입력값이 잘못됨 (검증 실패, 잘못된 JSON, 타입 불일치) | `INVALID_INPUT` |
| `401` | 로그인하지 않았거나 토큰이 만료됨 | `UNAUTHORIZED` |
| `403` | 로그인했지만 권한이 없음 (참석자가 아닌 회의의 회의록 열람 등) | `MEETING_ACCESS_DENIED` |
| `404` | 대상이 없음 | `MEETING_NOT_FOUND` |
| `409` | 지금 상태와 충돌 (중복, 이미 끝난 회의, 동시 수정) | `MEETING_ALREADY_ENDED` |
| `500` | 예상하지 못한 서버 오류 | `INTERNAL_ERROR` |

### 공통 응답 — `ApiResponse<T>`

성공:

```json
{
  "status": 200,
  "message": "회의를 조회했습니다.",
  "data": { "meetingId": 12, "title": "주간 회의", "startAt": "2026-12-15T14:00:00" }
}
```

실패:

```json
{
  "status": 404,
  "message": "회의를 찾을 수 없습니다.",
  "data": { "code": "MEETING_NOT_FOUND", "detail": "meetingId=12" }
}
```

- 실패한 `data`는 `{code, detail}`입니다. 검증 실패(400)는 `detail`에 실패한 필드를 모두 담습니다(`getFieldErrors()`).
- `detail`과 `message`에 비밀값과 개인정보를 넣지 않습니다.

### 목록과 페이지

- 요청: `?page=0&size=20&sort=createdAt,desc` — `page`는 0부터 셉니다.
- 응답: `data = { "items": [...], "page": 0, "size": 20, "totalElements": 135 }` (`PageResponseDTO`)
- 결과가 없어도 `200`과 빈 `items`를 돌려줍니다.

### 날짜와 시간

JSON에서는 ISO-8601 형식(`2026-12-15T14:00:00`)을 씁니다. 저장 기준 시간대는 [11절](#11-논의가-필요한-항목)에서 정합니다.

---

## 6. 예외와 로그

### 에러 코드와 예외

- 공통 인터페이스 `ErrorCode`(`getStatus()`, `getMessage()`, `name()`)를 두고, 도메인마다 enum을 만듭니다. 예: `MeetingErrorCode`, `MinutesErrorCode`. 공통 오류(`INVALID_INPUT`, `INTERNAL_ERROR` 등)는 `common.exception.CommonErrorCode`에 둡니다.
  - 수업에서는 enum 하나에 모든 에러 코드를 모았습니다. 7명이 같은 파일에 동시에 줄을 추가하면 병합 충돌이 잦아서, 도메인별로 나눴습니다.
- 에러 코드 이름은 `{도메인}_{이유}`입니다. 예: `MEETING_NOT_FOUND`, `MINUTES_EDIT_CONFLICT`
- Service는 `BusinessException(에러 코드)`를 던지고, `common.exception.GlobalExceptionHandler`(`@RestControllerAdvice`)가 `ApiResponse` 실패 응답으로 바꿉니다.
- 예외를 잡고 아무것도 하지 않는 `catch`는 쓰지 않습니다. 다시 던지거나 로그를 남깁니다.

### 로그

- `System.out.println`과 `e.printStackTrace()` 대신 `@Slf4j`의 `log`를 씁니다.

| 레벨 | 언제 | 예 |
|---|---|---|
| `error` | 처리하지 못한 예외 | `GlobalExceptionHandler`의 500 처리 |
| `warn` | 예상한 실패 중 살펴볼 것 | 외부 API(OpenAI, 캘린더) 호출 실패 후 재시도 |
| `info` | 중요한 상태 변화 | 회의 종료, 회의록 생성 완료 |
| `debug` | 개발 중 확인용 | 요청 값 확인 |

- **로그에 남기지 않는 것:** 토큰, 비밀번호, API 키, 회의 음성·전사 텍스트·회의록 본문. 회의 내용은 개인정보와 업무 정보가 섞여 있습니다. 필요하면 ID만 남깁니다(`meetingId=12`).

---

## 7. 설정과 비밀값

- `application*.yaml`·`application*.yml`·`application*.properties`와 `.env`는 `.gitignore`에 있어 커밋되지 않습니다. 예외는 예시 파일 (`application.yaml`, `.env.example`)과 테스트 프로필 (`application-test.yaml`)입니다.
- 설정 키를 새로 추가하면 같은 PR에서 `../minty/src/main/resources/application.yaml`에 가짜 값과 함께 추가합니다. 환경 변수를 새로 쓰면 저장소 루트의 `.env.example`에도 추가합니다. 다른 팀원이 이 파일들을 복사해 자기 설정을 만듭니다.
- 비밀값은 환경 변수로 받습니다. 예: `api-key: ${OPENAI_API_KEY:}` (`application.yaml`)
- 테스트 설정은 `minty/src/test/resources/application-test.yaml`(H2 메모리 DB, 가짜 키)에 둡니다. 여기에도 실제 비밀값을 넣지 않습니다.
- URL, 키, 모델 이름, 파일 경로를 코드에 직접 쓰지 않고 설정에서 읽습니다(`@Value`, `@ConfigurationProperties`).

---

## 8. AI 연동 (Spring AI)

회의 내용 제공(STT)과 회의록 제공(AI 요약)처럼 AI 모델을 부르는 코드의 규칙입니다.

- AI 모델 호출(`ChatClient` 등)은 도메인마다 전용 클래스 하나에 모읍니다. 예: `minutes.service.MinutesGenerator`. Controller와 다른 Service는 이 클래스만 부릅니다.
- 프롬프트는 코드 안 문자열이 아니라 `src/main/resources/prompts/`의 파일로 둡니다. 예: `prompts/minutes-summary.st`
- 모델 이름과 옵션(temperature 등)은 설정 파일에 둡니다.
- 테스트에서는 실제 OpenAI API를 부르지 않습니다. 비용이 들고, CI에는 API 키가 없습니다. AI 호출 클래스를 mock으로 바꿉니다.

---

## 9. 테스트

- 테스트는 `src/test/java`의 같은 패키지에 두고, 이름은 `{대상 클래스}Test`입니다.
- 테스트 메서드에는 `@DisplayName("…")`으로 무엇을 확인하는지 한국어로 적고, 본문은 `// given`, `// when`, `// then`으로 나눕니다.
- 기능 하나에 최소한 Service 단위 테스트(Mockito)로 **성공 1개 + 실패 1개**를 만듭니다. Controller는 필요하면 `@WebMvcTest`로 요청·응답 형식을 확인합니다.
- 외부 API(OpenAI, 캘린더, 알림)는 mock으로 바꿉니다.
- 테스트는 `test` 프로필(H2 메모리 DB, 가짜 OpenAI 키)로 돌아가므로 MySQL과 OpenAI 키 없이 통과해야 합니다. `./gradlew build`가 기본으로 이 프로필을 쓰고, `@SpringBootTest`에는 `@ActiveProfiles("test")`를 붙입니다.
- push 전에 `cd minty && ./gradlew build`로 빌드와 테스트를 돌립니다([CONTRIBUTING 5절](CONTRIBUTING.md#push-전에--최신-main-받기)). PR에서는 필수 검사 `Build & Test (minty)`가 같은 빌드를 다시 돌립니다.

```java
@Test
@DisplayName("없는 회의를 조회하면 MEETING_NOT_FOUND 예외가 난다")
void findMeeting_notFound() {
    // given
    given(meetingRepository.findById(99L)).willReturn(Optional.empty());

    // when & then
    assertThatThrownBy(() -> meetingService.findMeeting(99L))
            .isInstanceOf(BusinessException.class);
}
```

---

## 10. 형식과 주석

- 중괄호는 같은 줄에서 엽니다. 한 줄짜리 `if`에도 중괄호를 씁니다.
- import에 `*`를 쓰지 않고, 쓰지 않는 import는 지웁니다. (`.editorconfig`의 IntelliJ 설정으로도 `*`가 생기면 리뷰에서 고칩니다.)
- 숫자·문자열을 코드에 바로 쓰지 않고 이름 있는 상수로 둡니다. 예: `MAX_PARTICIPANTS`
- `Optional`은 반환 타입으로만 씁니다(필드·파라미터 ✗). 값을 꺼낼 때 `get()` 대신 `orElseThrow(() -> new BusinessException(...))`를 씁니다.
- 주석은 코드가 **무엇을** 하는지보다 **왜** 그렇게 했는지를 한국어로 적습니다.
- 주석 처리한 코드는 커밋하지 않습니다. 이전 코드는 git 이력에 남아 있습니다.
- `TODO`는 이슈 번호와 함께 씁니다. 예: `// TODO(#21): 참석자 권한 검사 추가`. 이슈가 없는 `TODO`는 남기지 않습니다.

---

## 11. 논의가 필요한 항목

| 항목 | 이 초안 | 고민할 점 |
|---|---|---|
| 기본 패키지 이름 | `sevendwarfs.minty.minty` 그대로 | main에 Java 파일이 49개(12월 10일 기준) 있어, `sevendwarfs.minty`로 줄이려면 모든 파일의 `package` 줄과 폴더를 함께 바꿔야 합니다. 열린 작업 브랜치와 충돌하므로 바꾼다면 한 번에 바꾸고 모두 main을 다시 받습니다. 개발 환경 구축 담당과 정합니다 |
| DTO 형태 | Lombok 클래스 (수업 방식) | Java 21의 `record`를 쓰면 코드가 짧고 값이 바뀌지 않습니다. 팀 전체가 익숙한 쪽으로 하나만 정합니다 |
| 에러 코드 | 도메인별 enum | 수업 방식(enum 하나)으로 돌아가면 한 파일에서 모두 보이지만 병합 충돌이 잦습니다 |
| 시간대 | 정하지 않음 | 서버·DB를 `Asia/Seoul`로 맞출지, UTC로 저장하고 화면에서 바꿀지 정합니다. 일정 연동(캘린더)과 알림 시각에 영향이 있습니다 |
| 들여쓰기 | 공백 4칸 | 지금 코드와 IntelliJ 기본값입니다. Google 스타일(2칸)을 쓰려면 지금 정해야 합니다 |
| 형식 자동 검사 | `.editorconfig`만 (저장할 때 맞춤). CI는 빌드·테스트만 함 | Checkstyle·Spotless로 PR마다 검사하면 확실하지만, 설정과 오류 대응에 시간이 듭니다 |
| 삭제 응답 | `204` (본문 없음) | 모든 응답을 `ApiResponse`로 맞추려면 `200`과 본문을 돌려줍니다. FE와 함께 정합니다 |
| FE와 공유할 규칙 | JSON camelCase, ISO-8601 시간, `page` 0부터, 공통 응답 형식 | API 명세서(작성 중)와 Minty-fe에 같은 내용을 적습니다 |

---

## 부록. 예시 코드

위 규칙을 한 도메인(`meeting`)에 적용한 예입니다. 실제 필드는 ERD와 API 명세서를 따릅니다.

### 공통 — 에러 코드와 응답

```java
// common/exception/ErrorCode.java
public interface ErrorCode {

    HttpStatus getStatus();

    String getMessage();

    String name();
}

// meeting/exception/MeetingErrorCode.java
@Getter
@RequiredArgsConstructor
public enum MeetingErrorCode implements ErrorCode {

    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 회의입니다.");

    private final HttpStatus status;
    private final String message;
}
```

### Entity

```java
@Entity
@Table(name = "meetings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", nullable = false)
    private Member host;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static Meeting create(Member host, String title, LocalDateTime startAt) {
        Meeting meeting = new Meeting();
        meeting.host = host;
        meeting.title = title;
        meeting.startAt = startAt;
        meeting.status = MeetingStatus.SCHEDULED;
        return meeting;
    }

    public void reschedule(LocalDateTime startAt) {
        if (status == MeetingStatus.ENDED) {
            throw new BusinessException(MeetingErrorCode.MEETING_ALREADY_ENDED);
        }
        this.startAt = startAt;
    }
}
```

### DTO

```java
@Getter
@Setter
@NoArgsConstructor
public class MeetingRescheduleRequestDTO {

    @NotNull
    @Future
    private LocalDateTime startAt;
}

@Getter
@AllArgsConstructor
public class MeetingResponseDTO {

    private Long meetingId;
    private String title;
    private LocalDateTime startAt;
    private MeetingStatus status;

    public static MeetingResponseDTO from(Meeting meeting) {
        return new MeetingResponseDTO(
                meeting.getId(),
                meeting.getTitle(),
                meeting.getStartAt(),
                meeting.getStatus());
    }
}
```

### Service

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingService {

    private final MeetingRepository meetingRepository;

    public MeetingResponseDTO findMeeting(Long meetingId) {
        return MeetingResponseDTO.from(getMeeting(meetingId));
    }

    @Transactional
    public MeetingResponseDTO rescheduleMeeting(Long meetingId, MeetingRescheduleRequestDTO request) {
        Meeting meeting = getMeeting(meetingId);
        meeting.reschedule(request.getStartAt());
        return MeetingResponseDTO.from(meeting);
    }

    private Meeting getMeeting(Long meetingId) {
        return meetingRepository.findById(meetingId)
                .orElseThrow(() -> new BusinessException(MeetingErrorCode.MEETING_NOT_FOUND));
    }
}
```

### Controller

```java
@Tag(name = "회의", description = "회의 예약·조회")
@RestController
@RequestMapping("/api/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    @Operation(summary = "회의 상세 조회")
    @GetMapping("/{meetingId}")
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> findMeeting(@PathVariable Long meetingId) {
        MeetingResponseDTO response = meetingService.findMeeting(meetingId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "회의를 조회했습니다.", response));
    }

    @Operation(summary = "회의 시간 변경")
    @PatchMapping("/{meetingId}/schedule")
    public ResponseEntity<ApiResponse<MeetingResponseDTO>> rescheduleMeeting(
            @PathVariable Long meetingId,
            @Valid @RequestBody MeetingRescheduleRequestDTO request) {
        MeetingResponseDTO response = meetingService.rescheduleMeeting(meetingId, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "회의 시간을 바꿨습니다.", response));
    }
}
```
