USE `hoj`;

CREATE TABLE IF NOT EXISTS `quiz_category` (
  `code` varchar(16) NOT NULL COMMENT '分类稳定标识',
  `name` varchar(32) NOT NULL COMMENT '分类名称',
  PRIMARY KEY (`code`),
  UNIQUE KEY `uk_quiz_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客观题与套卷分类';

INSERT IGNORE INTO `quiz_category` (`code`, `name`) VALUES
  ('cpp', 'C++'),
  ('python', 'Python');
