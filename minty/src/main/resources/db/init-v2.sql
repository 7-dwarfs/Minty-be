-- Minty 로컬 DB 변경 2 (init-v2.sql)
--
-- 하는 일
--   회원 테이블에서 생일(birth_date)을 지웁니다. 최종 화면에 입력칸이 없어 받지 않기로 했습니다(12월 11일).
--   테이블 정의는 docs/ERD.md 5절의 본 DDL과 같아집니다.
--
-- 실행 순서
--   1. init.sql     : 테이블 만들기
--   2. dummy.sql    : 예시 데이터 넣기
--   3. init-v2.sql  : 이 파일 (init.sql을 이미 실행한 DB에 한 번만 실행)
--
-- 실행 방법 (MySQL 8.0.16 이상, 저장소 루트에서)
--   mysql -u root -p -e "source minty/src/main/resources/db/init-v2.sql"

SET NAMES utf8mb4;

USE minty;

ALTER TABLE members DROP COLUMN birth_date;
