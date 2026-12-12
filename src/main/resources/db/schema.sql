-- rural_areas 建表脚本
-- 兼容 MySQL 5.7 / 8.0，字符集 utf8mb4，引擎 InnoDB
-- 执行方式：mysql -h <host> -P <port> -u <user> -p < schema.sql
--   或在已存在的库中执行本文件（库名见下方 CREATE DATABASE，如需改库名请同步改 application.yml）

CREATE DATABASE IF NOT EXISTS `rural_areas`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE `rural_areas`;

-- ---------------------------------------------------------------------------
-- 角色：与 pc 一致，id=1 为超级管理员（不绑定项目区）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role` (
  `id`        BIGINT       NOT NULL AUTO_INCREMENT,
  `role_name` VARCHAR(64)  NOT NULL COMMENT '角色名称',
  `remark`    VARCHAR(255) DEFAULT NULL,
  `gmt_create`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_name` (`role_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色';

-- ---------------------------------------------------------------------------
-- 用户：mobile 为登录账号，支持手机号或自定义账号（pc 用 mobile 字段登录，username 显示为姓名）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `username`     VARCHAR(64)  NOT NULL COMMENT '姓名',
  `mobile`       VARCHAR(64)  NOT NULL COMMENT '登录账号，支持手机号或自定义账号',
  `password`     VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
  `role_id`      BIGINT       NOT NULL COMMENT '角色 id',
  `project_id`   BIGINT       DEFAULT NULL COMMENT '绑定项目区，超管可为空',
  `tender_id`    BIGINT       DEFAULT NULL COMMENT '绑定标段',
  `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  `gmt_create`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`   TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_mobile` (`mobile`),
  KEY `idx_user_project` (`project_id`),
  KEY `idx_user_tender` (`tender_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '后台用户';

-- 已有库升级：账号放开后，旧库的 mobile 列可能仍是 VARCHAR(20)
ALTER TABLE `sys_user`
  MODIFY COLUMN `mobile` VARCHAR(64) NOT NULL COMMENT '登录账号，支持手机号或自定义账号';

-- ---------------------------------------------------------------------------
-- 项目区
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `project` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `project_name` VARCHAR(128) NOT NULL COMMENT '项目名称',
  `standards`    VARCHAR(128) DEFAULT NULL COMMENT '规格',
  `title`        VARCHAR(255) DEFAULT NULL COMMENT '描述',
  `company`      VARCHAR(128) DEFAULT NULL COMMENT '中标公司',
  `leader`       VARCHAR(64)  DEFAULT NULL COMMENT '负责人',
  `phone`        VARCHAR(32)  DEFAULT NULL COMMENT '负责人电话',
  `gmt_create`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`   TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_project_name` (`project_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '项目区';

-- ---------------------------------------------------------------------------
-- 标段：pc 混用 proId / projectId，本表统一定名为 project_id
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `tender` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `tender_name` VARCHAR(128) NOT NULL COMMENT '标段名称',
  `project_id`  BIGINT       NOT NULL COMMENT '所属项目区',
  `company`     VARCHAR(128) DEFAULT NULL COMMENT '中标单位',
  `leader`      VARCHAR(64)  DEFAULT NULL COMMENT '负责人',
  `phone`       VARCHAR(32)  DEFAULT NULL COMMENT '负责人电话',
  `standards`   VARCHAR(128) DEFAULT NULL,
  `title`       VARCHAR(1024) DEFAULT NULL COMMENT '标段描述（对外 JSON 字段为 description）',
  `gmt_create`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_tender_project` (`project_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '标段';

-- ---------------------------------------------------------------------------
-- 工程量：type 取工程类型枚举码 WELL/ROAD/BRIDGE/DAM/POOL/GREEN/ELEC/SMART/OTHER
-- dimension/longitude 为定位图片用的经纬度，沿用 pc 的列名（含义为经度/纬度）
-- `desc` 是 MySQL 保留字，落库列名用 description，对外 JSON 字段仍叫 desc
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `project_type` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `project_id`     BIGINT       NOT NULL,
  `tender_id`      BIGINT       NOT NULL,
  `type`           VARCHAR(32)  NOT NULL COMMENT '工程类型枚举码',
  `name`           VARCHAR(128) NOT NULL COMMENT '工程名称',
  `standards`      VARCHAR(128) DEFAULT NULL COMMENT '规格/宽度',
  `quantity`       VARCHAR(128) DEFAULT NULL COMMENT '数量/长度',
  `contract_price` DECIMAL(14, 2) DEFAULT NULL COMMENT '综合单价（元）',
  `description`    VARCHAR(512) DEFAULT NULL COMMENT '描述',
  `dimension`      VARCHAR(32)  DEFAULT NULL COMMENT '经度',
  `longitude`      VARCHAR(32)  DEFAULT NULL COMMENT '纬度',
  `road_icon`      VARCHAR(255) DEFAULT NULL COMMENT '道路定位图标文件名',
  `green_icon`     VARCHAR(255) DEFAULT NULL COMMENT '绿化定位图标文件名',
  `gmt_create`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`     TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_pt_tender` (`tender_id`),
  KEY `idx_pt_project` (`project_id`),
  KEY `idx_pt_type` (`type`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工程量';

-- ---------------------------------------------------------------------------
-- 进度明细值：一个工程量 x 一个进度项 = 一行
-- item_key 对应 pc 的 newKey 前缀（如 borehole / packing / roadbed）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `project_process` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `pro_type_id`  BIGINT      NOT NULL COMMENT '工程量 id',
  `item_key`     VARCHAR(64) NOT NULL COMMENT '进度项 key',
  `day_num`      DECIMAL(14, 2) DEFAULT NULL COMMENT '昨日进度',
  `total_num`    DECIMAL(14, 2) DEFAULT NULL COMMENT '累计进度',
  `unit`         VARCHAR(32)  DEFAULT NULL COMMENT '单位',
  `gmt_create`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_protype_item` (`pro_type_id`, `item_key`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工程进度明细';

-- ---------------------------------------------------------------------------
-- 日进度报告（pc 的 dailypaper，列表展示 projectName/tenderName/content）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `daily_paper` (
  `id`          BIGINT  NOT NULL AUTO_INCREMENT,
  `project_id`  BIGINT  DEFAULT NULL,
  `tender_id`   BIGINT  DEFAULT NULL,
  `content`     TEXT    COMMENT '日报内容',
  `paper_date`  DATE    NOT NULL COMMENT '报告日期',
  `gmt_create`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_dp_date` (`paper_date`),
  KEY `idx_dp_tender` (`tender_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '日进度报告';

-- ---------------------------------------------------------------------------
-- 通知单：pc 端只有列表/删除，创建来自移动端
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `notice` (
  `id`            BIGINT      NOT NULL AUTO_INCREMENT,
  `num`           VARCHAR(64)  DEFAULT NULL COMMENT '编号',
  `project_id`    BIGINT       DEFAULT NULL,
  `tender_id`     BIGINT       DEFAULT NULL,
  `pro_type_id`   BIGINT       DEFAULT NULL,
  `pro_type_name` VARCHAR(128) DEFAULT NULL COMMENT '关联工程名称',
  `type`          VARCHAR(64)  DEFAULT NULL COMMENT '通知单类型',
  `content`       TEXT         COMMENT '描述',
  `gmt_create`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`    TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_notice_type` (`type`),
  KEY `idx_notice_tender` (`tender_id`),
  KEY `idx_notice_project` (`project_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '通知单';

-- ---------------------------------------------------------------------------
-- 标段资料
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `tender_data` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `project_id`  BIGINT       DEFAULT NULL,
  `tender_id`   BIGINT       DEFAULT NULL,
  `title`       VARCHAR(255) NOT NULL COMMENT '标题（pc 字段名为拼写错误的 tittle）',
  `type`        VARCHAR(64)  DEFAULT NULL COMMENT '开工/过程/竣工/付款/验收资料',
  `remark`      VARCHAR(512) DEFAULT NULL,
  `gmt_create`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_td_tender` (`tender_id`),
  KEY `idx_td_type` (`type`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '标段资料';

-- ---------------------------------------------------------------------------
-- 现场影音：pc 中为全局模块，不挂项目/标段
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `video` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(255) NOT NULL,
  `type`        VARCHAR(64)  DEFAULT NULL COMMENT '是否app端渲染：是 / 否',
  `remark`      VARCHAR(512) DEFAULT NULL,
  `gmt_create`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_video_type` (`type`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '现场影音';

-- ---------------------------------------------------------------------------
-- 规范政策文件：全局数据，不挂项目/标段；附件复用 file_attachment
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `policy_document` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `file_name`   VARCHAR(255) NOT NULL COMMENT '文件名称',
  `type`        VARCHAR(64)  NOT NULL COMMENT '文件类型：标段规范/政策',
  `gmt_create`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `gmt_modified` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_policy_type` (`type`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '规范政策文件';

-- ---------------------------------------------------------------------------
-- 附件：统一承载通知单/资料/影音/规范政策文件/工程量图片上传的文件
-- business_type: notice | tender_data | video | policy_document | project_type_icon | project_type_environment | project_type_drawing
-- ---------------------------------------------------------------------------
-- ---------------------------------------------------------------------------
-- 通知单类型字典：pc 的 /notice/getAllNoticeType 返回字符串数组，前端再前置"全部"
-- 影音类型与标段资料类型在 pc 中是前端硬编码，此处保持一致，不建表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `notice_type_dict` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `name`       VARCHAR(64) NOT NULL,
  `gmt_create` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_type` (`name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '通知单类型字典';

CREATE TABLE IF NOT EXISTS `file_attachment` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `business_type` VARCHAR(32)  NOT NULL,
  `business_id`   BIGINT       DEFAULT NULL,
  `file_name`     VARCHAR(255) NOT NULL COMMENT '对外展示与下载用的文件名',
  `stored_path`   VARCHAR(512) NOT NULL COMMENT '服务器磁盘相对路径',
  `file_size`     BIGINT       DEFAULT NULL,
  `content_type`  VARCHAR(128) DEFAULT NULL,
  `gmt_create`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_biz` (`business_type`, `business_id`),
  KEY `idx_file_name` (`file_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '上传附件';
