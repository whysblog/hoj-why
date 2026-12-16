-- 视频课程管理员 (1011)。部署前确认 1011 未被自定义角色占用。
-- 重复执行不会新增重复角色或权限；保留已有普通用户权限。
INSERT INTO `role` (`id`, `role`, `description`, `status`, `gmt_create`, `gmt_modified`)
SELECT 1011, 'course_admin', '视频课程管理员', 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `id` = 1011 AND `role` = 'course_admin');

INSERT INTO `role_auth` (`auth_id`, `role_id`, `gmt_create`, `gmt_modified`)
SELECT DISTINCT ra.`auth_id`, 1011, NOW(), NOW()
FROM `role_auth` ra
JOIN `role` r ON r.`id` = 1011 AND r.`role` = 'course_admin'
WHERE ra.`role_id` = 1002
AND NOT EXISTS (SELECT 1 FROM `role_auth` existing WHERE existing.`role_id` = 1011 AND existing.`auth_id` = ra.`auth_id`);
