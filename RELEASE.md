# 简账 2.0.0（versionCode 14）发布记录

构建日期：2026-10-30
包名：`com.jianzhang.app`
minSdk：26 · targetSdk：35
签名证书：`CN=JianZhang, OU=HELISEC, O=JianZhang, L=Local, ST=Local, C=CN`
证书 SHA-256：`4f368a27fc384cabdcc34f2e5fa5b82e3528a998f8555601cbc79402ceef0aed`

## 2.0.0 重大更新

- 账户余额：编辑微信、支付宝、银行卡账户时，输入多少就显示多少；设置余额不生成隐式流水，重复保存不会累加。已有流水通过调整期初基线保留，当前余额只在此后记账、转账或余额校准时变化。
- 转账手续费：转出账户扣除“转账金额 + 手续费”，转入账户完整到账，手续费不再造成总资产重复减少。
- 提醒同源：应用内提醒与系统通知统一调用同一套规则；每日提醒时间、周期账目可确认状态、跨月周统计与忽略规则保持一致。
- 备份合并：先建立周期规则新旧 ID 映射，再导入流水，合并后 `recurring_id` 保持有效关联。
- 统计区间：环比和同比改为等长区间；年度走势按当前所选起止日期聚合并补齐空月份，不再固定偏向当前年份。
- 账单导入：设置页支持支付宝、微信官方 CSV 直读，自动识别 UTF-8 与 GB18030，跳过“不计收支”行，并按日期、类型、金额、备注、商家去重。
- 首次启动：新安装进入三步向导；已有安装通过数据库存在性检测自动跳过，不改变原有界面流程和数据。
- 默认账户与示例：向导可创建微信、支付宝、银行卡，选择默认账户，并按需添加三条可删除的示例账目。
- 备份提醒：有流水且从未备份或超过 30 天未备份时显示提醒；成功导出加密或明文备份后自动刷新备份时间。
- 大账本：概览、预算和提醒页改用 Room 聚合查询，最近流水限制为 7 条；新增 1,000 / 10,000 / 50,000 / 100,000 笔流水性能基准。
- 数据兼容：Room schema 版本保持 4，未新增或删除表字段，可覆盖安装保留原账本。

## 产物

| 文件 | 说明 |
|---|---|
| `dist/jianzhang-2.0.0-v14-release.apk` | 已签名、R8 压缩的发布包 |
| `dist/mapping-2.0.0-v14.txt` | R8 混淆映射，崩溃回溯用 |
| `dist/SHA256SUMS.txt` | 历史与本次产物校验值 |

APK SHA-256：

```text
64B99D0336CC50590BFC90EA7A96B15F612733799CC3890624FAB407752879D6
```

APK 大小：9,722,934 字节。
mapping 大小：42,795,119 字节。

## 已验证

| 项目 | 结果 |
|---|---|
| 全量单元测试 | 66 tests，0 失败，0 跳过 |
| `:app:lintDebug` | 0 errors / 4 warnings，均为依赖可升级提示 |
| `:app:assembleDebug` | 通过 |
| `:app:assembleRelease`（R8 + 资源压缩） | 通过 |
| `apksigner verify` | 通过，v2 + v3 有效，v1 关闭 |
| 包信息 | `versionCode=14`、`versionName=2.0.0`、`applicationId=com.jianzhang.app` |
| 签名证书 | 与 1.0.0—1.0.4 一致，可覆盖安装 |
| 数据库结构 | schema v4，无结构变更 |
| API 35 模拟器 | 安装、冷启动、三步向导、创建常用账户、示例账目和主账本渲染通过；应用进程存活，无 `FATAL EXCEPTION` |
| 聚合基准 | 1,000 笔 11ms；10,000 笔 15ms；50,000 笔 45ms；100,000 笔 91ms |

基准环境为 Robolectric 内存 Room 数据库，只统计月度收支与分类聚合查询，不包含设备存储 I/O、界面绘制或国产 ROM 差异。

