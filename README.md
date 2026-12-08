# Minty-be

**Minty — AI Meeting Minutes**

회의를 만들고, 회의 기록을 바탕으로 회의록을 제공하는 서비스의 백엔드 저장소입니다. 이름은 회의록(minutes)에서 따왔습니다.

저장소: https://github.com/7-dwarfs/Minty-be.git

## 개발 환경

백엔드 프로젝트 경로: `minty/`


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
