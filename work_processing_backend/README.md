# 项目订单模块与第三方接口探索报告

> 说明：本次探索仅读取文件，未做任何修改。

## 一、订单相关文件总览

| 分层 | 文件路径 | 类名 | 主要职责 |
|------|----------|------|----------|
| **Controller** | `work_processing_backend/src/main/java/com/fmtsw/controller/OrderController.java` | `OrderController` | 订单分页查询、Excel导出 |
| | `work_processing_backend/src/main/java/com/fmtsw/controller/OrderNotificationController.java` | `OrderNotificationController` | 接收第三方订单通知、通知已读/删除 |
| **Service** | `.../service/OrderService.java` / `impl/OrderServiceImpl.java` | `OrderService` / `OrderServiceImpl` | 保存/更新订单详情（从第三方拉取后落库） |
| | `.../service/OrderInfoService.java` / `impl/OrderInfoServiceImpl.java` | `OrderInfoService` / `OrderInfoServiceImpl` | 订单信息查询、分页、缓存 |
| | `.../service/OrderExportService.java` / `impl/OrderExportServiceImpl.java` | `OrderExportService` / `OrderExportServiceImpl` | 订单Excel导出 |
| | `.../service/OrderNotificationService.java` / `impl/OrderNotificationServiceImpl.java` | `OrderNotificationService` / `OrderNotificationServiceImpl` | 接收通知并发送到MQ |
| | `.../service/OrderNotificationConsumer.java` / `impl/OrderNotificationConsumerImpl.java` | `OrderNotificationConsumer` / `OrderNotificationConsumerImpl` | MQ消费、调用第三方详情接口、入库 |
| **Mapper** | `.../mapper/ServiceBillMapper.java` + `.xml` | `ServiceBillMapper` | 订单主表CRUD |
| | `.../mapper/ServiceItemMapper.java` + `.xml` | `ServiceItemMapper` | 检测项目表CRUD |
| | `.../mapper/SampleInfoMapper.java` + `.xml` | `SampleInfoMapper` | 样本信息表CRUD |
| | `.../mapper/HospitalOrderThirdpartyMapper.java` + `.xml` | `HospitalOrderThirdpartyMapper` | 院内第三方信息表CRUD |
| | `.../mapper/ExpFieldsMapper.java` + `.xml` | `ExpFieldsMapper` | 扩展字段表CRUD |
| | `.../mapper/OrderAttachmentMapper.java` + `.xml` | `OrderAttachmentMapper` | 订单附件表CRUD |
| | `.../mapper/OrderNotificationMapper.java` + `.xml` | `OrderNotificationMapper` | 订单通知主表 |
| **Entity** | `.../entity/ServiceBill.java` | `ServiceBill` | 订单主表实体 |
| | `.../entity/ServiceItem.java` | `ServiceItem` | 检测项目实体 |
| | `.../entity/SampleInfo.java` | `SampleInfo` | 样本信息实体 |
| | `.../entity/HospitalOrderThirdparty.java` | `HospitalOrderThirdparty` | 院内第三方信息实体 |
| | `.../entity/ExpFields.java` | `ExpFields` | 扩展字段实体 |
| | `.../entity/OrderAttachment.java` | `OrderAttachment` | 订单附件实体 |
| | `.../entity/OrderNotification.java` | `OrderNotification` | 订单通知主表实体 |
| **DTO** | `.../dto/OrderInfoDto.java` | `OrderInfoDto` | 订单列表/详情返回DTO |
| | `.../dto/OrderExportDto.java` | `OrderExportDto` | 订单导出DTO |
| | `.../dto/YoaiOrderDetailResponse.java` | `YoaiOrderDetailResponse` | 第三方订单详情响应DTO |
| | `.../dto/OrderNotificationMessage.java` | `OrderNotificationMessage` | MQ消息DTO |
| | `.../dto/OrderNotificationDto.java` | `OrderNotificationDto` | WebSocket通知DTO |
| | `.../dto/ExperimentResultRequest.java` | `ExperimentResultRequest` | 实验结果保存请求 |
| | `.../dto/SampleConfirmationRequest.java` / `Response.java` | `SampleConfirmationRequest` / `Response` | 样本确认收到请求/响应 |
| **常量** | `.../constant/NotificationType.java` | `NotificationType` | 通知类型：1新增/2修改 |

---

## 二、现有第三方/LIMS接口实现

### 2.1 先声/Yoai 订单详情接口（订单来源）

