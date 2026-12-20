# 简账 Android 3.0.0

本地优先的个人记账应用。正式包 com.jianzhang.app，版本 3.0.0（55），Android 8.0 及以上。支持浮光、纸境、极夜、独立账本与小简分析。详见 [更新日志与升级说明](RELEASE.md)。

正式安装包：`dist/release/3.0.0-v55/jianzhang-3.0.0-v55-release.apk`。

## 技术栈

- Kotlin 2.x · Jetpack Compose · Material 3
- Room + SQLCipher（全库加密）
- Hilt · Navigation Compose · DataStore · WorkManager
- 多模块：`app → feature:* → core:*`

## 模块

```text
app/                 入口、导航、启动引导、通知与周期调度
core/
  common/            金额、日期、口令 KDF
  model/             领域模型
  database/          Room 实体、DAO、旧库导入
  data/              仓储、设置、备份加密、密钥管理
  designsystem/      刻度 UI 令牌与组件（含液态玻璃底栏）
  navigation/        类型安全路由
feature/
  overview ledger record stats accounts planning analysis settings lock
```

## 构建

```powershell
$env:JAVA_HOME='C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot'
.\gradlew.bat :app:assembleDebug :app:lintDebug `
  :core:common:testDebugUnitTest :core:data:testDebugUnitTest :core:database:testDebugUnitTest `
  --no-configuration-cache --console=plain
```

发布签名读取根目录 `keystore.properties`；缺失时 `assembleRelease` 直接失败，不会静默使用 debug 签名。
这些文件与 `keystore/`、`local.properties` 均不得提交或外发。

## 安全模型

- 数据库：随机 32 字节口令，Android Keystore AES-GCM 包裹；SQLCipher 全库加密。
- 应用锁：PBKDF2-HMAC-SHA256（310,000 次，16 字节 salt）；旧 `sha256$` 口令在首次成功解锁后自动升级；历史低迭代 PBKDF2 也会自动重哈希。
- 失败锁定：5 次失败锁定 30 秒，失败次数与锁定截止时间持久化，重启不可绕过。
- 锁屏期间启用 `FLAG_SECURE`，最近任务与截屏不显示账目。
- 备份：v3 = PBKDF2 + AES-256-GCM（独立 salt/iv，头部作为 AAD）；兼容 v1/v2 明文备份导入；明文导出需二次确认。
- 网络：仅 `INTERNET` + `POST_NOTIFICATIONS`（另有 WorkManager 合并权限）；`cleartextTrafficPermitted=false`。
- `allowBackup=false`，数据提取规则排除数据库与偏好。

## 暖纸刻度（2.2.0 候选）

- 首页、流水、快捷记账、统计和大字简洁模式使用同一套暖纸／墨灰设计。底栏使用轻量半透明材质，无实时模糊；「我的 → 设置 → 减少透明效果」可切换为实色。
- 底栏「＋」直接打开支出；支持转到详细记账。保存成功默认返回来源，首页提示提供「查看流水」动作。
- DESIGN.md 记录色板和动效约定；签名 APK 与验收范围见 2.2.0 候选版说明。

## 手机字体（2.2.1 候选）

「我的 → 设置 → 外观 → 字体」可切换手机系统字体和本地字体。首次启动使用系统字体；导入有使用权限的 TTF 或 OTF 后立即启用，选择会保留。字体仅保存在本机，不进账本备份或安装包。

## 快捷记账与大字简洁模式

- 「我的 → 设置 → 大字简洁模式」切换首页；简洁首页仍保留流水、全部功能和设置入口。
- 「我的 → 设置 → 添加桌面记账小组件」由系统确认添加。也可从桌面小组件列表添加「简账 · 记支出」。
- 长按简账应用图标 → 「记支出」。桌面入口直接打开支出表单，不展示账户数据、不自动保存。
- 快捷表单优先选设置中的在用账户，其次是上次支出的在用账户；分类按收支分开记忆，未命中时优先「其他」。
- 「我的 → 设置 → 管理分类」里新增或编辑分类时可选择图标。图标键与旧版账本和备份兼容。

## 文档

- `RELEASE.md`：稳定发布记录。
- `docs/RELEASE-2.2.1-CANDIDATE.md`：字体切换候选版。
- `docs/RELEASE-2.2.0-CANDIDATE.md`：暖纸刻度候选版产物与验收范围。
- `docs/RELEASE-2.1.0-CANDIDATE.md`：2.1.0 候选版产物与验收范围。
- `docs/LEGACY-FEATURES.md`：旧版功能逐项对照。
