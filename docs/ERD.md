# Minty ERD

> **초안입니다.** 노션 WBS(12월 8일 기준)의 기능 목록과 Stitch 화면 설계(로그인, 프로필 입력, 회의 일정 및 목록, 회의 예약, 실시간 회의실, AI 회의록 열람·수정)를 바탕으로 잡았습니다.
> 팀 검토는 이슈 [#16](https://github.com/7-dwarfs/Minty-be/issues/16)에서 하고, 확정한 뒤 이 문서와 ERDCloud를 함께 고칩니다.
> ERDCloud: <https://www.erdcloud.com/d/7cuTng5TR7pFh6Zmp> (팀원만 열 수 있습니다). [3절 설계 이유](#3-설계-이유)는 ERDCloud의 메모와 같은 내용입니다.

---

## 1. 테이블 목록

ERDCloud에서는 테이블 색을 WBS 도메인(이슈 라벨과 같음)으로 나눴습니다.

| 색 | 도메인 | 테이블 |
|---|---|---|
| 파랑 | 인증/인가 | `members`, `refresh_tokens` |
| 초록 | 회의 생성 | `meetings`, `meeting_rooms`, `meeting_participants`, `notifications` |
| 주황 | 회의 기록 | `recordings`, `chat_messages` |
| 보라 | 회의 종료 | `transcripts`, `transcript_segments`, `minutes`, `minutes_decisions`, `minutes_action_items` |

배치는 가운데 줄의 `members`(왼쪽)와 `meetings`(오른쪽)가 중심입니다. 두 테이블을 모두 참조하는 테이블(알림, 참석자, 채팅, 회의록)은 그 사이 세로줄에, 한쪽만 참조하는 테이블은 그 바깥쪽에 두었습니다.

| 테이블 | 내용 | 관련 기능 | 근거 화면 |
|---|---|---|---|
| `members` | 회원. 소셜 로그인 정보, 프로필, 탈퇴 상태 | F-001-001 회원 가입, F-001-002 프로필 생성, F-001-005 회원 탈퇴, F-001-006 프로필 편집 | 로그인, 프로필 입력 |
| `refresh_tokens` | Refresh Token. 로그아웃·탈퇴 때 무효화 | F-001-003 로그인, F-001-004 로그아웃, F-001-005 회원 탈퇴 | 로그인 |
| `meeting_rooms` | 오프라인 회의실. 이름과 최대 인원 | F-002-001 예약 기능 | 회의 예약 |
| `meetings` | 회의 예약. 방식(온라인·오프라인), 일시, 장소, 안건, 상태 | F-002-001 예약 기능, F-002-002 일정 연동 기능 | 회의 예약, 회의 일정 및 목록 |
| `meeting_participants` | 참석자와 초대 응답 (대기·수락·거절) | F-002-001 예약 기능, F-002-002 일정 연동 기능, F-004-003 회의 기록 열람 | 회의 예약, 실시간 회의실 |
| `notifications` | 알림과 읽음 여부 | F-002-003 알림 기능 | 회의 일정 및 목록 |
| `recordings` | 회의 녹음 파일 | F-003-002 회의 음성 녹음 | 실시간 회의실 |
| `transcripts` | 녹음을 텍스트로 바꾼 결과 (STT)와 변환 상태 | F-004-001 회의 내용 제공 | AI 회의록 (전체 내용) |
| `transcript_segments` | 발화 단위 텍스트. 화자, 경과 시간 | F-003-002 회의 음성 녹음 (화자 분리), F-004-001 회의 내용 제공 | AI 회의록 (회의 대화 전문) |
| `minutes` | 회의록. 핵심 요약, AI 생성 상태, 수정 정보 | F-004-002 회의록 제공, F-004-003 회의 기록 열람, F-004-005 회의록 수정 | AI 회의록, 회의 일정 및 목록 |
| `minutes_decisions` | 회의록의 주요 결정 사항 | F-004-002 회의록 제공, F-004-005 회의록 수정 | AI 회의록 |
| `minutes_action_items` | 회의록의 실행 과제. 담당자, 기한 | F-004-002 회의록 제공, F-004-005 회의록 수정 | AI 회의록 |
| `chat_messages` | 회의 중 채팅 메시지 | F-003-004 실시간 채팅 | 실시간 회의실 |

테이블이 없는 기능: F-003-001 표출 기능, F-003-003 영상 송출(WebRTC 방·세션은 서버 메모리에서 관리한다고 가정), F-004-004 외부 파일 추출(저장된 회의록으로 PDF 생성).

---

## 2. 관계도

모든 테이블에 있는 `created_at`, `updated_at`은 그림에서 뺐습니다. 컬럼 전체는 [5절 DDL](#5-ddl)에 있습니다.

```mermaid
erDiagram
    members ||--o{ refresh_tokens : "발급"
    members ||--o{ meetings : "호스트"
    meeting_rooms |o--o{ meetings : "장소"
    meetings ||--o{ meeting_participants : "참석자"
    members ||--o{ meeting_participants : "참석"
    members ||--o{ notifications : "받음"
    meetings |o--o{ notifications : "관련 회의"
    meetings ||--o{ recordings : "녹음"
    recordings ||--o{ transcripts : "변환"
    meetings ||--o{ transcripts : "회의 내용"
    transcripts ||--o{ transcript_segments : "발화"
    members |o--o{ transcript_segments : "화자"
    meetings ||--o| minutes : "회의록"
    members |o--o{ minutes : "마지막 수정"
    minutes ||--o{ minutes_decisions : "결정 사항"
    minutes ||--o{ minutes_action_items : "실행 과제"
    members |o--o{ minutes_action_items : "담당"
    meetings ||--o{ chat_messages : "채팅"
    members ||--o{ chat_messages : "보냄"

    members {
        bigint id PK
        varchar provider "GOOGLE, KAKAO, GITHUB"
        varchar provider_id
        varchar name "프로필 필수"
        varchar email "프로필 필수"
        varchar phone "프로필 필수"
        date birth_date "프로필 필수"
        varchar nickname "선택"
        varchar organization "선택"
        varchar department "선택"
        varchar job_title "선택"
        varchar profile_image_url
        boolean profile_completed
        varchar status "ACTIVE, WITHDRAWN"
        datetime withdrawn_at
    }
    refresh_tokens {
        bigint id PK
        bigint member_id FK
        varchar token_hash
        datetime expires_at
        datetime revoked_at
    }
    meeting_rooms {
        bigint id PK
        varchar name
        int capacity
    }
    meetings {
        bigint id PK
        bigint host_id FK
        bigint meeting_room_id FK "오프라인 회의실"
        varchar meeting_type "ONLINE, OFFLINE"
        varchar title
        varchar room_code UK "온라인 입장 코드"
        varchar location "상세 장소 또는 외부 장소"
        datetime start_at
        datetime end_at
        text agenda
        varchar status "SCHEDULED, IN_PROGRESS, ENDED, CANCELED"
    }
    meeting_participants {
        bigint id PK
        bigint meeting_id FK
        bigint member_id FK
        varchar invite_status "PENDING, ACCEPTED, DECLINED"
    }
    notifications {
        bigint id PK
        bigint receiver_id FK
        bigint meeting_id FK
        varchar type
        varchar message
        datetime read_at "NULL이면 안 읽음"
    }
    recordings {
        bigint id PK
        bigint meeting_id FK
        varchar file_path
        int duration_seconds
    }
    transcripts {
        bigint id PK
        bigint meeting_id FK
        bigint recording_id FK
        varchar status "PROCESSING, DONE, FAILED"
    }
    transcript_segments {
        bigint id PK
        bigint transcript_id FK
        bigint member_id FK "확인된 화자"
        varchar speaker_label
        int start_ms
        int end_ms
        text content
    }
    minutes {
        bigint id PK
        bigint meeting_id FK "회의당 하나"
        varchar status "GENERATING, DONE, FAILED"
        text summary "핵심 요약"
        int version "동시 수정 확인"
        bigint last_editor_id FK
    }
    minutes_decisions {
        bigint id PK
        bigint minutes_id FK
        varchar content
        int sort_order
    }
    minutes_action_items {
        bigint id PK
        bigint minutes_id FK
        varchar content
        bigint assignee_id FK "담당자"
        date due_date "기한"
        int sort_order
    }
    chat_messages {
        bigint id PK
        bigint meeting_id FK
        bigint sender_id FK
        varchar content
    }
```

---

## 3. 설계 이유

### 회원 (`members`) — 로그인·프로필 입력 화면

- 로그인은 Google·카카오·GitHub 소셜 로그인뿐이라 비밀번호 컬럼이 없습니다. `provider` + `provider_id`를 UNIQUE로 묶어 같은 계정이 두 번 가입되지 않게 합니다.
- 이름·전화번호·생일·이메일은 화면에서 필수지만 컬럼은 NULL을 허용합니다. 소셜 로그인 직후에는 비어 있고 "프로필 저장" 때 채워지기 때문입니다. 필수 검사는 API에서 하고, `profile_completed`로 프로필 입력 창을 띄울지 정합니다.
- 소속·부서·직책은 화면의 "소속 정보(선택)"입니다.
- 탈퇴해도 행을 지우지 않고 `status`·`withdrawn_at`만 바꿉니다. 지난 회의의 호스트, 발화자, 채팅 작성자 기록이 깨지지 않게 하려는 것입니다.

### Refresh Token (`refresh_tokens`)

- 로그아웃·탈퇴 때 토큰을 무효화(`revoked_at`)해야 해서 서버에 저장합니다.
- 토큰 원문 대신 해시(`token_hash`)를 저장합니다. DB가 유출돼도 토큰을 쓸 수 없게 하려는 것입니다.

### 회의 (`meetings`, `meeting_rooms`) — 회의 예약·회의 일정 및 목록 화면

- 예약 화면에서 온라인/오프라인을 먼저 고르므로 `meeting_type`을 둡니다.
- 온라인 회의는 예약할 때 입장 링크가 자동으로 만들어집니다. 링크에 쓸 `room_code`를 저장하고 UNIQUE로 둡니다.
- 오프라인 회의의 "회의실 선택" 목록에 이름과 최대 인원이 있어 회의실을 `meeting_rooms`로 분리했습니다. 같은 회의실·같은 시간의 중복 예약 검사에도 씁니다. "외부 장소 직접 입력"이면 `meeting_room_id`는 NULL이고 `location`에 적습니다.
- 화면은 일자 + 시작 시간 + 종료 시간으로 받지만, 저장은 `start_at`·`end_at` 두 개로 합칩니다. 기간 조회와 일정 겹침 검사가 쉬워집니다.
- `status`는 목록 화면의 필터(진행 중·예정됨)와 WBS의 취소를 따릅니다. "AI 요약 완료"는 회의록(`minutes`)의 `status`로 판단합니다.
- `agenda`는 "회의 안건 및 메모(선택)"입니다.

### 참석자 (`meeting_participants`) — 회의 예약 화면의 "참석자 초대"

- 회원과 회의는 다대다(N:M)라 이 테이블로 풉니다. (`meeting_id`, `member_id`)를 UNIQUE로 묶어 같은 사람을 두 번 초대하지 않게 합니다.
- `invite_status`는 WBS의 초대 응답(대기·수락·거절)입니다. 캘린더에 어떤 회의를 보여 줄지도 이 값으로 정합니다.
- 회의록 열람·수정 권한도 "이 회의의 참석자인가"로 판단합니다.
- 호스트는 `meetings.host_id`에 있습니다. 회의 중 "시청 중" 같은 접속 상태는 실시간 정보라 DB에 저장하지 않습니다.

### 알림 (`notifications`) — 회의 일정 및 목록 화면의 "회의 알림"

- 알림 목록과 "읽지 않음" 개수를 보여 주기 위한 테이블입니다.
- 읽음 여부는 true/false 대신 `read_at`(읽은 시각)으로 둡니다. NULL이면 안 읽음이고, 언제 읽었는지도 남습니다.
- `type`은 화면의 알림(초대 도착, 회의 시작, AI 회의록 생성, 시작 15분 전 알림)과 WBS의 예약 수정·취소 알림을 모은 것입니다.
- `meeting_id`는 NULL을 허용합니다. 회의와 관계없는 알림이 생겨도 같은 테이블을 쓰기 위해서입니다.

### 녹음과 회의 내용 (`recordings` → `transcripts` → `transcript_segments`) — 실시간 회의실·AI 회의록 화면

- 실시간 회의실은 주최자가 음성·화면을 송출하고 녹음합니다. 녹음 파일은 파일 저장소에 두고 DB에는 위치(`file_path`)만 저장합니다.
- 녹음을 텍스트로 바꾸는(STT) 작업은 오래 걸리고 실패할 수 있어 `transcripts.status`로 진행 상태를 따로 둡니다.
- AI 회의록 화면의 "회의 대화 전문"은 발화마다 화자 이름과 경과 시간(예: 00:02:14)을 보여 주고 키워드로 검색합니다. 그래서 회의 내용을 한 덩어리가 아니라 발화 단위(`transcript_segments`)로 저장합니다.
- `speaker_label`은 화자 분리 결과(SPEAKER_1 등)이고, 누구인지 확인되면 `member_id`를 채웁니다.

### 회의록 (`minutes`, `minutes_decisions`, `minutes_action_items`) — AI 회의록 열람·수정 화면

- 화면의 "표준 회의록 템플릿"이 1. 핵심 요약, 2. 주요 결정 사항, 3. 실행 과제(과제 내용·담당자·기한)로 나뉘어 있어 본문 하나가 아니라 항목별로 저장합니다. 목록 화면의 "핵심 결정 3건 · 실행 과제 4건"도 바로 셀 수 있습니다.
- 요약은 회의록마다 하나라 `minutes.summary`에, 결정 사항과 실행 과제는 개수가 정해져 있지 않아 별도 테이블(1:N)에 둡니다. `sort_order`로 화면 순서를 지킵니다.
- 실행 과제의 담당자는 회원(`assignee_id`), 기한은 날짜(`due_date`)입니다. 담당자가 정해지지 않을 수 있어 NULL을 허용합니다.
- 회의 하나에 회의록은 하나입니다(`meeting_id` UNIQUE). `status`로 "AI 요약 완료" 배지를 표시합니다.
- 여러 참석자가 함께 수정할 수 있어 `version`으로 동시 수정 충돌을 막고(낙관적 잠금), "수정됨 (이름)" 표시는 `last_editor_id`로 합니다.

### 채팅 (`chat_messages`) — 실시간 회의실 화면

- 화면에 보낸 사람, 보낸 시각, 내용이 보여 그대로 저장합니다.
- 회의가 끝난 뒤에도 회의 기록으로 볼 수 있게 남깁니다.

---

## 4. 공통 규칙

[코드 컨벤션](https://github.com/7-dwarfs/Minty-be/issues/6) 초안의 DB 규칙을 따랐습니다.

- 테이블 이름은 snake_case 복수형, 컬럼 이름은 snake_case입니다.
- id는 `BIGINT AUTO_INCREMENT`, 시각은 `DATETIME(6)`입니다. 모든 테이블에 `created_at`, `updated_at`이 있습니다.
- 상태·유형(enum)은 순서 번호가 아니라 이름 문자열(`VARCHAR`)로 저장합니다. 순서 번호로 저장하면 enum 순서를 바꿀 때 기존 데이터의 의미가 틀어집니다. 허용하는 값은 컬럼 설명에 적었습니다.
- 외래 키는 `ON DELETE` 옵션을 두지 않아, 참조하는 행이 있으면 상위 행을 지울 수 없습니다.
- ERDCloud에서는 타입마다 도메인(`bigint`, `var50`, `datetime6`, `date` 등)을 만들어 컬럼에 연결했습니다. 관계로 나중에 추가한 외래 키 컬럼은 ERDCloud 표의 아래쪽에 보여, 컬럼 순서가 아래 DDL과 조금 다릅니다.

---

## 5. DDL

MySQL 8 기준입니다. 로컬 MySQL 8.0의 빈 데이터베이스에서 실행해 테이블 13개와 외래 키 19개가 만들어지는 것을 확인했고, ERDCloud의 테이블·컬럼·외래 키와 비교해 차이가 없음을 확인했습니다.

```sql
CREATE TABLE members (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 ID',
    provider          VARCHAR(20)  NOT NULL COMMENT 'OAuth 제공자: GOOGLE, KAKAO, GITHUB',
    provider_id       VARCHAR(100) NOT NULL COMMENT '제공자의 사용자 ID',
    name              VARCHAR(50)  NULL     COMMENT '이름 (프로필 필수)',
    email             VARCHAR(255) NULL     COMMENT '이메일 (프로필 필수)',
    phone             VARCHAR(20)  NULL     COMMENT '전화번호 (프로필 필수)',
    birth_date        DATE         NULL     COMMENT '생일 (프로필 필수)',
    nickname          VARCHAR(50)  NULL     COMMENT '닉네임 (선택)',
    organization      VARCHAR(100) NULL     COMMENT '소속 (선택)',
    department        VARCHAR(50)  NULL     COMMENT '부서 (선택)',
    job_title         VARCHAR(50)  NULL     COMMENT '직책 (선택)',
    profile_image_url VARCHAR(500) NULL     COMMENT '프로필 이미지 주소',
    profile_completed BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '프로필 생성 여부',
    status            VARCHAR(20)  NOT NULL COMMENT '상태: ACTIVE, WITHDRAWN',
    withdrawn_at      DATETIME(6)  NULL     COMMENT '탈퇴 시각',
    created_at        DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at        DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_members_provider (provider, provider_id)
) COMMENT = '회원';

CREATE TABLE refresh_tokens (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '토큰 ID',
    member_id  BIGINT       NOT NULL COMMENT '회원 ID',
    token_hash VARCHAR(255) NOT NULL COMMENT 'Refresh Token 해시',
    expires_at DATETIME(6)  NOT NULL COMMENT '만료 시각',
    revoked_at DATETIME(6)  NULL     COMMENT '무효화 시각 (로그아웃·탈퇴)',
    created_at DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = 'Refresh Token';

CREATE TABLE meeting_rooms (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회의실 ID',
    name       VARCHAR(100) NOT NULL COMMENT '회의실 이름 (예: 본사 4층 중회의실)',
    capacity   INT          NOT NULL COMMENT '최대 인원',
    created_at DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id)
) COMMENT = '회의실 (오프라인 회의 장소)';

CREATE TABLE meetings (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회의 ID',
    host_id         BIGINT       NOT NULL COMMENT '호스트 회원 ID',
    meeting_room_id BIGINT       NULL     COMMENT '회의실 ID (오프라인, 외부 장소면 NULL)',
    meeting_type    VARCHAR(20)  NOT NULL COMMENT '회의 방식: ONLINE, OFFLINE',
    title           VARCHAR(100) NOT NULL COMMENT '회의명',
    room_code       VARCHAR(50)  NULL     COMMENT '온라인 회의실 입장 코드 (링크에 사용)',
    location        VARCHAR(255) NULL     COMMENT '상세 장소 또는 외부 장소 (선택)',
    start_at        DATETIME(6)  NOT NULL COMMENT '시작 시각',
    end_at          DATETIME(6)  NOT NULL COMMENT '종료 시각',
    agenda          TEXT         NULL     COMMENT '회의 안건 및 메모 (선택)',
    status          VARCHAR(20)  NOT NULL COMMENT '상태: SCHEDULED, IN_PROGRESS, ENDED, CANCELED',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meetings_room_code (room_code),
    FOREIGN KEY (host_id) REFERENCES members (id),
    FOREIGN KEY (meeting_room_id) REFERENCES meeting_rooms (id)
) COMMENT = '회의';

CREATE TABLE meeting_participants (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '참석자 ID',
    meeting_id    BIGINT      NOT NULL COMMENT '회의 ID',
    member_id     BIGINT      NOT NULL COMMENT '회원 ID',
    invite_status VARCHAR(20) NOT NULL COMMENT '초대 상태: PENDING, ACCEPTED, DECLINED',
    created_at    DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_participants (meeting_id, member_id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = '회의 참석자';

CREATE TABLE notifications (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '알림 ID',
    receiver_id BIGINT       NOT NULL COMMENT '받는 회원 ID',
    meeting_id  BIGINT       NULL     COMMENT '관련 회의 ID',
    type        VARCHAR(30)  NOT NULL COMMENT '유형: MEETING_INVITED, MEETING_UPDATED, MEETING_CANCELED, MEETING_REMINDER, MEETING_STARTED, MINUTES_CREATED',
    message     VARCHAR(255) NOT NULL COMMENT '알림 문구',
    read_at     DATETIME(6)  NULL     COMMENT '읽은 시각 (NULL이면 안 읽음)',
    created_at  DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at  DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (receiver_id) REFERENCES members (id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id)
) COMMENT = '알림';

CREATE TABLE recordings (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '녹음 ID',
    meeting_id       BIGINT       NOT NULL COMMENT '회의 ID',
    file_path        VARCHAR(500) NOT NULL COMMENT '저장 위치',
    duration_seconds INT          NULL     COMMENT '길이 (초)',
    created_at       DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id)
) COMMENT = '회의 녹음';

CREATE TABLE transcripts (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '회의 내용 ID',
    meeting_id   BIGINT      NOT NULL COMMENT '회의 ID',
    recording_id BIGINT      NOT NULL COMMENT '녹음 ID',
    status       VARCHAR(20) NOT NULL COMMENT '변환 상태: PROCESSING, DONE, FAILED',
    created_at   DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    FOREIGN KEY (recording_id) REFERENCES recordings (id)
) COMMENT = '회의 내용 (STT 결과)';

CREATE TABLE transcript_segments (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '발화 ID',
    transcript_id BIGINT      NOT NULL COMMENT '회의 내용 ID',
    member_id     BIGINT      NULL     COMMENT '화자로 확인된 회원 ID',
    speaker_label VARCHAR(50) NOT NULL COMMENT '화자 분리 결과 (예: SPEAKER_1)',
    start_ms      INT         NOT NULL COMMENT '시작 위치 (ms)',
    end_ms        INT         NOT NULL COMMENT '끝 위치 (ms)',
    content       TEXT        NOT NULL COMMENT '발화 텍스트',
    created_at    DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (transcript_id) REFERENCES transcripts (id),
    FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = '발화 (화자별 텍스트)';

CREATE TABLE minutes (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '회의록 ID',
    meeting_id     BIGINT      NOT NULL COMMENT '회의 ID',
    status         VARCHAR(20) NOT NULL COMMENT 'AI 생성 상태: GENERATING, DONE, FAILED',
    summary        TEXT        NULL     COMMENT '회의 핵심 요약',
    version        INT         NOT NULL DEFAULT 0 COMMENT '동시 수정 확인용 버전',
    last_editor_id BIGINT      NULL     COMMENT '마지막으로 수정한 회원 ID',
    created_at     DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at     DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_minutes_meeting (meeting_id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    FOREIGN KEY (last_editor_id) REFERENCES members (id)
) COMMENT = '회의록';

CREATE TABLE minutes_decisions (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '결정 사항 ID',
    minutes_id BIGINT       NOT NULL COMMENT '회의록 ID',
    content    VARCHAR(500) NOT NULL COMMENT '결정 사항',
    sort_order INT          NOT NULL COMMENT '표시 순서',
    created_at DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (minutes_id) REFERENCES minutes (id)
) COMMENT = '회의록 주요 결정 사항';

CREATE TABLE minutes_action_items (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '실행 과제 ID',
    minutes_id  BIGINT       NOT NULL COMMENT '회의록 ID',
    content     VARCHAR(500) NOT NULL COMMENT '과제 내용',
    assignee_id BIGINT       NULL     COMMENT '담당자 회원 ID',
    due_date    DATE         NULL     COMMENT '기한',
    sort_order  INT          NOT NULL COMMENT '표시 순서',
    created_at  DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at  DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (minutes_id) REFERENCES minutes (id),
    FOREIGN KEY (assignee_id) REFERENCES members (id)
) COMMENT = '회의록 실행 과제';

CREATE TABLE chat_messages (
    id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '메시지 ID',
    meeting_id BIGINT        NOT NULL COMMENT '회의 ID',
    sender_id  BIGINT        NOT NULL COMMENT '보낸 회원 ID',
    content    VARCHAR(1000) NOT NULL COMMENT '메시지 내용',
    created_at DATETIME(6)   NOT NULL COMMENT '보낸 시각',
    updated_at DATETIME(6)   NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    FOREIGN KEY (sender_id) REFERENCES members (id)
) COMMENT = '채팅 메시지';
```

---

## 6. 정해야 할 것

- **일정 연동:** 화면에 "연동 일정", "저장 시 캘린더 연동"이 있습니다. 앱 안의 캘린더만 쓰는지, 외부 캘린더(예: Google Calendar)와 연동하는지 정해야 합니다. 외부와 연동하면 외부 일정 ID 컬럼이 필요합니다.
- **회의실 목록 관리:** `meeting_rooms`에 회의실을 누가, 어떻게 넣을지 정해야 합니다. 관리 화면이 없으면 초기 데이터로 넣습니다.
- **프로필 필수 항목:** 전화번호와 생일은 개인정보입니다. 화면대로 필수로 받을지 정해야 합니다.
- **녹음 단위:** 회의당 녹음 파일 하나인지, 녹음을 멈췄다 다시 시작하면 여러 개인지 정해야 합니다.
- **호스트의 참석자 행:** 호스트도 `meeting_participants`에 넣을지 정해야 합니다. 넣으면 참석자 목록·권한 조회가 한 테이블로 끝납니다.
- **알림의 보낸 사람:** 화면에 알림마다 보낸 사람 이름이 보입니다. 보낸 회원 컬럼을 둘지, 회의 호스트로 보여 줄지 정해야 합니다.
- **AI 원본 보관:** 회의록을 수정한 뒤에도 AI가 처음 만든 원본을 따로 남길지 정해야 합니다.
- **Refresh Token 저장소:** DB 테이블로 잡았습니다. Redis를 쓰면 이 테이블은 빠집니다.
- **채팅 저장 여부:** 채팅을 저장하지 않고 실시간 전달만 하면 `chat_messages`는 빠집니다.
