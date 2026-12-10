# Minty ERD

> **초안입니다.** 노션 WBS(12월 8일 기준)의 기능 목록과 Stitch 화면 설계(로그인, 프로필 입력, 회의 일정 및 목록, 회의 예약, 실시간 회의실, AI 회의록 열람·수정)를 바탕으로 잡았습니다.
> 12월 8일 수정: 사람(회원 → 회의 참여자)과 장소(소속 → 사내 회의실)의 두 겹 구조를 반영했습니다([3절](#두-겹-구조--사람과-장소)).
> 12월 8일 검토 반영: 회의실은 사내 회의실만 두고, 참여자 역할·입장 시각, 탈퇴·초대 취소 규칙, 실행 과제 담당자 이름, 조회 인덱스와 제약 이름을 더했습니다. 남은 결정은 [6절](#6-정해야-할-것)에 있습니다.
> 12월 8일 결정 반영: 소속은 프로필 필수이고, 회원이 목록에서 골라 이메일 도메인이나 가입 코드로 확인합니다. 오프라인 회의도 회의 화면을 쓰므로 모든 회의에 입장 코드를 만듭니다. 탈퇴·재가입, 같은 회의 참여자 확인(API), 시간대(한국 시간)도 정했습니다. 소속 확인과 입장 코드는 12월 9일 변경 2에서 없앴습니다.
> 12월 9일 변경: 회의록을 Notion·Google Docs 같은 문서 캔버스로 바꿨습니다. `minutes.summary`를 문서 JSON(`content`)으로 바꾸고, 결정 사항·실행 과제 테이블을 없애고, 수정 기록(`minutes_revisions`)과 의견(`minutes_comments`) 테이블을 더했습니다([3절](#회의록-minutes-minutes_revisions-minutes_comments--ai-회의록-열람수정-화면)).
> 12월 9일 변경 2: 회의는 모두 한 장소에 모이는 현장 회의입니다. 회의 방식(`meeting_type`)과 입장 코드(`room_code`)를 없애고, 장소는 사내 회의실이나 외부 장소 중 하나로, 최대 참여 인원(`max_participants`)을 더했습니다. 소속은 회원이 목록에서 고르고 소속 확인(`organization_verifications`, 이메일 도메인)은 없앴습니다. 부서는 소속의 부서 목록(`departments`)에서 고릅니다. 소속 관리자 승인과 외부 장소 지도 정보는 회색 "다음 단계" 테이블로만 그렸습니다([3절](#소속-관리와-지도-정보-다음-단계--회색-테이블)).
> 12월 9일 변경 3: F-004-002(AI 회의록) 담당 요청으로 회의록 요약 상태(`minutes.status`)를 `PENDING`(대기)·`PROCESSING`(요약 중)·`COMPLETED`(요약·저장 완료)·`FAILED`(실패)로 바꿨습니다([3절](#회의록-minutes-minutes_revisions-minutes_comments--ai-회의록-열람수정-화면)).
> 12월 9일 변경 4: F-004-005(회의록 수정) 규칙에 따라 회의록 배포(`minutes.published_at`·`published_by_id`)와 기록 전 수정(`minutes.unrecorded_since`)을 더했습니다. 수정 기록은 저장할 때마다가 아니라 편집을 마칠 때 남깁니다([3절](#회의록-minutes-minutes_revisions-minutes_comments--ai-회의록-열람수정-화면)).
> 12월 10일 변경: 팀 Figma 최종본(12월 10일 아침)을 기준으로 외부 장소 상세 안내(`location_detail`)와 일정 색(`event_color`)을 더했습니다([3절](#회의와-장소-meetings-meeting_rooms-organizations--회의-예약회의-일정-및-목록-화면)). 회의록 실패 시각(`failed_at`)을 더했습니다([3절](#회의록-minutes-minutes_revisions-minutes_comments--ai-회의록-열람수정-화면)). 알림에 회의록 수정·배포 유형과 보낸 회원(`actor_id`)을 더하고 시작 15분 전 알림은 뺐습니다([3절](#알림-notifications--회의-일정-및-목록-화면의-회의-알림)). 생일은 프로필 필수에서 선택으로 바꿨습니다([3절](#회원-members--로그인프로필-입력-화면)). 지도 정보 승격과 남은 화면 차이는 [6절](#6-정해야-할-것)에서 정합니다.
> 12월 10일 변경 2: 팀 Figma 최종본(12월 10일 오후)과 팀 결정을 반영했습니다. AI 한줄 요약(`minutes.one_line_summary`)과 프로필 사진 표시 설정(`members.show_profile_image`)을 더했고, 프로필 사진은 파일을 저장하지 않고 OAuth 제공자가 준 사진 주소만 저장합니다. 로그인 제공자에서 GOOGLE을 뺐습니다. 회의록 수정 알림(`MINUTES_UPDATED`)은 보내지 않기로 해 뺐고 다른 알림은 그대로입니다. 최종 화면에 의견 해결 표시가 없어 의견의 해결 컬럼(`status`·`resolved_by_id`·`resolved_at`)을 뺐습니다([3절](#회의록-minutes-minutes_revisions-minutes_comments--ai-회의록-열람수정-화면)).
> 12월 10일 변경 3: 회의에서는 물리적인 공간에서 호스트만 발언하고, 다른 사람이 나와 발표를 이어가도 사람을 나누어 받아쓰지 않습니다. 그래서 회의 내용은 음성을 텍스트로 바꾸는 것(STT)까지만 MVP로 두고, 발화의 화자 컬럼(`transcript_segments.speaker_label`·`speaker_id`)과 참여자로 가는 외래 키를 뺐습니다. 화자 구분은 고도화 기능으로, 회색 테이블(`transcript_segment_speakers`)로 옮겼습니다([3절](#녹음과-회의-내용-recordings--transcripts--transcript_segments--실시간-회의실ai-회의록-화면)).
> 12월 10일 변경 4: 프로필 사진은 OAuth 제공자에서 가져오는 방식만 두기로 해 사진 표시 설정(`members.show_profile_image`)을 뺐습니다. 회색은 고도화(다음 단계) 기능을 색으로만 구분하고 관계(외래 키)는 다른 테이블처럼 그려 두기로 해, `transcript_segment_speakers`도 발화(`transcript_segments`)와 참여자(`meeting_participants`)에 연결했습니다([5절](#5-ddl)).
> 팀 검토는 이슈 [#16](https://github.com/7-dwarfs/Minty-be/issues/16)에서 하고, 확정한 뒤 이 문서와 ERDCloud를 함께 고칩니다.
> ERDCloud: <https://www.erdcloud.com/d/7cuTng5TR7pFh6Zmp> (팀원만 열 수 있습니다). ERDCloud의 메모는 배치 설명을 빼고 모두 이 문서에도 있습니다(테이블 위치는 ERDCloud에서 봅니다). "히스토리" 메모는 이 머리말, "[색상과 배치 안내]"는 [1절](#1-테이블-목록), "[공통 규칙]"은 [4절](#4-공통-규칙), 나머지 메모는 [3절 설계 이유](#3-설계-이유)의 같은 이름 항목입니다.

---

## 1. 테이블 목록

ERDCloud에서는 테이블 색을 WBS 도메인(이슈 라벨과 같음)으로 나눴습니다.

| 색 | 도메인 | 테이블 |
|---|---|---|
| 파랑 | 인증/인가 | `members`, `refresh_tokens` |
| 초록 | 회의 생성 | `organizations`, `departments`, `meeting_rooms`, `meetings`, `meeting_participants`, `notifications` |
| 주황 | 회의 기록 | `recordings`, `chat_messages` |
| 보라 | 회의 종료 | `transcripts`, `transcript_segments`, `minutes`, `minutes_revisions`, `minutes_comments` |
| 회색 | 다음 단계 (지금 만들지 않음) | `organization_join_requests`, `organization_admins`, `meeting_locations`, `transcript_segment_speakers` |

| 테이블 | 내용 | 관련 기능 | 근거 화면 |
|---|---|---|---|
| `members` | 회원(사람의 첫 번째 겹). 소셜 로그인 정보, 프로필(OAuth 사진 주소 포함), 소속·부서, 탈퇴 상태 | F-001-001 회원 가입, F-001-002 프로필 생성, F-001-005 회원 탈퇴, F-001-006 프로필 편집 | 로그인, 프로필 입력 |
| `refresh_tokens` | Refresh Token. 로그아웃·탈퇴 때 무효화 | F-001-003 로그인, F-001-004 로그아웃, F-001-005 회원 탈퇴 | 로그인 |
| `organizations` | 소속(장소의 첫 번째 겹). 회사·기관 이름 | F-001-002 프로필 생성, F-001-006 프로필 편집, F-002-001 예약 기능 | 프로필 입력, 회의 예약 |
| `departments` | 소속의 부서 목록. 이름, 표시 순서 | F-001-002 프로필 생성, F-001-006 프로필 편집 | 프로필 입력 |
| `meeting_rooms` | 사내 회의실(장소의 두 번째 겹). 소속, 이름, 최대 인원 | F-002-001 예약 기능 | 회의 예약, 회의 일정 및 목록 |
| `meetings` | 회의 예약(현장 회의). 일시, 장소(사내 회의실 또는 외부 장소), 상세 안내, 일정 색, 최대 참여 인원, 안건, 상태 | F-002-001 예약 기능, F-002-002 일정 연동 기능 | 회의 예약, 회의 일정 및 목록 |
| `meeting_participants` | 회의 참여자(사람의 두 번째 겹). 역할(호스트·참석자), 초대 응답(대기·수락·거절·취소), 회의 화면을 연 시각 | F-002-001 예약 기능, F-002-002 일정 연동 기능, F-003-004 실시간 채팅, F-004-003 회의 기록 열람, F-004-005 회의록 수정 | 회의 예약, 실시간 회의실, 회의 일정 및 목록 |
| `notifications` | 알림, 받는 회원과 보낸 회원(`actor_id → members`), 읽음 여부 | F-002-003 알림 기능 | 회의 일정 및 목록 |
| `recordings` | 회의 녹음 파일 | F-003-002 회의 음성 녹음 | 실시간 회의실 |
| `transcripts` | 녹음을 텍스트로 바꾼 결과 (STT)와 변환 상태 | F-004-001 회의 내용 제공 | AI 회의록 (전체 내용) |
| `transcript_segments` | 발화 단위 텍스트와 경과 시간(화자 구분 없음) | F-004-001 회의 내용 제공 | AI 회의록 (회의 대화 전문) |
| `minutes` | 회의록. 문서(TipTap JSON), AI 한줄 요약, AI 요약 상태와 실패 시각, 수정 정보, 기록 전 수정, 배포 | F-004-002 회의록 제공, F-004-003 회의 기록 열람, F-004-005 회의록 수정 | AI 회의록, 회의 일정 및 목록 |
| `minutes_revisions` | 회의록 수정 기록. 편집을 마칠 때마다 문서 전체, 고친 참여자, 종류(AI 생성·수정·되돌리기·의견) | F-004-002 회의록 제공, F-004-005 회의록 수정 | AI 회의록 (수정 기록) |
| `minutes_comments` | 회의록 의견과 답글. 문서 안 의견 표시와 이어짐, 삭제 | F-004-005 회의록 수정 | AI 회의록 (의견) |
| `chat_messages` | 회의 중 채팅 메시지 | F-003-004 실시간 채팅 | 실시간 회의실 |

테이블이 없는 기능: F-003-001 표출 기능(호스트가 공유한 화면을 같은 방의 참여자가 각자 기기로 봄), F-003-003 영상 송출(WebRTC 방·세션은 서버 메모리에서 관리한다고 가정, 방 이름은 서버가 회의 ID로 정함), F-004-004 외부 파일 추출(저장된 회의록으로 PDF 생성).

회색 "다음 단계" 테이블은 첫 단계에 만들지 않습니다. 고도화 때 쓸 구조와 관계(외래 키)를 그려 두었고, 색으로만 구분합니다([3절](#소속-관리와-지도-정보-다음-단계--회색-테이블), 화자 구분은 [3절 녹음과 회의 내용](#녹음과-회의-내용-recordings--transcripts--transcript_segments--실시간-회의실ai-회의록-화면)).

| 테이블 | 내용 | 쓰는 때 |
|---|---|---|
| `organization_join_requests` | 소속 가입 요청. 대기·승인·거절·취소, 처리한 관리자 | 소속 관리자가 가입을 승인할 때 |
| `organization_admins` | 소속 관리자 | 소속 관리자 화면을 만들 때 |
| `meeting_locations` | 외부 장소의 지도 정보. 주소, 좌표, 지도 서비스의 장소 ID | 외부 장소에 지도를 보여 줄 때 |
| `transcript_segment_speakers` | 발화의 화자. 화자 분리 결과, 확인된 참여자 | 화자 구분을 고도화할 때 |

---

## 2. 관계도

모든 테이블에 있는 `created_at`, `updated_at`과 회색 "다음 단계" 테이블은 그림에서 뺐습니다. 컬럼 전체는 [5절 DDL](#5-ddl)에 있습니다.

```mermaid
erDiagram
    organizations |o--o{ members : "소속"
    organizations ||--o{ departments : "부서"
    departments |o--o{ members : "소속 부서"
    organizations ||--o{ meeting_rooms : "회의실"
    members ||--o{ refresh_tokens : "발급"
    members ||--o{ meetings : "호스트"
    meeting_rooms |o--o{ meetings : "장소"
    meetings ||--o{ meeting_participants : "참여자"
    members ||--o{ meeting_participants : "참여"
    members ||--o{ notifications : "받음"
    members |o--o{ notifications : "알림을 일으킴"
    meetings |o--o{ notifications : "관련 회의"
    meetings ||--o{ recordings : "녹음"
    recordings ||--o| transcripts : "변환"
    transcripts ||--o{ transcript_segments : "발화"
    meetings ||--o| minutes : "회의록"
    meeting_participants |o--o{ minutes : "마지막 수정"
    meeting_participants |o--o{ minutes : "배포"
    minutes ||--o{ minutes_revisions : "수정 기록"
    meeting_participants |o--o{ minutes_revisions : "수정자"
    minutes ||--o{ minutes_comments : "의견"
    meeting_participants ||--o{ minutes_comments : "씀"
    minutes_comments |o--o{ minutes_comments : "답글"
    meetings ||--o{ chat_messages : "채팅"
    meeting_participants ||--o{ chat_messages : "보냄"

    organizations {
        bigint id PK
        varchar name UK "회사·기관"
    }
    departments {
        bigint id PK
        bigint organization_id FK
        varchar name "소속 안에서 UNIQUE"
        int sort_order "표시 순서"
    }
    members {
        bigint id PK
        bigint organization_id FK "소속 (프로필 필수)"
        bigint department_id FK "부서 (선택)"
        varchar provider "KAKAO, GITHUB"
        varchar provider_id
        varchar name "프로필 필수"
        varchar email "프로필 필수"
        varchar phone "프로필 필수"
        date birth_date "선택"
        varchar nickname "선택"
        varchar job_title "선택"
        varchar profile_image_url "OAuth 사진 주소"
        boolean profile_completed
        varchar status "ACTIVE, WITHDRAWN"
        datetime withdrawn_at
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
        bigint meeting_room_id FK "사내 회의실 (내부 미팅)"
        varchar title
        varchar location "외부 장소 (외부 미팅)"
        varchar location_detail "외부 장소 상세 안내 (선택)"
        varchar event_color "GRAY, MINT, SKY, PURPLE, PINK, AMBER"
        int max_participants "호스트 포함"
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
        datetime joined_at "NULL이면 화면을 열지 않음"
    }
    notifications {
        bigint id PK
        bigint receiver_id FK
        bigint meeting_id FK
        bigint actor_id FK "보낸 회원, 시스템 알림이면 NULL"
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
        int start_ms
        int end_ms
        text content
    }
    minutes {
        bigint id PK
        bigint meeting_id FK "회의당 하나"
        varchar status "PENDING, PROCESSING, COMPLETED, FAILED"
        datetime failed_at "현재 요약 시도의 실패 시각"
        mediumtext content "회의록 문서 (TipTap JSON)"
        varchar one_line_summary "AI 한줄 요약"
        int version "동시 수정 확인"
        bigint last_editor_id FK "참여자"
        datetime unrecorded_since "기록 전 수정 시작"
        datetime published_at "배포 시각"
        bigint published_by_id FK "배포한 참여자 (호스트)"
    }
    minutes_revisions {
        bigint id PK
        bigint minutes_id FK
        int revision_no "회의록 안에서 1부터"
        mediumtext content "그 시점의 문서 전체"
        bigint editor_id FK "참여자, AI 생성이면 NULL"
        varchar change_type "AI_GENERATED, EDIT, RESTORE, COMMENT"
        int restored_from_revision_no "되돌리기의 원래 기록"
    }
    minutes_comments {
        bigint id PK
        bigint minutes_id FK
        bigint author_id FK "참여자"
        bigint parent_id FK "답글이면 원 의견"
        varchar anchor_id "문서 안 의견 표시 ID"
        varchar quoted_text "의견을 단 글"
        varchar content
        datetime deleted_at "삭제 시각"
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

ERDCloud 공통 안내의 "[읽는 법]", "[현실 → ERD]" 메모와 같은 내용입니다.

**읽는 법**

- 테이블에 저장되는 행 하나는 현실의 "하나"(회원 한 명, 회의 한 번, 채팅 한 줄)입니다. `id`가 기본 키(PK)이고, 다른 테이블의 `id`를 담는 `…_id` 컬럼(예: `meetings.host_id`)이 외래 키(FK)입니다.
- 관계선 끝의 기호는 세로줄(`|`) = 하나, 동그라미(`o`) = 없을 수도 있음, 세 갈래 발(Mermaid의 `{`) = 여럿입니다. 예: `organizations ||--o{ meeting_rooms`는 "소속 하나에 회의실 0개 이상"입니다. 회의록(회의당 하나), 회의 내용(녹음당 하나), 지도 정보(회의당 하나, 회색)만 1:0..1이고 나머지는 1:N입니다.
- ERDCloud는 NULL 허용, 기본값, 컬럼 설명(허용 값, UNIQUE 표시)을 기본 화면에 숨깁니다. 보기 설정에서 켜거나 [5절 DDL](#5-ddl)을 보세요.
- 색은 WBS 도메인이고([1절](#1-테이블-목록)), 회색은 다음 단계에 만들 테이블입니다. ERDCloud의 노란 메모는 제목의 [ ] 안 테이블을 왜 그렇게 만들었는지 설명합니다.
- 회원·소속·부서와 회원·참여자(호스트 포함)·회의를 어떻게 풀었는지는 아래 두 항목([회원 · 소속 · 부서를 어떻게 풀었나](#회원--소속--부서를-어떻게-풀었나), [회원 · 참여자 · 회의를 어떻게 풀었나](#회원--참여자--회의를-어떻게-풀었나))과 ERDCloud의 같은 이름 메모 두 개에 있습니다.
- 추천 순서: ① `members`·`organizations`·`departments`(누가) → ② `meetings`·`meeting_rooms`(언제·어디서) → ③ `meeting_participants`(누가 그 회의에) → ④ `recordings`·`transcripts`·`chat_messages`(회의 중) → ⑤ `minutes`(회의 뒤) → ⑥ `notifications`·`refresh_tokens`(서비스를 돌리는 테이블)

**현실을 옮긴 방법**

1. **명사를 모아 테이블로.** 화면과 WBS에 나오는 "것"을 모아 네 종류로 나눴습니다.
   - 오래 남는 것: 사람(`members`), 회사·기관(`organizations`), 부서(`departments`), 회의실(`meeting_rooms`)
   - 일어난 일: 회의 예약(`meetings`), 초대(`meeting_participants`), 녹음(`recordings`), 채팅(`chat_messages`), 알림(`notifications`)
   - 회의가 남긴 결과물: 받아쓴 글(`transcripts` → `transcript_segments`), 회의록(`minutes` → 수정 기록·의견)
   - 현실에는 없지만 서비스에 필요한 것: 로그인 토큰(`refresh_tokens`)
2. **문장을 관계로.** "소속에는 회의실이 여럿 있다"는 1:N입니다. "회원은 여러 회의에, 회의에는 여러 회원이"는 N:M이라 가운데 테이블 `meeting_participants`로 풉니다. 이 테이블의 한 줄은 "그 회의 속의 그 사람"(출석부 한 줄)이라, 같은 사람도 회의마다 역할·초대 응답·화면을 연 시각이 다릅니다.
3. **하나면 컬럼, 여럿이면 테이블.** 회의록 문서는 회의마다 하나라 컬럼(`content`)이고, 수정 기록·의견은 개수가 정해지지 않아 따로 테이블을 둡니다. 발화도 같은 이유로 한 줄씩 저장합니다.
4. **지우지 않고 상태로.** 일어난 일은 없던 일이 되지 않습니다. 탈퇴·초대 취소·회의 취소는 행을 지우지 않고 `status`·`invite_status`·`withdrawn_at`으로 남겨, 지난 회의 기록이 깨지지 않게 했습니다.
5. **실물이 없으면 대신할 값으로.** 외부 장소는 우리가 관리하는 방이 아니라 장소 이름(`location`) 글자로 둡니다(지도 정보는 다음 단계). 녹음 파일은 파일 저장소에 두고 위치(`file_path`)만 저장합니다. 시각은 한국 시간입니다.
6. **저장하지 않는 것.** 지금 접속 중인 사람, 화면 공유·음성 스트림 같은 실시간 상태는 서버 메모리에서 다루고 DB에 두지 않습니다.

회의 하나의 일생: 예약(`meetings` + 호스트 참여자 행) → 초대(참여자 `PENDING`, 최대 참여 인원 확인, 알림) → 수락(`ACCEPTED`) → 시작(`IN_PROGRESS`, `joined_at`, 화면 공유·채팅·녹음) → 종료(`ENDED`) → STT(`transcripts`·발화) → AI 회의록(`minutes`, 첫 수정 기록) → 열람·수정·의견(`version`, 수정 기록) → 배포(호스트, `published_at`) → PDF 저장

### 두 겹 구조 — 사람과 장소

- **사람: 회원 → 회의 참여자.** `members`는 서비스에 가입한 사람이고, `meeting_participants`는 그 회원이 회의 하나에 초대된 모습입니다. 로그인·알림·회의 예약(`meetings.host_id`)은 회원 단위로, 회의 안의 채팅 보낸 사람·회의록 수정자·의견 작성자·회의록 배포자는 참여자 단위로 기록합니다. 그래서 회의 기록에는 그 회의에 초대된 사람만 남습니다.
- **장소: 소속 → 사내 회의실.** `organizations`는 회사·기관이고, `meeting_rooms`는 그 소속의 사내 회의실(예약 화면의 "회의실 선택" 목록)입니다. 회의는 모두 호스트와 참여자가 한 장소에 모이는 현장 회의입니다(12월 9일 결정). 서로 다른 곳에서 하는 원격 온라인 회의는 이 서비스의 범위가 아니어서, 온라인 장소와 입장 코드가 없습니다.
- **소속은 프로필 필수이고 회원이 목록에서 고릅니다.** 첫 단계(테스트)에서는 회원이 목록에서 소속을 한 번 고르면 `members.organization_id`에 바로 연결하고, 바꾸는 것은 운영자만 합니다(12월 9일 결정). 아무나 아무 소속을 고를 수 있는 위험은 첫 단계에서 받아들이고, 다음 단계에서 소속 관리자가 가입을 승인합니다([소속 관리와 지도 정보](#소속-관리와-지도-정보-다음-단계--회색-테이블)).
- **회의는 두 겹이 만나는 곳입니다.** 사람은 참여자로, 장소는 아래 둘 중 하나로 정합니다. 사내 회의실 목록은 호스트 소속의 회의실입니다. 둘 중 정확히 하나만 채우는 규칙은 DB의 CHECK(`ck_meetings_place`)로 막고, 회의실이 호스트 소속인지는 API에서 확인합니다. 방식 컬럼은 따로 두지 않고 이 둘로 압니다.

  | 장소 | `meeting_room_id` | `location` |
  |---|---|---|
  | 내부 미팅 (사내 회의실) | 필수 (호스트 소속의 회의실) | NULL |
  | 외부 미팅 (외부 장소) | NULL | 필수 (빈 글자 불가) |

- 참여자를 가리키는 컬럼이 같은 회의의 참여자인지(예: 채팅의 `meeting_id`와 보낸 참여자의 회의가 같은지)는 단일 외래 키로는 보장되지 않습니다. 그래서 API에서 확인합니다(12월 8일 결정). WBS의 회의 기록 조회 API도 "참석자만 열람, 아니면 403"으로 API에서 확인합니다. AI 작업과 일괄 저장도 같은 확인을 거치고, 참여자의 `meeting_id`·`member_id`는 만든 뒤 바꾸지 않습니다.

### 회원 · 소속 · 부서를 어떻게 풀었나

ERDCloud의 "[회원 · 소속 · 부서] 어떻게 풀었나" 메모와 같은 내용입니다.

**풀어야 했던 것**

- 프로필 입력 화면에 소속·부서·직책이 있고, 회의 예약의 "회의실 선택" 목록은 소속마다 다릅니다. 그래서 소속은 프로필 필수입니다(12월 8일 결정).
- 같은 회사나 부서를 사람마다 다르게 적으면(예: "개발팀"과 "개발 팀") 모아 보거나 회의실과 이을 수 없습니다.
- 소속을 아무나 고를 수 있으면 다른 회사의 회의실이 보입니다. 이메일 도메인·가입 코드 확인은 첫 단계에서 빼기로 했습니다(12월 9일 결정).

**푼 방법**

1. **소속을 글자가 아니라 테이블로.** `organizations`(이름 UNIQUE)를 두고 회원은 소속 하나를 가리킵니다(`members.organization_id`, 회원 N : 소속 1). 로그인 직후에는 비어 있어 NULL을 허용하고, 필수 검사는 API에서 합니다.
2. **부서도 테이블로, 소속 아래에.** `departments`는 `organization_id`를 갖고, 이름은 소속 안에서 UNIQUE이며 `sort_order`로 정렬합니다. 회원은 부서 하나를 고르거나 비워 둡니다(`members.department_id`, 선택). 겸직(회원과 부서의 다대다)은 만들지 않습니다. 직책(`job_title`)은 목록이 필요 없어 글자로 둡니다.
3. **소속 정하기.** 첫 단계는 회원이 목록에서 한 번 고르고, 바꾸는 것은 운영자만 합니다. 다음 단계에서는 소속 관리자가 가입을 승인합니다(회색 `organization_join_requests`, `organization_admins`).
4. **세 테이블이 서로 맞는지.** "회원의 부서는 회원 소속의 부서"는 외래 키 하나로는 지킬 수 없습니다. `members.department_id`가 다른 소속의 부서를 가리켜도 외래 키는 통과하기 때문입니다. 그래서 API에서 확인하고, 소속이 바뀌거나 탈퇴하면 같은 트랜잭션에서 부서를 비웁니다. 회의를 예약할 때 "호스트 소속의 사내 회의실"인지도 같은 방법으로 확인합니다.

관계선: `organizations ||--o{ departments`(소속 하나에 부서 여럿), `organizations |o--o{ members`(회원은 소속 0..1), `departments |o--o{ members`(회원은 부서 0..1).

| 규칙 | 지키는 곳 |
|---|---|
| 소속 이름은 중복 없음 | DB: UNIQUE `uk_organizations_name` |
| 부서 이름은 소속 안에서 중복 없음 | DB: UNIQUE `uk_departments_name` |
| 부서·사내 회의실은 반드시 소속 아래 | DB: 외래 키(`organization_id` NOT NULL) |
| 프로필의 소속 필수 | API(`profile_completed`) |
| 회원의 부서는 회원 소속의 부서 | API |
| 사내 회의실은 호스트 소속의 회의실 | API |
| 소속 변경·탈퇴 때 부서 비우기, 소속 변경은 운영자만 | API(같은 트랜잭션) |

### 회원 · 참여자 · 회의를 어떻게 풀었나

ERDCloud의 "[회원 · 참여자 · 회의] 어떻게 풀었나" 메모와 같은 내용입니다.

**풀어야 했던 것**

- 회원 한 명은 여러 회의에, 회의 하나에는 여러 회원이 있습니다(다대다). 회원 테이블이나 회의 테이블의 컬럼 하나로는 담을 수 없습니다.
- 같은 사람이라도 회의마다 역할(호스트·참석자), 초대 응답, 화면을 연 시각이 다릅니다.
- 회의 중 기록(채팅, 회의록 수정·의견)은 "그 회의에 있던 그 사람"이 남긴 것이고, 회원이 탈퇴해도 남아야 합니다.
- 호스트도 다른 사람처럼 채팅하고 회의록을 고칩니다.

**푼 방법**

1. **가운데 테이블 `meeting_participants`.** 한 줄이 "그 회의의 그 사람"(출석부 한 줄)입니다. (`meeting_id`, `member_id`)가 UNIQUE라 같은 사람이 두 줄이 되지 않고, 다시 초대하면 같은 줄을 씁니다. 줄은 지우지 않고 `invite_status`(PENDING, ACCEPTED, DECLINED, CANCELED)로 남깁니다.
2. **호스트도 참여자.** 예약할 때 한 트랜잭션에서 `meetings.host_id`(예약한 회원)와 호스트 참여자 줄(`role` = HOST, `invite_status` = ACCEPTED)을 함께 만듭니다. `host_id`는 "누가 예약했나"(내 회의 목록, 예약 수정·취소 권한)를 바로 찾는 데 쓰고, 호스트 참여자 줄은 회의 안의 기록을 다른 참여자와 같은 방식으로 남기는 데 씁니다.
3. **기록은 회원이 아니라 참여자를 가리킵니다.** `chat_messages.sender_id`, `minutes.last_editor_id`·`published_by_id`, `minutes_revisions.editor_id`, `minutes_comments.author_id`가 참여자 ID입니다. 그래서 기록에는 그 회의에 초대된 사람만 남고, 회원이 탈퇴해도 참여자 줄이 남아 기록이 깨지지 않습니다. 회의 밖의 일(로그인 토큰 `refresh_tokens`, 알림 `notifications.receiver_id`, 회의 예약 `meetings.host_id`)은 회원을 가리킵니다.
4. **같은 회의인지.** 채팅의 `meeting_id`와 보낸 참여자의 회의가 같은지는 외래 키 하나로 보장되지 않아 API에서 확인합니다(12월 8일 결정). 참여자의 `meeting_id`·`member_id`는 만든 뒤 바꾸지 않습니다.
5. **인원과 권한.** 최대 참여 인원(`meetings.max_participants`)은 호스트와 대기·수락 참여자를 세고, 초대할 때 회의 행을 잠근 뒤 셉니다. 회의 화면·채팅·화면 공유·기록 열람·수정은 `role`과 `invite_status`로 정합니다(어느 상태까지 허용할지는 [6절](#6-정해야-할-것)). 회의록 배포는 호스트(`role` = HOST)만 합니다. `joined_at`은 출석이 아니라 처음 회의 화면을 연 시각입니다.

관계선: `members ||--o{ meeting_participants`(회원 하나가 여러 회의에), `meetings ||--o{ meeting_participants`(회의 하나에 여러 참여자), `members ||--o{ meetings`(호스트로 예약), `meeting_participants ||--o{ chat_messages` 등(기록).

| 규칙 | 지키는 곳 |
|---|---|
| 같은 회의에 같은 회원은 한 줄 | DB: UNIQUE `uk_meeting_participants` |
| 참여자 줄은 지우지 않음 | DB: 외래 키(ON DELETE 없음), API: 초대 취소는 `CANCELED` |
| 예약과 호스트 참여자 줄을 함께 만들고, 호스트 줄은 `host_id`의 회원 | API(한 트랜잭션) |
| 기록의 참여자는 같은 회의의 참여자 | API |
| 최대 참여 인원 | DB: CHECK(1 이상), API: 세기와 회의 행 잠금 |
| 회의 화면·기록 권한 | API(`role`, `invite_status`) |
| 회의록 배포는 호스트만 | API(`role`) |

### 회원 (`members`) — 로그인·프로필 입력 화면

- 로그인은 카카오·GitHub 소셜 로그인뿐이라 비밀번호 컬럼이 없습니다. `provider` + `provider_id`를 UNIQUE로 묶어 같은 계정이 두 번 가입되지 않게 합니다.
- 이름·전화번호·이메일·소속은 프로필 필수지만 컬럼은 NULL을 허용합니다. 소셜 로그인 직후에는 비어 있고 "프로필 저장" 때 채워지기 때문입니다. 생일은 선택이며 최종 화면에 입력칸이 없어 프로필 완료 조건에서 뺐습니다(12월 10일). 필수 검사는 API에서 합니다. 필수 항목을 모두 채우면 `profile_completed`가 true가 되고, false이면 프로필 입력 창을 띄웁니다.
- 화면에는 "소속 정보(선택)"로 되어 있지만 소속은 필수입니다(12월 8일 결정). 첫 단계에서는 회원이 목록에서 고른 소속을 확인 없이 `organization_id`에 연결하고, 한 번 고른 뒤에는 운영자만 바꿉니다(12월 9일 결정). 부서는 소속의 부서 목록에서 고르고(`department_id`, 선택, [부서](#부서-departments--프로필-입력-화면)), 직책(`job_title`)은 입력한 글자 그대로 둡니다(선택).
- 프로필 사진은 소셜 로그인으로 받은 사진을 씁니다(12월 10일 결정). 사진 파일은 서버에 올리거나 저장하지 않고, OAuth 제공자가 준 사진 주소(`profile_image_url`)만 저장해 로그인할 때마다 제공자가 준 최신 주소로 갱신합니다. 제공자에 사진이 없으면 NULL이고, 화면은 사진 대신 이름을 보여 줍니다. 회원이 사진을 바꾸거나 사진 표시 여부를 고르는 설정은 두지 않습니다(12월 10일 결정).
- 탈퇴해도 행을 지우지 않고 `status`·`withdrawn_at`을 바꿉니다. 지난 회의의 호스트와 참여자 기록(발화, 채팅, 회의록 수정 기록·의견)이 깨지지 않게 하려는 것입니다. 대신 탈퇴할 때 한 트랜잭션에서 아래를 처리합니다(12월 8일 결정).
  - 개인정보(이름, 이메일, 전화번호, 생일, 닉네임, 직책, 프로필 사진 주소)와 소속·부서(`organization_id`, `department_id`)를 NULL로 비우고, 화면에는 "탈퇴한 회원"으로 표시합니다.
  - `provider_id`를 `withdrawn-<회원 ID>`로 바꿉니다. 같은 소셜 계정으로 다시 가입하면 이전 회원을 되살리지 않고 새 회원으로 만듭니다. 지운 개인정보는 되살릴 수 없고, (`provider`, `provider_id`) UNIQUE에 걸리지 않게 하려는 것입니다.
  - 호스트로 잡아 둔 예정된 회의(`SCHEDULED`)는 취소(`CANCELED`)하고 참여자에게 취소 알림을 보냅니다. 호스트는 다른 회원으로 바꾸지 않습니다. 참여자로 초대받은 예정된 회의의 초대는 `CANCELED`로 바꿉니다.
  - Refresh Token은 모두 무효화하고, 탈퇴한 회원은 회의에 입장하거나 기록을 열람할 수 없습니다.

### Refresh Token (`refresh_tokens`)

- 로그아웃·탈퇴 때 토큰을 무효화(`revoked_at`)해야 해서 서버에 저장합니다.
- 토큰 원문 대신 해시(`token_hash`)를 저장합니다. DB가 유출돼도 토큰을 쓸 수 없게 하려는 것입니다. 재발급 때 해시로 찾으므로 UNIQUE입니다.
- Redis에 저장하기로 하면 이 테이블은 빠집니다([6절](#6-정해야-할-것)).

### 부서 (`departments`) — 프로필 입력 화면

- 회원은 부서를 하나 고릅니다(`members.department_id`, 선택). 팀은 회원과 부서의 다대다(겸직)를 만들지 않고 부서별로 모아 보고 정렬하려고 회원 프로필에 부서를 두기로 했고, 글자 대신 소속의 부서 목록 테이블로 두었습니다(12월 9일 결정). 같은 부서를 다르게 적는 일이 없고, 부서 이름을 바꿔도 회원 행을 고치지 않습니다. 겸직이 필요해지면 그때 회원과 부서의 가운데 테이블을 더합니다.
- 부서는 소속 아래에 있고(`organization_id`), 이름은 소속 안에서 UNIQUE입니다. 이름은 앞뒤 공백을 지우고 저장합니다.
- 정렬은 `sort_order`(작을수록 앞), 같으면 이름 순입니다. 부서를 고르지 않은 회원은 맨 뒤에 둡니다.
- 회원의 부서가 회원 소속의 부서인지는 API에서 확인합니다. 소속이 바뀌거나 탈퇴하면 같은 트랜잭션에서 `department_id`를 비웁니다. 목록에 없는 부서는 회원이 추가하지 않고 미지정으로 둡니다.
- 부서 목록은 초기 데이터로 넣습니다(다음 단계에서는 소속 관리자). 회원이 참조하는 부서는 외래 키 때문에 지울 수 없어, 회원의 부서를 먼저 비웁니다.

### 회의와 장소 (`meetings`, `meeting_rooms`, `organizations`) — 회의 예약·회의 일정 및 목록 화면

- 회의는 모두 호스트와 참여자가 한 장소에 모이는 현장 회의입니다(12월 9일 결정). 그래서 온라인/오프라인 방식(`meeting_type`)이 없습니다. 내부 미팅은 사내 회의실(`meeting_room_id`)을, 외부 미팅은 외부 장소(`location`)를 채우고, 정확히 하나만 채웁니다(CHECK `ck_meetings_place`, 외부 장소는 빈 글자 불가). 외부 장소의 지도 정보는 다음 단계입니다.
- 외부 장소의 상세 위치 및 안내는 `location_detail`에 따로 둡니다(선택). 사내 회의실이면 NULL이고, 빈 글자는 받지 않습니다(CHECK `ck_meetings_location_detail`). 일정 색(`event_color`)은 회의에 하나이며 예약할 때 `GRAY`, 일정 수정에서 바꿉니다. `GRAY`·`MINT`·`SKY`·`PURPLE`·`PINK`·`AMBER`만 API(enum)에서 받습니다.
- 같은 방에서 호스트는 화면을 공유하고 말하며, 참여자는 각자 기기로 공유 화면을 보고, 모두 하나의 실시간 채팅 창을 함께 씁니다. 화면 공유와 음성은 저장하지 않고 녹음(`recordings`)과 채팅(`chat_messages`)만 남깁니다.
- 회의 화면·알림·캘린더 링크는 회의 ID(`/meetings/{id}`)로 만들고 입장 코드(`room_code`)는 없앴습니다. 대신 화면 조회, 채팅 구독·전송, 화면 공유 세션 발급, 기록·PDF 조회 모두에서 같은 참여자 확인(초대 상태, 탈퇴 여부)을 합니다. 실시간 방 이름은 서버가 회의 ID로 정하고 회의실 ID로는 만들지 않습니다(같은 회의실의 다른 회의와 섞이지 않게). 초대받지 않고 현장에 온 사람은 호스트가 그 자리에서 초대를 추가합니다.
- **최대 참여 인원**(`max_participants`)은 호스트를 포함하고, 대기(PENDING)와 수락(ACCEPTED) 초대를 셉니다. 초대할 때 막아, 초대받고도 수락할 수 없는 사람이 생기지 않게 합니다. 1 이상이고(CHECK), 사내 회의실이면 회의실 최대 인원(`meeting_rooms.capacity`) 이하입니다(API). 초대·다시 초대·인원 줄이기·회의실 바꾸기는 회의 행을 잠그고(`SELECT … FOR UPDATE`) 다시 센 뒤 저장해, 마지막 자리에 두 요청이 동시에 들어와도 넘지 않게 합니다.
- "회의실 선택" 목록에 이름과 최대 인원이 있어 사내 회의실을 `meeting_rooms`로 분리했습니다. 회의실은 소속 아래에 있고(`organization_id`), 이름은 소속 안에서 UNIQUE입니다.
- 같은 회의실·같은 시간의 중복 예약은 UNIQUE로 막을 수 없습니다. 예약과 시간·장소 수정 트랜잭션에서 회의실 행을 먼저 잠그고(`SELECT … FOR UPDATE`) 취소되지 않은 회의 중 시간이 겹치는 것(`기존.start_at < 새.end_at AND 기존.end_at > 새.start_at`, 끝과 시작이 맞닿으면 허용)이 있는지 확인한 뒤 저장합니다. 외부 장소는 글자라 겹침을 검사하지 않습니다(독점 예약을 보장하지 않음).
- 소속 이름(`organizations.name`)은 UNIQUE로 둬 같은 소속이 두 번 생기지 않게 합니다.
- 화면은 일자 + 시작 시간 + 종료 시간으로 받지만, 저장은 `start_at`·`end_at` 두 개(한국 시간)로 합칩니다. 종료가 시작보다 뒤여야 합니다(CHECK). 기간 조회와 일정 겹침 검사가 쉬워집니다.
- `status`는 목록 화면의 필터(진행 중·예정됨)와 WBS의 취소를 따릅니다. "AI 요약 완료"는 회의록(`minutes`)의 `status`로 판단합니다.
- `agenda`는 "회의 안건 및 메모(선택)"입니다.

### 회의 참여자 (`meeting_participants`) — 회의 예약 화면의 "참석자 초대", 실시간 회의실의 "참여자"

- 회원과 회의는 다대다(N:M)라 이 테이블로 풉니다. 초대할 때 행을 만들고, (`meeting_id`, `member_id`)를 UNIQUE로 묶어 같은 사람을 두 번 초대하지 않게 합니다.
- `role`은 호스트(HOST)와 참석자(ATTENDEE)입니다. 호스트도 채팅·발화·회의록 수정을 하므로 참여자 행이 있어야 합니다. 회의 예약과 호스트의 참여자 행(`role` = HOST, `invite_status` = ACCEPTED)은 한 트랜잭션에서 만듭니다. `meetings.host_id`는 예약한 회원입니다.
- `invite_status`는 WBS의 초대 응답(대기·수락·거절)에 초대 취소(CANCELED)를 더한 것입니다. 캘린더에 어떤 회의를 보여 줄지도 이 값으로 정합니다.
- 기록(채팅, 발화, 회의록 수정 기록·의견)이 참여자 행을 참조하므로 참여자 행은 지우지 않습니다. 초대를 취소하면 `invite_status`를 CANCELED로 바꾸고, 다시 초대하면 같은 행을 PENDING으로 되돌립니다.
- `joined_at`은 자기 기기로 회의 화면을 처음 연 시각입니다. 현장 회의라 방에 와도 화면을 열지 않으면 비어 있어, 실제 참석 인원보다 적을 수 있습니다.
- 회의 화면·채팅·화면 공유·회의록 열람과 수정 권한은 `role`과 `invite_status`로 정합니다. 어느 상태까지 허용할지는 [6절](#6-정해야-할-것)에서 정합니다. 회의록 배포는 호스트만 합니다.
- 회의 중 "시청 중" 같은 접속 상태는 실시간 정보라 DB에 저장하지 않습니다.

### 알림 (`notifications`) — 회의 일정 및 목록 화면의 "회의 알림"

- 알림 목록과 "읽지 않음" 개수를 보여 주기 위한 테이블입니다.
- 읽음 여부는 true/false 대신 `read_at`(읽은 시각)으로 둡니다. NULL이면 안 읽음이고, 언제 읽었는지도 남습니다.
- `type`은 화면의 알림(초대 도착, 회의 시작, AI 회의록 생성·배포)과 WBS의 예약 수정·취소 알림을 모은 것입니다. 회의록 수정은 알림을 보내지 않습니다(12월 10일, 담당자와 결정).
- `actor_id`는 알림을 일으킨 회원(`members`)입니다. 자동 요약 같은 시스템 알림은 NULL입니다. 이름은 `message`에 넣지 않고 화면에서 회원 이름과 알림 문구를 합칩니다. 탈퇴한 회원은 "탈퇴한 회원"으로 표시합니다.
- `meeting_id`는 NULL을 허용합니다. 회의와 관계없는 알림이 생겨도 같은 테이블을 쓰기 위해서입니다.

### 녹음과 회의 내용 (`recordings` → `transcripts` → `transcript_segments`) — 실시간 회의실·AI 회의록 화면

- 실시간 회의실에서 호스트는 화면을 공유하고 말합니다. 녹음은 회의 화면에서 하고, 녹음 파일은 파일 저장소에 두고 DB에는 위치(`file_path`)만 저장합니다.
- 녹음을 텍스트로 바꾸는(STT) 작업은 오래 걸리고 실패할 수 있어 `transcripts.status`로 진행 상태를 따로 둡니다.
- 회의 내용은 녹음 하나에 하나입니다(`transcripts.recording_id` UNIQUE). STT를 다시 하면 같은 행을 덮어씁니다. 회의는 녹음(`recordings.meeting_id`)을 거쳐 찾습니다. 회의 ID를 회의 내용에도 두면 녹음의 회의와 어긋날 수 있어 두지 않았습니다.
- AI 회의록 화면의 "회의 대화 전문"은 발화마다 경과 시간(예: 00:02:14)을 보여 주고 키워드로 검색합니다. 그래서 회의 내용을 한 덩어리가 아니라 발화 단위(`transcript_segments`)로 저장합니다.
- 회의에서는 물리적인 공간에서 호스트만 발언합니다. 다른 사람이 나와 발표를 이어가도 사람을 나누어 받아쓰지 않으므로, MVP에서는 누가 말했는지(화자 구분)를 저장하지 않습니다(12월 10일 결정).
- 화자 구분은 고도화 기능입니다. 회색 `transcript_segment_speakers`가 발화 하나(`transcript_segment_id`, UNIQUE)의 화자 분리 결과(`speaker_label`, 예: SPEAKER_1)와 화자로 확인된 참여자(`speaker_id`)를 가집니다. 고도화할 때 이 테이블만 더하면 되고, 발화 테이블은 바꾸지 않습니다.

### 회의록 (`minutes`, `minutes_revisions`, `minutes_comments`) — AI 회의록 열람·수정 화면

12월 9일에 문서 캔버스로 바꿨습니다. 이전 안은 요약 컬럼(`summary`)과 결정 사항·실행 과제 테이블이었습니다. 같은 날 F-004-005(회의록 수정) 규칙에 따라 기록 전 수정과 배포를 더했습니다.

- 회의록은 Notion·Google Docs처럼 한 장의 문서입니다. 화면에서 바로 고치고 하이라이트·의견을 달기 때문에 본문을 칸으로 나누지 않고 문서 JSON 하나(`minutes.content`, TipTap 형식)로 저장합니다. 자유롭게 고치면 칸 구조가 유지되지 않아 결정 사항·실행 과제 테이블은 없앴습니다.
- AI는 지금처럼 요약·결정 사항·실행 과제를 만들고, 서버가 표준 템플릿 문서(제목 "핵심 요약"·"주요 결정 사항"·"실행 과제")로 바꿔 첫 기록(`AI_GENERATED`)으로 저장합니다. 실행 과제의 담당자·기한은 문서 안의 글(예: `과제 내용 — 담당자 · 기한 12월 20일`)로 들어갑니다.
- **한줄 요약**(`one_line_summary`, 12월 10일): 회의록 위 "AI 한줄 요약" 말풍선에 보여 줄 한 문장입니다. AI가 요약을 마칠 때 문서와 함께 저장하고, 요약 전이나 실패면 NULL입니다. 문서(`content`)와 따로 두어 문서를 읽지 않고도 꺼낼 수 있습니다. 수정할 수 있게 할지는 AI 회의록(F-004-002) 담당이 정합니다.
- **수정 기록**(`minutes_revisions`): 기록마다 그 시점의 문서 전체를 남기고, 남긴 기록은 바꾸지 않습니다. 누가(`editor_id`, 참여자) 언제 고쳤는지 보이고, 되돌리기는 고른 기록의 내용을 새 기록(`RESTORE`, `restored_from_revision_no`)으로 저장합니다. `(minutes_id, revision_no)`가 UNIQUE입니다. 종류(`change_type`)는 AI 생성, 수정, 되돌리기, 의견을 달며 생긴 기록(`COMMENT`)이고, AI 생성만 수정자가 없고 되돌리기만 원래 기록 번호가 있습니다(CHECK).
- **저장과 기록**(12월 9일, F-004-005): 자동 저장(입력을 멈추고 1~2초 뒤)은 문서(`content`)만 바꾸고 기록을 남기지 않습니다. 편집을 마칠 때(편집 창을 벗어나거나 30초 동안 입력이 없을 때) 그동안의 수정을 기록 하나(`EDIT`)로 남깁니다. 저장할 때마다 기록하면 몇 초마다 문서 전체가 쌓이기 때문입니다. 다른 참여자가 이어서 고치거나 의견·되돌리기·배포를 하면 남기지 않은 수정을 먼저 그 주인의 기록으로 남깁니다. 아직 기록하지 않은 수정은 `unrecorded_since`(첫 저장 시각)와 `last_editor_id`(그 수정을 한 참여자)로 알고, 기록하면 `unrecorded_since`를 비웁니다. `unrecorded_since`는 `COMPLETED`이고 `last_editor_id`가 있을 때만 값이 있습니다(CHECK `ck_minutes_unrecorded`). 수정 기록 화면은 기록 전 수정을 "기록 전 수정 · 이름 · 시각부터"로 보여 줍니다.
- **하이라이트와 의견 표시**는 문서 안의 표시(mark)라 글을 고쳐도 글과 함께 움직이고, 수정 기록과 되돌리기에도 함께 들어갑니다. 하이라이트는 4색(노랑·초록·파랑·분홍)이고 따로 테이블이 없습니다. 누가 칠했는지는 그 하이라이트가 생긴 수정 기록의 수정자로 봅니다.
- **의견**(`minutes_comments`)은 문서 안 의견 표시의 `commentId`(`anchor_id`)로 문서와 이어집니다. 원 의견만 `anchor_id`가 있고 답글은 `parent_id`로 원 의견을 가리킵니다(CHECK). 삭제는 `deleted_at`만 채우고 행은 남깁니다. 의견에는 해결 표시가 없습니다(12월 10일 Figma 최종본). 의견을 단 글(`quoted_text`)은 서버가 문서에서 모아 저장하므로 글이 바뀌어도 무엇에 단 의견인지 남습니다.
- **배포**(12월 9일, F-004-005): 호스트만 회의록을 배포하고(`published_at`, `published_by_id`) 되돌릴 수 없습니다. 배포하면 글 수정·하이라이트·의견(답글 포함)·되돌리기를 모두 막고(서버가 409 `MINUTES_PUBLISHED`), 수정 기록과 의견은 계속 볼 수 있습니다. PDF는 배포한 뒤에만 내려받고 하이라이트·의견은 넣지 않습니다. 배포 시각과 배포한 사람은 함께 채우고, 배포한 회의록은 `COMPLETED`이고 기록하지 않은 수정이 없습니다(CHECK `ck_minutes_published`). 배포는 수정 기록의 종류가 아니어서 `minutes_revisions`에는 남지 않고, 기록 화면은 `published_at`·`published_by_id`로 "배포됨"을 보여 줍니다.
- 회의 하나에 회의록은 하나입니다(`meeting_id` UNIQUE). `status`로 "AI 요약 완료" 배지를 표시하고, `COMPLETED`이면 `content`가 있어야 합니다(CHECK `ck_minutes_completed_content`).
- `failed_at`은 "다시 요약하기" 화면에 보여 줄 현재 요약 시도의 실패 시각입니다. `FAILED`일 때만 값이 있고, 다시 요약하거나 완료하면 NULL로 비웁니다(CHECK `ck_minutes_failed_at`). 예전 `FAILED` 행은 NULL일 수 있어 화면은 `updated_at`을 대신 씁니다. 실패 처리 코드가 시각도 함께 저장하게 바뀐 뒤 필수 여부를 더 조입니다.
- **요약 상태**(12월 9일, F-004-002 담당 요청): 회의를 끝내면(`/meetings/{id}/end`) 녹음을 끊고 회의록 행을 `PENDING`(요약 대기)으로 만듭니다. AI가 요약하는 동안은 `PROCESSING`, 요약한 문서와 첫 수정 기록(`AI_GENERATED`)까지 저장하면 `COMPLETED`, 요약이나 저장에 실패하면 `FAILED`입니다. 화면은 `PENDING`·`PROCESSING`이면 몇 초마다 다시 조회하고, `FAILED`이면 "다시 시도" 버튼을 보여 줍니다. 회의록 조회(`/meetings/{id}/minutes`)가 저장된 문서를 서식 그대로 주므로 따로 생성 요청 API(`/meetings/{id}/minutes/generate`)는 두지 않습니다. 다시 시도 횟수와 실패 원인은 [6절](#기록과-회의록)에서 정합니다.
- 여러 참여자가 함께 고치므로 `version`으로 동시 수정 충돌을 막습니다(낙관적 잠금). `version`은 저장·의견·되돌리기·배포마다 1 오르고, 편집을 마칠 때는 그대로입니다. "수정됨 (이름)" 표시는 `last_editor_id`(참여자)로 합니다. 목록 화면의 "핵심 결정 N건 · 실행 과제 N건"을 어떻게 셀지는 [6절](#기록과-회의록)에 남겼습니다.

### 채팅 (`chat_messages`) — 실시간 회의실 화면

- 호스트와 참여자 모두 하나의 공통 채팅 창에서 보내고 봅니다(12월 9일). 화면에 보낸 사람, 보낸 시각, 내용이 보여 그대로 저장합니다. 보낸 사람(`sender_id`)은 이 회의의 참여자이고, 서버가 로그인한 회원으로 정합니다.
- 회의가 끝난 뒤에도 회의 기록으로 볼 수 있게 남깁니다. 채팅을 저장하지 않고 실시간 전달만 하기로 하면 이 테이블은 빠집니다([6절](#6-정해야-할-것)).

### 소속 관리와 지도 정보 (다음 단계) — 회색 테이블

ERDCloud의 "[organization_join_requests · organization_admins]", "[meeting_locations]" 메모와 같은 내용입니다. 첫 단계에서는 만들지 않고, DDL은 [5절](#5-ddl)의 "다음 단계" 블록에 따로 있습니다. 관리자 화면은 첫 단계 화면 설계에 없습니다.

- **왜 다음 단계인가.** 첫 단계(테스트)는 회원이 소속을 스스로 고릅니다. 아무나 아무 소속을 고를 수 있는 위험은 첫 단계에서 받아들이고(12월 9일 결정), 다음 단계에서 소속 관리자가 가입을 승인합니다.
- **소속 관리자**(`organization_admins`): 소속의 관리자 회원입니다. (`organization_id`, `member_id`)가 UNIQUE입니다. 관리자는 그 소속의 회원이어야 하고(API 확인), 첫 관리자는 운영자가 초기 데이터로 넣습니다. 관리자가 소속을 옮기거나 탈퇴하면 관리자 행을 지웁니다.
- **소속 가입 요청**(`organization_join_requests`): 회원이 소속을 고르면 대기(`PENDING`) 요청을 만들고, 소속 관리자가 승인(`APPROVED`)하거나 거절(`REJECTED`)합니다. 신청자는 취소(`CANCELED`)할 수 있습니다. 승인할 때 같은 트랜잭션에서 `members.organization_id`를 채우고, 요청 중에는 기존 소속을 그대로 둡니다.
  - 회원마다 대기 요청은 하나입니다. 생성 컬럼 `pending_member_id`(대기 중일 때만 `member_id`)에 UNIQUE를 걸어 막습니다.
  - 승인·거절이면 처리한 관리자(`reviewed_by_id`)와 처리 시각이 있어야 하고, 대기·취소면 둘 다 없어야 합니다(CHECK). 처리할 때 요청 행을 잠그고, 대기 상태인지와 처리하는 회원이 지금 그 소속의 관리자인지 확인합니다. 처리자는 관리자 행이 아니라 회원을 가리켜, 관리자에서 빠져도 처리 기록이 남습니다.
  - 첫 단계에서 스스로 고른 회원을 어떻게 할지는 [6절](#회원과-소속)에 남겼습니다.
- **외부 장소 지도 정보**(`meeting_locations`): 외부 미팅에만 0..1개(`meeting_id` UNIQUE)입니다. 화면에 보이는 장소 이름은 `meetings.location`이고, 이 테이블은 지도에 쓸 주소·좌표·지도 서비스의 장소 ID입니다. 위도·경도는 둘 다 있거나 둘 다 없고 범위를 검사하며, 장소 ID가 있으면 지도 서비스도 있어야 합니다(CHECK). 외부 미팅인지는 API에서 확인하고, 장소를 바꾸면 이 행을 고치고 내부 미팅으로 바꾸면 지웁니다. 최종 화면의 예약 폼에 도로명주소 칸이 있어 승격 여부를 [6절](#회의와-참여자)에서 정합니다.

---

## 4. 공통 규칙

[코드 컨벤션](https://github.com/7-dwarfs/Minty-be/issues/6) 초안의 DB 규칙을 따랐습니다.

- 테이블 이름은 snake_case 복수형, 컬럼 이름은 snake_case입니다.
- id는 `BIGINT AUTO_INCREMENT`, 시각은 `DATETIME(6)`입니다. 모든 테이블에 `created_at`, `updated_at`이 있습니다.
- 시각은 한국 시간(Asia/Seoul)으로 저장합니다(12월 8일 결정). `DATETIME(6)`은 시간대를 저장하지 않으므로 서버(JVM), DB 연결, JSON 변환의 시간대를 모두 Asia/Seoul로 맞추고, Java에서는 `LocalDateTime`을 씁니다. `application.example.yaml`의 DB 주소에는 이미 `serverTimezone=Asia/Seoul`이 있습니다.
- 상태·유형(enum)은 순서 번호가 아니라 이름 문자열(`VARCHAR`)로 저장합니다. 순서 번호로 저장하면 enum 순서를 바꿀 때 기존 데이터의 의미가 틀어집니다. 허용하는 값은 컬럼 설명에 적었습니다.
- 외래 키는 `ON DELETE` 옵션을 두지 않아, 참조하는 행이 있으면 상위 행을 지울 수 없습니다. 그래서 회원은 탈퇴 상태로, 참여자는 초대 취소(`CANCELED`)로 바꾸고 행은 지우지 않습니다.
- 외래 키 이름은 `fk_<테이블>_<컬럼>`, UNIQUE는 `uk_`, 조회 인덱스는 `idx_`로 시작합니다.
- ERDCloud에는 UNIQUE와 인덱스가 보이지 않아 컬럼 주석에 적습니다. 컬럼 하나의 UNIQUE는 주석 끝에 `, UNIQUE`, 여러 컬럼의 UNIQUE는 `(…와 함께 UNIQUE)`로 적습니다. 관계선은 회의록(회의당 하나), 회의 내용(녹음당 하나), 지도 정보(회의당 하나, 회색)만 1:0..1이고 나머지는 1:N입니다.
- 회의 안의 활동을 기록하는 컬럼(`sender_id`, `last_editor_id`, `published_by_id`, `editor_id`, `author_id`)은 회원이 아니라 참여자를 가리킵니다. 주석에 "참여자 ID"라고 적어 구분합니다.
- 조회 인덱스(`idx_…`)는 화면의 조회(회의실 중복 예약, 내 일정, 알림 목록, 채팅·발화 순서, 회의록 의견 목록, 부서 순서)를 보고 넣은 초안입니다. 구현할 때 실제 쿼리를 `EXPLAIN`으로 확인합니다. 외래 키 컬럼에는 MySQL(InnoDB)이 인덱스를 자동으로 만듭니다.
- 문자 집합은 MySQL 8 기본값(`utf8mb4`, `utf8mb4_0900_ai_ci`)이라 문자열 비교와 UNIQUE가 대소문자를 구분하지 않습니다. 그래서 소속·부서·회의실 이름과 외부 장소는 앞뒤 공백을 지우고 저장하고, 빈 글자는 받지 않습니다.
- 값 규칙 일부는 DB의 CHECK로 둡니다: 회의 장소는 둘 중 하나(`ck_meetings_place`), 최대 참여 인원 1 이상, 종료가 시작보다 뒤, 회의록 상태·기록 전 수정·배포 규칙. ERDCloud에는 CHECK가 보이지 않아 [5절 DDL](#5-ddl)과 JPA 엔티티에 있습니다. 엔티티에는 같은 이름의 `@CheckConstraint`를 둬 테스트 DB(`ddl-auto`)에도 생기게 합니다.
- ERDCloud에서는 타입마다 도메인(`bigint`, `var50`, `datetime6`, `date` 등)을 만들어 컬럼에 연결했습니다. 관계로 나중에 추가한 외래 키 컬럼은 ERDCloud 표의 아래쪽에 보여, 컬럼 순서가 아래 DDL과 조금 다릅니다.

---

## 5. DDL

MySQL 8.0.16 이상 기준입니다(CHECK가 실제로 적용되는 버전). 12월 10일 변경 4까지 반영한 아래 본 DDL을 로컬 MySQL 8.0의 빈 데이터베이스에서 실행해 테이블 15개, 외래 키 25개, CHECK 11개, UNIQUE 10개가 만들어지고 CHECK가 잘못된 값을 막는 것을 확인했습니다. 회색 "다음 단계" 테이블 4개는 아래 두 번째 블록에 따로 있고, 두 블록을 함께 실행하면 테이블 19개와 외래 키 33개입니다. ERDCloud의 테이블·컬럼(타입, NULL 허용, 기본값, 주석)·외래 키와 비교해 차이가 없음을 확인했습니다. 새로 만드는 CREATE 전체본이며 기존 DB에 적용하는 이관 스크립트는 아닙니다.

```sql
CREATE TABLE organizations (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '소속 ID',
    name         VARCHAR(100) NOT NULL COMMENT '소속 이름 (회사·기관, UNIQUE)',
    created_at   DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_organizations_name (name)
) COMMENT = '소속 (장소의 첫 번째 겹)';

CREATE TABLE departments (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '부서 ID',
    organization_id BIGINT      NOT NULL COMMENT '소속 ID',
    name            VARCHAR(50) NOT NULL COMMENT '부서 이름 (앞뒤 공백 제거, organization_id와 함께 UNIQUE)',
    sort_order      INT         NOT NULL DEFAULT 0 COMMENT '표시 순서 (작을수록 앞, 같으면 이름 순)',
    created_at      DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_departments_name (organization_id, name),
    KEY idx_departments_order (organization_id, sort_order),
    CONSTRAINT fk_departments_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id)
) COMMENT = '소속의 부서';

CREATE TABLE members (
    id                       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 ID',
    provider                 VARCHAR(20)  NOT NULL COMMENT 'OAuth 제공자: KAKAO, GITHUB',
    provider_id              VARCHAR(100) NOT NULL COMMENT '제공자의 사용자 ID (provider와 함께 UNIQUE, 탈퇴하면 withdrawn-회원ID로 바꿈)',
    name                     VARCHAR(50)  NULL     COMMENT '이름 (프로필 필수)',
    email                    VARCHAR(255) NULL     COMMENT '이메일 (프로필 필수)',
    phone                    VARCHAR(20)  NULL     COMMENT '전화번호 (프로필 필수)',
    birth_date               DATE         NULL     COMMENT '생일 (선택, 최종 화면에 입력칸 없음, 탈퇴하면 비움)',
    nickname                 VARCHAR(50)  NULL     COMMENT '닉네임 (선택)',
    organization_id          BIGINT       NULL     COMMENT '소속 ID (프로필 필수, 첫 단계는 회원이 목록에서 한 번 골라 연결, 변경은 운영자만)',
    department_id            BIGINT       NULL     COMMENT '부서 ID (선택, 회원 소속의 부서, 소속이 바뀌거나 탈퇴하면 비움)',
    job_title                VARCHAR(50)  NULL     COMMENT '직책 (선택)',
    profile_image_url        VARCHAR(500) NULL     COMMENT '프로필 사진 주소 (OAuth 제공자가 준 URL, 파일은 저장하지 않음, 로그인할 때 갱신)',
    profile_completed        BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '프로필 생성 여부',
    status                   VARCHAR(20)  NOT NULL COMMENT '상태: ACTIVE, WITHDRAWN',
    withdrawn_at             DATETIME(6)  NULL     COMMENT '탈퇴 시각',
    created_at               DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at               DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_members_provider (provider, provider_id),
    CONSTRAINT fk_members_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_members_department_id FOREIGN KEY (department_id) REFERENCES departments (id)
) COMMENT = '회원 (사람의 첫 번째 겹)';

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
    meeting_room_id BIGINT       NULL     COMMENT '사내 회의실 ID (내부 미팅, location과 둘 중 하나만)',
    title           VARCHAR(100) NOT NULL COMMENT '회의명',
    location        VARCHAR(255) NULL     COMMENT '외부 장소 (외부 미팅, meeting_room_id와 둘 중 하나만)',
    location_detail VARCHAR(255) NULL     COMMENT '외부 장소 상세 위치 및 안내 (선택)',
    event_color     VARCHAR(10)  NOT NULL DEFAULT 'GRAY' COMMENT '일정 색: GRAY, MINT, SKY, PURPLE, PINK, AMBER (회의에 하나, 예약 시 GRAY, 일정 수정에서 변경)',
    max_participants INT         NOT NULL COMMENT '최대 참여 인원 (호스트 포함, 초대 대기·수락을 셈, 사내 회의실이면 회의실 최대 인원 이하)',
    start_at        DATETIME(6)  NOT NULL COMMENT '시작 시각',
    end_at          DATETIME(6)  NOT NULL COMMENT '종료 시각',
    agenda          TEXT         NULL     COMMENT '회의 안건 및 메모 (선택)',
    status          VARCHAR(20)  NOT NULL COMMENT '상태: SCHEDULED, IN_PROGRESS, ENDED, CANCELED',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    CONSTRAINT ck_meetings_place CHECK ((meeting_room_id IS NULL) <> (location IS NULL) AND (location IS NULL OR CHAR_LENGTH(TRIM(location)) > 0)),
    CONSTRAINT ck_meetings_location_detail CHECK (location_detail IS NULL OR (meeting_room_id IS NULL AND CHAR_LENGTH(TRIM(location_detail)) > 0)),
    CONSTRAINT ck_meetings_max_participants CHECK (max_participants > 0),
    CONSTRAINT ck_meetings_time CHECK (end_at > start_at),
    KEY idx_meetings_room_start (meeting_room_id, start_at),
    KEY idx_meetings_host_start (host_id, start_at),
    CONSTRAINT fk_meetings_host_id FOREIGN KEY (host_id) REFERENCES members (id),
    CONSTRAINT fk_meetings_meeting_room_id FOREIGN KEY (meeting_room_id) REFERENCES meeting_rooms (id)
) COMMENT = '회의 (참여자가 한 장소에 모이는 현장 회의)';

CREATE TABLE meeting_participants (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '참여자 ID',
    meeting_id    BIGINT      NOT NULL COMMENT '회의 ID',
    member_id     BIGINT      NOT NULL COMMENT '회원 ID (회의 안에서 UNIQUE)',
    role          VARCHAR(20) NOT NULL COMMENT '역할: HOST, ATTENDEE',
    invite_status VARCHAR(20) NOT NULL COMMENT '초대 상태: PENDING, ACCEPTED, DECLINED, CANCELED (호스트는 ACCEPTED)',
    joined_at     DATETIME(6) NULL     COMMENT '처음 회의 화면을 연 시각 (NULL이면 열지 않음)',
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
    actor_id    BIGINT       NULL     COMMENT '알림을 일으킨 회원 ID (자동 요약 같은 시스템 알림은 NULL)',
    type        VARCHAR(30)  NOT NULL COMMENT '유형: MEETING_INVITED, MEETING_UPDATED, MEETING_CANCELED, MEETING_STARTED, MINUTES_CREATED, MINUTES_PUBLISHED',
    message     VARCHAR(255) NOT NULL COMMENT '알림 문구',
    read_at     DATETIME(6)  NULL     COMMENT '읽은 시각 (NULL이면 안 읽음)',
    created_at  DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at  DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_notifications_receiver_created (receiver_id, created_at),
    CONSTRAINT fk_notifications_receiver_id FOREIGN KEY (receiver_id) REFERENCES members (id),
    CONSTRAINT fk_notifications_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    CONSTRAINT fk_notifications_actor_id FOREIGN KEY (actor_id) REFERENCES members (id)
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
    start_ms      INT         NOT NULL COMMENT '시작 위치 (ms)',
    end_ms        INT         NOT NULL COMMENT '끝 위치 (ms)',
    content       TEXT        NOT NULL COMMENT '발화 텍스트',
    created_at    DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at    DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    KEY idx_transcript_segments_start (transcript_id, start_ms),
    CONSTRAINT fk_transcript_segments_transcript_id FOREIGN KEY (transcript_id) REFERENCES transcripts (id)
) COMMENT = '발화 (STT 구간별 텍스트)';

CREATE TABLE minutes (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회의록 ID',
    meeting_id       BIGINT       NOT NULL COMMENT '회의 ID, UNIQUE',
    status           VARCHAR(20)  NOT NULL COMMENT 'AI 요약 상태: PENDING(대기), PROCESSING(요약 중), COMPLETED(요약·저장 완료), FAILED(실패)',
    failed_at        DATETIME(6)  NULL     COMMENT '현재 요약 시도의 실패 시각 (FAILED일 때만 값이 있음, 다시 요약하거나 완료하면 NULL, 예전 FAILED 행은 NULL일 수 있음)',
    content          MEDIUMTEXT   NULL     COMMENT '회의록 문서 (TipTap JSON, 요약이 끝나기 전이면 NULL, COMPLETED이면 필수)',
    one_line_summary VARCHAR(255) NULL     COMMENT 'AI 한줄 요약 (요약을 마칠 때 저장, 요약 전·실패면 NULL)',
    version          INT          NOT NULL DEFAULT 0 COMMENT '동시 수정 확인용 버전 (저장·의견·되돌리기·배포마다 1 증가, 편집 마침은 그대로)',
    last_editor_id   BIGINT       NULL     COMMENT '마지막으로 저장한 참여자 ID (기록 전 수정이 있으면 그 주인)',
    unrecorded_since DATETIME(6)  NULL     COMMENT '기록 전 수정 시작 시각 (마지막 수정 기록 뒤 저장만 된 수정의 첫 저장 시각, 기록하면 NULL)',
    published_at     DATETIME(6)  NULL     COMMENT '배포 시각 (NULL이면 배포 전, 배포는 되돌릴 수 없음)',
    published_by_id  BIGINT       NULL     COMMENT '배포한 참여자 ID (호스트만)',
    created_at       DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    CONSTRAINT ck_minutes_completed_content CHECK (status <> 'COMPLETED' OR content IS NOT NULL),
    CONSTRAINT ck_minutes_failed_at CHECK (failed_at IS NULL OR status = 'FAILED'),
    CONSTRAINT ck_minutes_unrecorded CHECK (unrecorded_since IS NULL OR (status = 'COMPLETED' AND last_editor_id IS NOT NULL)),
    CONSTRAINT ck_minutes_published CHECK ((published_at IS NULL) = (published_by_id IS NULL) AND (published_at IS NULL OR (status = 'COMPLETED' AND unrecorded_since IS NULL))),
    UNIQUE KEY uk_minutes_meeting (meeting_id),
    CONSTRAINT fk_minutes_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id),
    CONSTRAINT fk_minutes_last_editor_id FOREIGN KEY (last_editor_id) REFERENCES meeting_participants (id),
    CONSTRAINT fk_minutes_published_by_id FOREIGN KEY (published_by_id) REFERENCES meeting_participants (id)
) COMMENT = '회의록';

CREATE TABLE minutes_revisions (
    id                       BIGINT      NOT NULL AUTO_INCREMENT COMMENT '수정 기록 ID',
    minutes_id               BIGINT      NOT NULL COMMENT '회의록 ID',
    revision_no              INT         NOT NULL COMMENT '기록 번호 (회의록 안에서 1부터, minutes_id와 함께 UNIQUE)',
    content                  MEDIUMTEXT  NOT NULL COMMENT '그 시점의 문서 전체 (TipTap JSON)',
    editor_id                BIGINT      NULL     COMMENT '저장한 참여자 ID (AI 생성이면 NULL)',
    change_type              VARCHAR(20) NOT NULL COMMENT '종류: AI_GENERATED, EDIT(편집을 마칠 때·다른 참여자가 이어서 고칠 때 저장만 된 수정을 기록), RESTORE, COMMENT(의견을 달며 생긴 기록)',
    restored_from_revision_no INT        NULL     COMMENT '되돌리기면 원래 기록 번호',
    created_at               DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at               DATETIME(6) NOT NULL COMMENT '수정 시각 (기록은 바꾸지 않으므로 생성 시각과 같음)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_minutes_revisions_no (minutes_id, revision_no),
    CONSTRAINT ck_minutes_revisions_editor CHECK ((change_type = 'AI_GENERATED') = (editor_id IS NULL)),
    CONSTRAINT ck_minutes_revisions_restore CHECK ((change_type = 'RESTORE') = (restored_from_revision_no IS NOT NULL)),
    CONSTRAINT fk_minutes_revisions_minutes_id FOREIGN KEY (minutes_id) REFERENCES minutes (id),
    CONSTRAINT fk_minutes_revisions_editor_id FOREIGN KEY (editor_id) REFERENCES meeting_participants (id)
) COMMENT = '회의록 수정 기록';

CREATE TABLE minutes_comments (
    id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '의견 ID',
    minutes_id     BIGINT        NOT NULL COMMENT '회의록 ID',
    author_id      BIGINT        NOT NULL COMMENT '쓴 참여자 ID',
    parent_id      BIGINT        NULL     COMMENT '답글이면 원 의견 ID',
    anchor_id      VARCHAR(36)   NULL     COMMENT '문서 안 comment 표시의 commentId (원 의견만, minutes_id와 함께 UNIQUE)',
    quoted_text    VARCHAR(500)  NULL     COMMENT '의견을 단 글 (서버가 문서에서 모아 500자로 자름, 원 의견만)',
    content        VARCHAR(2000) NOT NULL COMMENT '의견 내용',
    deleted_at     DATETIME(6)   NULL     COMMENT '삭제 시각 (행은 남김)',
    created_at     DATETIME(6)   NOT NULL COMMENT '생성 시각',
    updated_at     DATETIME(6)   NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_minutes_comments_anchor (minutes_id, anchor_id),
    CONSTRAINT ck_minutes_comments_anchor CHECK ((parent_id IS NULL) = (anchor_id IS NOT NULL)),
    KEY idx_minutes_comments_minutes (minutes_id, created_at),
    CONSTRAINT fk_minutes_comments_minutes_id FOREIGN KEY (minutes_id) REFERENCES minutes (id),
    CONSTRAINT fk_minutes_comments_author_id FOREIGN KEY (author_id) REFERENCES meeting_participants (id),
    CONSTRAINT fk_minutes_comments_parent_id FOREIGN KEY (parent_id) REFERENCES minutes_comments (id)
) COMMENT = '회의록 의견';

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

### 다음 단계 (회색)

첫 단계에서는 만들지 않습니다. 회색은 고도화 기능을 색으로만 구분하고, 관계(외래 키)는 다른 테이블처럼 적어 두었습니다(12월 10일 결정). 위 테이블이 이 테이블을 참조하지 않으므로 나중에 이 블록만 실행해 더할 수 있습니다.

```sql
-- 다음 단계 (ERDCloud 회색): 지금 만들지 않는 테이블. 소속 관리자 기능, 외부 장소 지도 정보, 화자 구분(고도화).
CREATE TABLE organization_admins (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '소속 관리자 ID',
    organization_id BIGINT      NOT NULL COMMENT '소속 ID',
    member_id       BIGINT      NOT NULL COMMENT '관리자 회원 ID (그 소속의 회원, organization_id와 함께 UNIQUE)',
    created_at      DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_organization_admins_member (organization_id, member_id),
    CONSTRAINT fk_organization_admins_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_organization_admins_member_id FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT = '소속 관리자 (다음 단계)';

CREATE TABLE organization_join_requests (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '소속 가입 요청 ID',
    member_id       BIGINT      NOT NULL COMMENT '요청한 회원 ID',
    organization_id BIGINT      NOT NULL COMMENT '가입하려는 소속 ID',
    status          VARCHAR(20) NOT NULL COMMENT '상태: PENDING, APPROVED, REJECTED, CANCELED(신청자 취소)',
    pending_member_id BIGINT AS (IF(status = 'PENDING', member_id, NULL)) VIRTUAL COMMENT '대기 중이면 member_id (생성 컬럼, UNIQUE: 회원당 대기 요청 하나)',
    reviewed_by_id  BIGINT      NULL     COMMENT '처리한 관리자 회원 ID',
    reviewed_at     DATETIME(6) NULL     COMMENT '처리 시각',
    created_at      DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_organization_join_requests_pending (pending_member_id),
    CONSTRAINT ck_organization_join_requests_review CHECK ((status IN ('APPROVED', 'REJECTED') AND reviewed_by_id IS NOT NULL AND reviewed_at IS NOT NULL) OR (status IN ('PENDING', 'CANCELED') AND reviewed_by_id IS NULL AND reviewed_at IS NULL)),
    KEY idx_organization_join_requests_status (organization_id, status, created_at),
    CONSTRAINT fk_organization_join_requests_member_id FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_organization_join_requests_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_organization_join_requests_reviewed_by_id FOREIGN KEY (reviewed_by_id) REFERENCES members (id)
) COMMENT = '소속 가입 요청 (다음 단계)';

CREATE TABLE meeting_locations (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '장소 정보 ID',
    meeting_id   BIGINT        NOT NULL COMMENT '회의 ID (외부 미팅만, UNIQUE)',
    address      VARCHAR(255)  NULL     COMMENT '지도 주소 (화면에 보이는 장소 이름은 meetings.location)',
    latitude     DECIMAL(10,7) NULL     COMMENT '위도',
    longitude    DECIMAL(10,7) NULL     COMMENT '경도',
    map_provider VARCHAR(20)   NULL     COMMENT '지도 서비스: KAKAO, NAVER, GOOGLE',
    map_place_id VARCHAR(100)  NULL     COMMENT '지도 서비스의 장소 ID',
    created_at   DATETIME(6)   NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6)   NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_locations_meeting (meeting_id),
    CONSTRAINT ck_meeting_locations_coords CHECK ((latitude IS NULL) = (longitude IS NULL) AND (latitude IS NULL OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180))),
    CONSTRAINT ck_meeting_locations_place CHECK (map_place_id IS NULL OR map_provider IS NOT NULL),
    CONSTRAINT fk_meeting_locations_meeting_id FOREIGN KEY (meeting_id) REFERENCES meetings (id)
) COMMENT = '외부 장소 지도 정보 (다음 단계)';

CREATE TABLE transcript_segment_speakers (
    id                    BIGINT      NOT NULL AUTO_INCREMENT COMMENT '발화 화자 ID',
    transcript_segment_id BIGINT      NOT NULL COMMENT '발화 ID (UNIQUE: 발화당 화자 하나)',
    speaker_label         VARCHAR(50) NOT NULL COMMENT '화자 분리 결과 (예: SPEAKER_1)',
    speaker_id            BIGINT      NULL     COMMENT '화자로 확인된 참여자 ID',
    created_at            DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at            DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uk_transcript_segment_speakers_segment (transcript_segment_id),
    CONSTRAINT fk_transcript_segment_speakers_transcript_segment_id FOREIGN KEY (transcript_segment_id) REFERENCES transcript_segments (id),
    CONSTRAINT fk_transcript_segment_speakers_speaker_id FOREIGN KEY (speaker_id) REFERENCES meeting_participants (id)
) COMMENT = '발화 화자 (고도화, 다음 단계)';
```

---

## 6. 정해야 할 것

12월 8일 검토에서 나온 질문을 더했습니다. "제안"은 지금 ERD가 따르는 안이고, 팀이 다르게 정하면 ERD를 고칩니다. 12월 8일에 정한 탈퇴·재가입, 같은 회의 참여자 확인, 시간대와 12월 9일에 정한 현장 회의, 소속 선택, 부서, 최대 참여 인원, 링크 입장은 3·4절로 옮겼습니다. 12월 10일에 정한 생일 선택과 알림의 보낸 회원도 3절로 옮기고, Figma 최종본과의 남은 결정 거리를 더했습니다.

### 회원과 소속

- **소속 데이터:** 소속, 부서, 사내 회의실을 누가 넣을지 정해야 합니다. 제안: 관리 화면이 없으므로 초기 데이터로 넣고, 테스트 단계에는 실제 회사 이름을 넣지 않습니다.
- **프로필 미완성 회원 초대:** 프로필(소속 포함)을 완성하지 않은 회원을 초대할 수 있는지 정해야 합니다. 제안: 초대는 할 수 있고, 입장과 열람은 프로필을 완성한 뒤에 합니다.
- **소속 변경:** 운영자가 회원의 소속을 바꾸면 이전 소속의 사내 회의실에 잡아 둔 예정된 회의를 어떻게 할지 정해야 합니다. 부서는 같은 트랜잭션에서 비웁니다.
- **여러 소속:** 지금은 회원 하나에 소속 하나, 부서 하나입니다. 여러 소속이나 겸직이 필요한지 정해야 합니다.
- **다른 소속 초대:** 다른 소속의 회원을 참여자로 초대할 수 있는지 정해야 합니다. 사내 회의실은 호스트 소속 것만 고릅니다.
- **소속·부서·회의실 폐쇄:** 지난 예약과 회원이 참조하므로 행을 지울 수 없습니다. 비활성화 컬럼(예: `status`)을 둘지 정해야 합니다.
- **프로필 이름·이메일 공급 경로:** Figma 최종본의 신규 프로필 화면에는 이름·이메일 입력칸이 없습니다. 제안: 필수 정책은 유지하고, 로그인 결과에 없는 값만 프로필에서 받습니다.
- **부서 입력:** Figma 최종본은 글 입력이고 ERD는 목록 선택입니다. 제안: 소속의 부서 목록 선택을 유지하고 자동 완성으로 찾습니다.
- **소속 승인 전환 (다음 단계):** 소속 관리자 승인을 도입할 때 첫 단계에서 스스로 고른 회원을 어떻게 할지 정해야 합니다. 제안: 그대로 인정하고, 전환할 때 첫 관리자를 처리자로 한 승인(`APPROVED`) 기록을 채워 넣습니다. 승인을 기다리는 회원의 초대·입장도 함께 정합니다.

### 회의와 참여자

- **참여자 권한:** 초대 상태별로 입장·회의록 열람·수정을 허용할지 정해야 합니다. 제안: 호스트와 수락(ACCEPTED)한 참여자만 허용하고, 대기·거절·취소와 탈퇴한 회원은 허용하지 않습니다.
- **참석자 수:** 화면의 "참석자 N명"이 초대 인원인지 실제 참석 인원인지 정해야 합니다. 제안: 목록에서는 호스트와 수락한 참여자를 세고, 예약 폼의 초대 예정자 수는 따로 보여 줍니다. 현장 회의라 회의 화면을 연 사람(`joined_at`)만 세면 실제보다 적게 나올 수 있습니다.
- **참여자 시간 겹침:** 한 사람이 같은 시간의 두 현장 회의에 초대되거나 예약할 때 경고할지, 막을지 정해야 합니다.
- **일정 연동:** 화면에 "연동 일정", "저장 시 캘린더 연동"이 있습니다. 앱 안의 캘린더만 쓰는지, 외부 캘린더(예: Google Calendar)와 연동하는지 정해야 합니다. 외부와 연동하면 외부 일정 ID 컬럼이 필요합니다.
- **외부 장소 지도·도로명주소:** Figma 최종본의 회의 예약 화면에는 선택한 장소의 도로명주소 칸이 있지만, 저장한 주소를 다시 보여 주는 화면은 없습니다. 제안: `meeting_locations`는 회색으로 두고 장소 검색을 붙일 때 승격합니다. 주소 한 줄만 저장하면 `meetings.location_address` 컬럼 하나도 선택지입니다.
- **외부 회의의 최대 참여 인원:** 예약 폼에 `max_participants` 입력칸이 없어 값의 출처를 정해야 합니다. 제안: 서버 설정의 고정 상한을 씁니다.

### 기록과 회의록

- **녹음 단위:** 회의당 녹음 파일 하나인지, 녹음을 멈췄다 다시 시작하면 여러 개인지 정해야 합니다. 여러 개면 발화의 경과 시간을 어느 녹음 기준으로 보여 줄지도 정해야 합니다.
- **STT 다시 하기:** 지금은 녹음 하나에 회의 내용 하나이고 다시 변환하면 덮어씁니다. 이전 결과를 남겨야 하면 `transcripts.recording_id`의 UNIQUE를 풉니다.
- **실행 과제 담당자:** 회의록이 문서가 되어 담당자·기한은 문서 안의 글로만 남습니다(12월 9일). 담당자별 과제 목록이나 기한 알림이 필요하면 별도 테이블을 다시 두거나 AI 결과를 따로 저장해야 합니다.
- **목록 화면의 건수:** "핵심 결정 N건 · 실행 과제 N건"을 문서에서 어떻게 셀지 정해야 합니다. 제안: 문서 구조로 항목을 구분할 수 있을 때만 계산하고, 자유 편집으로 구분이 어려우면 건수 표시를 뺍니다.
- **수정 기록 보존:** 기록은 지우지 않고 편집을 마칠 때마다 문서 전체를 남깁니다. 오래된 기록을 정리할 기간을 둘지 정해야 합니다. AI가 처음 만든 원본은 1번 기록(`AI_GENERATED`)으로 남습니다.
- **채팅 저장 여부:** 채팅을 저장하지 않고 실시간 전달만 하면 `chat_messages`는 빠집니다.
- **다시 요약하기 권한·횟수·실패 원인:** `FAILED`일 때 누가 다시 요약할 수 있는지, 최초 시도를 포함한 횟수와 실패 원인 표시를 정해야 합니다. 제안: 호스트만 최초 1회 + 재시도 3회로 제한하고, `retry_count`만 더합니다. 상한은 API에서 검사하고, 실패 원인은 저장하지 않으며 화면에는 정해진 실패 안내를 보여 줍니다.
- **기존 설명과 화면 차이:** 실행 과제 담당자·기한의 글 예시, "다시 시도" 버튼 이름, 하이라이트 4색은 Figma 최종본과 다름 — 회의록 수정 기능 작업 때 정함.
- **히스토리 번호와 사건:** 문서 기록 번호(`revision_no`)와 동시 수정용 `version`, 의견·답글·배포 사건의 표시를 정해야 합니다. 제안: 기존 기록 번호는 유지하고, 의견만 남긴 사건은 번호 없이 합쳐 보여 주며 중복 표시를 막습니다. 화면의 문서 버전 번호를 따로 매길지는 작업 전에 정합니다.
- **변경 요약과 하이라이트 집계:** 변경 설명·차이 표시와 "하이라이트 N"의 단위를 정해야 합니다. 제안: 인접한 문서 기록을 비교해 설명을 계산하고, 뜻을 구분할 수 없으면 "문서 내용 수정"으로 표시합니다. 하이라이트는 문서 표시로 유지하고 의견 스레드와 답글 수를 구분하며, 독립적인 작성자·시각 컬럼은 더하지 않습니다.
- **표준 템플릿:** 초기 문서의 3절·7절 구성을 정해야 합니다. 제안: 고정 초기 템플릿으로 시작하고, 문서에 적은 다음 일정은 예약과 별개로 둡니다. 한줄 요약은 12월 10일에 문서와 따로 컬럼(`one_line_summary`)으로 두기로 했습니다.
- **과거 이력과 복원 후 의견 연결:** 과거 의견의 수정 전 내용까지 재현할지, 복원한 문서에 표시가 없는 의견을 어떻게 다룰지 정해야 합니다. 제안: 불변 문서 기록과 현재 의견은 분리하고, 연결 없는 의견도 패널에 표시합니다. 삭제한 의견은 문서 복원만으로 되살리지 않습니다.
- **활동 표시:** 의견·답글 활동의 히스토리 문구·아이콘을 정해야 합니다. 제안: 의견·답글은 문서 수정 기록과 구분해 보여 줍니다. 회의록 수정 알림은 보내지 않습니다(12월 10일 결정).
- **상태 이름 맞추기:** 회의 내용(`transcripts.status`)은 아직 `PROCESSING`·`DONE`·`FAILED`입니다. 회의록과 같이 `PENDING`·`COMPLETED`로 맞출지 정해야 합니다. 제안: 맞춥니다.

### DB 규칙

- **CHECK 제약:** 회의록 테이블의 상태·기록 전 수정·배포 규칙과 회의의 장소·최대 참여 인원·시간 규칙은 12월 9일에 CHECK로 넣었습니다. 남은 값 규칙(`meeting_rooms.capacity > 0`, `end_ms >= start_ms`)도 DB의 CHECK로 둘지, JPA·API 검사로만 둘지 정해야 합니다.
- **Refresh Token 저장소:** DB 테이블로 잡았습니다. Redis를 쓰면 이 테이블은 빠집니다.
