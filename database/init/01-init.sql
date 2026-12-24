-- ============================================================
-- ISCMS Database Bootstrap Script (MySQL 8.x)
-- Creates application & test schemas and dedicated users.
-- Tables and seed data are managed exclusively by Flyway.
-- ============================================================

CREATE DATABASE IF NOT EXISTS iscms_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS iscms_test
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Application user: privileges strictly scoped to iscms_db
CREATE USER IF NOT EXISTS 'iscms_user'@'localhost' IDENTIFIED BY 'iscms_dev_password';
CREATE USER IF NOT EXISTS 'iscms_user'@'%' IDENTIFIED BY 'iscms_dev_password';
GRANT ALL PRIVILEGES ON iscms_db.* TO 'iscms_user'@'localhost';
GRANT ALL PRIVILEGES ON iscms_db.* TO 'iscms_user'@'%';

-- Integration test user: privileges strictly scoped to iscms_test
CREATE USER IF NOT EXISTS 'iscms_test_user'@'localhost' IDENTIFIED BY 'iscms_test_password';
CREATE USER IF NOT EXISTS 'iscms_test_user'@'%' IDENTIFIED BY 'iscms_test_password';
GRANT ALL PRIVILEGES ON iscms_test.* TO 'iscms_test_user'@'localhost';
GRANT ALL PRIVILEGES ON iscms_test.* TO 'iscms_test_user'@'%';

FLUSH PRIVILEGES;