| 项 | 内容 |
|---|---|
| **实现类** | `com.fmtsw.service.impl.YoaiApiServiceImpl` |
| **接口** | `com.fmtsw.service.YoaiApiService` |
| **方法签名** | `YoaiOrderDetailResponse getOrderDetail(Long orderId, LocalDateTime messageTime)` |
| **调用方式** | WebClient GET 同步阻塞调用 |
| **请求URL** | `${business.yoai.base-url}/std/order/detail?orderId={orderId}` |
| **请求头** | `Business`, `appId`, `appSecret`, `Timestamp`, `sign`, `apptype`, `areanum`, `ext-yoai-ut`, `key`, `version`, `channel`, `client` |
| **签名逻辑** | `SignUtils.generateSign(Map.of("orderId", orderId), timestamp, appSecret)` |
| **响应结构** | `YoaiOrderDetailResponse`：{v, errorCode, errorMsg, data} |

**响应 DTO `YoaiOrderDetailResponse.OrderDetailData` 字段：**
- `serviceBillId`（Long）：服务单ID/订单ID
- `patientName`, `sex`, `timeBirthday`
- `clinicalInfo`, `clinicalInfoData`（JSON字符串）
- `status`（Integer）
- `serviceItemList`：检测项目列表
  - `limsTestCode`
  - `samplerInfoList`：样本列表（`samplerCode`, `samplePurpose`, `stopBindSampleCode`, `samplingType`, `histologicOrigin`, `timeSampling`, `sampleReceiveTime`, `sampleTypeName`, `identityCode`, `identityDesc`, `identityName`, `confirmed`, `submissionCount`, `reportTime`）
  - `sampleCount`, `submittedCount`, `status`
- `hospitalId`, `patientId`, `labName`, `labCode`
- `associationServiceBillIds`
- `limsTestCode`
- `expFileds`：{`doctorName`, `departmentName`, `isGift`, `hospitalOrderThirdparty`}
  - `hospitalOrderThirdparty`：{`hospitalOrderId`, `patientSex`, `patientAge`, `patientArea`, `orderType`, `hospitalNum`, `cardCode`, `officeName`, `doctor`, `bedNum`, `sampleId`, `sampleType`, `sampleTime`, `receiveTime`}

### 2.2 订单通知接收流程

| 项 | 内容 |
|---|---|
| **入口** | `OrderNotificationController.receiveOrderNotification(Long orderId, Integer type)` |
| **端点** | `GET /api/order/notify?orderId=123&type=1` |
| **鉴权** | 已放行，无需登录（`SecurityConfig` 中 `/api/order/notify` permitAll） |
| **流程** | 1. 参数校验 → 2. 立即返回成功 → 3. `OrderNotificationService.processOrderNotification` 发送MQ → 4. `OrderNotificationConsumerImpl` 消费 → 5. 调用 `YoaiApiService.getOrderDetail` → 6. `OrderService.saveOrUpdateOrderDetail` 落库 |

### 2.3 LIMS 实验结果保存接口

| 项 | 内容 |
|---|---|
| **实现类** | `com.fmtsw.service.impl.ExperimentResultServiceImpl` |
| **接口** | `com.fmtsw.service.ExperimentResultService` |
| **入口Controller** | `ExperimentResultController.saveExperimentResult(@RequestBody ExperimentResultRequest request)` |
| **端点** | `POST /api/experiment/saveResult` |
| **调用URL** | `${business.lims.api.base-url}/lims/api/open/saveResult` |
| **请求头** | `source=25`, `ts={timestamp}`, `sign={md5(privateKey+timestamp)}`, `Content-Type=application/json` |
| **方法签名** | `Object saveExperimentResult(ExperimentResultRequest request)` |
| **入参** | `ExperimentResultRequest`：{`serviceBillId`, `goodsCode`, `nodeCode`, `sampleCodeList`, `experimentResult`(JSON字符串), `needBase64Convert`} |
| **出参** | LIMS原生响应，直接透传 |

---

## 三、Order 实体字段与订单状态

### 3.1 `ServiceBill` 订单主表字段

对应数据库表 `service_bill`：

| 字段 | 类型 | 含义 |
|---|---|---|
| `service_bill_id` | bigint PK | 服务单ID，订单唯一标识 |
| `patient_name` | varchar | 患者姓名 |
| `sex` | tinyint | 性别：1-男，2-女 |
| `clinical_info` | longtext | 临床信息描述（JSON） |
| `clinical_info_data` | longtext | 临床信息结构化数据（JSON） |
| `time_birthday` | datetime | 患者出生年月日 |
| `status` | tinyint | 订单状态：1-已通过/可实验，2-停止检测，3-服务完成 |
| `hospital_id` | varchar | 下单医院ID |
| `patient_id` | varchar | 患者ID |
| `lab_name` | varchar | 实验室名称 |
| `lab_code` | varchar | 实验室code码 |
| `association_service_bill_ids` | text | 关联服务单，逗号分隔 |
| `lims_test_code` | varchar | 主检测编码 |
| `created_at` | timestamp | 创建时间 |
| `updated_at` | timestamp | 最后更新时间 |