## 未验证

| 项目 | 原因 / 下一步 |
|---|---|
| 真机覆盖安装 | 当前无 ADB 设备连接；需在装过 1.0.4 的手机上确认账户、流水、预算、周期规则和备份口令数据保留 |
| 系统通知实际投递 | 需 Android 13+ 真机验证通知权限、后台、锁屏和省电模式 |
| 精准提醒与重启恢复 | 需 Android 12+ 真机授予精准闹钟权限并执行重启测试 |
| 真实支付宝/微信账单 | 已用官方列结构样例和 GB18030 样例验证，仍需用用户本人导出的全量文件验收退款、转账等特殊状态 |
| 国产 ROM | 小米、华为、OPPO、vivo 的后台限制和自启动策略未实机验证 |

## 安装

```powershell
adb install -r dist\jianzhang-2.0.0-v14-release.apk
```

覆盖安装保留应用数据。卸载会删除本地账本，操作前先导出加密备份。

## 版本历史

- 2.0.0 / versionCode 14：余额与手续费修复、提醒同源、统计区间、账单导入、首次向导、备份提醒和大账本聚合优化。
- 1.0.4 / versionCode 13：修复首页刻度文字挤压与窄屏排版；通知权限、渠道、去重、精准闹钟、开机恢复全面加固。
- 1.0.3 / versionCode 12：修复 AI 分析闪退高风险路径，移除 OkHttp 回调链，范围查询，Throwable 兜底，响应长度上限，新增崩溃留痕。
- 1.0.2 / versionCode 11：AI 分析传输与数据处理加固。
- 1.0.1 / versionCode 10：修复解锁后 `DatabaseBootstrap` 重复初始化导致的转圈与闪烁。
- 1.0.0 / versionCode 9：底层重构、02 刻度 UI、液态玻璃底栏、全功能迁移。

## 1.0.4 历史发布记录

### 1.0.4 修复：首页刻度排版与通知可靠性

#### 首页刻度排版

- 新增 `Money.formatAxis()`：一万元以下显示取整到元的千分位金额，一万元以上切换为 `1万` / `12.3万` / `1亿`，避免长金额挤爆刻度行。
- 首页预算刻度由 5 个完整金额改为 3 个短标签：`0`、预算中点、预算总额。
- `GaugeScale` 改为等权布局：首项左对齐、中项居中、末项右对齐，单行、禁用换行、超出省略。
- 刻度文字改为 11sp 等宽字体、`ink2` 对比度，并增加 2dp 顶部间距。
- 页面标题、分区标题、金额、分类预算、分类明细、最近流水全部补齐单行省略与横向页面边距。
- 「已用 / 已超支」与「日均可用」改为左右等权布局，避免窄屏碰撞。
- 分类预算行改为 `30% 名称 / 42% 刻度 / 28% 金额` 权重布局，金额右对齐并使用紧凑金额。
- 百分比改为四舍五入，消除 `99.999%` 一类异常显示。

#### 通知与提醒

- Android 13+ 同时检查 `POST_NOTIFICATIONS` 运行时权限和系统通知总开关，权限不足时不再假装发送成功。
- 通知渠道升级为 `jianzhang-alerts` 与 `jianzhang-cadence-v2`；每日/每周渠道由 `IMPORTANCE_LOW` 提升为 `IMPORTANCE_DEFAULT`，并删除旧 `jianzhang-cadence`。
- 通知增加提醒分类、私密锁屏可见性、时间戳、排序键、自动取消和点击深链。
- 同一提醒 key 当天只发送一次；跨天自动重新提醒；旧状态自动清理，避免 SharedPreferences 无限增长。
- 每日提醒从 WorkManager 延迟任务改为 `AlarmManager` 墙钟闹钟；Android 12+ 优先 `setExactAndAllowWhileIdle`，无精准闹钟权限时降级 `setAndAllowWhileIdle`。
- 新增 `ReminderAlarmReceiver` 与 `ReminderBootReceiver`：开机、改时间、改时区、应用升级、精准闹钟权限变化后自动恢复调度。
- 提醒页在 `ON_RESUME` 实时刷新通知权限与精准提醒权限；未授权时显示明确状态卡片，并提供系统设置入口。
- 打开「系统通知」开关时，Android 13+ 立即请求通知权限。
- 通知调度与 `AppViewModel` 同步链路增加异常兜底，避免单个 OEM 限制导致进程崩溃。

