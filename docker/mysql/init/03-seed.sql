-- [3] 기초 데이터: 회의실 100개, 기록용 회원 1만 명, 예약 100만 건
-- 7단계 bulk-data.sql 과 같은 규칙. 9단계 migration.sql 을 거친 결과(member_id)로 바로 넣는다

-- ⚠️ 이 파일을 읽는 mysql 클라이언트의 기본 문자셋이 latin1이라, 없으면 한글이 두 번 인코딩돼 깨진다
SET NAMES utf8mb4;
USE meetingroom;

-- 숫자 0~9 보조 테이블 (6번 CROSS JOIN = 100만 행)
CREATE TABLE digits (d INT NOT NULL PRIMARY KEY);
INSERT INTO digits VALUES (0), (1), (2), (3), (4), (5), (6), (7), (8), (9);

-- 회의실 100개 (4, 6, 8, 10, 12명)
INSERT INTO room (id, name, capacity)
SELECT n + 1, CONCAT('회의실', n + 1), 4 + (n % 5) * 2
FROM (SELECT a.d + b.d * 10 AS n FROM digits a, digits b) t;

-- 기록용 회원 1만 명: 'NO_LOGIN'은 BCrypt 모양이 아니라 어떤 비밀번호로도 로그인이 안 됨 (9단계 04와 같음)
INSERT INTO member (id, username, password, role)
SELECT n + 1, CONCAT('예약자', n + 1), 'NO_LOGIN', 'USER'
FROM (SELECT a.d + b.d * 10 + c.d * 100 + e.d * 1000 AS n FROM digits a, digits b, digits c, digits e) t;

-- 예약 100만 건: 회의실 100개에 고르게, 2026-01-01부터 1분씩, 길이 1~3시간
INSERT INTO reservation (id, room_id, member_id, start_at, end_at)
SELECT n + 1,
       n % 100 + 1,
       n % 10000 + 1,
       DATE_ADD('2026-01-01 00:00:00', INTERVAL n MINUTE),
       DATE_ADD('2026-01-01 00:00:00', INTERVAL n + 60 + (n % 3) * 60 MINUTE)
FROM (
    SELECT a.d + b.d * 10 + c.d * 100 + e.d * 1000 + f.d * 10000 + g.d * 100000 AS n
    FROM digits a, digits b, digits c, digits e, digits f, digits g
) t;

DROP TABLE digits;
