-- Minty 로컬 DB 생성 (init.sql)
--
-- 하는 일
--   데이터베이스 minty(utf8mb4)가 없으면 만들고, MVP 테이블 15개가 이미 있으면 지운 뒤 다시 만듭니다.
--   테이블 정의는 docs/ERD.md 5절의 본 DDL과 같습니다. 회색 "다음 단계" 테이블 4개
--   (organization_admins, organization_join_requests, meeting_locations, transcript_segment_speakers)는
--   고도화 기능이라 만들지 않습니다.
--
-- 주의
--   다시 실행하면 아래 테이블의 데이터가 모두 지워집니다. 로컬 개발 DB에서만 실행합니다.
--   데이터베이스 이름을 minty가 아닌 이름으로 쓰면 아래 CREATE DATABASE, ALTER DATABASE, USE의 minty를 바꿉니다.
--
-- 실행 순서
--   1. init.sql  : 테이블 만들기
--   2. dummy.sql : 예시 데이터 넣기
--
-- 실행 방법 (MySQL 8.0.16 이상)
--   MySQL Workbench: File > Open SQL Script로 이 파일을 열고 전체 실행(번개 아이콘)
--   명령 줄(저장소 루트에서, Windows PowerShell·cmd와 macOS 모두):
--     mysql -u root -p -e "source minty/src/main/resources/db/init.sql"
--
-- 스키마가 바뀌면
--   이 파일은 그대로 두고 init-v2.sql, init-v3.sql처럼 번호를 붙인 파일을 더합니다.
--   예시 데이터도 dummy-v2.sql, dummy-v3.sql처럼 더합니다.

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS minty
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;
-- 이미 있던 데이터베이스도 새로 만드는 테이블의 기본 문자셋을 utf8mb4로 맞춥니다.
ALTER DATABASE minty
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE minty;

-- 기존 테이블 지우기: 외래 키 순서와 관계없이 지우도록 잠시 외래 키 검사를 끕니다.
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS chat_messages;
DROP TABLE IF EXISTS minutes_comments;
DROP TABLE IF EXISTS minutes_revisions;
DROP TABLE IF EXISTS minutes;
DROP TABLE IF EXISTS transcript_segments;
DROP TABLE IF EXISTS transcripts;
DROP TABLE IF EXISTS recordings;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS meeting_participants;
DROP TABLE IF EXISTS meetings;
DROP TABLE IF EXISTS meeting_rooms;
DROP TABLE IF EXISTS refresh_tokens;
DROP TABLE IF EXISTS members;
DROP TABLE IF EXISTS departments;
DROP TABLE IF EXISTS organizations;
SET FOREIGN_KEY_CHECKS = 1;

-- 테이블 만들기 (docs/ERD.md 5절 본 DDL)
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
