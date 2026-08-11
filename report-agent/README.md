# 报告推送本地 Agent（report-agent）

本地报告服务器上的 Python 守护脚本，实现「本地报告 → RustFS → 云端」的异步同步解耦：
**云端服务只读取 RustFS / report_file_index 表，不直接访问本地报告目录。**

```
┌─────────────────────────────┐       上传 RustFS 固定 key         ┌──────────────────────────────┐
│  本地报告服务器                │ ───────────────────────────────► │  云端服务（线上部署）            │
│  /data/data2025/fmt_report_  │    {hospitalId}/{yyyy}/{MM}/      │  report_file_index 表（上报）  │
│  data/{年月}/{批次}/reports/  │    {sampleCode}_{patientName}_{   │  ReportPush：匹配→登记→推送     │
│  patient_database.samplelist │    fileName}.pdf                  │  （只读 RustFS，不碰本地）      │
│  agent.py（守护循环）          │ ───────────────────────────────► │  POST /api/reportpush/agent/   │
└─────────────────────────────┘   批量上报记录（X-Agent-Token）     │  records                       │
                                  └──────────────────────────────┘
```

## 部署

```bash
cd report-agent
pip install -r requirements.txt
cp config.example.json config.json
# 编辑 config.json：本地数据库、RustFS 凭证、云端 API 地址与 agent_token、
# 机构→医院编号映射（agent_hospital_map，与云端「医院编号管理」保持一致）
```

## Docker 部署（推荐，自带内存限制）
```bash
cd report-agent

# 1. 生成容器版配置（注意路径已按容器约定写死，只需填凭证）：
#    report_root=/data/reports、state_file=/app/data/state.json
cp config.docker.example.json config.json
# 编辑 config.json：local_db / s3 / cloud_api / agent_hospital_map

# 2. 构建并启动（守护模式，内存限制 256m，重启策略 unless-stopped）
docker compose up -d --build

# 3. 查看日志 / 排障
docker compose logs -f report-agent
docker compose exec report-agent python agent.py --config /app/config/config.json --once --dry-run --verbose

# 4. 停止 / 重启
docker compose down          # 停止（state/ 目录保留，再启动不重复上传）
docker compose restart
```

容器内路径约定（由 `docker-compose.yml` 挂载，不要改）：

| 容器内 | 宿主机 | 说明 |
|---|---|---|
| `/app/config/config.json` | `./config.json` | 配置（只读） |
| `/app/data/state.json` | `./state/` | 状态持久化（重复上传防护） |
| `/data/reports` | `/data/data2025/fmt_report_data` | 报告根目录（只读） |

内存限制：`mem_limit: 256m`（默认，轻量脚本足够；samplelist 极大时可调到 512m）。
日志：docker json-file 驱动，单文件 10m、保留 3 份，不会撑爆磁盘。

## 后端未部署到云端时：frp 穿透

后端暂在本地 Windows（13001）时，报告服务器上的 Agent 通过 frp 访问：

```
报告服务器 Agent ──► 公网服务器 frps:8080 ──frp──► 本地 Windows frpc ──► 后端 13001
```

配置文件见 `frp/frps.toml.example`（公网服务器）与 `frp/frpc.toml.example`（本地 Windows）。
Agent 的 `config.json` 中：

```json
"cloud_api": {
  "base_url": "http://公网服务器IP:8080/api/reportpush/agent",
  "agent_token": "与后端 REPORT_PUSH_AGENT_TOKEN 一致"
}
```

frpc 只转发 `/api/reportpush/agent/**` 路径（locations 限制），后端其余接口不暴露；
该路径本身还有 `X-Agent-Token` 鉴权，双重保护。后端正式部署到云端后，把
`base_url` 改成云端地址并停掉 frp 即可。

## 直接运行（不装 Docker）

```bash
# 守护模式（默认每 300 秒扫描一轮，可配置 interval_seconds）
python agent.py --config config.json

# 单次执行
python agent.py --config config.json --once

# 排障：只扫描+匹配，不上传不上报
python agent.py --config config.json --dry-run --verbose

# 排障：用本地 JSON 代替数据库读取 samplelist（[{sample_id,name,agent,seller,...}]）
python agent.py --samplelist-json samplelist.json --dry-run --verbose

# Linux 后台运行
nohup python agent.py --config config.json > agent.log 2>&1 &

# Windows 计划任务 / 任务计划程序：python agent.py --config config.json --once
```

## 工作流程（每轮）

1. 读取本地订单库 `patient_database.samplelist`（只读：sample_id/name/agent/seller/contact_info/tube_id/arrive_date/outputdir/report_or_not）
2. 递归扫描 `report_root` 下所有 `*.pdf`（含 `{年月}/{批次}/reports/` 子目录）
3. 智能匹配（与云端算法一致）：
   - **报告类型关键词定位姓名**：报告名一般为「{姓名}宏基因肠菌检测报告/肠菌检测报告」（`report_type_keywords` 可配置），取关键词前紧邻的汉字即为姓名 → 精确匹配 samplelist（结构可靠，得分 70）
   - 编码 token 提取（完整采样编码 100 / 编码段 `-` 后部分 80）
   - 滑动窗口姓名提取兜底（60 分）、2 字姓名低置信兜底
   - 双重校验打分取最高分
4. 上传 RustFS，key = `{hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{fileName}`
   - `hospitalId` 来自 `agent_hospital_map`（机构→医院编号），**未分配编号的机构不上传**（与云端校验一致）
5. 批量上报云端 `POST {base_url}/records`（Header `X-Agent-Token`），云端 upsert 到 `report_file_index`
6. `state.json` 记录已处理文件（大小+修改时间），避免重复上传；上报失败下轮自动重试

## 云端配套（已实现）

| 项 | 说明 |
|---|---|
| 表 `report_file_index` | `backend/src/main/resources/sql/reportpush_schema.sql`（需在 db_report_bridge 执行） |
| 上报接口 | `POST /api/reportpush/agent/records`、`GET /api/reportpush/agent/health`（X-Agent-Token 鉴权） |
| Token 配置 | `business.report-push.agent-token`（`REPORT_PUSH_AGENT_TOKEN` 环境变量） |
| 匹配 | ReportPush 列表/确认上传优先用上报表（Agent-采样编码 200 分），本地扫描索引仅兜底 |
| 确认上传 | 命中 Agent 已上传对象时**直接登记推送记录**（服务只读 RustFS，不再读本地文件） |

## 注意事项

- `patient_database` 为**只读**访问，Agent 绝不写入
- `agent_token` 与云端 `REPORT_PUSH_AGENT_TOKEN` 必须一致；云端未配置 token 时 Agent 请求会被拒绝
- 样本管编码（`tube_id`）作为元数据随上报记录入库，不参与 key 结构
- 机构改名/新增机构后，需同步更新 `agent_hospital_map` 与云端「医院编号管理」
