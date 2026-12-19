-- 课程兑换码表（可重复执行）
CREATE TABLE IF NOT EXISTS `course_redeem_code` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL COMMENT '课程ID',
  `code` varchar(32) NOT NULL COMMENT '兑换码',
  `max_uses` int NOT NULL DEFAULT 1 COMMENT '最大可用次数',
  `used_count` int NOT NULL DEFAULT 0 COMMENT '已使用次数',
  `expire_days` int DEFAULT NULL COMMENT '兑换后有效天数(为空永久)',
  `code_expire_time` datetime DEFAULT NULL COMMENT '兑换码过期时间(为空永久)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '1有效 0禁用',
  `created_by` varchar(255) DEFAULT NULL,
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_cid` (`cid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程兑换码';
