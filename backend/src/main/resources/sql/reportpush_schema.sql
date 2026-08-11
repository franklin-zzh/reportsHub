-- =====================================================================
-- ReportPush 报告推送模块 - 数据库初始化脚本
-- 目标库：db_report_bridge（本系统自有库）
-- 说明：可重复执行（IF NOT EXISTS）
-- 本地服务器订单库（patient_database.samplelist）只读，绝不在此脚本中修改
-- =====================================================================

USE db_report_bridge;

-- ---------------------------------------------------------------------
-- 1. 报告推送记录表
--    每个采样编码（sample_code）一条记录，保存报告文件与推送状态
--    push_status：0 未上传 1 已上传 2 推送成功 3 推送失败
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS report_push_record (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    sample_code     VARCHAR(64)   NOT NULL COMMENT '采样编码（patient_database.samplelist.sample_id）',
    patient_name    VARCHAR(255)           DEFAULT NULL COMMENT '姓名快照',
    mobile          VARCHAR(100)           DEFAULT NULL COMMENT '手机号（可选，推送给医院）',
    agent_name      VARCHAR(255)           DEFAULT NULL COMMENT '机构名快照（samplelist.agent）',
    seller_name     VARCHAR(255)           DEFAULT NULL COMMENT '销售名快照（samplelist.seller）',
    file_object_key VARCHAR(512)           DEFAULT NULL COMMENT 'RustFS 对象 key',
    file_url        VARCHAR(1024)          DEFAULT NULL COMMENT '公开下载 URL（RustFS 公开读）',
    file_name       VARCHAR(255)           DEFAULT NULL COMMENT '报告文件名',
    file_size       BIGINT        NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    push_status     TINYINT       NOT NULL DEFAULT 0 COMMENT '状态：0 未上传 1 已上传 2 推送成功 3 推送失败',
    push_time       DATETIME               DEFAULT NULL COMMENT '推送时间',
    fail_reason     VARCHAR(1000)          DEFAULT NULL COMMENT '推送失败原因',
    uploaded_at     DATETIME               DEFAULT NULL COMMENT '报告上传时间',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sample_code (sample_code),
    KEY idx_push_status (push_status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='报告推送记录表';

-- ---------------------------------------------------------------------
-- 2. 销售用户-机构绑定表
--    销售角色只能看到绑定机构（agent）的订单；由超级管理员维护
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS report_user_org (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT       NOT NULL COMMENT '系统用户ID（sys_user.id）',
    agent_name VARCHAR(255) NOT NULL COMMENT '机构名（对应 patient_database.samplelist.agent）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_org (user_id, agent_name),
    KEY idx_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='报告推送-销售用户机构绑定表';

-- ---------------------------------------------------------------------
-- 3. 机构-医院编号映射表
--    本地订单库只有机构名（agent），此处为其分配医院编号（hospitalId），
--    用于 RustFS 独立桶 fmt-report-push 内的目录分类：{hospitalId}/{yyyy}/{MM}/...
--    由超级管理员维护
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS report_hospital (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    hospital_id VARCHAR(64)  NOT NULL COMMENT '医院编号（如 H001，桶内目录名）',
    agent_name  VARCHAR(255) NOT NULL COMMENT '机构名（对应 patient_database.samplelist.agent）',
    remark      VARCHAR(255)          DEFAULT NULL COMMENT '备注',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospital_id (hospital_id),
    UNIQUE KEY uk_agent_name (agent_name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='报告推送-机构医院编号映射表';

-- ---------------------------------------------------------------------
-- 4. 报告文件索引表（本地 Agent 上报）
--    本地报告服务器上的 Agent 守护脚本：扫描本地报告目录 → 与本地订单库
--    samplelist 匹配（采样编码+姓名双重校验）→ 上传 RustFS 固定 key →
--    将匹配结果与上传记录批量上报本表。云端 ReportPush 仅基于本表 + RustFS
--    工作（不直接访问本地目录），实现「服务与异步同步解耦」。
--    key 结构：{hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{fileName}
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS report_file_index (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    sample_code VARCHAR(64)   NOT NULL COMMENT '采样编码（samplelist.sample_id）',
    patient_name VARCHAR(255)          DEFAULT NULL COMMENT '患者姓名（samplelist.name）',
    agent_name  VARCHAR(255)           DEFAULT NULL COMMENT '机构名（samplelist.agent）',
    seller_name VARCHAR(255)           DEFAULT NULL COMMENT '销售名（samplelist.seller）',
    tube_id     VARCHAR(64)            DEFAULT NULL COMMENT '样本管编码（samplelist.tube_id，可选）',
    file_name   VARCHAR(512)  NOT NULL COMMENT '报告文件名',
    object_key  VARCHAR(512)  NOT NULL COMMENT 'RustFS 对象 key（≤512 字符：utf8mb4 下 512*4=2048 字节，低于 InnoDB 3072 字节索引上限）',
    file_url    VARCHAR(1024)          DEFAULT NULL COMMENT '公开读 URL（{endpoint}/{bucket}/{key}）',
    file_size   BIGINT        NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    uploaded_at DATETIME               DEFAULT NULL COMMENT '上传时间（Agent 侧）',
    matched_by  VARCHAR(64)            DEFAULT NULL COMMENT 'Agent 匹配方式：sample_code / code_segment / name / both',
    report_date VARCHAR(32)            DEFAULT NULL COMMENT '报告目录批次日期（如 202608）',
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_object_key (object_key),
    KEY idx_sample_code (sample_code),
    KEY idx_patient_name_agent (patient_name, agent_name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='报告文件索引表（本地 Agent 上报）';
