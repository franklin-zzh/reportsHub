-- =====================================================================
-- MedReportSync 第三方报告同步模块 - 数据库初始化脚本
-- 目标库：db_report_bridge（MySQL 8）
-- 说明：本脚本可重复执行（IF NOT EXISTS / INSERT ... ON DUPLICATE KEY）
-- =====================================================================

CREATE DATABASE IF NOT EXISTS db_report_bridge
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE db_report_bridge;

-- ---------------------------------------------------------------------
-- 1. 第三方医院配置表
--    每家合作医院一行，access_key/access_secret 用于第三方调用查询接口时鉴权
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS med_hospital_config (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    hospital_id   VARCHAR(64)  NOT NULL COMMENT '医院编号（唯一标识，如 H001）',
    hospital_name VARCHAR(128) NOT NULL COMMENT '医院名称',
    access_key    VARCHAR(128) NOT NULL COMMENT '访问密钥 Key（第三方调用时通过请求头传递）',
    access_secret VARCHAR(128) NOT NULL COMMENT '访问密钥 Secret（第三方调用时通过请求头传递）',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 禁用',
    remark        VARCHAR(255)          DEFAULT NULL COMMENT '备注',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospital_id (hospital_id),
    UNIQUE KEY uk_access_key (access_key)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='第三方医院配置表';

-- ---------------------------------------------------------------------
-- 2. 报告文件记录表
--    一份报告对应一个 service_bill_id（医院内唯一）；文件存储于 RustFS/S3
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS med_report_file (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    hospital_id    VARCHAR(64)  NOT NULL COMMENT '医院编号',
    service_bill_id VARCHAR(64) NOT NULL COMMENT '第三方服务单号/条码号',
    s3_object_key  VARCHAR(512) NOT NULL COMMENT 'RustFS/S3 对象 key',
    file_name      VARCHAR(255) NOT NULL COMMENT '原始文件名（直接使用上传文件名，不加工）',
    file_size      BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    report_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报告时间（默认取上传时间，第三方按订单时间范围查询）',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospital_bill (hospital_id, service_bill_id),
    KEY idx_report_time (report_time),
    KEY idx_hospital_time (hospital_id, report_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='报告文件记录表';

-- ---------------------------------------------------------------------
-- 3. 示例医院数据（联调用，正式环境请通过管理端维护）
-- ---------------------------------------------------------------------
INSERT INTO med_hospital_config (hospital_id, hospital_name, access_key, access_secret, status, remark)
VALUES ('H001', '示例医院', 'demo-access-key', 'demo-access-secret', 1, '联调示例医院，请及时替换密钥')
ON DUPLICATE KEY UPDATE hospital_name = VALUES(hospital_name);
