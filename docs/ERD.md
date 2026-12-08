# Minty ERD

> **초안입니다.** 노션 WBS(12월 8일 기준)의 기능 목록과 Stitch 화면 설계(로그인, 프로필 입력, 회의 일정 및 목록, 회의 예약, 실시간 회의실, AI 회의록 열람·수정)를 바탕으로 잡았습니다.
> 12월 8일 수정: 사람(회원 → 회의 참여자)과 장소(소속 → 사내 회의실)의 두 겹 구조를 반영했습니다([3절](#두-겹-구조--사람과-장소)).
> 12월 8일 검토 반영: 회의실은 사내 회의실만 두고, 참여자 역할·입장 시각, 탈퇴·초대 취소 규칙, 실행 과제 담당자 이름, 조회 인덱스와 제약 이름을 더했습니다. 남은 결정은 [6절](#6-정해야-할-것)에 있습니다.
> 12월 8일 결정 반영: 소속은 프로필 필수이고, 회원이 목록에서 골라 이메일 도메인이나 가입 코드로 확인합니다. 오프라인 회의도 회의 화면을 쓰므로 모든 회의에 입장 코드를 만듭니다. 탈퇴·재가입, 같은 회의 참여자 확인(API), 시간대(한국 시간)도 정했습니다.
> 팀 검토는 이슈 [#16](https://github.com/7-dwarfs/Minty-be/issues/16)에서 하고, 확정한 뒤 이 문서와 ERDCloud를 함께 고칩니다.
> ERDCloud: <https://www.erdcloud.com/d/7cuTng5TR7pFh6Zmp> (팀원만 열 수 있습니다). ERDCloud의 메모는 모두 이 문서에도 있습니다. "초안" 메모는 이 머리말, "[색상과 배치 안내]"는 [1절](#1-테이블-목록), "[공통 규칙]"은 [4절](#4-공통-규칙), 나머지 메모는 [3절 설계 이유](#3-설계-이유)의 같은 이름 항목입니다.

---

## 1. 테이블 목록

ERDCloud에서는 테이블 색을 WBS 도메인(이슈 라벨과 같음)으로 나눴습니다.

| 색 | 도메인 | 테이블 |
|---|---|---|
| 파랑 | 인증/인가 | `members`, `refresh_tokens`, `organization_verifications` |
| 초록 | 회의 생성 | `organizations`, `meeting_rooms`, `meetings`, `meeting_participants`, `notifications` |
| 주황 | 회의 기록 | `recordings`, `chat_messages` |
| 보라 | 회의 종료 | `transcripts`, `transcript_segments`, `minutes`, `minutes_decisions`, `minutes_action_items` |

배치는 가운데 줄의 `members`(왼쪽)와 `meetings`(오른쪽)가 중심입니다. 가운데 세로줄에는 두 중심을 모두 참조하는 알림·참여자와, 참여자를 거쳐 사람과 이어지는 채팅·회의록을 두었습니다. 한쪽만 참조하는 테이블은 바깥쪽에 두었고, 오른쪽 세로줄은 장소의 두 겹(`organizations` → `meeting_rooms` → `meetings`)입니다. 회원의 소속 확인 기록(`organization_verifications`)은 왼쪽 아래에 두었습니다.

| 테이블 | 내용 | 관련 기능 | 근거 화면 |
|---|---|---|---|
| `members` | 회원(사람의 첫 번째 겹). 소셜 로그인 정보, 프로필, 확인된 소속, 탈퇴 상태 | F-001-001 회원 가입, F-001-002 프로필 생성, F-001-005 회원 탈퇴, F-001-006 프로필 편집 | 로그인, 프로필 입력 |
| `refresh_tokens` | Refresh Token. 로그아웃·탈퇴 때 무효화 | F-001-003 로그인, F-001-004 로그아웃, F-001-005 회원 탈퇴 | 로그인 |
| `organization_verifications` | 소속 확인 기록. 가입 코드를 보낸 이메일, 코드 해시, 만료·확인 시각 | F-001-002 프로필 생성, F-001-006 프로필 편집 | 프로필 입력 |
| `organizations` | 소속(장소의 첫 번째 겹). 회사·기관 이름, 이메일 도메인 | F-001-002 프로필 생성, F-001-006 프로필 편집, F-002-001 예약 기능 | 프로필 입력, 회의 예약 |
| `meeting_rooms` | 사내 회의실(장소의 두 번째 겹). 소속, 이름, 최대 인원 | F-002-001 예약 기능 | 회의 예약, 회의 일정 및 목록 |
| `meetings` | 회의 예약. 방식(온라인·오프라인), 일시, 장소, 입장 코드, 안건, 상태 | F-002-001 예약 기능, F-002-002 일정 연동 기능 | 회의 예약, 회의 일정 및 목록 |
| `meeting_participants` | 회의 참여자(사람의 두 번째 겹). 역할(호스트·참석자), 초대 응답(대기·수락·거절·취소), 입장 시각 | F-002-001 예약 기능, F-002-002 일정 연동 기능, F-003-004 실시간 채팅, F-004-003 회의 기록 열람, F-004-005 회의록 수정 | 회의 예약, 실시간 회의실, 회의 일정 및 목록 |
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
    organizations |o--o{ members : "소속"
    members ||--o{ organization_verifications : "소속 확인"
    organizations ||--o{ organization_verifications : "확인 대상"
    organizations ||--o{ meeting_rooms : "회의실"
    members ||--o{ refresh_tokens : "발급"
    members ||--o{ meetings : "호스트"
    meeting_rooms |o--o{ meetings : "장소"
    meetings ||--o{ meeting_participants : "참여자"
    members ||--o{ meeting_participants : "참여"
    members ||--o{ notifications : "받음"
    meetings |o--o{ notifications : "관련 회의"
    meetings ||--o{ recordings : "녹음"
    recordings ||--o| transcripts : "변환"
    transcripts ||--o{ transcript_segments : "발화"
    meeting_participants |o--o{ transcript_segments : "화자"
    meetings ||--o| minutes : "회의록"
    meeting_participants |o--o{ minutes : "마지막 수정"
    minutes ||--o{ minutes_decisions : "결정 사항"
    minutes ||--o{ minutes_action_items : "실행 과제"
    meeting_participants |o--o{ minutes_action_items : "담당"
    meetings ||--o{ chat_messages : "채팅"
    meeting_participants ||--o{ chat_messages : "보냄"

    organizations {
        bigint id PK
        varchar name UK "회사·기관"
        varchar email_domain UK "소속 확인용"
    }
    members {
        bigint id PK
        bigint organization_id FK "확인된 소속 (프로필 필수)"
        datetime organization_verified_at
        varchar provider "GOOGLE, KAKAO, GITHUB"
        varchar provider_id
        varchar name "프로필 필수"
        varchar email "프로필 필수"
        varchar phone "프로필 필수"
        date birth_date "프로필 필수"
        varchar nickname "선택"
        varchar department "선택"
        varchar job_title "선택"
        varchar profile_image_url
        boolean profile_completed
        varchar status "ACTIVE, WITHDRAWN"
        datetime withdrawn_at
    }
    organization_verifications {
        bigint id PK
        bigint member_id FK
        bigint organization_id FK
        varchar email "코드를 보낸 주소"
        varchar code_hash
        datetime expires_at
        int attempt_count
        datetime verified_at "NULL이면 미확인"
    }
    refresh_tokens {
        bigint id PK
        bigint member_id FK
        varchar token_hash UK
        datetime expires_at
        datetime revoked_at
    }
    meeting_rooms {
        bigint id PK
        bigint organization_id FK
        varchar name "소속 안에서 UNIQUE"
        int capacity
    }
    meetings {
        bigint id PK
        bigint host_id FK
        bigint meeting_room_id FK "사내 회의실, 온라인·외부 장소면 NULL"
        varchar meeting_type "ONLINE, OFFLINE"
        varchar title
        varchar room_code UK "입장 코드 (모든 회의)"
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
        varchar role "HOST, ATTENDEE"
        varchar invite_status "PENDING, ACCEPTED, DECLINED, CANCELED"
        datetime joined_at "NULL이면 입장 안 함"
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
        bigint recording_id FK "녹음당 하나"
        varchar status "PROCESSING, DONE, FAILED"
    }
    transcript_segments {
        bigint id PK
        bigint transcript_id FK
        bigint speaker_id FK "확인된 화자 (참여자)"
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
        bigint last_editor_id FK "참여자"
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
        bigint assignee_id FK "담당 참여자"
        varchar assignee_name "AI가 뽑은 담당자 이름"
        date due_date "기한"
        int sort_order
    }
    chat_messages {
        bigint id PK
        bigint meeting_id FK
        bigint sender_id FK "참여자"
        varchar content
    }
```

---

## 3. 설계 이유

### 읽는 법 — 현실을 테이블로 옮긴 방법

ERDCloud 왼쪽 위의 "[읽는 법]", "[현실 → ERD]" 메모와 같은 내용입니다.

**읽는 법**

- 테이블에 저장되는 행 하나는 현실의 "하나"(회원 한 명, 회의 한 번, 채팅 한 줄)입니다. `id`가 기본 키(PK)이고, 다른 테이블의 `id`를 담는 `…_id` 컬럼(예: `meetings.host_id`)이 외래 키(FK)입니다.
- 관계선 끝의 기호는 세로줄(`|`) = 하나, 동그라미(`o`) = 없을 수도 있음, 세 갈래 발(Mermaid의 `{`) = 여럿입니다. 예: `organizations ||--o{ meeting_rooms`는 "소속 하나에 회의실 0개 이상"입니다. 회의록(회의당 하나)과 회의 내용(녹음당 하나)만 1:0..1이고 나머지는 1:N입니다.
- ERDCloud는 NULL 허용, 기본값, 컬럼 설명(허용 값, UNIQUE 표시)을 기본 화면에 숨깁니다. 보기 설정에서 켜거나 [5절 DDL](#5-ddl)을 보세요.
- 추천 순서: ① `members`·`organizations`(누가) → ② `meetings`·`meeting_rooms`(언제·어디서) → ③ `meeting_participants`(누가 그 회의에) → ④ `recordings`·`transcripts`·`chat_messages`(회의 중) → ⑤ `minutes`(회의 뒤) → ⑥ `notifications`·`refresh_tokens`·`organization_verifications`(서비스를 돌리는 테이블)

**현실을 옮긴 방법**

1. **명사를 모아 테이블로.** 화면과 WBS에 나오는 "것"을 모아 네 종류로 나눴습니다.
   - 오래 남는 것: 사람(`members`), 회사·기관(`organizations`), 회의실(`meeting_rooms`)
   - 일어난 일: 회의 예약(`meetings`), 초대(`meeting_participants`), 녹음(`recordings`), 채팅(`chat_messages`), 알림(`notifications`)
   - 회의가 남긴 결과물: 받아쓴 글(`transcripts` → `transcript_segments`), 회의록(`minutes` → 결정 사항·실행 과제)
   - 현실에는 없지만 서비스에 필요한 것: 로그인 토큰(`refresh_tokens`), 소속 확인 코드(`organization_verifications`)
2. **문장을 관계로.** "소속에는 회의실이 여럿 있다"는 1:N입니다. "회원은 여러 회의에, 회의에는 여러 회원이"는 N:M이라 가운데 테이블 `meeting_participants`로 풉니다. 이 테이블의 한 줄은 "그 회의 속의 그 사람"(출석부 한 줄)이라, 같은 사람도 회의마다 역할·초대 응답·입장 시각이 다릅니다.
3. **하나면 컬럼, 여럿이면 테이블.** 회의록의 핵심 요약은 하나라 컬럼(`summary`)이고, 결정 사항·실행 과제는 개수가 정해지지 않아 따로 테이블을 둡니다. 발화도 같은 이유로 한 줄씩 저장합니다.
4. **지우지 않고 상태로.** 일어난 일은 없던 일이 되지 않습니다. 탈퇴·초대 취소·회의 취소는 행을 지우지 않고 `status`·`invite_status`·`withdrawn_at`으로 남겨, 지난 회의 기록이 깨지지 않게 했습니다.
5. **실물이 없으면 대신할 값으로.** 온라인 회의에는 방이 없어 회의실 대신 입장 코드(`room_code`)로 들어갑니다. 녹음 파일은 파일 저장소에 두고 위치(`file_path`)만 저장합니다. 시각은 한국 시간입니다.
6. **저장하지 않는 것.** 지금 접속 중인 사람, 영상·음성 스트림 같은 실시간 상태는 서버 메모리에서 다루고 DB에 두지 않습니다.

회의 하나의 일생: 예약(`meetings` + 호스트 참여자 행) → 초대(참여자 `PENDING`, 알림) → 수락(`ACCEPTED`) → 시작(`IN_PROGRESS`, `joined_at`, 채팅·녹음) → 종료(`ENDED`) → STT(`transcripts`·발화) → AI 회의록(`minutes`) → 열람·수정(`version`) → PDF 저장

### 두 겹 구조 — 사람과 장소

- **사람: 회원 → 회의 참여자.** `members`는 서비스에 가입한 사람이고, `meeting_participants`는 그 회원이 회의 하나에 초대된 모습입니다. 로그인·알림·회의 예약(`meetings.host_id`)은 회원 단위로, 회의 안의 채팅 보낸 사람·발화자·실행 과제 담당자·회의록 마지막 수정자는 참여자 단위로 기록합니다. 그래서 회의 기록에는 그 회의에 초대된 사람만 남습니다.
- **장소: 소속 → 사내 회의실.** `organizations`는 회사·기관이고, `meeting_rooms`는 그 소속의 사내 회의실(예약 화면의 "회의실 선택" 목록)입니다. 모든 회의는 예약할 때 만들어지는 입장 링크(`room_code`)로 회의 화면에 들어가고, 온라인 회의는 회의실을 고르지 않습니다. 회의 목록의 "장소: 온라인 회의실 A" 같은 온라인 장소 표시는 회의실 행이 아니라 화면에서 만드는 표시입니다.
- **소속은 프로필 필수이고 확인을 거칩니다.** 회원이 프로필에서 목록의 소속을 고르고, 이메일 도메인이나 가입 코드로 확인하면 `members.organization_id`에 연결합니다([회원](#회원-members--로그인프로필-입력-화면)). 스스로 고른 것만으로 다른 회사의 회의실을 예약하지 못하게 하려는 것입니다.
- **회의는 두 겹이 만나는 곳입니다.** 사람은 참여자로, 장소는 아래 셋 중 하나로 정합니다. 사내 회의실 목록은 호스트의 확인된 소속의 회의실입니다. 소속을 확인하지 않은 회원은 프로필이 완성되지 않아 온라인 회의를 포함해 어떤 회의도 예약할 수 없습니다. 오프라인 회의도 회의 화면에서 화면 공유와 녹음을 하고 AI 회의록을 만들므로 모든 회의에 `room_code`가 있습니다. DDL은 아래 조합을 막지 않으므로 API에서 확인합니다.

  | 장소 | `meeting_type` | `meeting_room_id` | `location` | `room_code` |
  |---|---|---|---|---|
  | 온라인 | ONLINE | NULL | NULL | 필수 |
  | 사내 회의실 | OFFLINE | 필수 (호스트 소속의 회의실) | 선택 (상세 장소) | 필수 |
  | 외부 장소 | OFFLINE | NULL | 필수 | 필수 |

- 참여자를 가리키는 컬럼이 같은 회의의 참여자인지(예: 채팅의 `meeting_id`와 보낸 참여자의 회의가 같은지)는 단일 외래 키로는 보장되지 않습니다. 그래서 API에서 확인합니다(12월 8일 결정). WBS의 회의 기록 조회 API도 "참석자만 열람, 아니면 403"으로 API에서 확인합니다. STT·AI 작업과 일괄 저장도 같은 확인을 거치고, 참여자의 `meeting_id`·`member_id`는 만든 뒤 바꾸지 않습니다.

### 회원 (`members`) — 로그인·프로필 입력 화면

- 로그인은 Google·카카오·GitHub 소셜 로그인뿐이라 비밀번호 컬럼이 없습니다. `provider` + `provider_id`를 UNIQUE로 묶어 같은 계정이 두 번 가입되지 않게 합니다.
- 이름·전화번호·생일·이메일·소속은 프로필 필수지만 컬럼은 NULL을 허용합니다. 소셜 로그인 직후에는 비어 있고 "프로필 저장"과 소속 확인 때 채워지기 때문입니다. 필수 검사는 API에서 합니다. 필수 항목을 모두 채우고 소속을 확인하면 `profile_completed`가 true가 되고, false이면 프로필 입력 창을 띄웁니다.
- 화면에는 "소속 정보(선택)"로 되어 있지만 소속은 필수입니다(12월 8일 결정). 회원이 목록에서 고른 소속을 이메일 도메인이나 가입 코드로 확인하면 `organization_id`와 `organization_verified_at`을 채웁니다([소속 확인](#소속-확인-organization_verifications--프로필-입력-화면)). 소속을 확인하지 않은 회원은 회의를 예약할 수 없습니다. 부서(`department`)와 직책(`job_title`)은 입력한 글자 그대로 둡니다(선택).
- 탈퇴해도 행을 지우지 않고 `status`·`withdrawn_at`을 바꿉니다. 지난 회의의 호스트와 참여자 기록(발화, 채팅, 실행 과제)이 깨지지 않게 하려는 것입니다. 대신 탈퇴할 때 한 트랜잭션에서 아래를 처리합니다(12월 8일 결정).
  - 개인정보(이름, 이메일, 전화번호, 생일, 닉네임, 부서·직책, 프로필 이미지)와 소속(`organization_id`, `organization_verified_at`)을 NULL로 비우고, 화면에는 "탈퇴한 회원"으로 표시합니다. 소속 확인 기록(`organization_verifications`)은 이메일이 들어 있어 지웁니다.
  - `provider_id`를 `withdrawn-<회원 ID>`로 바꿉니다. 같은 소셜 계정으로 다시 가입하면 이전 회원을 되살리지 않고 새 회원으로 만듭니다. 지운 개인정보는 되살릴 수 없고, (`provider`, `provider_id`) UNIQUE에 걸리지 않게 하려는 것입니다.
  - 호스트로 잡아 둔 예정된 회의(`SCHEDULED`)는 취소(`CANCELED`)하고 참여자에게 취소 알림을 보냅니다. 호스트는 다른 회원으로 바꾸지 않습니다. 참여자로 초대받은 예정된 회의의 초대는 `CANCELED`로 바꿉니다.
  - Refresh Token은 모두 무효화하고, 탈퇴한 회원은 회의에 입장하거나 기록을 열람할 수 없습니다.

### Refresh Token (`refresh_tokens`)

- 로그아웃·탈퇴 때 토큰을 무효화(`revoked_at`)해야 해서 서버에 저장합니다.
- 토큰 원문 대신 해시(`token_hash`)를 저장합니다. DB가 유출돼도 토큰을 쓸 수 없게 하려는 것입니다. 재발급 때 해시로 찾으므로 UNIQUE입니다.
- Redis에 저장하기로 하면 이 테이블은 빠집니다([6절](#6-정해야-할-것)).

### 소속 확인 (`organization_verifications`) — 프로필 입력 화면

- 회원이 프로필에서 목록의 소속을 고르면 두 방법 중 하나로 확인합니다(12월 8일 결정).
- **이메일 도메인:** 소셜 로그인 제공자가 확인한 이메일의 도메인이 소속의 `email_domain`과 같으면 코드 없이 바로 확인합니다. 이 테이블에는 행을 만들지 않습니다.
- **가입 코드:** 회원이 소속 도메인의 이메일 주소를 입력하면 그 주소로 가입 코드를 보냅니다. 코드 원문 대신 해시(`code_hash`)와 만료 시각(`expires_at`)을 저장하고, 맞는 코드를 입력하면 `verified_at`과 회원의 소속을 채웁니다. 다섯 번 틀리면(`attempt_count`) 그 코드는 쓸 수 없습니다.
- 코드를 다시 보내면 새 행을 만들고 가장 최근 행만 확인합니다. 이메일이 개인정보라 탈퇴하면 그 회원의 행을 지웁니다.
- 이메일 도메인(`organizations.email_domain`)은 소속마다 하나이고 UNIQUE이며 소문자로 저장합니다.

### 회의와 장소 (`meetings`, `meeting_rooms`, `organizations`) — 회의 예약·회의 일정 및 목록 화면

- 예약 화면에서 온라인/오프라인을 먼저 고르므로 `meeting_type`을 둡니다.
- 모든 회의는 예약할 때 입장 링크가 자동으로 만들어집니다. 오프라인 회의도 현장에서 회의 화면을 열어 화면 공유와 녹음을 하고 AI 회의록을 만들기 때문입니다(12월 8일 결정). 링크에 쓸 `room_code`는 필수이고 UNIQUE입니다. 온라인 회의는 회의실을 고르지 않습니다.
- "회의실 선택" 목록에 이름과 최대 인원이 있어 사내 회의실을 `meeting_rooms`로 분리했습니다. 회의실은 소속 아래에 있고(`organization_id`), 이름은 소속 안에서 UNIQUE입니다. "외부 장소 직접 입력"이면 `meeting_room_id`는 NULL이고 `location`에 적습니다. 장소별로 채우는 컬럼은 [두 겹 구조](#두-겹-구조--사람과-장소)의 표와 같습니다.
- 같은 회의실·같은 시간의 중복 예약은 UNIQUE로 막을 수 없습니다. 예약 트랜잭션에서 회의실 행을 먼저 잠그고(`SELECT … FOR UPDATE`) 시간이 겹치는 예약이 있는지 확인한 뒤 저장해, 동시에 들어온 예약이 둘 다 저장되지 않게 합니다.
- 소속 이름(`organizations.name`)은 UNIQUE로 둬 같은 소속이 두 번 생기지 않게 합니다. 소속 확인에 쓰는 이메일 도메인(`email_domain`)도 UNIQUE입니다.
- 화면은 일자 + 시작 시간 + 종료 시간으로 받지만, 저장은 `start_at`·`end_at` 두 개(한국 시간)로 합칩니다. 기간 조회와 일정 겹침 검사가 쉬워집니다.
- `status`는 목록 화면의 필터(진행 중·예정됨)와 WBS의 취소를 따릅니다. "AI 요약 완료"는 회의록(`minutes`)의 `status`로 판단합니다.
- `agenda`는 "회의 안건 및 메모(선택)"입니다.

### 회의 참여자 (`meeting_participants`) — 회의 예약 화면의 "참석자 초대", 실시간 회의실의 "참여자"

- 회원과 회의는 다대다(N:M)라 이 테이블로 풉니다. 초대할 때 행을 만들고, (`meeting_id`, `member_id`)를 UNIQUE로 묶어 같은 사람을 두 번 초대하지 않게 합니다.
- `role`은 호스트(HOST)와 참석자(ATTENDEE)입니다. 호스트도 채팅·발화·회의록 수정을 하므로 참여자 행이 있어야 합니다. 회의 예약과 호스트의 참여자 행(`role` = HOST, `invite_status` = ACCEPTED)은 한 트랜잭션에서 만듭니다. `meetings.host_id`는 예약한 회원입니다.
- `invite_status`는 WBS의 초대 응답(대기·수락·거절)에 초대 취소(CANCELED)를 더한 것입니다. 캘린더에 어떤 회의를 보여 줄지도 이 값으로 정합니다.
- 기록(채팅, 발화, 실행 과제, 회의록 수정)이 참여자 행을 참조하므로 참여자 행은 지우지 않습니다. 초대를 취소하면 `invite_status`를 CANCELED로 바꾸고, 다시 초대하면 같은 행을 PENDING으로 되돌립니다.
- `joined_at`은 처음 입장한 시각입니다. 초대받은 사람과 실제로 들어온 사람을 나눌 수 있어, 끝난 회의의 참석자 수를 셀 수 있습니다.
- 입장·회의록 열람·수정 권한은 `role`과 `invite_status`로 정합니다. 어느 상태까지 허용할지는 [6절](#6-정해야-할-것)에서 정합니다.
- 회의 중 "시청 중" 같은 접속 상태는 실시간 정보라 DB에 저장하지 않습니다.

### 알림 (`notifications`) — 회의 일정 및 목록 화면의 "회의 알림"

- 알림 목록과 "읽지 않음" 개수를 보여 주기 위한 테이블입니다.
- 읽음 여부는 true/false 대신 `read_at`(읽은 시각)으로 둡니다. NULL이면 안 읽음이고, 언제 읽었는지도 남습니다.
- `type`은 화면의 알림(초대 도착, 회의 시작, AI 회의록 생성, 시작 15분 전 알림)과 WBS의 예약 수정·취소 알림을 모은 것입니다.
- `meeting_id`는 NULL을 허용합니다. 회의와 관계없는 알림이 생겨도 같은 테이블을 쓰기 위해서입니다.

### 녹음과 회의 내용 (`recordings` → `transcripts` → `transcript_segments`) — 실시간 회의실·AI 회의록 화면

- 실시간 회의실은 주최자가 음성·화면을 송출하고 녹음합니다. 녹음 파일은 파일 저장소에 두고 DB에는 위치(`file_path`)만 저장합니다.
- 녹음을 텍스트로 바꾸는(STT) 작업은 오래 걸리고 실패할 수 있어 `transcripts.status`로 진행 상태를 따로 둡니다.
- 회의 내용은 녹음 하나에 하나입니다(`transcripts.recording_id` UNIQUE). STT를 다시 하면 같은 행을 덮어씁니다. 회의는 녹음(`recordings.meeting_id`)을 거쳐 찾습니다. 회의 ID를 회의 내용에도 두면 녹음의 회의와 어긋날 수 있어 두지 않았습니다.
- AI 회의록 화면의 "회의 대화 전문"은 발화마다 화자 이름과 경과 시간(예: 00:02:14)을 보여 주고 키워드로 검색합니다. 그래서 회의 내용을 한 덩어리가 아니라 발화 단위(`transcript_segments`)로 저장합니다.
- `speaker_label`은 화자 분리 결과(SPEAKER_1 등)이고, 누구인지 확인되면 그 회의의 참여자(`speaker_id`)를 채웁니다.

### 회의록 (`minutes`, `minutes_decisions`, `minutes_action_items`) — AI 회의록 열람·수정 화면

- 화면의 "표준 회의록 템플릿"이 1. 핵심 요약, 2. 주요 결정 사항, 3. 실행 과제(과제 내용·담당자·기한)로 나뉘어 있어 본문 하나가 아니라 항목별로 저장합니다. 목록 화면의 "핵심 결정 3건 · 실행 과제 4건"도 바로 셀 수 있습니다.
- 요약은 회의록마다 하나라 `minutes.summary`에, 결정 사항과 실행 과제는 개수가 정해져 있지 않아 별도 테이블(1:N)에 둡니다. `sort_order`로 화면 순서를 지킵니다.
- 실행 과제의 담당자는 이 회의의 참여자(`assignee_id`), 기한은 날짜(`due_date`)입니다. AI는 담당자를 이름 글자로 뽑으므로 그 이름을 `assignee_name`에 함께 남깁니다. 참여자와 연결되지 않거나 담당자가 없으면 `assignee_id`는 NULL입니다.
- 회의 하나에 회의록은 하나입니다(`meeting_id` UNIQUE). `status`로 "AI 요약 완료" 배지를 표시합니다.
- 여러 참여자가 함께 수정할 수 있어 `version`으로 동시 수정 충돌을 막습니다(낙관적 잠금). 결정 사항·실행 과제만 고쳐도 같은 트랜잭션에서 `minutes`의 `version`을 확인·증가하고 `last_editor_id`를 바꿉니다. "수정됨 (이름)" 표시는 `last_editor_id`(참여자)로 합니다.

### 채팅 (`chat_messages`) — 실시간 회의실 화면

- 화면에 보낸 사람, 보낸 시각, 내용이 보여 그대로 저장합니다. 보낸 사람(`sender_id`)은 이 회의의 참여자입니다.
- 회의가 끝난 뒤에도 회의 기록으로 볼 수 있게 남깁니다. 채팅을 저장하지 않고 실시간 전달만 하기로 하면 이 테이블은 빠집니다([6절](#6-정해야-할-것)).

---

## 4. 공통 규칙

[코드 컨벤션](https://github.com/7-dwarfs/Minty-be/issues/6) 초안의 DB 규칙을 따랐습니다.

- 테이블 이름은 snake_case 복수형, 컬럼 이름은 snake_case입니다.
- id는 `BIGINT AUTO_INCREMENT`, 시각은 `DATETIME(6)`입니다. 모든 테이블에 `created_at`, `updated_at`이 있습니다.
- 시각은 한국 시간(Asia/Seoul)으로 저장합니다(12월 8일 결정). `DATETIME(6)`은 시간대를 저장하지 않으므로 서버(JVM), DB 연결, JSON 변환의 시간대를 모두 Asia/Seoul로 맞추고, Java에서는 `LocalDateTime`을 씁니다. `application.example.yaml`의 DB 주소에는 이미 `serverTimezone=Asia/Seoul`이 있습니다.
- 상태·유형(enum)은 순서 번호가 아니라 이름 문자열(`VARCHAR`)로 저장합니다. 순서 번호로 저장하면 enum 순서를 바꿀 때 기존 데이터의 의미가 틀어집니다. 허용하는 값은 컬럼 설명에 적었습니다.
- 외래 키는 `ON DELETE` 옵션을 두지 않아, 참조하는 행이 있으면 상위 행을 지울 수 없습니다. 그래서 회원은 탈퇴 상태로, 참여자는 초대 취소(`CANCELED`)로 바꾸고 행은 지우지 않습니다.
- 외래 키 이름은 `fk_<테이블>_<컬럼>`, UNIQUE는 `uk_`, 조회 인덱스는 `idx_`로 시작합니다.
- ERDCloud에는 UNIQUE와 인덱스가 보이지 않아 컬럼 주석에 적습니다. 컬럼 하나의 UNIQUE는 주석 끝에 `, UNIQUE`, 여러 컬럼의 UNIQUE는 `(…와 함께 UNIQUE)`로 적습니다. 관계선은 회의록(회의당 하나)과 회의 내용(녹음당 하나)만 1:0..1이고 나머지는 1:N입니다.
- 회의 안의 활동을 기록하는 컬럼(`sender_id`, `speaker_id`, `assignee_id`, `last_editor_id`)은 회원이 아니라 참여자를 가리킵니다. 주석에 "참여자 ID"라고 적어 구분합니다.
- 조회 인덱스(`idx_…`)는 화면의 조회(회의실 중복 예약, 내 일정, 알림 목록, 채팅·발화·회의록 항목 순서, 가장 최근 소속 확인)를 보고 넣은 초안입니다. 구현할 때 실제 쿼리를 `EXPLAIN`으로 확인합니다. 외래 키 컬럼에는 MySQL(InnoDB)이 인덱스를 자동으로 만듭니다.
- 문자 집합은 MySQL 8 기본값(`utf8mb4`, `utf8mb4_0900_ai_ci`)이라 문자열 비교와 UNIQUE가 대소문자를 구분하지 않습니다. 그래서 `room_code`와 소속 이메일 도메인은 소문자로만 저장하고, 소속 이름은 앞뒤 공백을 지우고 저장합니다.
- ERDCloud에서는 타입마다 도메인(`bigint`, `var50`, `datetime6`, `date` 등)을 만들어 컬럼에 연결했습니다. 관계로 나중에 추가한 외래 키 컬럼은 ERDCloud 표의 아래쪽에 보여, 컬럼 순서가 아래 DDL과 조금 다릅니다.

---

## 5. DDL

MySQL 8 기준입니다. 로컬 MySQL 8.0의 빈 데이터베이스에서 실행해 테이블 15개와 외래 키 22개가 만들어지는 것을 확인했고, ERDCloud의 테이블·컬럼·외래 키와 비교해 차이가 없음을 확인했습니다.

```sql
CREATE TABLE organizations (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '소속 ID',
    name         VARCHAR(100) NOT NULL COMMENT '소속 이름 (회사·기관, UNIQUE)',
    email_domain VARCHAR(100) NOT NULL COMMENT '소속 이메일 도메인 (예: example.com, 소문자, 소속 확인에 사용, UNIQUE)',
    created_at   DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_organizations_name (name),
    UNIQUE KEY uk_organizations_email_domain (email_domain)
) COMMENT = '소속 (장소의 첫 번째 겹)';

CREATE TABLE members (
    id                       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 ID',
    provider                 VARCHAR(20)  NOT NULL COMMENT 'OAuth 제공자: GOOGLE, KAKAO, GITHUB',
    provider_id              VARCHAR(100) NOT NULL COMMENT '제공자의 사용자 ID (provider와 함께 UNIQUE, 탈퇴하면 withdrawn-회원ID로 바꿈)',
    name                     VARCHAR(50)  NULL     COMMENT '이름 (프로필 필수)',
    email                    VARCHAR(255) NULL     COMMENT '이메일 (프로필 필수)',
    phone                    VARCHAR(20)  NULL     COMMENT '전화번호 (프로필 필수)',
    birth_date               DATE         NULL     COMMENT '생일 (프로필 필수)',
    nickname                 VARCHAR(50)  NULL     COMMENT '닉네임 (선택)',
    organization_id          BIGINT       NULL     COMMENT '확인된 소속 ID (프로필 필수, 이메일 도메인·가입 코드로 확인한 뒤 연결)',
    organization_verified_at DATETIME(6)  NULL     COMMENT '소속 확인 시각',
    department               VARCHAR(50)  NULL     COMMENT '부서 (선택)',
    job_title                VARCHAR(50)  NULL     COMMENT '직책 (선택)',
    profile_image_url        VARCHAR(500) NULL     COMMENT '프로필 이미지 주소',
    profile_completed        BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '프로필 생성 여부',
    status                   VARCHAR(20)  NOT NULL COMMENT '상태: ACTIVE, WITHDRAWN',
    withdrawn_at             DATETIME(6)  NULL     COMMENT '탈퇴 시각',
    created_at               DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at               DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_members_provider (provider, provider_id),
    CONSTRAINT fk_members_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id)
) COMMENT = '회원 (사람의 첫 번째 겹)';

CREATE TABLE organization_verifications (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '소속 확인 ID',
    member_id       BIGINT       NOT NULL COMMENT '확인을 요청한 회원 ID',
    organization_id BIGINT       NOT NULL COMMENT '확인하려는 소속 ID',
    email           VARCHAR(255) NOT NULL COMMENT '가입 코드를 보낸 이메일 (소속 도메인 주소)',
    code_hash       VARCHAR(255) NOT NULL COMMENT '가입 코드 해시',
    expires_at      DATETIME(6)  NOT NULL COMMENT '코드 만료 시각',
    attempt_count   INT          NOT NULL DEFAULT 0 COMMENT '코드를 틀린 횟수 (5번이면 코드 무효)',
    verified_at     DATETIME(6)  NULL     COMMENT '확인 시각 (NULL이면 미확인)',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_organization_verifications_member_created (member_id, created_at),
    CONSTRAINT fk_organization_verifications_member_id FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_organization_verifications_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id)
) COMMENT = '소속 확인 (가입 코드)';

CREATE TABLE refresh_tokens (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '토큰 ID',
    member_id  BIGINT       NOT NULL COMMENT '회원 ID',
    token_hash VARCHAR(255) NOT NULL COMMENT 'Refresh Token 해시, UNIQUE',
    expires_at DATETIME(6)  NOT NULL COMMENT '만료 시각',
    revoked_at DATETIME(6)  NULL     COMMENT '무효화 시각 (로그아웃·탈퇴)',
    created_at DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_refresh_tokens_token_hash (token_hash),
    CONSTRAINT fk_refresh_tokens_member_id FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = 'Refresh Token';

CREATE TABLE meeting_rooms (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회의실 ID',
    organization_id BIGINT       NOT NULL COMMENT '소속 ID',
    name            VARCHAR(100) NOT NULL COMMENT '회의실 이름 (예: 본사 4층 중회의실, 소속 안에서 UNIQUE)',
    capacity        INT          NOT NULL COMMENT '최대 인원',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_rooms_name (organization_id, name),
    CONSTRAINT fk_meeting_rooms_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id)
) COMMENT = '사내 회의실 (장소의 두 번째 겹)';

CREATE TABLE meetings (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회의 ID',
    host_id         BIGINT       NOT NULL COMMENT '호스트 회원 ID',
    meeting_room_id BIGINT       NULL     COMMENT '사내 회의실 ID (사내 회의실을 고른 오프라인 회의만, 온라인·외부 장소면 NULL)',
    meeting_type    VARCHAR(20)  NOT NULL COMMENT '회의 방식: ONLINE, OFFLINE',
    title           VARCHAR(100) NOT NULL COMMENT '회의명',
    room_code       VARCHAR(50)  NOT NULL COMMENT '회의 화면 입장 코드 (링크에 사용, 모든 회의에 만듦, 소문자, UNIQUE)',
    location        VARCHAR(255) NULL     COMMENT '상세 장소 또는 외부 장소 (선택)',
    start_at        DATETIME(6)  NOT NULL COMMENT '시작 시각',
    end_at          DATETIME(6)  NOT NULL COMMENT '종료 시각',
    agenda          TEXT         NULL     COMMENT '회의 안건 및 메모 (선택)',
    status          VARCHAR(20)  NOT NULL COMMENT '상태: SCHEDULED, IN_PROGRESS, ENDED, CANCELED',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meetings_room_code (room_code),
    KEY idx_meetings_room_start (meeting_room_id, start_at),
    KEY idx_meetings_host_start (host_id, start_at),
    CONSTRAINT fk_meetings_host_id FOREIGN KEY (host_id) REFERENCES members (id),
    CONSTRAINT fk_meetings_meeting_room_id FOREIGN KEY (meeting_room_id) REFERENCES meeting_rooms (id)
) COMMENT = '회의';

CREATE TABLE meeting_participants (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '참여자 ID',
    meeting_id    BIGINT      NOT NULL COMMENT '회의 ID',
    member_id     BIGINT      NOT NULL COMMENT '회원 ID (회의 안에서 UNIQUE)',
    role          VARCHAR(20) NOT NULL COMMENT '역할: HOST, ATTENDEE',
    invite_status VARCHAR(20) NOT NULL COMMENT '초대 상태: PENDING, ACCEPTED, DECLINED, CANCELED (호스트는 ACCEPTED)',
    joined_at     DATETIME(6) NULL     COMMENT '처음 입장한 시각 (NULL이면 입장 안 함)',
    created_at    DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_participants (meeting_id, member_id),
    CONSTRAINT fk_meeting_participants_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    CONSTRAINT fk_meeting_participants_member_id FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = '회의 참여자 (사람의 두 번째 겹)';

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
    KEY idx_notifications_receiver_created (receiver_id, created_at),
    CONSTRAINT fk_notifications_receiver_id FOREIGN KEY (receiver_id) REFERENCES members (id),
    CONSTRAINT fk_notifications_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id)
) COMMENT = '알림';

CREATE TABLE recordings (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '녹음 ID',
    meeting_id       BIGINT       NOT NULL COMMENT '회의 ID',
    file_path        VARCHAR(500) NOT NULL COMMENT '저장 위치',
    duration_seconds INT          NULL     COMMENT '길이 (초)',
    created_at       DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    CONSTRAINT fk_recordings_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id)
) COMMENT = '회의 녹음';

CREATE TABLE transcripts (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '회의 내용 ID',
    recording_id BIGINT      NOT NULL COMMENT '녹음 ID, UNIQUE',
    status       VARCHAR(20) NOT NULL COMMENT '변환 상태: PROCESSING, DONE, FAILED',
    created_at   DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_transcripts_recording (recording_id),
    CONSTRAINT fk_transcripts_recording_id FOREIGN KEY (recording_id) REFERENCES recordings (id)
) COMMENT = '회의 내용 (STT 결과)';

CREATE TABLE transcript_segments (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '발화 ID',
    transcript_id BIGINT      NOT NULL COMMENT '회의 내용 ID',
    speaker_id    BIGINT      NULL     COMMENT '화자로 확인된 참여자 ID',
    speaker_label VARCHAR(50) NOT NULL COMMENT '화자 분리 결과 (예: SPEAKER_1)',
    start_ms      INT         NOT NULL COMMENT '시작 위치 (ms)',
    end_ms        INT         NOT NULL COMMENT '끝 위치 (ms)',
    content       TEXT        NOT NULL COMMENT '발화 텍스트',
    created_at    DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_transcript_segments_start (transcript_id, start_ms),
    CONSTRAINT fk_transcript_segments_transcript_id FOREIGN KEY (transcript_id) REFERENCES transcripts (id),
    CONSTRAINT fk_transcript_segments_speaker_id FOREIGN KEY (speaker_id) REFERENCES meeting_participants (id)
) COMMENT = '발화 (화자별 텍스트)';

CREATE TABLE minutes (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '회의록 ID',
    meeting_id     BIGINT      NOT NULL COMMENT '회의 ID, UNIQUE',
    status         VARCHAR(20) NOT NULL COMMENT 'AI 생성 상태: GENERATING, DONE, FAILED',
    summary        TEXT        NULL     COMMENT '회의 핵심 요약',
    version        INT         NOT NULL DEFAULT 0 COMMENT '동시 수정 확인용 버전',
    last_editor_id BIGINT      NULL     COMMENT '마지막으로 수정한 참여자 ID',
    created_at     DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at     DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_minutes_meeting (meeting_id),
    CONSTRAINT fk_minutes_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    CONSTRAINT fk_minutes_last_editor_id FOREIGN KEY (last_editor_id) REFERENCES meeting_participants (id)
) COMMENT = '회의록';

CREATE TABLE minutes_decisions (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '결정 사항 ID',
    minutes_id BIGINT       NOT NULL COMMENT '회의록 ID',
    content    VARCHAR(500) NOT NULL COMMENT '결정 사항',
    sort_order INT          NOT NULL COMMENT '표시 순서',
    created_at DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_minutes_decisions_order (minutes_id, sort_order),
    CONSTRAINT fk_minutes_decisions_minutes_id FOREIGN KEY (minutes_id) REFERENCES minutes (id)
) COMMENT = '회의록 주요 결정 사항';

CREATE TABLE minutes_action_items (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '실행 과제 ID',
    minutes_id    BIGINT       NOT NULL COMMENT '회의록 ID',
    content       VARCHAR(500) NOT NULL COMMENT '과제 내용',
    assignee_id   BIGINT       NULL     COMMENT '담당 참여자 ID',
    assignee_name VARCHAR(50)  NULL     COMMENT '담당자 이름 (AI가 뽑은 글자, 참여자와 연결되지 않아도 남김)',
    due_date      DATE         NULL     COMMENT '기한',
    sort_order    INT          NOT NULL COMMENT '표시 순서',
    created_at    DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_minutes_action_items_order (minutes_id, sort_order),
    CONSTRAINT fk_minutes_action_items_minutes_id FOREIGN KEY (minutes_id) REFERENCES minutes (id),
    CONSTRAINT fk_minutes_action_items_assignee_id FOREIGN KEY (assignee_id) REFERENCES meeting_participants (id)
) COMMENT = '회의록 실행 과제';

CREATE TABLE chat_messages (
    id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '메시지 ID',
    meeting_id BIGINT        NOT NULL COMMENT '회의 ID',
    sender_id  BIGINT        NOT NULL COMMENT '보낸 참여자 ID',
    content    VARCHAR(1000) NOT NULL COMMENT '메시지 내용',
    created_at DATETIME(6)   NOT NULL COMMENT '보낸 시각',
    updated_at DATETIME(6)   NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_chat_messages_meeting_created (meeting_id, created_at),
    CONSTRAINT fk_chat_messages_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    CONSTRAINT fk_chat_messages_sender_id FOREIGN KEY (sender_id) REFERENCES meeting_participants (id)
) COMMENT = '채팅 메시지';
```

---

## 6. 정해야 할 것

12월 8일 검토에서 나온 질문을 더했습니다. "제안"은 지금 ERD가 따르는 안이고, 팀이 다르게 정하면 ERD를 고칩니다. 같은 날 정한 소속 확인, 오프라인 회의의 회의 화면, 탈퇴·재가입, 같은 회의 참여자 확인, 시간대는 3·4절로 옮겼습니다.

### 회원과 소속

- **소속 데이터:** 소속, 이메일 도메인, 사내 회의실을 누가 넣을지 정해야 합니다. 제안: 관리 화면이 없으므로 초기 데이터로 넣습니다.
- **가입 코드:** 코드의 유효 시간과 다시 보내기 제한을 정해야 합니다. 제안: 6자리 숫자, 10분, 1분에 한 번만 다시 보내기입니다.
- **소속 확인 전 초대:** 소속을 확인하지 않아 프로필이 완성되지 않은 회원을 초대할 수 있는지 정해야 합니다. 제안: 초대는 할 수 있고, 입장과 열람은 프로필을 완성한 뒤에 합니다.
- **소속 변경:** 회원이 다른 소속을 다시 확인하면 이전 소속의 사내 회의실에 잡아 둔 예정된 회의를 어떻게 할지 정해야 합니다.
- **여러 소속:** 지금은 회원 하나에 확인된 소속 하나, 소속 하나에 이메일 도메인 하나입니다. 여러 소속이나 여러 도메인이 필요한지 정해야 합니다.
- **다른 소속 초대:** 다른 소속의 회원을 참여자로 초대할 수 있는지 정해야 합니다. 사내 회의실은 호스트 소속 것만 고릅니다.
- **소속·회의실 폐쇄:** 지난 예약이 참조하므로 행을 지울 수 없습니다. 비활성화 컬럼(예: `status`)을 둘지 정해야 합니다.
- **프로필 필수 항목:** 전화번호와 생일은 개인정보입니다. 화면대로 필수로 받을지 정해야 합니다.

### 회의와 참여자

- **참여자 권한:** 초대 상태별로 입장·회의록 열람·수정을 허용할지 정해야 합니다. 제안: 호스트와 수락(ACCEPTED)한 참여자만 허용하고, 대기·거절·취소와 탈퇴한 회원은 허용하지 않습니다.
- **링크로 입장:** 초대받지 않은 회원이 입장 링크만으로 들어올 수 있는지 정해야 합니다. 제안: 초대받은 회원만 입장합니다. 허용하면 입장할 때 참여자 행을 만듭니다.
- **참석자 수:** 화면의 "참석자 N명"이 초대 인원인지 실제 입장 인원인지 정해야 합니다. 제안: 예정된 회의는 호스트와 수락한 참여자, 끝난 회의는 입장한(`joined_at`) 참여자입니다.
- **회의실 수용 인원:** `capacity`를 초대 수, 수락 수, 동시 접속 수 중 무엇으로 셀지 정해야 합니다. 제안: 호스트를 포함한 수락 인원입니다.
- **일정 연동:** 화면에 "연동 일정", "저장 시 캘린더 연동"이 있습니다. 앱 안의 캘린더만 쓰는지, 외부 캘린더(예: Google Calendar)와 연동하는지 정해야 합니다. 외부와 연동하면 외부 일정 ID 컬럼이 필요합니다.
- **알림의 보낸 사람:** 화면에 알림마다 보낸 사람 이름이 보입니다. 보낸 회원 컬럼을 둘지, 회의 호스트로 보여 줄지 정해야 합니다.

### 기록과 회의록

- **녹음 단위:** 회의당 녹음 파일 하나인지, 녹음을 멈췄다 다시 시작하면 여러 개인지 정해야 합니다. 여러 개면 발화의 경과 시간을 어느 녹음 기준으로 보여 줄지도 정해야 합니다.
- **STT 다시 하기:** 지금은 녹음 하나에 회의 내용 하나이고 다시 변환하면 덮어씁니다. 이전 결과를 남겨야 하면 `transcripts.recording_id`의 UNIQUE를 풉니다.
- **실행 과제 담당자:** 지금은 그 회의의 참여자만 담당자로 연결하고, 연결되지 않으면 이름(`assignee_name`)만 남깁니다. 회의에 없던 회원을 담당자로 연결해야 하면 회원을 가리키는 컬럼이 필요합니다.
- **AI 원본 보관:** 회의록을 수정한 뒤에도 AI가 처음 만든 원본을 따로 남길지 정해야 합니다.
- **채팅 저장 여부:** 채팅을 저장하지 않고 실시간 전달만 하면 `chat_messages`는 빠집니다.

### DB 규칙

- **CHECK 제약:** `end_at > start_at`, `capacity > 0`, `end_ms >= start_ms` 같은 값 규칙을 DB의 CHECK로도 둘지, JPA·API 검사로만 둘지 정해야 합니다.
- **Refresh Token 저장소:** DB 테이블로 잡았습니다. Redis를 쓰면 이 테이블은 빠집니다.
