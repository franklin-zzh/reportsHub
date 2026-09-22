# AGENTS.md

> 本文档面向 AI 编程助手。当前 `AGENTS.md` 原本不存在，本文根据项目实际内容首次创建。
> 项目主要注释与文档语言为中文，因此本文档使用中文撰写。

---

## 1. 项目概述

本项目是 **“富玛特-报告管理系统”**（`report-management`）的完整代码仓库，采用前后端分离架构：

- **后端**：`backend/`，基于 Spring Boot 3.3.5 的单体 Java 服务。
- **前端**：`frontend/`，基于 Vue 3 + Vite 的单页应用。
- **数据与中间件**：通过根目录 `docker-compose.yml` 在本地提供 MySQL 8、Redis 6.2、RabbitMQ 3.12（management）。

业务目标是为医院/第三方订单（样本、实验结果、报告等）提供录入、确认、通知、导出、文件上传、权限管理、监控告警等能力。

---

## 2. 技术栈与版本

### 后端

| 技术 | 版本 / 说明 |
|------|------------|
| Java | 21 |
| Spring Boot | 3.3.5（parent） |
| 构建工具 | Maven（`pom.xml`） |
| 持久层 | MyBatis Spring Boot Starter 3.0.3 + MySQL 8 |
| 连接池 | `org.apache.tomcat.jdbc.pool.DataSource` |
| 安全 | Spring Security + JWT（jjwt 0.11.5）+ BCrypt |
| 缓存/消息 | Spring Data Redis（Lettuce）+ Spring AMQP（RabbitMQ） |
| 实时通信 | Spring WebSocket / STOMP + SockJS |
| 对象存储 | AWS S3 SDK 2.25.27（当前代码实际对接 RustFS/S3） |
| Excel | Apache POI 5.2.3 |
| API 文档 | Springdoc OpenAPI 2.6.0 + Knife4j 4.5.0 |
| 工具 | Lombok、Hutool（已注释） |
| 日志 | Logback（`logback-spring.xml`） |

### 前端

| 技术 | 版本 / 说明 |
|------|------------|
| Node.js | `^20.19.0 \|\| >=22.12.0` |
| 框架 | Vue 3.5.18（Composition API + `<script setup>`） |
| 构建工具 | Vite 7.1.7 |
| UI 组件库 | Element Plus 2.11.3（中文语言包） |
| 路由 | Vue Router 4.4.5（hash 模式） |
| 状态管理 | Pinia 2.3.1 |
| HTTP | Axios 1.7.7 |
| WebSocket | `@stomp/stompjs` + `sockjs-client` |
| 监控 | Sentry Vue 7 + `web-vitals` |

---

## 3. 运行架构与外部依赖

```text
┌─────────────────────┐      HTTP/WebSocket       ┌─────────────────────┐
│  frontend            │ ◄───────────────────────► │  backend             │
│  (Vue3/Vite)         │   http://localhost:12500  │  (Spring Boot)      
└─────────────────────┘                           └──────────┬──────────┘
                                                             │
            ┌────────────────┬────────────────┬──────────────┘
            ▼                ▼                ▼
      MySQL 8:3308    Redis 6.2:6381   RabbitMQ 3.12:5672/15672
      (docker)         (docker)         (docker)
```

- 后端默认端口：**13001**（`application.yml`），前端开发服务器端口：**12500**（`vite.config.js`）。
- 本地 Profile 激活 `local`，会从 `backend/application-local.yml` 读取敏感业务配置（已加入 `.gitignore`）。
- 数据库名：`db_report_bridge`，字符集 `utf8mb4`。
- 文件存储当前仍使用 `business.rustfs.s3` 配置（默认 `http://127.0.0.1:9000`）；`business.aliyun-oss` 配置已预留但代码中尚未替换。
- RabbitMQ 队列：`q.order.notification`，并带死信队列 `q.order.notification.dlq`。
- WebSocket 端点：`/ws`，订阅 `/topic/order-notifications`（广播）与 `/user/queue/order-notifications`（点对点）。

---

## 4. 代码组织

### 后端 `backend/src/main/java/com/fmtsw/`

```text
com.fmtsw
├── ReportManagementApplication.java   # 启动类，@MapperScan("com.fmtsw.mapper")
├── config/                              # Spring 配置：安全、WebSocket、Redis、RabbitMQ、S3、CORS 等
├── constant/                            # 枚举常量
├── controller/                          # REST 控制器
├── dto/ / dto/auth/                     # 请求/响应 DTO
├── entity/                              # MyBatis 实体
├── exception/                           # 业务异常
├── handler/                             # 全局异常处理、WebSocket Principal 处理
├── mapper/                              # MyBatis Mapper 接口
├── security/                            # JWT、UserDetails、认证过滤器、安全工具
├── service/ / service/impl/             # 业务接口与实现
└── util/                                # 工具类
```

