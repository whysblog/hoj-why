-- 常用软件下载表（可重复执行）
CREATE TABLE IF NOT EXISTS `software_download` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `name` varchar(255) NOT NULL COMMENT '软件名称',
  `version` varchar(64) DEFAULT NULL COMMENT '版本号',
  `category` varchar(64) DEFAULT NULL COMMENT '分类',
  `description` text COMMENT '简介',
  `file_url` varchar(1024) NOT NULL COMMENT '下载地址(本地文件或外链)',
  `file_name` varchar(255) DEFAULT NULL COMMENT '原始文件名',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `downloads` int NOT NULL DEFAULT 0 COMMENT '下载次数',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '1上架 0下架',
  `rank` int NOT NULL DEFAULT 0 COMMENT '排序(升序)',
  `gmt_create` datetime DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='常用软件下载';
