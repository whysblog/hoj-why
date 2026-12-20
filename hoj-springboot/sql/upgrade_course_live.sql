ALTER TABLE `course_lesson`
    ADD COLUMN `is_live` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否为直播课时',
    ADD COLUMN `live_status` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '直播状态: 0未开始 1直播中 2已结束',
    ADD COLUMN `live_start_time` DATETIME NULL COMMENT '预计开播时间',
    ADD COLUMN `live_stream_key` VARCHAR(128) NULL COMMENT 'RTMP推流码',
    ADD COLUMN `live_url` VARCHAR(512) NULL COMMENT '自定义直播流地址(留空使用SRS自建HLS)';