**主要控制器与端点：**

| 控制器 | 基础路径 | 说明 |
|--------|---------|------|
| `AuthController` | `/api/auth` | 登录、刷新 Token、个人信息、菜单、改密、登出 |
| `UserController` | `/api/users` | 用户 CRUD |
| `RoleController` | `/api/roles` | 角色管理 |
| `PermissionController` | `/api/permissions` | 权限树/CRUD |
| `OrderController` | `/api/order` | 订单分页、单条/批量/全部/按时间导出 Excel |
| `OrderNotificationController` | `/api/order` | 接收第三方通知、通知列表/已读/删除 |
| `ExternalOrderController` | `/api/external/order` | 第三方标准订单查询接口（给其他医院/外部系统使用） |
| `ExperimentResultController` | `/api/experiment` | 实验结果录入（含文件） |
| `SampleConfirmationController` | `/api/sample` | 样本确认接收 |
| `FileStorageController` | `/api/file` | 文件上传（S3/RustFS） |
| `NodeNumberController` | `/api/node` | 节点号管理 |
| `MonitorController` | `/api/monitor` | RUM 监控上报 |
| `ConnectionPoolMonitorController` | `/api/monitor` | 连接池监控 |
| `ActuatorProxyController` | `/api/actuator` | Actuator 代理（health/metrics/refresh/access-logs） |
| `ReportPushManageController` | `/api/reportpush/manage` | 报告推送：订单列表/文件检测/确认上传/推送/机构绑定（见下方模块说明） |

Mapper XML 位于 `src/main/resources/mapper/*.xml`；订单库只读 Mapper 位于 `src/main/resources/mapper/order/*.xml`。

**ReportPush 报告推送模块**（后端 `com.fmtsw.reportpush/`，前端 `src/views/reportpush/ReportPushPage.vue`）：

- 与 MedReportSync（第三方查询我方报告）方向相反：我方读取**本地订单库（只读）** → 智能匹配报告文件（采样编码+姓名双重校验）→ 上传/登记 RustFS **独立桶** → 调用医院推送接口 `POST /api_push_report`（Query 参数：`id_code`/`sampleCode`/`name`/`mobile` 可选/`file_path`）。
- **服务与异步同步解耦（Agent 架构）**：线上部署时云端不访问本地报告目录，由本地报告服务器上的 **`report-agent/agent.py`**（Python 守护脚本）负责：扫描 `{base-path}/{年月}/{批次}/reports/*.pdf` → 与本地 `patient_database.samplelist` 匹配 → 上传 RustFS 固定 key `{hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{fileName}` → 批量上报 `POST /api/reportpush/agent/records`（`X-Agent-Token` 鉴权，配置 `business.report-push.agent-token`）。云端 ReportPush 仅基于 `report_file_index` 表 + RustFS 工作，确认上传命中 Agent 记录时**直接登记**（不再读本地文件）；本地目录扫描（`ReportFileIndexService` 内存索引）仅作为本地开发兜底。
- **双数据源**：主库 `db_report_bridge`（业务/权限/推送记录/文件索引）；订单库 `business.order-db`（默认 `${ORDER_DB_URL:jdbc:mysql://192.168.110.16:3306/patient_database...}`，强制只读 `defaultReadOnly=true`，MyBatis 独立 SqlSessionFactory，Mapper 包 `com.fmtsw.reportpush.ordermapper`）。samplelist 字段：`sample_id`(采样编码)、`name`、`agent`、`seller`、`tube_id`(样本管编码)、`contact_info`、`arrive_date`、`outputdir`、`report_or_not` 等。
- **独立存储桶**：`business.report-push.s3`（默认桶 `fmt-report-push`，按该容器单独分配 key/secret，与 MedReportSync 的 `fmt-xiansheng` 互不影响）；桶内目录分类 `{hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{文件名}`，`file_path` 公开读 URL = `{endpoint}/{bucket}/{key}`。
- 新表：`report_push_record`（推送状态 0未上传/1已上传/2推送成功/3推送失败）、`report_user_org`（销售用户↔机构绑定）、`report_hospital`（机构↔医院编号映射，上传前必须分配编号）、`report_file_index`（Agent 上报的报告文件索引，`object_key` 唯一 upsert）。建表/权限脚本：`src/main/resources/sql/reportpush_schema.sql`、`reportpush_permissions.sql`。
- 权限角色：超管（ROLE_ADMIN 全量 + 机构绑定/医院编号管理）、生信（ROLE_BIOINFO 全机构查看 + 上传/推送/删除）、销售（ROLE_SALES 仅绑定机构查看/下载）。
- 业务配置：`business.report-push`（`${REPORT_PUSH_HOSPITAL_URL}`、`${REPORT_PUSH_ID_CODE:beijingfumate}`、`${REPORT_PUSH_BASE_PATH}`、`push-timeout-seconds`、`${REPORT_PUSH_AGENT_TOKEN}`）与 `business.report-push.s3`（`${REPORT_PUSH_S3_*}`）。
- 匹配打分（Agent 与云端一致）：Agent 上报-采样编码绑定 200 > Agent-姓名+机构 120 > 完整采样编码 100 > 编码段 80 > 姓名 60；仅姓名命中前端标记「🟡 弱匹配」且不可批量勾选。

