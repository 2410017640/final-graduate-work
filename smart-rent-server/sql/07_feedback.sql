-- 07: 用户反馈表
CREATE TABLE IF NOT EXISTS `feedback` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '反馈ID',
    `user_id`    BIGINT       NOT NULL COMMENT '反馈发起用户ID',
    `content`    VARCHAR(500) NOT NULL COMMENT '反馈内容',
    `reply`      VARCHAR(1000) DEFAULT NULL COMMENT '管理员回复内容',
    `admin_id`   BIGINT       DEFAULT NULL COMMENT '回复的管理员ID',
    `status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0待回复 1已回复',
    `create_time` DATETIME    DEFAULT NULL COMMENT '提交时间',
    `reply_time`  DATETIME    DEFAULT NULL COMMENT '回复时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户反馈';
