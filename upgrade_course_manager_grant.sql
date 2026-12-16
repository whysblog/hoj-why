-- 在 upgrade_course.sql 和 upgrade_course_review.sql 后执行；可重复运行。
-- 委派管理权限与学员授权独立，保留原创建者，可为同一课程分配多个管理员。
CREATE TABLE IF NOT EXISTS `course_manager_grant` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
    `cid` bigint(20) unsigned NOT NULL,
    `uid` varchar(32) NOT NULL,
    `granted_by` varchar(32) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_course_manager` (`cid`, `uid`),
    KEY `idx_manager_uid` (`uid`),
    CONSTRAINT `fk_course_manager_course` FOREIGN KEY (`cid`) REFERENCES `course` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程管理员委派';
