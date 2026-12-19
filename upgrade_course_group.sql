-- 课程团队权限表（将整个团队赋予课程学习权限，可重复执行）
CREATE TABLE IF NOT EXISTS `course_group` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL COMMENT '课程ID',
  `gid` bigint(20) unsigned NOT NULL COMMENT '团队ID',
  `expire_time` datetime DEFAULT NULL COMMENT '到期时间(为空永久)',
  `assigned_by` varchar(255) DEFAULT NULL,
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cid_gid` (`cid`, `gid`),
  KEY `idx_gid` (`gid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程团队权限';
