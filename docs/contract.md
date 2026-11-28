# InfoGuard 开发契约 v0.1

> 状态：草案，确认后冻结。
> 原则：UI、AI、存储三方只通过本文件定义的模型与接口交互；任何一方不得私改字段名或语义。
> 变更：改契约 = 升版本号 + 写变更说明 + 通知所有人。口头变更无效。

---

## 0. 范围

### 0.1 MVP 范围（校赛 / 省赛第一版）
- 主场景：合同与权益（租房合同）
- 平台：Android 原生，Kotlin + Jetpack Compose，minSdk 26，targetSdk 35
- 主链路：拍照 / 相册导入 → 端侧 OCR → 三级信息呈现（原文 / 结构化 / 摘要）→ 加密入库 → 位置记忆 → 检索 → 到期提醒 → 隐私分级
- 结构化：云端 LLM（只收脱敏文本），端侧规则兜底
- 无账号、无云同步、无多端

### 0.2 明确不做
账号体系、云备份、iOS / Web、手写体专项优化、医疗 / 金融分析、向量检索、复杂推荐。

---

## 1. 术语

| 术语 | 含义 |
|---|---|
| 文档 Document | 一份被管理的原始材料（合同 / 保修单 / 通知 / 证件） |
| 三级信息 | 原文（图片）、结构化字段、AI 摘要 |
| 位置记忆 | 纸质原件在现实中的存放位置（房间 / 容器 / 细节） |
| 抽取 Extraction | 把 OCR 文本转成结构化字段与摘要的过程 |
| 建议提醒 | 由抽取结果推导、需用户确认后才创建的提醒 |

---

## 2. 分层与依赖

```
UI (Compose)
  └─ ViewModel
       └─ Repository
            ├─ Local : DB (Room + SQLCipher) / File (AES-GCM) / Keystore
            ├─ Remote: CloudLlm (文本输入、JSON 输出)
            └─ Extractor: Fake / Cloud / OnDevice
```

硬约束：
1. ViewModel 不直接访问 Room，不直接发 HTTP。
2. Repository 是唯一数据入口；UI 只拿不可变状态。
3. `Extractor` 不依赖 Android `Context`，便于 JVM 单测。
4. 网络层只接受 `String`（脱敏文本），不接收图片路径。

---

## 3. 数据模型

### 3.1 Document

| 字段 | 类型 | 约束 / 说明 |
|---|---|---|
| id | String | UUID，主键 |
| docType | DocType | CONTRACT / DEVICE / NOTICE / ID / OTHER |
| title | String | 展示标题，默认由抽取结果生成 |
| source | Source | CAMERA / GALLERY / SHARE |
| imagePath | String | 相对路径，指向加密图片文件，禁止存绝对路径 |
| ocrText | String? | 端侧 OCR 原文，仅本地 |
| summary | String? | JSON 数组序列化的 3–5 条摘要 |
| rawJson | String? | 云端返回快照，便于复现与调试 |
| privacyLevel | PrivacyLevel | NORMAL / IMPORTANT / SENSITIVE |
| category | String? | 用户可见分类 |
| locationId | String? | FK → Location.id，可空 |
| status | DocStatus | ACTIVE / ARCHIVED / DELETED |
| createdAt | Long | epoch millis |
| updatedAt | Long | epoch millis |

### 3.2 Field

| 字段 | 类型 | 约束 / 说明 |
|---|---|---|
| id | String | UUID |
| documentId | String | FK → Document.id，ON DELETE CASCADE |
| key | String | schema 定义的字段键，如 `endDate` |
| label | String | 中文展示名，如“到期日” |
| value | String | 统一字符串存储，日期 ISO-8601 |
| confidence | Float | 0.0–1.0，低于 0.6 在 UI 上标黄 |
| orderIndex | Int | 展示顺序 |
| editedByUser | Boolean | 用户是否改过，用于回流评测 |

约束：`UNIQUE(documentId, key)`。

### 3.3 Reminder

| 字段 | 类型 | 约束 / 说明 |
|---|---|---|
| id | String | UUID |
| documentId | String | FK → Document.id，ON DELETE CASCADE |
| type | ReminderType | TIME / RIGHT / ACTION |
| title | String | 通知标题 |
| triggerAt | Long | epoch millis |
| repeatRule | String? | RFC-5545 简化串，MVP 可空 |
| status | ReminderStatus | PENDING / DONE / SNOOZED / CANCELLED |
| note | String? | 用户备注 |
| createdAt | Long | epoch millis |

