CREATE TABLE IF NOT EXISTS `sso_client` (
    `client_id` VARCHAR(64) NOT NULL COMMENT 'OAuth2 Client ID',
    `client_secret` VARCHAR(128) NOT NULL COMMENT 'OAuth2 Client Secret',
    `name` VARCHAR(128) NOT NULL COMMENT '应用名称',
    `redirect_uris` TEXT NOT NULL COMMENT '允许的回调地址(逗号或换行分隔)',
    `auto_approve` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否自动授权(内部应用免确认)',
    `status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0禁用',
    `gmt_create` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `gmt_modified` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`client_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Akioi OAuth2/OIDC 单点登录应用表';

INSERT IGNORE INTO `sso_client` (`client_id`, `client_secret`, `name`, `redirect_uris`, `auto_approve`, `status`) VALUES
('akioi-oj', 'akioi-oj-sso-secret-2026', 'Akioi Online Judge', 'https://fastoj.akioi.top,https://akioi.top:8300,http://localhost:8066', 1, 1),
('akioi-excalidraw', 'akioi-excalidraw-sso-secret-2026', 'Akioi 在线画板', 'https://fastoj.akioi.top/excalidraw/,https://akioi.top:8300/excalidraw/,http://localhost:8066/excalidraw/', 1, 1);
