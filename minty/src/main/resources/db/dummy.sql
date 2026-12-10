-- Minty 로컬 예시 데이터 (dummy.sql)
--
-- 넣는 데이터
--   소속 3곳, 소속마다 부서와 사내 회의실. 이름은 모두 테스트용으로 지은 것입니다.
--   회원과 회의는 넣지 않습니다. 회원은 소셜 로그인으로 만들어지고, 프로필 입력에서 이 소속과 부서를 고릅니다.
--
-- 실행 순서
--   init.sql로 테이블을 새로 만든 바로 다음에 실행합니다.
--   ID를 직접 넣으므로 다시 넣으려면 init.sql부터 다시 실행합니다.
--
-- 실행 방법 (저장소 루트에서)
--   MySQL Workbench: File > Open SQL Script로 이 파일을 열고 전체 실행
--   명령 줄: mysql -u root -p -e "source minty/src/main/resources/db/dummy.sql"
--
-- 스키마가 바뀌면
--   이 파일은 그대로 두고 dummy-v2.sql, dummy-v3.sql처럼 번호를 붙인 파일을 더합니다.

SET NAMES utf8mb4;
USE minty;

-- 시각은 한국 시간으로 저장합니다(docs/ERD.md 4절).
SET time_zone = '+09:00';
SET @now = NOW(6);

INSERT INTO organizations (id, name, created_at, updated_at) VALUES
    (1, '민티 테스트 회사', @now, @now),
    (2, '샘플 연구소', @now, @now),
    (3, '데모 디자인 스튜디오', @now, @now);

INSERT INTO departments (id, organization_id, name, sort_order, created_at, updated_at) VALUES
    (1, 1, '개발팀', 1, @now, @now),
    (2, 1, '기획팀', 2, @now, @now),
    (3, 1, '디자인팀', 3, @now, @now),
    (4, 1, '인사팀', 4, @now, @now),
    (5, 2, 'AI 연구팀', 1, @now, @now),
    (6, 2, '데이터팀', 2, @now, @now),
    (7, 2, '경영지원팀', 3, @now, @now),
    (8, 3, 'UX팀', 1, @now, @now),
    (9, 3, '브랜드팀', 2, @now, @now);

INSERT INTO meeting_rooms (id, organization_id, name, capacity, created_at, updated_at) VALUES
    (1, 1, '본사 4층 소회의실', 4, @now, @now),
    (2, 1, '본사 4층 중회의실', 8, @now, @now),
    (3, 1, '본사 5층 대회의실', 20, @now, @now),
    (4, 2, '연구동 2층 세미나실', 12, @now, @now),
    (5, 2, '연구동 3층 회의실', 6, @now, @now),
    (6, 3, '스튜디오 1층 회의실', 6, @now, @now);
