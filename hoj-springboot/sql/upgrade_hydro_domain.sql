-- Hydro-style Domain (域) tables for HOJ
CREATE TABLE IF NOT EXISTS `domain` (
    `id` VARCHAR(32) NOT NULL COMMENT '域ID (如 system, noi, school_a)',
    `name` VARCHAR(128) NOT NULL COMMENT '域名称',
    `bulletin` TEXT NULL COMMENT '域公告/简介(Markdown)',
    `avatar` VARCHAR(255) NULL COMMENT '域图标URL',
    `owner_uid` VARCHAR(32) NULL COMMENT '域主UID',
    `join_mode` VARCHAR(16) NOT NULL DEFAULT 'PUBLIC' COMMENT '加入方式: PUBLIC/INVITE/CLOSED',
    `invite_code` VARCHAR(64) NULL COMMENT '邀请码',
    `status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '状态: 1正常 0禁用',
    `gmt_create` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `gmt_modified` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Hydro风格域表';

CREATE TABLE IF NOT EXISTS `domain_member` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `domain_id` VARCHAR(32) NOT NULL COMMENT '域ID',
    `uid` VARCHAR(32) NOT NULL COMMENT '用户UUID',
    `role` VARCHAR(32) NOT NULL DEFAULT 'member' COMMENT '域内角色: owner/admin/problem_admin/member',
    `gmt_create` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `gmt_modified` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_domain_uid` (`domain_id`, `uid`),
    KEY `idx_uid` (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='域成员与权限表';

CREATE TABLE IF NOT EXISTS `domain_resource_ref` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `domain_id` VARCHAR(32) NOT NULL COMMENT '目标子域ID',
    `resource_type` VARCHAR(16) NOT NULL COMMENT '资源类型: PROBLEM / TRAINING',
    `resource_id` BIGINT NOT NULL COMMENT '引用的默认域资源ID',
    `added_by` VARCHAR(32) NULL COMMENT '操作人',
    `gmt_create` DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_domain_res` (`domain_id`, `resource_type`, `resource_id`),
    KEY `idx_domain_type` (`domain_id`, `resource_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='子域引用默认域资源表';

-- Insert default system domain
INSERT IGNORE INTO `domain` (`id`, `name`, `bulletin`, `join_mode`, `status`)
VALUES ('system', '默认域', '欢迎来到默认域，承载全站公共题目、比赛、题单与课程资源。', 'PUBLIC', 1);

-- Add domain_id column to domain-scoped tables (idempotent procedure)
DROP PROCEDURE IF EXISTS `add_domain_id_col`;

-- Auto-enroll every newly registered/created user into the default 'system' domain
DROP TRIGGER IF EXISTS `trg_user_info_auto_join_system_domain`;
DELIMITER $$
CREATE TRIGGER `trg_user_info_auto_join_system_domain`
AFTER INSERT ON `user_info`
FOR EACH ROW
BEGIN
    INSERT IGNORE INTO `domain_member` (`domain_id`, `uid`, `role`)
    VALUES ('system', NEW.uuid, 'default_user');
END$$
DELIMITER ;
DELIMITER $$
CREATE PROCEDURE `add_domain_id_col`(IN tbl VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl)
       AND NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND COLUMN_NAME = 'domain_id') THEN
        SET @s = CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `domain_id` VARCHAR(32) NOT NULL DEFAULT ''system'' COMMENT ''所属域ID'', ADD KEY `idx_', tbl, '_domain_id` (`domain_id`)');
        PREPARE stmt FROM @s;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_domain_id_col('problem');
CALL add_domain_id_col('contest');
CALL add_domain_id_col('training');
CALL add_domain_id_col('announcement');
CALL add_domain_id_col('discussion');
CALL add_domain_id_col('course');
CALL add_domain_id_col('quiz_question');
CALL add_domain_id_col('quiz_paper');
CALL add_domain_id_col('software_download');
CALL add_domain_id_col('judge');
CALL add_domain_id_col('group');
CALL add_domain_id_col('file');
CALL add_domain_id_col('certificate');

DROP PROCEDURE IF EXISTS `add_domain_id_col`;

-- Auto-enroll every newly registered/created user into the default 'system' domain
DROP TRIGGER IF EXISTS `trg_user_info_auto_join_system_domain`;
DELIMITER $$
CREATE TRIGGER `trg_user_info_auto_join_system_domain`
AFTER INSERT ON `user_info`
FOR EACH ROW
BEGIN
    INSERT IGNORE INTO `domain_member` (`domain_id`, `uid`, `role`)
    VALUES ('system', NEW.uuid, 'default_user');
END$$
DELIMITER ;