索引：`(status, triggerAt)`。

### 3.4 Location

| 字段 | 类型 | 说明 |
|---|---|---|
| id | String | UUID |
| room | String | 如“书房” |
| container | String | 如“第二个抽屉” |
| detail | String? | 如“蓝色文件夹” |
| createdAt | Long | epoch millis |

### 3.5 AccessLog

| 字段 | 类型 | 说明 |
|---|---|---|
| id | String | UUID |
| documentId | String? | 可空（如“全部导出”） |
| action | AccessAction | VIEW / EDIT / EXPORT / DELETE / SHARE |
| at | Long | epoch millis |
| detail | String? | 脱敏描述，禁止写原文 |

索引：`(documentId, at)`。

### 3.6 加密

- SQLCipher：32 字节随机密码，用 Keystore AES-GCM 包裹后存 DataStore。
- 图片：AES-GCM 加密后落盘，IV 与密文同文件存储。
- 日志、崩溃上报：禁止出现原文、证件号、手机号、银行卡号。
- 备份：MVP 不做自动云备份；导出为本地 zip，导出前二次确认。

---

## 4. 结构化 Schema

### 4.1 通用信封

```json
{
  "schemaVersion": "1.0",
  "docType": "CONTRACT",
  "title": "房屋租赁合同",
  "confidence": 0.86,
  "fields": [
    { "key": "startDate", "label": "起租日", "value": "2026-12-01", "confidence": 0.95 },
    { "key": "endDate", "label": "到期日", "value": "2027-11-30", "confidence": 0.93 }
  ],
  "summary": [
    "租期一年，押一付三",
    "月租 3000 元，提前 30 天通知可续租",
    "提前退租需支付一个月违约金"
  ],
  "suggestedReminders": [
    {
      "type": "TIME",
      "title": "租房合同到期前 30 天",
      "triggerDate": "2027-10-31",
      "reason": "合同到期，需确认是否续租"
    }
  ],
  "privacyLevel": "IMPORTANT",
  "warnings": []
}
```

规则：
1. 日期一律 `YYYY-MM-DD`；时间戳一律 epoch millis。
2. 金额用 number，另给 `currency`，禁止把“叁仟元”直接塞进 number。
3. 无法确定的字段**省略**，不要填空字符串或 0。
4. `confidence` 缺失按 0.5 处理。
5. `summary` 3–5 条，每条 ≤ 40 字。
6. 模型只输出 JSON，不输出解释文字；解析失败按 `E_PARSE` 处理。

### 4.2 合同字段键

| key | label | 说明 |
|---|---|---|
| partyA | 甲方 | 出租方 |
| partyB | 乙方 | 承租方 |
| startDate | 起租日 | ISO 日期 |
| endDate | 到期日 | ISO 日期 |
| rentAmount | 月租金 | number |
| currency | 币种 | CNY |
| deposit | 押金 | number |
| paymentCycle | 付款周期 | 如“押一付三” |
| breachClause | 违约责任 | 原文摘录，≤ 80 字 |
| renewalClause | 续租条款 | 原文摘录，≤ 80 字 |
| keyObligations | 关键义务 | 原文摘录，≤ 80 字 |

### 4.3 保修单字段键

`deviceName`、`model`、`serialNumber`、`purchaseDate`、`warrantyEnd`、`warrantyScope`、`exclusions`、`seller`、`price`、`currency`。

### 4.4 通知字段键

`issuer`、`deadline`、`materials`（字符串数组）、`submissionMethod`、`contact`、`eligibility`。

### 4.5 建议提醒

| 字段 | 说明 |
|---|---|
| type | TIME / RIGHT / ACTION |
| title | 通知标题 |
| triggerDate | 建议触发日期，ISO；与 `offsetDays` 二选一 |
| offsetDays | 相对某个字段的前置天数，如提前 30 天 |
| reason | 给用户看的理由，≤ 30 字 |

**建议提醒不自动落库**，必须经用户确认。

---

## 5. Extractor 接口

