# AGENTS.md

## 프로젝트

- 이 저장소는 회의 생성과 회의 기록·회의록 제공을 위한 백엔드 프로젝트다. 프론트엔드는 별도 프로젝트에서 관리한다.
- 백엔드 프로젝트 경로는 `minty/`다. 현재 개발 환경과 의존성의 기준은 `README.md`와 `minty/build.gradle`이다.
- 회의 녹음을 텍스트로 바꾸는 Python STT 워커는 `stt-worker/`다. Spring만 HTTP로 워커를 부른다.
- 기능의 범위와 동작은 팀이 승인한 요구사항과 설계를 따른다. 노션의 담당 기능은 조사 자료를 발표하고 승인을 받은 뒤 개발을 시작하도록 되어 있다.

## 작업 원칙

- 문서 공부와 조사를 포함한 모든 작업은 먼저 이슈를 등록한 뒤 시작하고, 커밋과 PR에 해당 이슈를 연결한다.
- 작업 전에 관련 코드와 문서를 확인하고, 요청받은 범위 안에서 변경한다. 기존 팀원의 작업과 무관한 변경을 보존한다.
- API 키, 비밀번호, 토큰 등 비밀값을 코드나 저장소에 기록하지 않는다. 설정 예시에는 실제 비밀값을 넣지 않는다.

## 이슈 단위 작업

자세한 규칙과 이유는 `docs/CONTRIBUTING.md` 3절 "작업 범위"에 있다.

- 작업은 이슈 하나 단위로 한다. 시작할 때 이슈 본문(`gh issue view 번호`)의 작업 내용과 완료 조건을 읽고, 현재 브랜치 이름의 이슈 번호가 그 이슈인지 확인한다.
- 파일을 바꾸는 범위는 그 이슈가 정의한 문제뿐이다. 다른 버그 수정, 리팩터링, 바꾸지 않은 줄의 형식 정리, 다른 기능의 파일 수정은 하지 않는다.
- 구현을 위해 기존 파일을 읽고 검토하는 것은 범위와 상관없이 할 수 있다.
- 하나의 작업은 하나의 이슈다. 기능 이슈에서는 자기 작업 기능의 패키지(README "패키지별 기능"에 나열된 패키지, `common` 제외) 안에서만 코드를 바꾼다. 공통 작업과 `common` 패키지, 설정·리소스 파일(`application.yaml`, `src/main/resources/`)은 고치지 않고, 필요하면 사용자에게 알리고 별도 공통 이슈 초안을 제안한다.
- 예외로 기능에 필요한 의존성(`build.gradle`) 변경은 사용자에게 확인한 뒤 하고, PR 본문의 "범위 밖 변경"에 이유를 적는다.
- 범위 밖 문제를 발견하면 고치지 않고 사용자에게 알리며, 새 이슈 초안을 제안한다.
- 이슈에 작업 내용이나 완료 조건이 없거나 불명확하면 구현하기 전에 사용자에게 확인한다.

## 규칙 문서

팀 규칙은 아래 문서에만 적는다. 이 파일과 스킬에는 규칙을 복사하지 않고 위치만 적는다. 이 파일의 요약과 규칙 문서가 다르면 규칙 문서를 따른다. 규칙 문서는 모두 팀 합의 전 초안이다.

| 문서 | 내용 | 읽는 때 |
| --- | --- | --- |
| [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md) | 깃 컨벤션: 기능 ID와 작업 3단계, 이슈, 라벨, 브랜치, 커밋, PR, 리뷰, 병합, 노션 WBS 연결 | 이슈·브랜치·커밋·PR을 만들거나 검토하기 전 |
| [`docs/CODE_CONVENTION.md`](docs/CODE_CONVENTION.md) | 코드 컨벤션: 이름, 패키지 구조, 계층별 책임, API·응답·예외 형식, 로그, 설정과 비밀값, 테스트 | `minty/`의 코드를 만들거나 바꾸기 전, 코드를 리뷰할 때 |
| [`stt-worker/API.md`](stt-worker/API.md) | STT 워커 변환 API 계약: 엔드포인트, 요청·응답 필드, 상태의 뜻, Spring 상태와의 대응 | 워커 API를 고치거나 Spring에서 워커를 부르는 코드를 만들기 전 |
| [`stt-worker/README.md`](stt-worker/README.md) | STT 워커 설치·실행 환경, Spring 설정 키 | 워커 실행 환경을 바꿀 때 |
| [`.editorconfig`](.editorconfig) | 파일 형식: 인코딩, 줄바꿈, 파일 끝 빈 줄, 들여쓰기, Java 한 줄 길이 | 파일을 만들거나 고칠 때 |
| [`.github/ISSUE_TEMPLATE/`](.github/ISSUE_TEMPLATE/), [`.github/pull_request_template.md`](.github/pull_request_template.md) | 이슈·PR 본문 양식 | 이슈·PR 본문을 쓸 때 |
| [`.agents/skills/`](.agents/skills/) | 스킬 원본. Codex와 Gemini CLI는 이 폴더를, Claude Code는 복사본 `.claude/skills/`를 읽는다 | 작업을 시작할 때, 스킬을 고칠 때 |
| [`.agents/skills/check-commit-message/SKILL.md`](.agents/skills/check-commit-message/SKILL.md) | 커밋 메시지 검토 절차 | 커밋하기 전 |

## 에이전트가 지킬 것

자세한 규칙과 이유는 괄호 안의 절에 있다.

- 작업을 시작하거나 다시 시작할 때마다 최신 `main`을 먼저 받는다. 로컬 `main`에서 커밋하지 않는다. (CONTRIBUTING 5절)
- 이슈·브랜치·PR의 제목과 이름은 규칙 문서의 형식을 따르고, 이슈·PR 본문은 템플릿의 절을 채운다. (CONTRIBUTING 3·5·7절)
- 커밋하기 전에 `check-commit-message` 스킬로 메시지를 검토한다.
- 도구가 이 저장소의 스킬 목록을 보여 주지 않으면, 작업을 시작할 때 `.agents/skills/*/SKILL.md`의 `description`을 확인하고 작업에 맞는 스킬을 읽어 따른다.
- 스킬은 원본 `.agents/skills/`에서만 고친다. `.claude/skills/`는 Claude Code용 복사본이라 직접 고치지 않는다. 스킬을 추가·수정·삭제하면 `java scripts/SyncAgentSkills.java`를 실행하고, 두 폴더의 변경을 같은 커밋에 넣는다. (CONTRIBUTING 2절)
- 커밋 메시지에 에이전트가 작성했다는 기록(`Co-Authored-By: Claude …`, `Generated with …` 등)을 남기지 않는다. 도구가 자동으로 붙이면 지운다. (CONTRIBUTING 6절)
- 편집기가 형식을 맞춰 주지 않으므로, 파일을 쓸 때 `.editorconfig`의 설정을 직접 지킨다. 바꾸지 않은 줄의 형식은 건드리지 않는다. (CODE_CONVENTION 1절, CONTRIBUTING 2절)
- 규칙이 없거나 규칙 문서끼리 다르면 추측해서 정하지 않고 사용자에게 확인한다.
