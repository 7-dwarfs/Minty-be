# Minty-be

**Minty — AI Meeting Minutes**

회의를 만들고, 회의 기록을 바탕으로 회의록을 제공하는 서비스의 백엔드 저장소입니다. 이름은 회의록(minutes)에서 따왔습니다.

저장소: [https://github.com/7-dwarfs/Minty-be.git](https://github.com/7-dwarfs/Minty-be.git)

## 개발 환경

백엔드 프로젝트 경로: `minty/`

STT 워커 경로: `stt-worker/` (Python 3.12, faster-whisper). Spring만 HTTP로 부르고, GPU PC 한 대에서 돌립니다. 설치·실행·원격 접속 방법은 [`stt-worker/README.md`](stt-worker/README.md)에 있습니다. 워커가 없어도 기본 설정(`STT_CLIENT=fake`)으로 개발할 수 있습니다.


| 구분                  | 기술 / 의존성                                           | 버전                     |
| ------------------- | -------------------------------------------------- | ---------------------- |
| 언어                  | Java (JDK)                                         | 21                     |
| 프레임워크               | Spring Boot                                        | 4.2.0                  |
| 빌드 도구               | Gradle Wrapper                                     | 9.9.3                  |
| Gradle 플러그인         | Spring Dependency Management                       | 1.1.7                  |
| 웹 API               | Spring Web MVC (`spring-boot-starter-webmvc`)      | Spring Boot 4.2.0 관리   |
| 입력값 검증              | Bean Validation (`spring-boot-starter-validation`) | Spring Boot 4.2.0 관리   |
| 데이터 접근              | Spring Data JPA (`spring-boot-starter-data-jpa`)   | Spring Boot 4.2.0 관리   |
| AI 연동               | Spring AI OpenAI Starter                           | Spring AI BOM 2.1.0 관리 |
| API 명세 / Swagger UI | springdoc-openapi-starter-webmvc-ui                | 3.2.1                  |
| 코드 생성               | Lombok                                             | Spring Boot 4.2.0 관리   |
| DB 드라이버             | MySQL Connector/J                                  | Spring Boot 4.2.0 관리   |
| 테스트                 | Spring Boot Web MVC Test / JUnit Platform          | Spring Boot 4.2.0 관리   |


## 아키텍처

공통 기능은 `common`에 두고, 각 도메인은 필요한 레이어를 패키지 안에 둡니다. 상세 구조 예시는 `meeting`의 하위 구조를 참고하시면 됩니다.(intergration 폴더는 선택적으로 추가하시면 됩니다.)

저장소 루트에는 Spring 프로젝트 `minty/`와 같은 높이에 STT 워커 `stt-worker/`가 있습니다. `stt-worker/`는 STT 기능 이슈(`recording`)에서 고치고, 실행 스크립트·의존성 버전처럼 실행 환경을 바꾸는 일은 `[환경]` 이슈로 따로 등록합니다.

```text
stt-worker/          # Python STT 워커 (faster-whisper)
├── app.py
├── requirements.txt
├── setup.ps1        # 설치: Python 3.12 확인 → .venv → 패키지 → GPU·DLL 확인 → 모델 받기 (Windows 전용)
└── run.ps1          # 실행: 포트 확인 후 기본 127.0.0.1:9000, -Remote면 0.0.0.0 (Windows 전용)
```

```text
minty/
├── common/
│   ├── config/
│   ├── security/
│   └── exception/
├── auth/
├── member/
├── meeting/
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   ├── dto/
│   └── integration/
├── notification/
├── broadcast/
├── chat/
├── recording/
├── minutes/
└── overview/
```

### 도메인 내부 레이어

기본 호출 흐름은 `controller → service → repository`입니다.


| 폴더            | 역할                                                       |
| ------------- | -------------------------------------------------------- |
| `controller`  | HTTP 요청이나 WebSocket 메시지를 받아 입력을 검증하고 서비스 결과를 응답으로 전달합니다. |
| `service`     | 권한 확인, 상태 변경, 트랜잭션을 처리하고 필요한 경우 다른 도메인의 서비스를 호출합니다.      |
| `repository`  | 도메인이 관리하는 데이터를 저장하고 조회합니다.                               |
| `entity`      | 데이터베이스에 저장하는 모델을 정의합니다.                                  |
| `dto`         | 요청과 응답에서 주고받는 데이터를 정의합니다.                                |
| `integration` | 지도 API, STT, AI 요약 등 외부 서비스 연동을 담당합니다.                   |


### 패키지별 기능

담당 기능에 적어둔 내용은 2026.12.09 기준의 API 명세서, WBS 문서, 화면 설계서를 참고하여 채워둔 값입니다. 추후 사양 변경에 따라 바뀔 수 있습니다. (패키지만 잘 지켜주시는 것을 목적으로 해주시면 좋을 것 같습니다.)


| 패키지            | 담당 기능                                                                                                                                                                                                             |
| -------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `common`       | 공통 설정(`config`), 로그인 사용자 식별(`security`), 공통 예외 응답(`exception`)                                                                                                                                                    |
| `auth`         | 카카오·GitHub OAuth 로그인, 첫 로그인 시 회원 등록 요청, 토큰 발급·재발급·폐기                                                                                                                                                              |
| `member`       | 회원 등록·탈퇴, 내 정보와 프로필 관리, 소속 조회, 초대 대상 회원 검색                                                                                                                                                                        |
| `meeting`      | 예약·수정·취소, 초대와 참석 상태, 입장 권한, 회의 시작·종료, 캘린더와 기본 상세 조회. 내부 예약은 회사 소유 회의실을 선택하고 예약 가능 여부를 확인합니다. 외부 예약은 지도 API로 장소를 검색해 선택한 장소명·주소·좌표를 저장합니다. `meeting/service`의 `MeetingEndService`는 회의 종료 상태가 저장되면 자동 요약 생성을 요청합니다. |
| `notification` | 초대·일정 변경·취소·시작 전 알림, 실시간 발송, 알림 목록, 미읽음 건수, 개별·전체 읽음 처리                                                                                                                                                           |
| `broadcast`    | WebRTC 시그널링, 호스트의 화면·음성 송출 상태, 시청 세션 관리                                                                                                                                                                           |
| `chat`         | 실시간 채팅 송수신, 연결 종료 처리, 채팅 이력 조회                                                                                                                                                                                    |
| `recording`    | 녹음 데이터 수신·저장, STT, 전사 결과 조회. 화자 분리는 고도화 단계에서 다룹니다.                                                                                                                                                                |
| `minutes`      | 전사 결과를 바탕으로 AI 회의록을 생성해 DB에 저장합니다. 생성 상태 조회, 실패 시 사용자 요청에 따른 재시도, 회의록 열람·수정, PDF 내보내기를 담당합니다.                                                                                                                     |
| `overview`     | 각 도메인의 조회 서비스를 사용해 홈과 회의 목록에 필요한 회의 상태, 송출·녹음 상태, 요약 상태를 모아 제공합니다.                                                                                                                                                |


## 협업 규칙

이슈·브랜치·커밋·PR·리뷰·병합 규칙은 [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md)에 있습니다. 팀 협의를 위한 초안입니다.

- 문서 공부와 조사를 포함한 모든 작업은 이슈를 먼저 등록한 뒤 시작합니다. 기준은 노션의 기능명세서와 WBS입니다.
- 작업은 상위 작업(기능 ID) / 하위 작업(WBS) / 세부 작업(이슈 번호) 3단계입니다. 이슈 제목은 `[기능 ID] 상위 작업 / 하위 작업`이고, 하위 작업을 이슈 여러 개로 나누면 `/ 세부 작업`을 붙입니다.
- 코드 작성 규칙은 [`docs/CODE_CONVENTION.md`](docs/CODE_CONVENTION.md)에 있고, 들여쓰기·줄바꿈은 루트의 `.editorconfig`가 맞춥니다.
- AI 에이전트(Codex, Claude Code, Gemini CLI)는 [`AGENTS.md`](AGENTS.md)의 지침과 `.agents/skills/`의 스킬을 따릅니다. 스킬을 고치면 `java scripts/SyncAgentSkills.java`로 Claude Code용 복사본을 맞춥니다.
- 작업을 시작할 때마다 최신 `main`을 먼저 pull합니다. `main`에서는 직접 작업하지 않습니다.
- 브랜치는 `타입/이슈번호-기능ID-영문이름`입니다. 예: `feat/5-F-001-001-signup-api`
- 커밋은 `type: 헤더`(명사형) 형식이고, 마지막 줄에 `Refs #이슈번호`를 적습니다. 에이전트가 작성했다는 기록은 남기지 않습니다.
- PR 제목은 `타입: [기능 ID] 작업 이름`이고, 승인 2명을 받은 뒤 작성자가 Squash and merge 합니다.
- PR에서는 필수 검사 3개(빌드·테스트, 시크릿 검사, PR 규칙 검사)가 돌고, 모두 통과해야 병합할 수 있습니다.

### 코드 리뷰 자동화

- [`.coderabbit.yaml`](.coderabbit.yaml)에서 CodeRabbit 리뷰 언어를 한국어(`ko-KR`)로 설정합니다.
- [`.github/CODEOWNERS`](.github/CODEOWNERS)에 전체 멤버를 등록하여 모든 파일에 대해 PR 작성자를 제외한 멤버들에게 자동으로 리뷰를 요청합니다.
- 리뷰어 자동 요청은 `CODEOWNERS`가 PR 대상 브랜치에 반영된 뒤 적용됩니다. Draft PR은 리뷰 준비 상태로 전환할 때 요청됩니다.
- 멤버가 추가되거나 탈퇴하면 `CODEOWNERS`의 계정 목록을 갱신합니다. 등록 계정에는 저장소 쓰기 권한이 필요합니다.