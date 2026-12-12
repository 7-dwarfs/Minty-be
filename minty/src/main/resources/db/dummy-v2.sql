-- Minty 로컬 예시 데이터 2판 (dummy-v2.sql)
--
-- 넣는 데이터
--   예시 회원 7명, 회의 10개(종료·진행 중·예정·취소), 참여자, 녹음과 회의 내용(발화),
--   회의록(완료·배포·실패·요약 중·대기), 수정 기록, 의견, 채팅, 알림.
--   이름과 연락처는 모두 테스트용으로 지은 것입니다.
--
-- 이미 있는 데이터를 지우지 않습니다
--   DELETE·TRUNCATE·DROP TABLE을 쓰지 않고 행을 더하기만 합니다. ID는 DB가 자동으로 매깁니다.
--   소속·부서·회의실은 dummy.sql의 이름으로 찾습니다. 없으면 소속을 비우고, 회의 장소는 외부 장소로 넣습니다.
--   예시 회원의 provider_id는 dummy-v2-로 시작합니다(실제 소셜 계정과 겹치지 않음).
--   예시 회원이 이미 있으면 아무것도 넣지 않고 끝납니다. 두 번 실행해도 중복되지 않습니다.
--
-- 내 계정을 예시 회의에 넣기 (선택)
--   아래 SET @my_member_id = NULL; 의 NULL을 내 회원 ID로 바꾸면,
--   내 계정이 예시 회의 4개(종료·진행 중·예정·초대 대기)의 참석자가 되고 알림 3개를 받습니다.
--   내 회원 ID 찾기: SELECT id, provider, name, email FROM members;
--   NULL로 두거나 없는 ID면 내 계정은 연결하지 않습니다.
--
-- 실행 순서
--   init.sql → dummy.sql → init-v2.sql(생일 컬럼 삭제) 다음에 실행합니다.
--   회의 날짜는 실행한 날을 기준으로 정합니다(예: 3일 전에 끝난 회의, 4일 뒤 예정 회의).
--
-- 실행 방법 (저장소 루트에서)
--   MySQL Workbench: File > Open SQL Script로 이 파일을 열고 전체 실행
--   명령 줄: mysql -u root -p -e "source minty/src/main/resources/db/dummy-v2.sql"
--
-- 스키마가 바뀌면
--   이 파일은 그대로 두고 dummy-v3.sql처럼 번호를 붙인 파일을 더합니다.

SET NAMES utf8mb4;
USE minty;

-- 시각은 한국 시간으로 저장합니다(docs/ERD.md 4절).
SET time_zone = '+09:00';

-- 내 회원 ID (선택). 예: SET @my_member_id = 12;
SET @my_member_id = NULL;

DROP PROCEDURE IF EXISTS minty_dummy_v2;

DELIMITER //

