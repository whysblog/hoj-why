/* 课程模块升级脚本(可重复执行,不删除已有数据)
   课时通过 tid 直接关联现有 training(题单),题目/通过状态全部复用原有数据 */
CREATE TABLE IF NOT EXISTS `course` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `title` varchar(255) NOT NULL COMMENT '课程标题',
  `description` mediumtext COMMENT '课程介绍(Markdown)',
  `cover` varchar(512) DEFAULT NULL COMMENT '封面URL',
  `teacher` varchar(255) DEFAULT NULL COMMENT '讲师',
  `level` varchar(32) DEFAULT NULL COMMENT '分类/难度标签',
  `price` int NOT NULL DEFAULT 0 COMMENT '价格(元),0为免费',
  `access_type` varchar(16) NOT NULL DEFAULT 'FREE' COMMENT 'FREE登录即可加入 / ASSIGN仅管理员分配或购买',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0下架 1上架',
  `rank` int NOT NULL DEFAULT 0,
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程';

CREATE TABLE IF NOT EXISTS `course_section` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL,
  `title` varchar(255) NOT NULL,
  `rank` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_cid` (`cid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程章节';

CREATE TABLE IF NOT EXISTS `course_lesson` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL,
  `sid` bigint(20) unsigned NOT NULL,
  `title` varchar(255) NOT NULL,
  `video_url` varchar(1024) DEFAULT NULL,
  `content` mediumtext COMMENT '课时内容(Markdown)',
  `resources` text COMMENT '学习资源JSON: [{name,url}]',
  `tid` bigint(20) unsigned DEFAULT NULL COMMENT '关联训练题单training.id',
  `free_preview` tinyint NOT NULL DEFAULT 0 COMMENT '1可试看',
  `rank` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_cid` (`cid`),
  KEY `idx_sid` (`sid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课时';

CREATE TABLE IF NOT EXISTS `user_course` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL,
  `uid` varchar(32) NOT NULL,
  `source` varchar(16) NOT NULL DEFAULT 'FREE' COMMENT 'FREE/ADMIN/PURCHASE',
  `expire_time` datetime DEFAULT NULL COMMENT '为空则永久有效',
  `assigned_by` varchar(255) DEFAULT NULL,
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cid_uid` (`cid`,`uid`),
  KEY `idx_uid` (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户课程权限';

CREATE TABLE IF NOT EXISTS `course_lesson_progress` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `cid` bigint(20) unsigned NOT NULL,
  `lid` bigint(20) unsigned NOT NULL,
  `uid` varchar(32) NOT NULL,
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lid_uid` (`lid`,`uid`),
  KEY `idx_cid_uid` (`cid`,`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课时学习进度';