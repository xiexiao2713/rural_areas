-- 监理通知单模块建表脚本
-- 仅新增本模块两张表，不改动 schema.sql 与现有业务表。
-- 执行方式：mysql -h <host> -P <port> -u <user> -p < db/supervisor_notice_schema.sql

USE `rural_areas`;

-- 通知单主表：一条通知单一个会话，驳回后重新回复不新建会话
CREATE TABLE IF NOT EXISTS `supervisor_notice` (
  `id`               BIGINT      NOT NULL AUTO_INCREMENT,
  `serial_no`        INT         NOT NULL COMMENT '同一发起人的顺序号',
  `title`            VARCHAR(128) NOT NULL COMMENT '通知事项',
  `issuer_id`        BIGINT      NOT NULL COMMENT '发起人 userId',
  `issuer_name`      VARCHAR(64) NOT NULL COMMENT '发起人姓名快照',
  `role_id`          BIGINT      NOT NULL COMMENT '发起时角色快照',
  `tender_id`        BIGINT      DEFAULT NULL COMMENT '操作人所在标段 id',
  `tender_name`      VARCHAR(128) DEFAULT NULL COMMENT '操作人所在标段名称快照',
  `status`           VARCHAR(16) NOT NULL COMMENT 'pending 待回复 / replied 待审核 / approved 已通过 / rejected 已驳回',
  `current_entry_id` BIGINT      NOT NULL COMMENT '当前最新轮次 id',
  `last_submit_at`   DATETIME    NOT NULL COMMENT '最近一次通知或回复时间',
  `gmt_create`       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`       TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supervisor_notice_serial` (`issuer_id`, `serial_no`),
  KEY `idx_supervisor_notice_status` (`status`),
  KEY `idx_supervisor_notice_tender` (`tender_id`),
  KEY `idx_supervisor_notice_submit` (`last_submit_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '监理通知单主表';

-- 轮次表：发起通知与每次回复各追加一行，历史不修改
CREATE TABLE IF NOT EXISTS `supervisor_notice_entry` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `notice_id`      BIGINT       NOT NULL COMMENT '通知单主表 id',
  `round`          INT          NOT NULL COMMENT '第几轮，1 为监理发起，2 起为施工单位回复',
  `phase`          VARCHAR(16)  NOT NULL COMMENT 'issue 发起 / reply 回复',
  `content`        TEXT         NOT NULL COMMENT '通知或回复内容',
  `status`         VARCHAR(16)  NOT NULL COMMENT '本轮状态',
  `user_id`        BIGINT       NOT NULL COMMENT '本轮提交人 userId',
  `user_name`      VARCHAR(64)  NOT NULL COMMENT '本轮提交人姓名快照',
  `reviewer_id`    BIGINT       DEFAULT NULL,
  `reviewer_name`  VARCHAR(64)  DEFAULT NULL,
  `review_comment` VARCHAR(512) DEFAULT NULL COMMENT '审核操作意见',
  `reviewed_at`    DATETIME     DEFAULT NULL,
  `gmt_create`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supervisor_notice_entry_round` (`notice_id`, `round`),
  KEY `idx_supervisor_notice_entry_notice` (`notice_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '监理通知单发起与回复轮次';

-- 附件复用 file_attachment：business_type = supervisor_notice_entry，business_id = supervisor_notice_entry.id
