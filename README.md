# InfoGuard

个人重要信息档案：拍照 → 端侧 OCR → 三级信息 → 加密存档 → 位置记忆 → 主动提醒。

比赛：第十六届中南大学大学生软件创新大赛 / 第二十届全国大学生软件创新大赛（赛题方向：AI 融入日常）。

## 关键日程

| 阶段 | 时间 | 状态 |
|---|---|---|
| S0 基础 | 11/27 | 完成 |
| S1 真实采集与识别 | 11/28–12/01 | 完成 |
| S2 档案、归类与检索 | 12/02–12/04 | 完成 |
| S3 主动提醒 | 12/05–12/07 | 完成 |
| S4 隐私闭环 | 12/08–12/09 | 进行中 |
| S5 稳定与答辩准备 | 12/10–12/12 | 未开始 |
| S6 材料与提交 | 12/13–12/15 | 未开始 |
| S7 校赛答辩 | 12/16–12/19 | 未开始 |
| S8 省赛升级 | 12/20–1/15 | 未开始 |

校赛初审 2026-12-15 23:00；答辩 12-19；国赛/区域赛 2027-01-15 前提交。完整计划见 [ROADMAP.md](ROADMAP.md)。

## 当前状态

| 项 | 状态 |
|---|---|
| 开发契约 `docs/contract.md` | v0.1 已定稿 |
| Android 工程骨架 | 已编译通过，5 个页面可导航 |
| 真实采集链路 | 拍照 / 相册 → 压缩 → 端侧 OCR → 规则或云端结构化 → 保存 → 列表 → 详情 |
| 文字与文档导入 | 直接输入文字；导入 PDF（前 5 页 OCR）、DOCX、TXT/MD，走同一套结构化与归类流程 |
| 分类字段模板 | 合同/设备/权益/通知/证件/财务/学习/其他各自一套字段，学习不再出现甲乙方 |
| 类型化字段 | 日期/金额/枚举/布尔/列表有类型、规范化与保存校验；首页/详情实时算到期状态 |
| 行动建议 | 按类别生成“开箱录像/保修/材料截止/考试/续租”等建议，确认后才建提醒 |
| 提醒管理 | 待提醒置顶，已完成/已取消折叠；单条删除、清空已完成 |
| 自动归类 | 8 类，规则 + LLM，采集页可改、首页筛选、详情可改 |
| 位置记忆 / 搜索 | 保存后记录原件位置；“合同放哪”可搜到并显示位置 |
| 字段编辑 / 导出 / 删除 | 详情页可改字段；导出 zip（JSON+原图）；软删除二次确认 |
| 提醒与系统入口 | 三类提醒、通知完成/稍后、点通知进详情、分享菜单、桌面快捷方式 |
| 隐私闭环 | 隐私分级、敏感档案生物识别、上传前 PII 提示、访问日志、清除全部数据（已装机，待手势验收） |
| 数据层 / 加密 | Room + SQLCipher + Keystore + AES-GCM 已接入 |
| 信息展示 | 首页一句话结论 + 到期状态；详情页按“结论→关键事实→下一步→时间线→全部字段”展示 |
| 单元测试 | 42 项通过 |
| 真机运行 | 已装真机验证（采集、归类、搜索、位置、导出、提醒、通知） |
| 隐私页 | S4 已装机，待手势验收 |

已产出：`app/build/outputs/apk/debug/app-debug.apk`（约 74.8 MB，含 ML Kit 中文 OCR 与 SQLCipher 四架构 so）。

S1 验收材料：[docs/stages/S1-report.md](docs/stages/S1-report.md) · S2 验收材料：[docs/stages/S2-report.md](docs/stages/S2-report.md) · S3 验收材料：[docs/stages/S3-report.md](docs/stages/S3-report.md) · S4 验收材料：[docs/stages/S4-report.md](docs/stages/S4-report.md)

信息展示结构设计：[docs/information-architecture.md](docs/information-architecture.md)

## 环境

- JDK 17
- Android SDK：platform 35 + build-tools 35.0.0
- Gradle 8.9（wrapper 生成后使用 `gradlew`）
- minSdk 26 / targetSdk 35

本机工具链装在 `.toolchain/`（已被 `.gitignore` 忽略），不污染系统。

构建：

```powershell
$env:JAVA_HOME = "D:\InfoGuard\.toolchain\jdk"
$env:ANDROID_HOME = "D:\InfoGuard\.toolchain\android-sdk"
$env:GRADLE_USER_HOME = "D:\InfoGuard\.gradle"
.\gradlew.bat assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

## 目录

```
app/src/main/java/com/infoguard/app/
├── MainActivity.kt
├── InfoGuardApp.kt          # 导航 + 底部栏
├── core/
│   ├── data/db/             # Room + SQLCipher（待接入）
│   ├── data/file/           # AES-GCM 文件存储（待接入）
│   ├── crypto/              # Keystore（待接入）
│   ├── ai/                  # Extractor、OCR、PII、规则（待接入）
│   └── ui/                  # 主题与通用组件
└── feature/
    ├── home/                # 档案列表
    ├── capture/             # 采集与三级信息
    ├── detail/              # 详情
    ├── reminders/           # 提醒
    └── settings/            # 隐私与设置
docs/contract.md             # 开发契约（数据模型 / Schema / 接口 / 隐私）
fixtures/contract_001.json   # FakeExtractor 的固定样本
```

## 开发顺序

见 `docs/contract.md` 第 8 节验收标准。近期顺序：

1. Room + SQLCipher 建表，Keystore 加密
2. FakeExtractor + 三级信息页
3. 采集 → 保存 → 列表 → 详情闭环
4. 位置记忆与搜索
5. 提醒与通知
6. 隐私分级与访问日志

## 隐私原则（写进产品，不只是文档）

1. 图片默认不出设备，只有用户明确同意才上传原图。
2. 上传前做 PII 掩码：身份证、银行卡、手机号。
3. 敏感档案打开需生物识别。
4. 访问日志本地可见、可清除。
5. 不宣传“数据绝不离开手机”，UI 文案与实际数据流一致。

## 匿名

所有提交材料不得出现学校、学院、专业、班级、姓名、指导老师信息；源码与文档同样遵守。
