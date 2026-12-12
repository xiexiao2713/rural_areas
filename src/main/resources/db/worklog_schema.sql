-- 施工日志 / 监理日志模块建表脚本
-- 仅新增本模块两张表，不改动 schema.sql 与现有业务表。
-- 执行方式：mysql -h <host> -P <port> -u <user> -p < db/worklog_schema.sql

USE `rural_areas`;

-- 日志主表：一条日志一个会话，重新上报不新建会话
CREATE TABLE IF NOT EXISTS `work_log` (
  `id`               BIGINT      NOT NULL AUTO_INCREMENT,
  `serial_no`        INT         NOT NULL COMMENT '同一上报人同一类型的顺序号',
  `kind`             VARCHAR(16) NOT NULL COMMENT 'construction 施工日志 / supervision 监理日志',
  `reporter_id`      BIGINT      NOT NULL COMMENT '上报人 userId',
  `reporter_name`    VARCHAR(64) NOT NULL COMMENT '上报人姓名快照',
  `role_id`          BIGINT      NOT NULL COMMENT '上报时角色快照',
  `tender_id`        BIGINT      DEFAULT NULL COMMENT '操作人所在标段 id',
  `tender_name`      VARCHAR(128) DEFAULT NULL COMMENT '操作人所在标段名称快照',
  `status`           VARCHAR(16) NOT NULL COMMENT 'pending / approved / rejected',
  `current_entry_id` BIGINT      NOT NULL COMMENT '当前最新版本 id',
  `last_submit_at`   DATETIME    NOT NULL COMMENT '最近一次上报时间',
  `gmt_create`       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`       TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_work_log_serial` (`kind`, `reporter_id`, `serial_no`),
  KEY `idx_work_log_kind_status` (`kind`, `status`),
  KEY `idx_work_log_reporter` (`reporter_id`),
  KEY `idx_work_log_tender` (`tender_id`),
  KEY `idx_work_log_submit` (`last_submit_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '施工/监理日志主表';

-- 上报版本表：每次上报与审核记录追加一行，历史不修改
CREATE TABLE IF NOT EXISTS `work_log_entry` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `log_id`         BIGINT       NOT NULL COMMENT '日志主表 id',
  `round`          INT          NOT NULL COMMENT '第几次上报，从 1 开始',
  `content`        TEXT         NOT NULL COMMENT '日志内容',
  `status`         VARCHAR(16)  NOT NULL COMMENT '本版本审核状态',
  `reviewer_id`    BIGINT       DEFAULT NULL,
  `reviewer_name`  VARCHAR(64)  DEFAULT NULL,
  `review_comment` VARCHAR(512) DEFAULT NULL COMMENT '审核操作意见',
  `reviewed_at`    DATETIME     DEFAULT NULL,
  `gmt_create`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_work_log_entry_round` (`log_id`, `round`),
  KEY `idx_work_log_entry_log` (`log_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '施工/监理日志上报版本';

-- 附件复用 file_attachment：business_type = work_log_entry，business_id = work_log_entry.id
