# S1 阶段报告：真实采集与识别

- 阶段：S1（2026-11-28 – 12-01 计划窗口）
- 状态：**代码完成、编译通过、单测通过；真机验收待做**
- 目标：把“示例数据”换成“用户自己的合同”，证明主链路真的成立

---

## 1. 本阶段做了什么

| 能力 | 实现 |
|---|---|
| 拍照 | 系统相机 + `FileProvider`，不申请相机权限 |
| 相册 | 系统 Photo Picker，无需存储权限 |
| 图片处理 | 长边 1600、≤500KB、按 EXIF 旋转后重新编码（自动去掉元数据） |
| 端侧 OCR | ML Kit 中文（bundled，不依赖 GMS） |
| 云端结构化 | OpenAI 兼容接口，Key 在设置页输入，Keystore 加密保存 |
| 端侧兜底 | 规则抽取日期 / 金额 / 甲乙方 / 付款周期 / 违约与续租条款 |
| 三级信息 | 原图、可编辑字段、AI 摘要 |
| 保存与详情 | Room + SQLCipher 入库，原图 AES-GCM 加密落盘，首页列表点进详情 |
| 失败处理 | 超时 / 断网 / 空 OCR → 端侧规则或手动填写 |

关键文件：

- 采集：`feature/capture/CaptureScreen.kt`、`CaptureViewModel.kt`
- 图像：`core/imaging/ImageCompressor.kt`
- OCR：`core/ai/ocr/MlKitOcrEngine.kt`
- 规则：`core/ai/rules/RuleExtractor.kt`
- 云端：`core/ai/cloud/CloudExtractor.kt`、`CloudResponseParser.kt`
- 设置：`core/settings/SecureSettings.kt`、`feature/settings/SettingsScreen.kt`
- 存储：`core/data/DocumentRepository.kt`

---

## 2. 验收对照

| 验收项 | 状态 | 说明 |
|---|---|---|
| 拍印刷体合同 90 秒内出三级信息 | 待真机 | 代码路径完整，需手机实测耗时 |
| 保存后首页可见、重启仍在 | 待真机 | Room + SQLCipher 已接 |
| 详情页可看原图与字段 | 待真机 | 原图解密显示已实现 |
| 断网走端侧 OCR + 手动补字段 | 待真机 | 无 Key / 云端失败自动回落规则 |
| 图片落盘为密文 | 待真机 | AES-GCM；文件头非 JPG/PNG 可验证 |
| 10 份样本准确率初测 | 部分 | 样本与空白表已给，OCR 需真机跑 |

---

## 3. 测试记录

- `assembleDebug`：**BUILD SUCCESSFUL**
- `testDebugUnitTest`：**7 项全过**
  - 规则抽取 2 项（字段、摘要与建议提醒）
  - 云端返回解析 1 项（含代码围栏）
  - PII 掩码 3 项
  - Schema 解析 1 项
- APK：`app/build/outputs/apk/debug/app-debug.apk`，**74.8 MB**
- 已确认 APK 内含 `libmlkit_google_ocr_pipeline.so` 四架构与 OCR 模型
- 本机 `adb devices` 为空，**未做真机运行**

---

## 4. 怎么验收（手机 5 分钟）

1. 安装新 APK（覆盖安装即可，数据库结构未变）。
2. 打开“设置”，二选一：
   - 不填 Key：走纯端侧，OCR + 规则抽取；
   - 填 Key（默认 DashScope 兼容地址 / `qwen-plus`）：端侧 OCR → 脱敏文本 → 云端结构化。
3. 打开“采集” → “从相册选择” → 选 `samples/contracts/contract_01.png`。
4. 检查：原图、标题、起租日、到期日、月租金、押金、摘要。
5. 点“保存到档案”→ 首页出现“房屋租赁合同”→ 点进详情看原图。
6. 杀进程重开，确认数据还在。
7. 开飞行模式，重复第 3–5 步，确认仍能保存（字段可能少，需手动补）。

---

## 5. 准确率初测表（真机跑完请填）

样本：`samples/contracts/contract_01.png` ～ `contract_10.png`，期望值见 `samples/expected.csv`。

| 样本 | OCR 成功 | 起租日 | 到期日 | 月租金 | 押金 | 备注 |
|---|---|---|---|---|---|---|
| 01 |  |  |  |  |  |  |
| 02 |  |  |  |  |  |  |
| 03 |  |  |  |  |  |  |
| 04 |  |  |  |  |  |  |
| 05 |  |  |  |  |  |  |
| 06 |  |  |  |  |  |  |
| 07 |  |  |  |  |  |  |
| 08 |  |  |  |  |  |  |
| 09 |  |  |  |  |  |  |
| 10 |  |  |  |  |  |  |

> 这些是**合成样本**（虚构姓名、无真实个人信息），用于回归测试；正式材料请换成脱敏真实合同。

---

## 6. 已知限制

1. **只保证印刷体**；手写、印章遮挡、表格跨行识别率不承诺。
2. 云端结构化**未实测**（当前没有 API Key），只验证了请求构造与返回解析。
3. 规则抽取只覆盖合同常见字段；“叁仟元”这类中文数字金额暂不解析。
4. APK 74.8 MB，主要来自 ML Kit 中文 OCR 模型与四架构 so。
5. 列表暂无缩略图（避免每行解密大图）；详情页有原图。
6. 首次拍照由系统相机完成，不同 ROM 的相机 UI 会有差异，但返回结果一致。

---

## 7. 给 S2 的输入

- 位置记忆需要文档详情页增加“原件放哪”的编辑入口；
- 搜索需要 SQL `LIKE` + 字段索引，当前 `documents` 已有 `updatedAt`、`docType` 索引；
- 若 S1 真机发现 OCR 耗时长，S2 前先做一次性能采样（冷启动、单次识别）。
