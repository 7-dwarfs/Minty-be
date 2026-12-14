-- Minty 로컬 DB 변경 3 (init-v3.sql)
--
-- 하는 일
--   회의 전문을 회의 내용(transcripts)의 content 한 컬럼에 저장하고, 발화 테이블(transcript_segments)을 지웁니다(12월 14일).
--   테이블 정의는 docs/ERD.md 5절의 본 DDL과 같아집니다.
--
-- 주의
--   transcript_segments의 데이터는 옮기지 않고 지웁니다. 로컬 개발 DB에서만 실행합니다.
--
-- 실행 순서
--   1. init.sql     : 테이블 만들기
--   2. dummy.sql    : 예시 데이터 넣기
--   3. init-v2.sql  : 회원 생일 컬럼 지우기
--   4. init-v3.sql  : 이 파일 (init-v2.sql까지 실행한 DB에 한 번만 실행)
--
-- 실행 방법 (MySQL 8.0.16 이상, 저장소 루트에서)
--   mysql -u root -p -e "source minty/src/main/resources/db/init-v3.sql"

SET NAMES utf8mb4;

USE minty;

ALTER TABLE transcripts
    ADD COLUMN content MEDIUMTEXT NULL COMMENT '회의 전문 (변환이 끝나기 전·실패하면 NULL)' AFTER status;

DROP TABLE transcript_segments;