### 前端 `frontend/src/`

```text
src/
├── api/               # HTTP API 模块（authApi/orderApi/systemApi/monitorApi/httpClient）
├── components/        # 可复用组件（NotificationPanel/OrderList/ReportSubmissionForm）
├── config/            # 环境配置（dev/prod URL、功能开关）
├── router/            # 路由定义 + 基于菜单的动态路由注册
├── services/          # WebSocket 通知服务单例
├── store/             # Pinia authStore
├── style/             # 全局 CSS
├── utils/             # 工具函数（临床信息解析、错误跟踪、Web Vitals）
├── views/             # 页面级组件
│   ├── LoginPage.vue / ForbiddenPage.vue / OrderLayout.vue / OrderListPage.vue / ProfilePage.vue
│   └── system/        # 系统管理页面（用户/角色/权限/菜单/监控/Actuator）
├── App.vue
└── main.js
```

---

## 5. 关键配置文件说明

| 文件 | 说明 |
|------|------|
| `backend/pom.xml` | Maven 构建配置、依赖版本、Spring Boot 版本、JDK 21。 |
| `backend/src/main/resources/application.yml` | 主配置：端口、数据库、Redis、RabbitMQ、JWT、Actuator、MyBatis、日志级别；默认 `spring.profiles.active=local`。 |
| `backend/application-local.yml` | **本地敏感配置**（OSS 密钥、external-api 客户端/服务端鉴权、yoai mock），已加入 `.gitignore`。仅在从 `backend/` 目录启动时会被 Spring Boot 加载。 |
| `backend/src/main/resources/logback-spring.xml` | 日志输出到 `logs/`，按天/大小滚动，保留 30 天或 5GB，错误日志独立。 |
| `docker-compose.yml` | 本地开发所需 MySQL、Redis、RabbitMQ。 |
| `frontend/package.json` | 前端依赖与脚本。 |
| `frontend/vite.config.js` | Vite 配置：alias `@/`、`port:12500`、手动分块、Terser、`drop_console`、SCSS charset。 |
| `frontend/src/config/index.js` | 运行期环境配置；开发 API 指向 `http://localhost:13001`，生产默认 `http://localhost:13002`。 |
| `.gitignore` | 忽略 `.dockerdata`、数据库备份、IDE 配置、日志、`application-local.yml`、`node_modules`、`dist` 等。 |

---

## 6. 构建与运行命令

### 后端

```bash
# 进入后端目录
cd backend

# 编译并打包（跳过测试，因为当前没有测试代码）
mvn clean package -DskipTests

# 直接运行（需先启动 docker-compose 中的中间件）
mvn spring-boot:run

# 运行生成的 jar（在 target/ 下）
java -jar target/report-management-backend-0.26.jar
```

### 前端

```bash
# 进入前端目录
cd frontend

# 安装依赖
npm install

# 启动开发服务器（默认 http://localhost:12500）
npm run dev

# 生产构建（输出到 dist/）
npm run build

# 预览生产构建
npm run preview

# 清理构建产物
npm run clean
```

---

## 7. 开发环境启动流程

1. **启动基础设施**

   ```bash
   docker-compose up -d
   ```

   将启动：
   - MySQL：`localhost:3308`（root / fumate）
   - Redis：`localhost:6381`（密码 fumate）
   - RabbitMQ：`localhost:5672`（fumate / fumate），管理后台 `http://localhost:15672`

