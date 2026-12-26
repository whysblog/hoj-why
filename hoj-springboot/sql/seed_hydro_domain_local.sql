-- Local test seed data for Hydro-style Domains (DO NOT RUN ON PRODUCTION)
INSERT IGNORE INTO `domain` (`id`, `name`, `bulletin`, `join_mode`, `invite_code`, `status`) VALUES
('system', '默认域', '全站默认公共域，包含基础题库、公共题单与公开视频课程。', 'PUBLIC', NULL, 1),
('noi', '信息学竞赛域', '面向 CSP-J/S 与 NOIP 集训队，支持引用默认域经典题目。', 'PUBLIC', NULL, 1),
('school_a', '实验中学域', '实验中学专属封闭域，需邀请码 TEST2026 加入。', 'INVITE', 'TEST2026', 1);

-- Seed sample problems across domains
INSERT IGNORE INTO `problem` (`id`, `problem_id`, `title`, `author`, `type`, `time_limit`, `memory_limit`, `stack_limit`, `description`, `auth`, `is_remote`, `is_group`, `domain_id`) VALUES
(9001, 'SYS-1001', 'A + B Problem（默认域）', 'root', 0, 1000, 256, 128, '输入两个整数 A 和 B，输出 A+B。', 1, 0, 0, 'system'),
(9002, 'SYS-1002', '快速排序模板（默认域）', 'root', 0, 1000, 256, 128, '对 N 个整数进行升序排序。', 1, 0, 0, 'system'),
(9003, 'NOI-2001', '线段树区间和（竞赛域专属）', 'root', 0, 1000, 256, 128, '信息学竞赛域专属题目：维护区间加与区间求和。', 1, 0, 0, 'noi'),
(9004, 'SCH-3001', '实验中学月考 T1（实验中学域专属）', 'root', 0, 1000, 256, 128, '实验中学域专属测试题。', 1, 0, 0, 'school_a');

-- Share SYS-1001 from default domain into 'noi' domain!
INSERT IGNORE INTO `domain_resource_ref` (`domain_id`, `resource_type`, `resource_id`, `added_by`) VALUES
('noi', 'PROBLEM', 9001, 'root');

-- Seed sample announcements across domains
INSERT IGNORE INTO `announcement` (`id`, `title`, `content`, `uid`, `status`, `domain_id`)
SELECT 9001, '欢迎来到默认域', '这是全站默认域公告。', uuid, 0, 'system' FROM user_info WHERE username = 'root' LIMIT 1;

INSERT IGNORE INTO `announcement` (`id`, `title`, `content`, `uid`, `status`, `domain_id`)
SELECT 9002, '信息学竞赛域开营通知', '欢迎加入信息学竞赛域！本域已共享默认域的 SYS-1001，并包含专属题 NOI-2001。', uuid, 0, 'noi' FROM user_info WHERE username = 'root' LIMIT 1;

INSERT IGNORE INTO `announcement` (`id`, `title`, `content`, `uid`, `status`, `domain_id`)
SELECT 9003, '实验中学域期中测验说明', '本域仅对持有邀请码 TEST2026 的同学开放。', uuid, 0, 'school_a' FROM user_info WHERE username = 'root' LIMIT 1;

-- Add root as owner of all 3 domains
INSERT IGNORE INTO `domain_member` (`domain_id`, `uid`, `role`)
SELECT 'system', uuid, 'owner' FROM user_info WHERE username = 'root' LIMIT 1;
INSERT IGNORE INTO `domain_member` (`domain_id`, `uid`, `role`)
SELECT 'noi', uuid, 'owner' FROM user_info WHERE username = 'root' LIMIT 1;
INSERT IGNORE INTO `domain_member` (`domain_id`, `uid`, `role`)
SELECT 'school_a', uuid, 'owner' FROM user_info WHERE username = 'root' LIMIT 1;
