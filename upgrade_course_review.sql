-- 先执行 upgrade_course.sql、upgrade_course_admin.sql，再执行本脚本。
-- 旧课程没有可靠的创建者记录，保留原上架状态和原管理员权限，不自动归属任何用户。
-- 使用 information_schema 兼容 MySQL 5.7/8.0，支持重复执行。
SET @ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'owner_uid'),
    'SELECT 1', 'ALTER TABLE `course` ADD COLUMN `owner_uid` varchar(32) DEFAULT NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'review_status'),
    'SELECT 1', 'ALTER TABLE `course` ADD COLUMN `review_status` varchar(16) NOT NULL DEFAULT ''NOT_REQUIRED''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'review_version'),
    'SELECT 1', 'ALTER TABLE `course` ADD COLUMN `review_version` bigint NOT NULL DEFAULT 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND INDEX_NAME = 'idx_course_owner'),
    'SELECT 1', 'ALTER TABLE `course` ADD INDEX `idx_course_owner` (`owner_uid`)');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