2. **初始化数据库**

   使用 `db/work_processing_backup_20260625.sql` 还原 `db_report_bridge` 库（该文件已被 `.gitignore` 忽略，但当前仓库中有一份示例备份）。

3. **配置本地敏感信息**

   复制或编辑 `backend/application-local.yml`，填入真实的阿里云 OSS / 第三方接口 / yoai 等凭证。

4. **启动后端**

   ```bash
   cd backend
   mvn spring-boot:run
   ```

5. **启动前端**

   ```bash
   cd frontend
   npm run dev
   ```

6. **访问**
   - 前端：`http://localhost:12500`
   - 后端 Swagger：`http://localhost:13001/swagger-ui/index.html`
   - Knife4j（如启用）：`http://localhost:13001/doc.html`

---

## 8. 代码规范与约定

### 后端

- **包名**：统一以 `com.fmtsw` 为根。
- **命名**：实体类/Mapper/Service/Controller 按职责命名；MyBatis Mapper XML 与接口同名并在 `src/main/resources/mapper` 下。
- **Lombok**：实体与配置类广泛使用 `@Data`/`@RequiredArgsConstructor`/`@Slf4j`。
- **统一响应**：统一使用 `ApiResponse<T>` 包装；部分旧接口仍返回 `SampleConfirmationResponse`。
- **参数校验**：DTO 使用 Jakarta Validation 注解，Controller 使用 `@Valid`。
- **异常处理**：`GlobalExceptionHandler` 集中处理验证、认证、权限、数据库、IO、404 等异常。
- **安全**：接口默认需认证；放行 `/api/auth/**`、`/ws/**`、`/api/order/notify`、Swagger/OpenAPI、OPTIONS；具体权限通过 `@PreAuthorize("hasAuthority('xxx')")` 控制。
- **注释**：中文注释为主，保留较多业务说明与调试注释。

### 前端

- **语法**：Vue 3 Composition API，使用 `<script setup>`。
- **路径别名**：`@/` 映射到 `./src`（`vite.config.js` + `jsconfig.json`）。
- **状态**：认证信息通过 Pinia `authStore` 管理，并持久化到 `localStorage`。
- **权限**：菜单树从 `/api/auth/menus` 获取，动态注册路由，`meta.permission` 控制访问。
- **API**：统一通过 `src/api/httpClient.js` 的 Axios 实例发送请求，自动注入 `Bearer Token`，支持简单重试与 GET 缓存。
- **代码风格**：无 ESLint/Prettier 配置，以现有文件风格为准。

---

## 9. 测试说明

- **后端**：`src/test` 目录不存在，当前没有单元测试或集成测试。
- **前端**：未配置 ESLint、Prettier、Vitest、Cypress、Playwright 等测试/代码质量工具。
- **验证方式**：
  - 本地启动后通过 Swagger/Knife4j 手工调用接口。
  - 前端页面功能联调。
  - 通过 Spring Boot Actuator `/actuator/health` 观察服务健康状态。

---

## 10. 安全注意事项

- **敏感配置**：真实密钥、数据库密码、JWT Secret 应通过环境变量或 `application-local.yml` 注入，不要提交到 Git。`application-local.yml` 已在 `.gitignore` 中。
- **JWT**：Access Token 默认 2 小时，Refresh Token 7 天；Secret 通过 `${JWT_SECRET:...}` 读取，生产环境必须替换默认值。
- **CORS**：`CorsConfig` 允许 `https://*` 等较宽范围，生产环境应根据实际域名收紧。
- **WebSocket 鉴权**：Token 通过 URL 查询参数 `?token=` 传递，存在被日志记录风险；敏感生产环境建议改用 STOMP 头或 Cookie。
- **本地存储**：前端将 Access/Refresh Token 存储在 `localStorage`，需防范 XSS。
- **Actuator**：已暴露 `health,info,metrics,env,configprops,loggers`，其中 `env`/`configprops` 可能泄露敏感配置，建议生产环境仅保留必要端点。
- **外部标准接口**：`/api/external/**` 已放行 Spring Security，由 `ExternalOrderController` 自行校验 `X-App-Key`/`X-App-Secret`；`application.yml` 中 `business.external-api.server` 配置客户端凭证与允许查询的医院ID范围，生产环境必须为每个医院单独配置 `allowed-hospital-ids` 以做数据隔离。
- **SQL 注入**：数据访问通过 MyBatis XML 参数绑定，避免直接字符串拼接。
- **文件上传**：限制单文件 100MB，上传接口要求 `file:upload` 权限；对象存储凭证当前硬编码在 `RustfsS3Config` 默认值中，生产必须改为安全注入。