### 3.2 订单/通知状态相关枚举

当前没有使用 Java `enum`，而是用常量类：

- **`NotificationType`**（`com.fmtsw.constant.NotificationType`）
  - `ADD = 1`：新增订单
  - `UPDATE = 2`：修改订单
  - 提供 `getTypeDescription(Integer)` 和 `isValidType(Integer)` 方法

- **订单状态**直接写在 `ServiceBill` 注释和数据库注释中：
  - `1`：已通过，状态正常可实验
  - `2`：停止检测，订单终止
  - `3`：服务完成

- **样本确认状态**（`SampleInfo.confirmed`）：
  - `0`：未确认
  - `1`：已确认

- **样本用途**（`SampleInfo.samplePurpose`）：
  - `true/1`：实验
  - `false/0`：备用

---

## 四、第三方订单查询逻辑与表结构

### 4.1 是否有“第三方订单”单独表？

**没有独立的“第三方订单表”**。第三方订单信息分散在以下表中：

1. **`service_bill`**：主订单表，`service_bill_id` 即第三方推送的订单ID。
2. **`hospital_order_thirdparty`**：院内/第三方医院订单信息（医院订单ID、病区、科室、医生、床号、住院号、门诊号等）。
   - 字段 `hospital_order_id` 可理解为医院侧订单号。
   - 表名 `hospital_order_thirdparty` 即“医院订单第三方信息表”。
3. **`exp_fields`**：扩展字段，包含 `doctorName`、`departmentName`、`isGift`。
4. **`service_item`** + **`sample_info`**：检测项目与样本信息。
5. **`order_attachments`**：从 `clinicalInfoData` 解析出的病历图片、出院小结附件。

### 4.2 现有查询能力

- `ServiceBillMapper.selectByServiceBillId(Long)`：按服务单ID查订单主信息
- `ServiceBillMapper.selectByPatientName(String)`：按患者姓名前缀模糊查询
- `ServiceBillMapper.selectServiceBillsPage(...)` + `countServiceBills(...)`：按服务单ID/患者姓名分页查询
- `ServiceBillMapper.selectByCreatedTimeRange(LocalDateTime, LocalDateTime)`：按创建时间范围查询
- `HospitalOrderThirdpartyMapper.selectByServiceBillId(Long)` / `selectByServiceBillIds(List)`：批量查第三方医院信息
- `OrderAttachmentMapper.selectByServiceBillId(Long)` / `selectByServiceBillIdAndType(...)`：查订单附件

---

## 五、配置文件中的第三方接口配置前缀

### 5.1 `application.yml`（已重构，剔除先声和LIMS）

```yaml
business:
  aliyun-oss:
    endpoint: oss-cn-beijing.aliyuncs.com
    access-key-id: ${OSS_ACCESS_KEY_ID:...}
    access-key-secret: ${OSS_ACCESS_KEY_SECRET:...}
    bucket-name: fmt-report-pdf

  external-api:          # 预留的标准第三方接口配置
    base-url: ${EXTERNAL_API_BASE_URL:http://api-placeholder.com}
    app-key: ${EXTERNAL_API_APP_KEY:waiting_for_key}
    app-secret: ${EXTERNAL_API_APP_SECRET:waiting_for_secret}
    tenant-id: ${EXTERNAL_API_TENANT_ID:default}

  rabbitmq:
    queue:
      order-notification: q.order.notification

  # LIMS 配置在 application.yml 中已不存在
  # yoai 配置在 application.yml 中已不存在
```

### 5.2 `application-local.yml`（本地敏感配置，仍保留旧配置）

```yaml
business:
  aliyun-oss:
    access-key-id: 
    access-key-secret: 

  external-api:
    base-url: https://api.real-thirdparty.com
    app-key: real_app_key
    app-secret: real_app_secret
    tenant-id: default

  yoai:                  # 仍保留的旧先声配置
    base-url: http://127.0.0.1:8080
    business: mock_business
    app-id: mock_appid
    app-secret: mock_secret
    app-type: mock_type
    area-num: "0"
    ext-yoai-ut: mock_ut
    key: mock_key
    version: 1.0.0
    channel: mock_channel
    client: mock_client

  # LIMS 配置未在 application-local.yml 中显式配置，
  # 代码中使用默认值：base-url=http://indigolabs.simceredx.com,
  # private-key=8f58e0829eab9f01ec1f85e1ebbfc0f4
```