### 1.0.4 产物

| 文件 | 说明 |
|---|---|
| `dist/jianzhang-1.0.4-v13-release.apk` | 已签名、已 R8 压缩的发布包 |
| `dist/mapping-1.0.4-v13.txt` | R8 混淆映射，崩溃回溯用 |
| `dist/SHA256SUMS.txt` | 产物校验值 |

APK SHA-256：

```text
25E2D3108ACC36AB54F9F2ED7589BD3D5F2D83433393873E454DF51C24EC8067
```

APK 大小：9,706,550 字节。
mapping 大小：42,446,480 字节。

### 1.0.4 已验证

| 项目 | 结果 |
|---|---|
| `:app:assembleDebug` | 通过 |
| `:app:assembleRelease`（R8 + 资源压缩） | 通过 |
| `:app:lintDebug` | 0 errors / 6 warnings（均为依赖有新版本） |
| 单元测试合计 | 49 tests，0 失败（analysis、common、data、database） |
| `apksigner verify` | 通过，v2 + v3 有效，v1 关闭 |
| 包信息 | `versionCode=13`、`versionName=1.0.4`、`applicationId=com.jianzhang.app` |
| 签名证书 | 与 1.0.0—1.0.3 一致，可覆盖安装 |
| R8 mapping | 保留 `MainActivity`、`NotificationCenter`、`ReminderAlarmReceiver`、`ReminderBootReceiver`、两个 Worker |
| 数据库结构 | 无 schema 变更，覆盖安装保留数据 |

### 1.0.4 未验证

| 项目 | 原因 / 下一步 |
|---|---|
| 首页刻度真机观感 | 构建时无连接设备；需在 320dp / 360dp / 412dp 宽度检查不换行、不重叠、不截断 |
| 通知实际投递 | 需 API 33+ 真机授权通知权限，验证锁屏、后台、省电模式 |
| 精准提醒 | 需 Android 12+ 真机授予「闹钟和提醒」权限后验证准时性 |
| 开机恢复 | 需真机重启后验证 `BOOT_COMPLETED` 重建闹钟 |
| 旧数据原地升级 | 需在装过 1.0.3 的设备上覆盖安装验收账户、流水、预算、周期规则 |
| 国产 ROM 后台限制 | 小米/华为/OPPO/vivo 需单独验证自启动与后台弹窗权限 |

### 1.0.4 安装

```powershell
adb install -r dist\jianzhang-1.0.4-v13-release.apk
```

覆盖安装保留应用数据。卸载会删除本地账本，操作前先导出加密备份。

### 1.0.4 版本历史

- 1.0.4 / versionCode 13：修复首页刻度文字挤压与窄屏排版；通知权限、渠道、去重、精准闹钟、开机恢复全面加固。
- 1.0.3 / versionCode 12：修复 AI 分析闪退高风险路径，移除 OkHttp 回调链，范围查询，Throwable 兜底，响应长度上限，新增崩溃留痕。
- 1.0.2 / versionCode 11：AI 分析传输与数据处理加固。
- 1.0.1 / versionCode 10：修复解锁后 `DatabaseBootstrap` 重复初始化导致的转圈与闪烁。
- 1.0.0 / versionCode 9：底层重构、02 刻度 UI、液态玻璃底栏、全功能迁移。