---

## 11. 部署说明

- 当前仓库**没有为前后端应用编写 Dockerfile**，`docker-compose.yml` 仅用于本地开发中间件。
- 典型部署流程：
  1. 后端：`mvn clean package -DskipTests`，将 `target/report-management-backend-*.jar` 部署到服务器，配置外部化环境变量或 `application-prod.yml`。
  2. 前端：`npm run build`，将 `dist/` 目录部署到 Nginx/静态服务器，并配置反向代理到后端。
  3. 生产环境需独立部署 MySQL、Redis、RabbitMQ、对象存储，并替换所有 mock/localhost 配置。
- 后端可通过 Java 系统属性或环境变量切换 Profile：

  ```bash
  java -jar report-management-backend-0.26.jar --spring.profiles.active=prod
  ```

---

## 12. 已知问题与注意事项

- `logback-spring.xml` 的 `<root>` 引用了名为 `CONSOLE` 的 appender，但文件内未定义该 appender，启动时可能会输出 Logback 配置错误。如需控制台日志，应补充 `CONSOLE` appender；如故意关闭控制台输出，应移除 `<appender-ref ref="CONSOLE"/>`。
- 后端同时存在 `business.aliyun-oss` 与 `business.rustfs.s3` 两套存储配置，但代码中 `RustfsFileService` 与 `FileStorageController` 仍使用 RustFS/S3；切换到阿里云 OSS 需额外改造。
- `application-local.yml` 位于 `backend/` 目录下，只有从该目录启动时 Spring Boot 才会自动加载；从项目根目录启动需指定 `--spring.config.location`。
- 日志观察到一次启动端口为 `13002`，与 `application.yml` 中的 `13001` 不一致，可能是本地 IDE 启动参数或旧配置覆盖导致，需检查运行配置。
- 前端生产环境配置 `src/config/index.js` 仍默认指向 `localhost:13002`，上线前必须修改为真实生产地址。
- 最近一次启动日志显示 RustFS/S3 端点存在 HTTPS 证书 SAN 不匹配问题，生产环境需确保证书与域名一致。
- **ReportPush 报告推送**：
  - ReportPush 使用**独立桶** `fmt-report-push`（`business.report-push.s3`，按该容器单独分配的 key/secret，占位凭证会返回 401 `Your account is not signed up`）；推送给医院的 `file_path` 使用 RustFS **公开读 URL**（`{endpoint}/{bucket}/{key}`，如 `https://rustfs.fmtcloud.cn/fmt-report-push/{hospitalId}/{yyyy}/{MM}/...`），bucket 需开启公共读，否则医院无法下载。
  - 桶内按**医院编号**分目录：机构（samplelist.agent）必须先分配编号（`report_hospital` 表，超管在「医院编号管理」维护），未分配编号的订单不允许上传；新增机构时不要忘记分配编号。
  - `business.report-push.hospital-push-url` 默认值为按对方示例推断的 `https://fc-mp-c397af13-...next.bspapp.com/api_push_report`，上线前务必确认真实地址（`REPORT_PUSH_HOSPITAL_URL` 覆盖；`application-local.yml` 中该值为占位符形式，环境变量可覆盖）。
  - 报告目录结构约定 `{base-path}/{销售}/{机构}/*.pdf`（`${REPORT_PUSH_BASE_PATH}`）；后端若与报告文件不在同一台服务器，`base-path` 需配置 UNC 路径（如 `\\192.168.110.16\...`）。
  - 双数据源后 Spring Boot 的 DataSource/MyBatis 自动配置会退避：主数据源/主 SqlSessionFactory 已在 `PrimaryDataSourceConfig` 显式声明，主 Mapper 通过 `@MapperScan` 绑定 `primarySqlSessionFactory`；新增主库 Mapper 时不要忘记纳入该 MapperScan，新增订单库 Mapper 放入 `com.fmtsw.reportpush.ordermapper`（自动绑定 `orderSqlSessionFactory`）。
  - 订单库 `patient_database` 仅查询（连接强制只读），严禁任何写操作；`samplelist.contact_info` 字段多为空或非手机号文本，推送时仅当其为 7~20 位数字才作为 `mobile` 发送。
  - 冒烟测试脚本：`backend/smoke_reportpush.py`（A 列表/文件检测、B 推送状态流转、C 权限隔离）与 `mock_hospital.py`（本地 mock 医院推送接口）。
