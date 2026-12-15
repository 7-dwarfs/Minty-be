-- Minty 로컬 DB 변경 5 (init-v5.sql)
--
-- 하는 일
--   녹음을 받고 STT 워커에 비동기로 변환을 맡기는 데 필요한 상태와 컬럼을 더합니다(12월 14일).
--   - recordings.ended_at: 녹음을 마친 시각. NULL이면 아직 받는 중입니다.
--   - transcripts.status: PROCESSING, DONE, FAILED → PENDING, PROCESSING, COMPLETED, FAILED (minutes.status와 같은 이름)
--   - transcripts.stt_job_id, failed_at, retry_count: 워커 작업 번호, 마지막 실패 시각, 다시 시도한 횟수
--   테이블 정의는 docs/ERD.md 5절의 본 DDL과 같아집니다.
--
-- 이미 있는 데이터
--   DONE은 COMPLETED로 바꿉니다. 이미 있는 녹음은 모두 끝난 녹음으로 보고 ended_at에 updated_at을 넣습니다.
--
-- 실행 순서
--   1. init.sql      : 테이블 만들기
--   2. dummy.sql     : 예시 데이터 넣기
--   3. init-v2.sql   : 회원 생일 컬럼 지우기
--   4. init-v3.sql   : 회의 전문을 transcripts 한 컬럼으로
--   5. dummy-v2.sql  : 예시 데이터 2판 (선택)
--   6. init-v4.sql   : 회의 방송 시작·종료 시각
--   7. init-v5.sql   : 이 파일 (위 순서까지 실행한 DB에 한 번만 실행)
--   dummy-v2.sql은 DONE을 넣으므로 이 파일보다 먼저 실행합니다.
--
-- 실행 방법 (MySQL 8.0.16 이상, 저장소 루트에서)
--   mysql -u root -p -e "source minty/src/main/resources/db/init-v5.sql"

SET NAMES utf8mb4;

USE minty;

ALTER TABLE recordings
    ADD COLUMN ended_at DATETIME(6) NULL COMMENT '녹음을 마친 시각 (NULL이면 아직 받는 중)' AFTER duration_seconds;

UPDATE recordings SET ended_at = updated_at WHERE ended_at IS NULL;

UPDATE transcripts SET status = 'COMPLETED' WHERE status = 'DONE';

ALTER TABLE transcripts
    MODIFY COLUMN status VARCHAR(20) NOT NULL COMMENT '변환 상태: PENDING(대기), PROCESSING(변환 중), COMPLETED(변환·저장 완료), FAILED(실패)',
    ADD COLUMN stt_job_id  VARCHAR(64) NULL COMMENT 'STT 워커 작업 번호 (워커에 맡기기 전이면 NULL)' AFTER content,
    ADD COLUMN failed_at   DATETIME(6) NULL COMMENT '마지막 실패 시각 (FAILED일 때만 값이 있음)' AFTER stt_job_id,
    ADD COLUMN retry_count INT         NOT NULL DEFAULT 0 COMMENT '다시 시도한 횟수' AFTER failed_at,
    ADD CONSTRAINT ck_transcripts_completed_content CHECK (status <> 'COMPLETED' OR content IS NOT NULL),
    ADD CONSTRAINT ck_transcripts_failed_at CHECK (failed_at IS NULL OR status = 'FAILED');