> 注意：`YoaiApiServiceImpl` 仍读取 `${business.yoai.xxx}`，`ExperimentResultServiceImpl` 读取 `${business.lims.api.xxx}`（带默认值）。当前 `application.yml` 未声明这些前缀，因此实际运行时依赖 `application-local.yml` 中的 `yoai` 配置和代码中的 LIMS 默认值。

---

## 六、建议新增标准查询接口可复用/参考的部分

### 6.1 可直接复用的组件

| 组件 | 复用建议 |
|---|---|
| **`OrderInfoServiceImpl.orderInfoListPage(Long, String, int, int)`** | 现有分页查询骨架，可直接扩展查询条件 |
| **`OrderInfoServiceImpl.buildOrderInfoListOptimized(List<ServiceBill>)`** | 已解决N+1问题，批量查询 `service_item`/`exp_fields`/`hospital_order_thirdparty`/`sample_info`，新增接口可直接参考此模式组装 DTO |
| **`OrderInfoDto`** | 现有的订单详情返回结构，可作为标准查询响应的基础 |
| **`ServiceBillMapper.countServiceBills` / `selectServiceBillsPage`** | 现有分页SQL可按医院ID、时间范围、状态等扩展 `<where>` 条件 |
| **`UnifiedCacheService`** | 现有缓存生成/清除逻辑，新增查询接口需遵循相同缓存键规范并接入缓存同步 |
| **`PageResult<T>`** | 统一分页返回结构 |

### 6.2 建议新增标准查询接口的设计

基于现有代码，建议新增标准订单查询接口时：

1. **扩展 `ServiceBillMapper` 和 XML**
   - 在 `countServiceBills` / `selectServiceBillsPage` 中增加可选条件：`status`、`hospitalId`、`timeRange`、`limsTestCode`。
   - 已有索引：`idx_status`、`idx_hospital_id`、`idx_patient_name_created`、`idx_created_at`，可直接利用。

2. **扩展 `OrderInfoServiceImpl`**
   - 新增 `orderInfoListPage(QueryRequest request)` 方法，参考现有 `orderInfoListPage(Long, String, int, int)` 的分页+缓存逻辑。
   - 复用 `buildOrderInfoListOptimized` 组装完整订单信息（含检测项目、样本、扩展字段、院内信息）。

3. **新增 Controller 端点**
   - 建议路径：`GET /api/order/search` 或 `POST /api/order/query`
   - 参数建议：serviceBillId、patientName、hospitalId、status、startTime、endTime、page、size
   - 权限：`@PreAuthorize("hasAuthority('order:list')")`

4. **第三方订单号查询**
   - 若需按医院侧订单号（`hospital_order_id`）查询，可在 `HospitalOrderThirdpartyMapper` 新增 `selectByHospitalOrderId(String)`，再关联 `service_bill`。
   - 表 `hospital_order_thirdparty` 已有索引 `idx_hospital_order_id`。

5. **与现有 MQ 通知流程解耦**
   - 标准查询接口应只读数据库，不依赖 `YoaiApiService`。
   - 订单数据由 `OrderNotificationConsumerImpl` 在收到第三方通知时已经同步落库。

### 6.3 不建议直接复用的部分

- **`YoaiApiServiceImpl`**：与先声接口签名强耦合，若未来切换第三方，建议面向 `external-api` 配置重新封装。
- **`OrderServiceImpl.saveOrUpdateOrderDetail`**：写入逻辑复杂且与第三方响应结构强绑定，查询接口不应调用。
- **`ExperimentResultServiceImpl`**：仅用于向LIMS推送实验结果，与订单查询无关。

---

## 七、关键路径速查

- 订单主表：**`service_bill`**
- 第三方医院信息表：**`hospital_order_thirdparty`**，字段 `hospital_order_id` 为医院侧订单号
- 订单通知入口：**`GET /api/order/notify`**
- 订单分页查询入口：**`GET /api/order/listPage`**
- 订单导出入口：**`GET /api/order/export/single|all|byTime` / `POST /api/order/export/batch`**
- LIMS实验结果入口：**`POST /api/experiment/saveResult`**
- MQ队列：**`q.order.notification`**，死信队列 **`q.order.notification.dlq`**
- 第三方详情接口（当前先声）：`GET /std/order/detail?orderId={orderId}`