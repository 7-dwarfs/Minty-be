# Minty-be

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

아래 규칙은 팀 협의를 위한 초안입니다.

### 커밋 메시지

첫 줄은 `type: 헤더` 형식으로 작성합니다. 헤더에는 변경 내용을 명확한 명사형으로 적고, `~다.`처럼 서술형 문장으로 끝내지 않습니다. 필요하면 첫 줄 다음에 빈 줄을 넣고 본문에 변경 이유나 추가 설명을 작성합니다.

```text
feat: 로그인 기능 구현

OAuth 로그인 후 사용자 정보를 저장하도록 처리
```


| type       | 사용 예시                                              |
| ---------- | -------------------------------------------------- |
| `feat`     | 기능 추가 또는 개선                                        |
| `fix`      | 오류 수정                                              |
| `refactor` | 동작 변경 없는 코드 구조 개선                                  |
| `test`     | 테스트 추가 또는 수정(테스트 코드를 의미합니다. 테스트용 코드는 해당되지 않습니다.)   |
| `docs`     | 문서 추가 또는 수정                                        |
| `chore`    | 빌드 설정, 개발 환경 등 그 밖의 작업(코드 작업 외 대부분 여기 해당할 가능성이 높음) |


예: `fix: 회의 생성 오류 수정`, `docs: 프로젝트 실행 방법 추가`

잘못된 예: `feat: 로그인을 구현했다.` (서술형), `로그인 수정` (타입 누락)

### 브랜치

- 문서 공부, 조사, 개발 환경 정리를 포함한 모든 작업은 먼저 이슈를 등록한 뒤 시작합니다.
- `main`은 팀이 함께 사용하는 기준 브랜치로 두고 직접 작업하지 않습니다.
- 작업할 때 `main`에서 새 브랜치를 만들고 PR을 통해 변경 내용을 공유합니다.
- 브랜치 이름은 `타입/작업내용`으로 작성합니다. 이슈가 있으면 번호를 포함할 수 있습니다.
- 예: `feat/12-login`, `fix/meeting-time`, `docs/setup-guide`
- PR을 올린 뒤 팀원의 리뷰와 필요한 검증을 거쳐 병합합니다.

### 코드 리뷰 자동화

- [`.coderabbit.yaml`](.coderabbit.yaml)에서 CodeRabbit 리뷰 언어를 한국어(`ko-KR`)로 설정합니다.
- [`.github/CODEOWNERS`](.github/CODEOWNERS)에 전체 멤버를 등록하여 모든 파일에 대해 PR 작성자를 제외한 멤버들에게 자동으로 리뷰를 요청합니다.
- 리뷰어 자동 요청은 `CODEOWNERS`가 PR 대상 브랜치에 반영된 뒤 적용됩니다. Draft PR은 리뷰 준비 상태로 전환할 때 요청됩니다.
- 멤버가 추가되거나 탈퇴하면 `CODEOWNERS`의 계정 목록을 갱신합니다. 등록 계정에는 저장소 쓰기 권한이 필요합니다.
