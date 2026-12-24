-- [1] 테이블 만들기 (엔티티와 같은 모양. 앱은 ddl-auto=validate 라 테이블을 만들지 않는다)
-- 7단계 bulk-data.sql + 8단계 version 컬럼 + 9단계 migration.sql 을 거친 "최종 모양"을 한 번에 만든다

-- ⚠️ 이 파일을 읽는 mysql 클라이언트의 기본 문자셋이 latin1이라, 없으면 한글이 두 번 인코딩돼 깨진다
SET NAMES utf8mb4;
USE meetingroom;

CREATE TABLE room (
    id       BIGINT      NOT NULL AUTO_INCREMENT,
    name     VARCHAR(50) NOT NULL,
    capacity INT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_room_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE member (
    id       BIGINT       NOT NULL AUTO_INCREMENT,
    username VARCHAR(50)  NOT NULL,
    password VARCHAR(100) NOT NULL,
    role     VARCHAR(20)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_username UNIQUE (username)
) ENGINE = InnoDB;

CREATE TABLE reservation (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    room_id   BIGINT      NOT NULL,
    member_id BIGINT      NOT NULL,
    start_at  DATETIME(6) NOT NULL,
    end_at    DATETIME(6) NOT NULL,
    version   BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_room_start (room_id, start_at),
    CONSTRAINT fk_reservation_room   FOREIGN KEY (room_id)   REFERENCES room (id),
    CONSTRAINT fk_reservation_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE = InnoDB;