CREATE PROCEDURE minty_dummy_v2()
proc: BEGIN
    DECLARE v_now DATETIME(6) DEFAULT NOW(6);
    DECLARE v_today DATE DEFAULT CURDATE();
    DECLARE v_me BIGINT DEFAULT NULL;
    DECLARE v_org1, v_org2, v_dept_dev, v_dept_plan, v_dept_design, v_dept_ai BIGINT DEFAULT NULL;
    DECLARE v_room_small, v_room_mid, v_room_big, v_room_lab BIGINT DEFAULT NULL;
    DECLARE m_a, m_b, m_c, m_d, m_e, m_new, m_out BIGINT;
    DECLARE mt1, mt2, mt3, mt4, mt5, mt6, mt7, mt8, mt9, mt10 BIGINT;
    DECLARE p1a, p1b, p1c, p2b, p2c, p6a, p6b BIGINT;
    DECLARE v_rec, v_tr, v_min, v_cm BIGINT;
    DECLARE v_doc1_ai, v_doc1_edit, v_doc1_comment, v_doc1_now, v_doc2_ai, v_doc2_now, v_doc10 MEDIUMTEXT;

    IF EXISTS (SELECT 1 FROM members WHERE provider = 'KAKAO' AND provider_id = 'dummy-v2-1') THEN
        SELECT '예시 데이터가 이미 있어 아무것도 넣지 않았습니다.' AS result;
        LEAVE proc;
    END IF;

    IF @my_member_id IS NOT NULL
        AND EXISTS (SELECT 1 FROM members WHERE id = @my_member_id AND status = 'ACTIVE') THEN
        SET v_me = @my_member_id;
    END IF;

    -- dummy.sql의 소속·부서·회의실을 이름으로 찾습니다(없으면 NULL).
    SELECT id INTO v_org1 FROM organizations WHERE name = '민티 테스트 회사';
    SELECT id INTO v_org2 FROM organizations WHERE name = '샘플 연구소';
    SELECT id INTO v_dept_dev FROM departments WHERE organization_id = v_org1 AND name = '개발팀';
    SELECT id INTO v_dept_plan FROM departments WHERE organization_id = v_org1 AND name = '기획팀';
    SELECT id INTO v_dept_design FROM departments WHERE organization_id = v_org1 AND name = '디자인팀';
    SELECT id INTO v_dept_ai FROM departments WHERE organization_id = v_org2 AND name = 'AI 연구팀';
    SELECT id INTO v_room_small FROM meeting_rooms WHERE organization_id = v_org1 AND name = '본사 4층 소회의실';
    SELECT id INTO v_room_mid FROM meeting_rooms WHERE organization_id = v_org1 AND name = '본사 4층 중회의실';
    SELECT id INTO v_room_big FROM meeting_rooms WHERE organization_id = v_org1 AND name = '본사 5층 대회의실';
    SELECT id INTO v_room_lab FROM meeting_rooms WHERE organization_id = v_org2 AND name = '연구동 2층 세미나실';

    -- ---------- 회원 ----------
    -- 프로필 입력을 마친 회원 5명, 프로필 입력 전 회원 1명, 탈퇴한 회원 1명
    INSERT INTO members (provider, provider_id, name, email, phone, nickname, organization_id, department_id,
                         job_title, profile_completed, status, created_at, updated_at)
    VALUES ('KAKAO', 'dummy-v2-1', '홍길동', 'gildong@example.com', '010-0000-0001', '길동', v_org1,
            v_dept_dev, '팀장', IF(v_org1 IS NULL, FALSE, TRUE), 'ACTIVE', v_now, v_now);
    SET m_a = LAST_INSERT_ID();
    INSERT INTO members (provider, provider_id, name, email, phone, nickname, organization_id, department_id,
                         job_title, profile_completed, status, created_at, updated_at)
    VALUES ('KAKAO', 'dummy-v2-2', '김철수', 'chulsoo@example.com', '010-0000-0002', NULL, v_org1,
            v_dept_plan, '매니저', IF(v_org1 IS NULL, FALSE, TRUE), 'ACTIVE', v_now, v_now);
    SET m_b = LAST_INSERT_ID();
    INSERT INTO members (provider, provider_id, name, email, phone, nickname, organization_id, department_id,
                         job_title, profile_completed, status, created_at, updated_at)
    VALUES ('GITHUB', 'dummy-v2-3', '이영희', 'younghee@example.com', '010-0000-0003', '영희', v_org1,
            v_dept_design, '디자이너', IF(v_org1 IS NULL, FALSE, TRUE), 'ACTIVE', v_now, v_now);
    SET m_c = LAST_INSERT_ID();
    INSERT INTO members (provider, provider_id, name, email, phone, nickname, organization_id, department_id,
                         job_title, profile_completed, status, created_at, updated_at)
    VALUES ('GITHUB', 'dummy-v2-4', '박민수', 'minsoo@example.com', '010-0000-0004', NULL, v_org1,
            v_dept_dev, '개발자', IF(v_org1 IS NULL, FALSE, TRUE), 'ACTIVE', v_now, v_now);
    SET m_d = LAST_INSERT_ID();
    INSERT INTO members (provider, provider_id, name, email, phone, nickname, organization_id, department_id,
                         job_title, profile_completed, status, created_at, updated_at)
    VALUES ('KAKAO', 'dummy-v2-5', '최지우', 'jiwoo@example.com', '010-0000-0005', NULL, v_org2,
            v_dept_ai, '연구원', IF(v_org2 IS NULL, FALSE, TRUE), 'ACTIVE', v_now, v_now);
    SET m_e = LAST_INSERT_ID();
    INSERT INTO members (provider, provider_id, profile_completed, status, created_at, updated_at)
    VALUES ('KAKAO', 'dummy-v2-6', FALSE, 'ACTIVE', v_now, v_now);
    SET m_new = LAST_INSERT_ID();
    -- 탈퇴하면 provider_id를 withdrawn-회원ID로 바꾸고 프로필을 비웁니다(docs/ERD.md 3절).
    INSERT INTO members (provider, provider_id, profile_completed, status, withdrawn_at, created_at, updated_at)
    VALUES ('GITHUB', 'dummy-v2-7', TRUE, 'WITHDRAWN', v_now - INTERVAL 1 DAY, v_now, v_now);
    SET m_out = LAST_INSERT_ID();
    UPDATE members SET provider_id = CONCAT('withdrawn-', m_out) WHERE id = m_out;

    -- ---------- 회의 ----------
    -- 사내 회의실이 없으면 같은 이름의 외부 장소로 넣습니다(회의실과 외부 장소 중 하나만).
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          agenda, status, created_at, updated_at)
    VALUES (m_a, v_room_mid, '주간 서비스 기획 회의', IF(v_room_mid IS NULL, '본사 4층 중회의실', NULL), 'MINT', 8,
            TIMESTAMP(v_today - INTERVAL 3 DAY, '14:00:00'), TIMESTAMP(v_today - INTERVAL 3 DAY, '15:00:00'),
            '회의록 편집 화면 진행 상황 공유', 'ENDED', v_now, v_now);
    SET mt1 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, title, location, location_detail, event_color, max_participants, start_at, end_at,
                          agenda, status, created_at, updated_at)
    VALUES (m_b, '출시 점검 회의', '강남역 공유 오피스', '3층 B룸, 입구에서 이름을 말하면 안내해 줍니다', 'SKY', 6,
            TIMESTAMP(v_today - INTERVAL 2 DAY, '10:00:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '11:00:00'),
            '출시 전 점검 목록 확인', 'ENDED', v_now, v_now);
    SET mt2 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          status, created_at, updated_at)
    VALUES (m_a, v_room_small, '디자인 리뷰', IF(v_room_small IS NULL, '본사 4층 소회의실', NULL), 'PURPLE', 4,
            TIMESTAMP(v_today - INTERVAL 1 DAY, '16:00:00'), TIMESTAMP(v_today - INTERVAL 1 DAY, '17:00:00'),
            'ENDED', v_now, v_now);
    SET mt3 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          agenda, status, created_at, updated_at)
    VALUES (m_c, v_room_big, '스프린트 회고', IF(v_room_big IS NULL, '본사 5층 대회의실', NULL), 'PINK', 10,
            v_now - INTERVAL 3 HOUR, v_now - INTERVAL 2 HOUR,
            '이번 스프린트에서 잘한 점과 아쉬운 점', 'ENDED', v_now, v_now);
    SET mt4 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          status, created_at, updated_at)
    VALUES (m_a, v_room_mid, '고객 인터뷰 정리', IF(v_room_mid IS NULL, '본사 4층 중회의실', NULL), 'AMBER', 8,
            v_now - INTERVAL 70 MINUTE, v_now - INTERVAL 10 MINUTE, 'ENDED', v_now, v_now);
    SET mt5 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          agenda, status, created_at, updated_at)
    VALUES (m_a, v_room_small, '긴급 장애 대응 회의', IF(v_room_small IS NULL, '본사 4층 소회의실', NULL), 'GRAY', 4,
            v_now - INTERVAL 20 MINUTE, v_now + INTERVAL 40 MINUTE,
            '결제 오류 원인 확인', 'IN_PROGRESS', v_now, v_now);
    SET mt6 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          agenda, status, created_at, updated_at)
    VALUES (m_a, v_room_mid, '월간 결산 회의', IF(v_room_mid IS NULL, '본사 4층 중회의실', NULL), 'GRAY', 8,
            TIMESTAMP(v_today + INTERVAL 4 DAY, '14:00:00'), TIMESTAMP(v_today + INTERVAL 4 DAY, '15:00:00'),
            '이번 달 실적과 다음 달 계획', 'SCHEDULED', v_now, v_now);
    SET mt7 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, title, location, event_color, max_participants, start_at, end_at,
                          status, created_at, updated_at)
    VALUES (m_b, '협력사 미팅', '판교역 카페', 'GRAY', 4,
            TIMESTAMP(v_today + INTERVAL 7 DAY, '15:00:00'), TIMESTAMP(v_today + INTERVAL 7 DAY, '16:00:00'),
            'SCHEDULED', v_now, v_now);
    SET mt8 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          status, created_at, updated_at)
    VALUES (m_a, v_room_small, '채용 면접 준비', IF(v_room_small IS NULL, '본사 4층 소회의실', NULL), 'GRAY', 4,
            TIMESTAMP(v_today + INTERVAL 1 DAY, '10:00:00'), TIMESTAMP(v_today + INTERVAL 1 DAY, '11:00:00'),
            'CANCELED', v_now, v_now);
    SET mt9 = LAST_INSERT_ID();
    INSERT INTO meetings (host_id, meeting_room_id, title, location, event_color, max_participants, start_at, end_at,
                          status, created_at, updated_at)
    VALUES (m_e, v_room_lab, '모델 성능 리뷰', IF(v_room_lab IS NULL, '연구동 2층 세미나실', NULL), 'SKY', 12,
            TIMESTAMP(v_today - INTERVAL 1 DAY, '13:00:00'), TIMESTAMP(v_today - INTERVAL 1 DAY, '14:00:00'),
            'ENDED', v_now, v_now);
    SET mt10 = LAST_INSERT_ID();

    -- ---------- 참여자 ----------
    -- 호스트는 ACCEPTED. 참석자는 초대 대기·수락·거절·취소. 회의록 기록에 쓰는 참여자 ID는 변수에 담습니다.
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt1, m_a, 'HOST', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 3 DAY, '13:58:00'), v_now, v_now);
    SET p1a = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt1, m_b, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 3 DAY, '14:01:00'), v_now, v_now);
    SET p1b = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt1, m_c, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 3 DAY, '14:02:00'), v_now, v_now);
    SET p1c = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt1, m_out, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 3 DAY, '14:03:00'), v_now, v_now);

    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt2, m_b, 'HOST', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 2 DAY, '09:59:00'), v_now, v_now);
    SET p2b = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt2, m_c, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 2 DAY, '10:05:00'), v_now, v_now);
    SET p2c = LAST_INSERT_ID();

    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt2, m_a, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 2 DAY, '10:00:00'), v_now, v_now),
           (mt3, m_a, 'HOST', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 1 DAY, '16:00:00'), v_now, v_now),
           (mt3, m_c, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 1 DAY, '16:00:00'), v_now, v_now),
           (mt3, m_d, 'ATTENDEE', 'DECLINED', NULL, v_now, v_now),
           (mt4, m_c, 'HOST', 'ACCEPTED', v_now - INTERVAL 3 HOUR, v_now, v_now),
           (mt4, m_a, 'ATTENDEE', 'ACCEPTED', v_now - INTERVAL 3 HOUR, v_now, v_now),
           (mt4, m_d, 'ATTENDEE', 'ACCEPTED', v_now - INTERVAL 3 HOUR, v_now, v_now),
           (mt5, m_a, 'HOST', 'ACCEPTED', v_now - INTERVAL 70 MINUTE, v_now, v_now),
           (mt5, m_b, 'ATTENDEE', 'ACCEPTED', v_now - INTERVAL 70 MINUTE, v_now, v_now),
           (mt7, m_a, 'HOST', 'ACCEPTED', NULL, v_now, v_now),
           (mt7, m_b, 'ATTENDEE', 'ACCEPTED', NULL, v_now, v_now),
           (mt7, m_c, 'ATTENDEE', 'PENDING', NULL, v_now, v_now),
           (mt8, m_b, 'HOST', 'ACCEPTED', NULL, v_now, v_now),
           (mt8, m_a, 'ATTENDEE', 'PENDING', NULL, v_now, v_now),
           (mt9, m_a, 'HOST', 'ACCEPTED', NULL, v_now, v_now),
           (mt9, m_b, 'ATTENDEE', 'CANCELED', NULL, v_now, v_now),
           (mt10, m_e, 'HOST', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 1 DAY, '13:00:00'), v_now, v_now);

    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt6, m_a, 'HOST', 'ACCEPTED', v_now - INTERVAL 20 MINUTE, v_now, v_now);
    SET p6a = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt6, m_b, 'ATTENDEE', 'ACCEPTED', v_now - INTERVAL 19 MINUTE, v_now, v_now);
    SET p6b = LAST_INSERT_ID();
    INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at, created_at, updated_at)
    VALUES (mt6, m_d, 'ATTENDEE', 'ACCEPTED', NULL, v_now, v_now);

    -- ---------- 녹음·회의 내용·발화 ----------
    -- 회의 1·2·3·10은 변환 완료(DONE), 회의 4는 변환 중(PROCESSING). 회의 5는 녹음이 아직 없습니다.
    INSERT INTO recordings (meeting_id, file_path, duration_seconds, created_at, updated_at)
    VALUES (mt1, 'recordings/dummy-v2-weekly-planning.webm', 3540, v_now, v_now);
    SET v_rec = LAST_INSERT_ID();
    INSERT INTO transcripts (recording_id, status, created_at, updated_at) VALUES (v_rec, 'DONE', v_now, v_now);
    SET v_tr = LAST_INSERT_ID();
    INSERT INTO transcript_segments (transcript_id, start_ms, end_ms, content, created_at, updated_at)
    VALUES (v_tr, 0, 8000, '이번 주 회의를 시작하겠습니다. 회의록 편집 화면 진행 상황부터 보겠습니다.', v_now, v_now),
           (v_tr, 9000, 17000, '자동 저장과 의견 달기는 동작합니다. 배포 기능도 붙였습니다.', v_now, v_now),
           (v_tr, 18000, 26000, '수정 기록이 너무 잘게 쪼개지지 않으면 좋겠습니다.', v_now, v_now),
           (v_tr, 27000, 35000, '그럼 편집을 마칠 때 기록을 남기는 방식으로 하죠.', v_now, v_now),
           (v_tr, 36000, 44000, '다음 주까지 저장 버튼 위치를 정리해서 공유하겠습니다.', v_now, v_now);

    INSERT INTO recordings (meeting_id, file_path, duration_seconds, created_at, updated_at)
    VALUES (mt2, 'recordings/dummy-v2-release-check.webm', 3300, v_now, v_now);
    SET v_rec = LAST_INSERT_ID();
    INSERT INTO transcripts (recording_id, status, created_at, updated_at) VALUES (v_rec, 'DONE', v_now, v_now);
    SET v_tr = LAST_INSERT_ID();
    INSERT INTO transcript_segments (transcript_id, start_ms, end_ms, content, created_at, updated_at)
    VALUES (v_tr, 0, 8000, '출시 전 점검 목록을 하나씩 보겠습니다.', v_now, v_now),
           (v_tr, 9000, 17000, '결제 테스트는 모두 통과했습니다.', v_now, v_now),
           (v_tr, 18000, 26000, '알림 문구는 한 번 더 다듬어야 합니다.', v_now, v_now),
           (v_tr, 27000, 35000, '배포는 금요일 오후로 하겠습니다.', v_now, v_now);

    INSERT INTO recordings (meeting_id, file_path, duration_seconds, created_at, updated_at)
    VALUES (mt3, 'recordings/dummy-v2-design-review.webm', 2700, v_now, v_now);
    SET v_rec = LAST_INSERT_ID();
    INSERT INTO transcripts (recording_id, status, created_at, updated_at) VALUES (v_rec, 'DONE', v_now, v_now);
    SET v_tr = LAST_INSERT_ID();
    INSERT INTO transcript_segments (transcript_id, start_ms, end_ms, content, created_at, updated_at)
    VALUES (v_tr, 0, 8000, '오늘은 회의록 화면의 시안을 보겠습니다.', v_now, v_now),
           (v_tr, 9000, 17000, '하이라이트 색은 세 가지로 줄이면 좋겠습니다.', v_now, v_now),
           (v_tr, 18000, 26000, '의견 패널은 오른쪽에 고정하는 안으로 가겠습니다.', v_now, v_now);

    INSERT INTO recordings (meeting_id, file_path, duration_seconds, created_at, updated_at)
    VALUES (mt4, 'recordings/dummy-v2-retro.webm', 3600, v_now, v_now);
    SET v_rec = LAST_INSERT_ID();
    INSERT INTO transcripts (recording_id, status, created_at, updated_at) VALUES (v_rec, 'PROCESSING', v_now, v_now);

    INSERT INTO recordings (meeting_id, file_path, duration_seconds, created_at, updated_at)
    VALUES (mt10, 'recordings/dummy-v2-model-review.webm', 1800, v_now, v_now);
    SET v_rec = LAST_INSERT_ID();
    INSERT INTO transcripts (recording_id, status, created_at, updated_at) VALUES (v_rec, 'DONE', v_now, v_now);
    SET v_tr = LAST_INSERT_ID();
    INSERT INTO transcript_segments (transcript_id, start_ms, end_ms, content, created_at, updated_at)
    VALUES (v_tr, 0, 8000, '모델 정확도는 지난주보다 3퍼센트 올랐습니다.', v_now, v_now),
           (v_tr, 9000, 17000, '잡음이 많은 녹음에서는 아직 오류가 많습니다.', v_now, v_now);

    -- ---------- 회의록 ----------
    -- 문서는 TipTap JSON입니다. 의견을 단 글에는 comment 표시(commentId)가 붙습니다.
    SET v_doc1_ai = '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"요약"}]},{"type":"paragraph","content":[{"type":"text","text":"회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다."}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"결정 사항"}]},{"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"수정 기록은 편집을 마칠 때 남긴다."}]}]}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},{"type":"taskList","content":[{"type":"taskItem","attrs":{"checked":false},"content":[{"type":"paragraph","content":[{"type":"text","text":"저장 버튼 위치 정리 (홍길동)"}]}]}]}]}';
    SET v_doc1_edit = '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"요약"}]},{"type":"paragraph","content":[{"type":"text","text":"회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다."}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"결정 사항"}]},{"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"수정 기록은 편집을 마칠 때 남긴다."}]}]},{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"배포 기능은 이번 주에 붙인다."}]}]}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},{"type":"taskList","content":[{"type":"taskItem","attrs":{"checked":false},"content":[{"type":"paragraph","content":[{"type":"text","text":"저장 버튼 위치 정리 (홍길동)"}]}]},{"type":"taskItem","attrs":{"checked":true},"content":[{"type":"paragraph","content":[{"type":"text","text":"배포 기능 연결 (김철수)"}]}]}]}]}';
    SET v_doc1_comment = REPLACE(v_doc1_edit,
        '{"type":"text","text":"회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다."}',
        '{"type":"text","text":"회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다.","marks":[{"type":"comment","attrs":{"commentId":"6f2b1c0e-1a2b-4c3d-8e9f-0a1b2c3d4e51"}}]}');
    SET v_doc1_comment = REPLACE(v_doc1_comment,
        '{"type":"text","text":"배포 기능은 이번 주에 붙인다."}',
        '{"type":"text","text":"배포 기능은 이번 주에 붙인다.","marks":[{"type":"comment","attrs":{"commentId":"6f2b1c0e-1a2b-4c3d-8e9f-0a1b2c3d4e52"}}]}');
    SET v_doc1_now = '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"요약"}]},{"type":"paragraph","content":[{"type":"text","text":"회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다.","marks":[{"type":"comment","attrs":{"commentId":"6f2b1c0e-1a2b-4c3d-8e9f-0a1b2c3d4e51"}}]}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"결정 사항"}]},{"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"수정 기록은 편집을 마칠 때 남긴다."}]}]},{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"배포 기능은 이번 주에 붙인다."}]}]}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},{"type":"taskList","content":[{"type":"taskItem","attrs":{"checked":false},"content":[{"type":"paragraph","content":[{"type":"text","text":"저장 버튼 위치 정리 (홍길동)"}]}]},{"type":"taskItem","attrs":{"checked":true},"content":[{"type":"paragraph","content":[{"type":"text","text":"배포 기능 연결 (김철수)"}]}]}]},{"type":"paragraph","content":[{"type":"text","text":"다음 회의: 월간 결산 회의","marks":[{"type":"highlight","attrs":{"color":"orange"}}]}]}]}';
    SET v_doc2_ai = '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"요약"}]},{"type":"paragraph","content":[{"type":"text","text":"출시 전 점검 목록을 확인했고 결제 테스트는 모두 통과했습니다."}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"결정 사항"}]},{"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"배포는 금요일 오후에 한다."}]}]}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},{"type":"taskList","content":[{"type":"taskItem","attrs":{"checked":false},"content":[{"type":"paragraph","content":[{"type":"text","text":"알림 문구 다듬기 (이영희)"}]}]}]}]}';
    SET v_doc2_now = REPLACE(v_doc2_ai, '"checked":false', '"checked":true');
    SET v_doc10 = '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"요약"}]},{"type":"paragraph","content":[{"type":"text","text":"모델 정확도가 지난주보다 3퍼센트 올랐습니다."}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},{"type":"taskList","content":[{"type":"taskItem","attrs":{"checked":false},"content":[{"type":"paragraph","content":[{"type":"text","text":"잡음 많은 녹음 표본 모으기 (최지우)"}]}]}]}]}';

    -- 회의 1: 요약 완료. AI 생성 → 편집 → 의견 기록 뒤, 호스트가 저장만 한 수정(기록 전 수정)이 있습니다.
    INSERT INTO minutes (meeting_id, status, content, one_line_summary, version, last_editor_id, unrecorded_since,
                         created_at, updated_at)
    VALUES (mt1, 'COMPLETED', v_doc1_now, '자동 저장과 의견 달기 동작 확인, 수정 기록은 편집을 마칠 때 남김', 4, p1a,
            v_now - INTERVAL 2 HOUR, TIMESTAMP(v_today - INTERVAL 3 DAY, '15:05:00'), v_now - INTERVAL 2 HOUR);
    SET v_min = LAST_INSERT_ID();
    INSERT INTO minutes_revisions (minutes_id, revision_no, content, editor_id, change_type, created_at, updated_at)
    VALUES (v_min, 1, v_doc1_ai, NULL, 'AI_GENERATED',
            TIMESTAMP(v_today - INTERVAL 3 DAY, '15:05:00'), TIMESTAMP(v_today - INTERVAL 3 DAY, '15:05:00')),
           (v_min, 2, v_doc1_edit, p1b, 'EDIT',
            TIMESTAMP(v_today - INTERVAL 3 DAY, '16:00:00'), TIMESTAMP(v_today - INTERVAL 3 DAY, '16:00:00')),
           (v_min, 3, v_doc1_comment, p1c, 'COMMENT',
            TIMESTAMP(v_today - INTERVAL 2 DAY, '09:10:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '09:10:00'));
    INSERT INTO minutes_comments (minutes_id, author_id, anchor_id, quoted_text, content, created_at, updated_at)
    VALUES (v_min, p1c, '6f2b1c0e-1a2b-4c3d-8e9f-0a1b2c3d4e51',
            '회의록 편집 화면의 자동 저장과 의견 달기가 동작하는 것을 확인했습니다.',
            '자동 저장 주기도 적어 두면 좋겠어요.',
            TIMESTAMP(v_today - INTERVAL 2 DAY, '09:10:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '09:10:00'));
    SET v_cm = LAST_INSERT_ID();
    INSERT INTO minutes_comments (minutes_id, author_id, parent_id, content, created_at, updated_at)
    VALUES (v_min, p1a, v_cm, '좋아요, 다음 편집 때 추가할게요.',
            TIMESTAMP(v_today - INTERVAL 2 DAY, '09:20:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '09:20:00'));
    -- 삭제한 의견도 행은 남깁니다.
    INSERT INTO minutes_comments (minutes_id, author_id, anchor_id, quoted_text, content, deleted_at,
                                  created_at, updated_at)
    VALUES (v_min, p1b, '6f2b1c0e-1a2b-4c3d-8e9f-0a1b2c3d4e52', '배포 기능은 이번 주에 붙인다.',
            '날짜를 정해 둘까요?', TIMESTAMP(v_today - INTERVAL 2 DAY, '10:00:00'),
            TIMESTAMP(v_today - INTERVAL 2 DAY, '09:40:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '10:00:00'));

    -- 회의 2: 편집을 마치고 호스트가 배포했습니다.
    INSERT INTO minutes (meeting_id, status, content, one_line_summary, version, last_editor_id, published_at,
                         published_by_id, created_at, updated_at)
    VALUES (mt2, 'COMPLETED', v_doc2_now, '출시 점검 완료, 배포는 금요일 오후', 2, p2c,
            TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00'), p2b,
            TIMESTAMP(v_today - INTERVAL 2 DAY, '11:05:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00'));
    SET v_min = LAST_INSERT_ID();
    INSERT INTO minutes_revisions (minutes_id, revision_no, content, editor_id, change_type, created_at, updated_at)
    VALUES (v_min, 1, v_doc2_ai, NULL, 'AI_GENERATED',
            TIMESTAMP(v_today - INTERVAL 2 DAY, '11:05:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '11:05:00')),
           (v_min, 2, v_doc2_now, p2c, 'EDIT',
            TIMESTAMP(v_today - INTERVAL 2 DAY, '14:30:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '14:30:00'));

    -- 회의 3: 요약 실패. 회의 4: 요약 중. 회의 5: 대기.
    INSERT INTO minutes (meeting_id, status, failed_at, created_at, updated_at)
    VALUES (mt3, 'FAILED', TIMESTAMP(v_today - INTERVAL 1 DAY, '17:06:00'),
            TIMESTAMP(v_today - INTERVAL 1 DAY, '17:05:00'), TIMESTAMP(v_today - INTERVAL 1 DAY, '17:06:00'));
    INSERT INTO minutes (meeting_id, status, created_at, updated_at)
    VALUES (mt4, 'PROCESSING', v_now - INTERVAL 2 HOUR, v_now - INTERVAL 2 HOUR),
           (mt5, 'PENDING', v_now - INTERVAL 10 MINUTE, v_now - INTERVAL 10 MINUTE);

    -- 회의 10: 요약 완료, 아무도 고치지 않은 AI 생성 그대로입니다.
    INSERT INTO minutes (meeting_id, status, content, one_line_summary, created_at, updated_at)
    VALUES (mt10, 'COMPLETED', v_doc10, '모델 정확도 3퍼센트 향상',
            TIMESTAMP(v_today - INTERVAL 1 DAY, '14:05:00'), TIMESTAMP(v_today - INTERVAL 1 DAY, '14:05:00'));
    SET v_min = LAST_INSERT_ID();
    INSERT INTO minutes_revisions (minutes_id, revision_no, content, editor_id, change_type, created_at, updated_at)
    VALUES (v_min, 1, v_doc10, NULL, 'AI_GENERATED',
            TIMESTAMP(v_today - INTERVAL 1 DAY, '14:05:00'), TIMESTAMP(v_today - INTERVAL 1 DAY, '14:05:00'));

    -- ---------- 채팅 ----------
    INSERT INTO chat_messages (meeting_id, sender_id, content, created_at, updated_at)
    VALUES (mt1, p1a, '오늘은 회의록 편집 화면부터 보겠습니다.',
            TIMESTAMP(v_today - INTERVAL 3 DAY, '14:01:30'), TIMESTAMP(v_today - INTERVAL 3 DAY, '14:01:30')),
           (mt1, p1b, '공유한 화면 잘 보입니다.',
            TIMESTAMP(v_today - INTERVAL 3 DAY, '14:02:10'), TIMESTAMP(v_today - INTERVAL 3 DAY, '14:02:10')),
           (mt6, p6a, '결제 서버 로그 먼저 확인 부탁드립니다.', v_now - INTERVAL 18 MINUTE, v_now - INTERVAL 18 MINUTE),
           (mt6, p6b, '네, 지금 오류 로그 공유하겠습니다.', v_now - INTERVAL 17 MINUTE, v_now - INTERVAL 17 MINUTE);

    -- ---------- 알림 ----------
    -- 읽은 알림과 안 읽은 알림, 시스템 알림(actor 없음)
    INSERT INTO notifications (receiver_id, meeting_id, actor_id, type, message, read_at, created_at, updated_at)
    VALUES (m_c, mt7, m_a, 'MEETING_INVITED', '홍길동님이 월간 결산 회의에 초대했어요.', NULL,
            v_now - INTERVAL 1 HOUR, v_now - INTERVAL 1 HOUR),
           (m_a, mt8, m_b, 'MEETING_INVITED', '김철수님이 협력사 미팅에 초대했어요.', NULL,
            v_now - INTERVAL 50 MINUTE, v_now - INTERVAL 50 MINUTE),
           (m_b, mt9, m_a, 'MEETING_CANCELED', '채용 면접 준비 회의가 취소됐어요.', v_now - INTERVAL 30 MINUTE,
            v_now - INTERVAL 40 MINUTE, v_now - INTERVAL 30 MINUTE),
           (m_d, mt6, m_a, 'MEETING_STARTED', '긴급 장애 대응 회의가 시작됐어요.', NULL,
            v_now - INTERVAL 20 MINUTE, v_now - INTERVAL 20 MINUTE),
           (m_a, mt1, NULL, 'MINUTES_CREATED', '주간 서비스 기획 회의의 회의록이 만들어졌어요.',
            TIMESTAMP(v_today - INTERVAL 3 DAY, '15:30:00'),
            TIMESTAMP(v_today - INTERVAL 3 DAY, '15:05:00'), TIMESTAMP(v_today - INTERVAL 3 DAY, '15:30:00')),
           (m_a, mt2, m_b, 'MINUTES_PUBLISHED', '출시 점검 회의의 회의록이 배포됐어요.', NULL,
            TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00')),
           (m_c, mt2, m_b, 'MINUTES_PUBLISHED', '출시 점검 회의의 회의록이 배포됐어요.', NULL,
            TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00'), TIMESTAMP(v_today - INTERVAL 2 DAY, '15:00:00'));

    -- ---------- 내 계정 연결 (선택) ----------
    -- 종료(회의록 있음)·진행 중·예정 회의의 참석자, 협력사 미팅의 초대 대기, 그리고 알림 3개
    IF v_me IS NOT NULL THEN
        INSERT INTO meeting_participants (meeting_id, member_id, role, invite_status, joined_at,
                                          created_at, updated_at)
        VALUES (mt1, v_me, 'ATTENDEE', 'ACCEPTED', TIMESTAMP(v_today - INTERVAL 3 DAY, '14:04:00'), v_now, v_now),
               (mt6, v_me, 'ATTENDEE', 'ACCEPTED', NULL, v_now, v_now),
               (mt7, v_me, 'ATTENDEE', 'ACCEPTED', NULL, v_now, v_now),
               (mt8, v_me, 'ATTENDEE', 'PENDING', NULL, v_now, v_now);
        INSERT INTO notifications (receiver_id, meeting_id, actor_id, type, message, read_at, created_at, updated_at)
        VALUES (v_me, mt8, m_b, 'MEETING_INVITED', '김철수님이 협력사 미팅에 초대했어요.', NULL,
                v_now - INTERVAL 50 MINUTE, v_now - INTERVAL 50 MINUTE),
               (v_me, mt6, m_a, 'MEETING_STARTED', '긴급 장애 대응 회의가 시작됐어요.', NULL,
                v_now - INTERVAL 20 MINUTE, v_now - INTERVAL 20 MINUTE),
               (v_me, mt1, NULL, 'MINUTES_CREATED', '주간 서비스 기획 회의의 회의록이 만들어졌어요.',
                TIMESTAMP(v_today - INTERVAL 3 DAY, '15:30:00'),
                TIMESTAMP(v_today - INTERVAL 3 DAY, '15:05:00'), TIMESTAMP(v_today - INTERVAL 3 DAY, '15:30:00'));
    END IF;

    SELECT CONCAT('예시 데이터를 넣었습니다. 내 계정 연결: ', IF(v_me IS NULL, '안 함', CONCAT('회원 ', v_me)))
        AS result;
END //

DELIMITER ;

-- 실패하면 넣던 데이터가 남지 않게 한 번에 넣습니다.
START TRANSACTION;
CALL minty_dummy_v2();
COMMIT;

DROP PROCEDURE minty_dummy_v2;
