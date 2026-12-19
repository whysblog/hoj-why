-- 登录弹窗公告表（与首页普通公告独立，可重复执行）
CREATE TABLE IF NOT EXISTS `popup_announcement` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `title` varchar(255) NOT NULL COMMENT '弹窗公告标题',
  `content` mediumtext COMMENT '公告内容(Markdown)',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录弹窗公告';
