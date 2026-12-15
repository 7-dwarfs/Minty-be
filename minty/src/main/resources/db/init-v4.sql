-- Minty 로컬 DB 변경 4 (init-v4.sql)
--
-- 하는 일
--   회의(meetings)에 방송 시작 시각(broadcast_started_at)과 방송 종료 시각(broadcast_ended_at)을 더합니다(12월 15일).
--   주최자가 처음 입장해 방송을 시작한 시각과 방송이 끝난 시각이고, 그 전에는 NULL입니다.
--   테이블 정의는 docs/ERD.md 5절의 본 DDL과 같아집니다.
--
-- 주의
--   이미 있는 회의 행은 두 컬럼이 NULL로 남습니다. 데이터는 지우지 않습니다.
--
-- 실행 순서
--   1. init.sql      : 테이블 만들기
--   2. dummy.sql     : 예시 데이터 넣기
--   3. init-v2.sql   : 회원 생일 컬럼 지우기
--   4. init-v3.sql   : 회의 전문을 한 컬럼에 저장
--   5. dummy-v2.sql  : 예시 데이터 2판 넣기 (선택)
--   6. init-v4.sql   : 이 파일 (init-v3.sql까지 실행한 DB에 한 번만 실행)
--
-- 실행 방법 (MySQL 8.0.16 이상, 저장소 루트에서)
--   mysql -u root -p -e "source minty/src/main/resources/db/init-v4.sql"

SET NAMES utf8mb4;

USE minty;

ALTER TABLE meetings
    ADD COLUMN broadcast_started_at DATETIME(6) NULL COMMENT '방송 시작 시각 (주최자가 처음 입장해 방송을 시작한 시각, 시작 전 NULL)' AFTER status,
    ADD COLUMN broadcast_ended_at   DATETIME(6) NULL COMMENT '방송 종료 시각 (방송이 끝나기 전 NULL)' AFTER broadcast_started_at;
