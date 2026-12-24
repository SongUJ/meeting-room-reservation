#!/bin/bash
# [2] 앱 계정 만들기 (7단계 최소 권한: 데이터 읽기·쓰기만, 테이블 변경 권한 없음)
# .sql 파일은 환경 변수를 못 읽어서 셸 스크립트로 만든다. 값은 compose.yaml → .env 에서 온다
set -e

mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE USER '${DB_USER}'@'%' IDENTIFIED BY '${DB_PASSWORD}';
GRANT SELECT, INSERT, UPDATE, DELETE ON meetingroom.* TO '${DB_USER}'@'%';
SQL

echo "앱 계정을 만들었어요 (SELECT, INSERT, UPDATE, DELETE)"
