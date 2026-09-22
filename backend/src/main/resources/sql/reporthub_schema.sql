-- =====================================================================
-- ReportHub 第三方报告分发中台 - 数据库初始化脚本
-- 目标库：db_report_bridge（MySQL 8）
-- 说明：支持可重复执行（IF NOT EXISTS）
-- =====================================================================

USE db_report_bridge;

-- ---------------------------------------------------------------------
-- 1. 医院档案与分发策略配置表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hub_hospital_config (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    hospital_id         VARCHAR(64)  NOT NULL COMMENT '医院唯一编号 (如 HOSP_001)',
    hospital_name       VARCHAR(128) NOT NULL COMMENT '医院全称',
    agent_name          VARCHAR(255) NOT NULL COMMENT '本地订单库对应的机构名 (samplelist.agent)',
    dispatch_mode       VARCHAR(32)  NOT NULL DEFAULT 'PUSH' COMMENT '分发模式: PUSH(主动推) / PULL(医院拉) / AGENT(前置机)',
    push_url            VARCHAR(512)          DEFAULT NULL COMMENT '医院 Webhook 接收地址',
    push_timeout_sec    INT          NOT NULL DEFAULT 5 COMMENT '单次调用超时(秒)',
    max_retries         INT          NOT NULL DEFAULT 4 COMMENT '最大退避重试次数',
    auth_policy         VARCHAR(32)  NOT NULL DEFAULT 'HMAC_SHA256' COMMENT '鉴权策略: HMAC_SHA256 / SIMPLE_KEY / TOKEN',
    app_key             VARCHAR(128) NOT NULL COMMENT '医院身份 AppKey',
    app_secret          VARCHAR(128) NOT NULL COMMENT '医院通信 Secret',
    ip_whitelist        VARCHAR(512)          DEFAULT NULL COMMENT 'IP白名单(逗号分隔，*表示不限)',
    status              TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    remark              VARCHAR(255)          DEFAULT NULL COMMENT '备注',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospital_id (hospital_id),
    UNIQUE KEY uk_agent_name (agent_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ReportHub-医院档案与策略表';

-- ---------------------------------------------------------------------
-- 2. 报告业务实体与版本主表（生命周期：草稿 -> 审核 -> 签发 -> 修订/撤回）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hub_report (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    report_id           VARCHAR(64)  NOT NULL COMMENT '报告业务全局唯一编号 (如 REP_20260915_001)',
    sample_code         VARCHAR(64)  NOT NULL COMMENT '实验室送检编号 (内部单号 samplelist.sample_id)',
    tube_id             VARCHAR(64)           DEFAULT NULL COMMENT '样本管编码 (医院条码 samplelist.tube_id)',
    patient_name        VARCHAR(128)          DEFAULT NULL COMMENT '患者姓名快照',
    agent_name          VARCHAR(255)          DEFAULT NULL COMMENT '所属机构快照',
    test_item           VARCHAR(128)          DEFAULT NULL COMMENT '检测项目 (16S/18S/宏基因等)',
    version             INT          NOT NULL DEFAULT 1 COMMENT '报告版本号 (1, 2, 3...)',
    report_status       VARCHAR(32)  NOT NULL DEFAULT 'ISSUED' COMMENT '状态: DRAFT, AUDITED, ISSUED, REVISED, CANCELLED',
    is_latest           TINYINT      NOT NULL DEFAULT 1 COMMENT '是否当前最新有效版本: 1是 0否',
    superseded_by       VARCHAR(64)           DEFAULT NULL COMMENT '若已修订，指向新版本 report_id',
    cancel_reason       VARCHAR(500)          DEFAULT NULL COMMENT '作废/撤回原因',
    report_path         VARCHAR(1024)         DEFAULT NULL COMMENT '本地服务器物理完整路径',
    issued_at           DATETIME              DEFAULT NULL COMMENT '正式签发时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_id (report_id),
    KEY idx_sample_version (sample_code, version),
    KEY idx_tube_id (tube_id),
    KEY idx_sample_latest (sample_code, is_latest)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ReportHub-报告实体与版本主表';

-- ---------------------------------------------------------------------
-- 3. 报告文件资产表（母档与衍生压缩档）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hub_report_file (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    report_id           VARCHAR(64)  NOT NULL COMMENT '关联 hub_report.report_id',
    file_type           VARCHAR(32)  NOT NULL DEFAULT 'RAW' COMMENT '类型: RAW(原始母档) / DERIVED_COMPRESSED(派生压缩档)',
    storage_provider    VARCHAR(32)  NOT NULL DEFAULT 'ALIYUN_OSS' COMMENT '提供商: ALIYUN_OSS / RUSTFS_S3',
    bucket_name         VARCHAR(128) NOT NULL COMMENT '存储桶名',
    object_key          VARCHAR(512) NOT NULL COMMENT '对象键',
    file_name           VARCHAR(255) NOT NULL COMMENT '文件名',
    file_path           VARCHAR(1024)         DEFAULT NULL COMMENT '本地服务器物理完整路径',
    file_size           BIGINT       NOT NULL DEFAULT 0 COMMENT '文件字节大小',
    sha256_hash         VARCHAR(64)           DEFAULT NULL COMMENT 'SHA-256 校验和',
    is_digitally_signed TINYINT      NOT NULL DEFAULT 0 COMMENT '是否含电子签章/CA数字证书: 1是(严禁改动) 0否',
    compression_ratio   DECIMAL(5,2)          DEFAULT NULL COMMENT '压缩率百分比',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_object_key (object_key),
    KEY idx_report_file (report_id, file_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ReportHub-报告文件资产表';

-- ---------------------------------------------------------------------
-- 4. 投递目标流转表（支持一份报告投递多家医院/多系统，带状态机）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hub_delivery_target (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    report_id           VARCHAR(64)  NOT NULL COMMENT '关联 hub_report.report_id',
    hospital_id         VARCHAR(64)  NOT NULL COMMENT '关联 hub_hospital_config.hospital_id',
    bar_code            VARCHAR(128)          DEFAULT NULL COMMENT '医院LIS认的条码号 (样本管编码)',
    hospital_order_id   VARCHAR(128)          DEFAULT NULL COMMENT '医院院内原始订单号 (可选)',
    
    -- 投递状态机:
    -- PENDING: 待分发
    -- SENDING: 发送中
    -- NOTIFIED: Webhook 网络已送达 (医院HTTP响应200)
    -- CLAIMED: 医院系统已通过Ticket换取直链或下载流
    -- ACKED: 医院 LIS 最终业务确认落库
    -- RETRY_SCHEDULED: 等待下一次退避重试
    -- DEAD: 达到最大重试次数，进入死信待人工排查
    delivery_status     VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT '投递状态机',
    retry_count         INT          NOT NULL DEFAULT 0 COMMENT '已重试次数',
    next_retry_time     DATETIME              DEFAULT NULL COMMENT '下次重试计划时间',
    last_sent_time      DATETIME              DEFAULT NULL COMMENT '最后一次发送调用时间',
    
    -- 审计与追踪
    fetched_count       INT          NOT NULL DEFAULT 0 COMMENT '文件被下载/查看累计次数',
    first_fetched_at    DATETIME              DEFAULT NULL COMMENT '首次被查看/下载时间',
    acked_at            DATETIME              DEFAULT NULL COMMENT '医院 LIS 最终业务回执时间',
    fail_reason         VARCHAR(1000)         DEFAULT NULL COMMENT '最后一次失败原因',
    
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_hospital (report_id, hospital_id),
    KEY idx_hosp_status (hospital_id, delivery_status),
    KEY idx_next_retry (delivery_status, next_retry_time),
    KEY idx_barcode (hospital_id, bar_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ReportHub-投递目标流转表';

-- ---------------------------------------------------------------------
-- 5. 投递尝试明细表（请求/响应报文全量流水审计）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hub_delivery_attempt (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    target_id           BIGINT       NOT NULL COMMENT '关联 hub_delivery_target.id',
    attempt_seq         INT          NOT NULL COMMENT '第几次尝试 (1, 2, 3...)',
    request_url         VARCHAR(512) NOT NULL COMMENT '实际请求地址',
    request_headers     TEXT                  DEFAULT NULL COMMENT '请求头快照',
    request_payload     TEXT                  DEFAULT NULL COMMENT '请求报文快照',
    response_code       INT                   DEFAULT NULL COMMENT 'HTTP响应码',
    response_payload    TEXT                  DEFAULT NULL COMMENT '响应报文快照',
    cost_ms             BIGINT       NOT NULL DEFAULT 0 COMMENT '耗时(毫秒)',
    error_message       TEXT                  DEFAULT NULL COMMENT '异常摘要',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_target_seq (target_id, attempt_seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ReportHub-投递尝试审计明细表';

-- ---------------------------------------------------------------------
-- 6. 示例医院策略数据（若不存在则初始化）
-- ---------------------------------------------------------------------
INSERT INTO hub_hospital_config (hospital_id, hospital_name, agent_name, dispatch_mode, push_url, auth_policy, app_key, app_secret, ip_whitelist, status, remark)
SELECT 'HOSP_DEMO', '示例医院', '示例机构', 'PUSH', 'https://fc-mp-c397af13-7bd8-45dd-97bc-b402019c0195.next.bspapp.com/api_push_report', 'SIMPLE_KEY', 'demo_key', 'demo_secret', '*', 1, '初始化演示医院'
WHERE NOT EXISTS (SELECT 1 FROM hub_hospital_config WHERE hospital_id = 'HOSP_DEMO');