```kotlin
enum class DocType { CONTRACT, DEVICE, NOTICE, ID, OTHER }
enum class Engine { FAKE, ON_DEVICE_OCR_ONLY, CLOUD_TEXT, CLOUD_VISION }

sealed interface ExtractResult {
    data class Success(
        val extraction: Extraction,
        val engine: Engine,
        val latencyMs: Long
    ) : ExtractResult

    data class Failure(
        val code: ErrorCode,
        val message: String,
        val cause: Throwable? = null
    ) : ExtractResult
}

data class ExtractInput(
    val documentId: String,
    val imagePath: String,
    val ocrText: String,
    val docTypeHint: DocType?
)

interface Extractor {
    suspend fun extract(input: ExtractInput): ExtractResult
}
```

### 5.1 实现约定

| 实现 | 用途 | 行为 |
|---|---|---|
| FakeExtractor | UI 开发、演示彩排 | 读 `fixtures/contract_001.json`，延迟 800ms |
| CloudExtractor | 正式结构化 | 只发送脱敏文本，超时 15s，重试 1 次 |
| OnDeviceExtractor | 离线 / 云端失败 | OCR + 规则，不联网，永不抛未捕获异常 |

### 5.2 降级顺序

```
CloudExtractor 失败
  → OnDeviceExtractor（端侧 OCR + 规则）
    → 仍失败：进入手动填写页，保留原文与 OCR 文本
```

### 5.3 错误码

| code | 含义 |
|---|---|
| E_TIMEOUT | 请求超时 |
| E_NETWORK | 无网络 / DNS 失败 |
| E_AUTH | API Key 无效 |
| E_RATE_LIMIT | 限流 |
| E_PARSE | 返回不是合法 JSON 或字段不合法 |
| E_OCR_EMPTY | 图片无文字 |
| E_UNSUPPORTED | 类型不支持 |

---

## 6. 隐私契约

1. **图片默认不出设备**；只有用户明确同意时，才允许 `CLOUD_VISION` 上传原图。
2. 上传前必须做 PII 掩码：
   - 身份证 18 位 → 保留前 3 后 4
   - 银行卡 16–19 位 → 保留前 4 后 4
   - 手机号 11 位 → 保留前 3 后 4
3. 首次使用展示“数据流向说明”，设置页可切换“仅端侧模式”。
4. `SENSITIVE` 档案打开必须通过 `BiometricPrompt`，失败回退锁屏密码。
5. 访问日志本地存储、用户可见、可一键清除。
6. UI 文案与实际数据流一致，**禁止**“绝不上传”“数据绝不离开手机”这类绝对表述。

---

## 7. 包结构

```
app/src/main/java/com/infoguard/app/
├── MainActivity.kt
├── InfoGuardApp.kt
├── core/
│   ├── data/db/          # Room 实体、DAO、AppDatabase
│   ├── data/file/        # EncryptedFileStore
│   ├── crypto/           # KeyStoreManager
│   ├── ai/               # Extractor 接口与实现
│   │   ├── fake/
│   │   ├── ocr/
│   │   ├── pii/
│   │   └── rules/
│   └── ui/               # theme、通用组件
├── feature/
│   ├── home/             # 列表 + 搜索
│   ├── capture/          # 拍照 / 导入 / 三级信息
│   ├── detail/           # 详情 + 位置 + 提醒
│   ├── reminders/        # 提醒列表
│   └── settings/         # 隐私与数据流向
docs/contract.md
docs/adr/
fixtures/contract_001.json
```

---

## 8. 验收标准（walking skeleton 完成）

1. `./gradlew assembleDebug` 通过，产出可安装 APK。
2. 5 个页面可互相导航，无崩溃。
3. FakeExtractor 全链路：拍照 / 导入 → 三级页 → 保存 → 列表 → 详情。
4. 杀进程重启，数据仍在。
5. 数据库文件头不是明文 `SQLite format 3`。
6. 图片落盘为密文，直接打开不可读。
7. 单测通过：schema 解析、PII 掩码、日期规则抽取。
8. 新人按 README 10 分钟内能跑起来。

---

## 9. 变更流程

1. 改字段 / 接口 → 改本文件 → 版本号 +0.1。
2. 在 `docs/adr/` 写一条决策记录（背景、选项、结论）。
3. 通知所有并行开发的人；未同步的代码不允许合并。
