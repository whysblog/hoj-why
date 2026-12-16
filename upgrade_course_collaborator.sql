-- 课程协作管理员表（被分享的 course_admin 拥有编辑/大纲/分配学员权限，无删除权限）。
-- 可重复执行，不影响已有数据。
CREATE TABLE IF NOT EXISTS `course_collaborator` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL COMMENT '课程ID',
  `uid` varchar(32) NOT NULL COMMENT '协作者UID',
  `granted_by` varchar(255) DEFAULT NULL COMMENT '分享人用户名',
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cid_uid` (`cid`, `uid`),
  KEY `idx_uid` (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程协作管理员';
