# 简账 2.1.0（build 15）候选版

## 本轮范围

- 大字简洁模式：独立首页与本地持久化开关。首页显示账户净余额和本月支出，提供「记一笔支出」「查看流水」「全部功能」及设置入口。不修改账本结构。
- 快捷记账：桌面小组件与长按图标都打开同一支出表单。账户优先级为配置的在用账户、上次用于支出的在用账户、首个在用账户；分类按收支分开记忆，找不到时优先「其他」。桌面不展示金额或账目，也不会自动保存。
- 记账 UI：统一支出／收入、分类、账户和数字键盘图标样式；38 种分类图标沿用旧账本键，设置中支持为分类选图标。调整记账页安全区与触控区域。
- 本轮未修改备份替换、账单导入和删除账户等既有数据逻辑。已知问题仍阻塞公开发布；本包只供候选验收。

## 构建产物

- `dist/candidates/2.1.0-v15/jianzhang-2.1.0-v15-candidate.apk`（签名、R8）
- `dist/candidates/2.1.0-v15/mapping-2.1.0-v15.txt`
- `dist/candidates/2.1.0-v15/SHA256SUMS.txt`

APK 包名 `com.jianzhang.app`，版本 `2.1.0`（`versionCode 15`），与本地 2.0.0 证书一致。现有 2.0.0 稳定产物未覆盖。

## 构建核验

- `:app:assembleRelease` 通过；`apksigner verify` 与 `zipalign -c -P 16 4` 通过。
- 70 项单元测试，0 失败、0 跳过；`:app:lintDebug` 0 错误、7 警告。
- 7 条 Lint 警告是 targetSdk／依赖更新提示及 Android 12+ 的小组件预览、网格属性；低版本保留基础尺寸和预览图。
- Android 15（API 35）模拟器：2.0.0 → 2.1.0 覆盖安装成功，原账户余额保留；开启大字简洁模式后强制停止重开，开关仍生效。
- 实际从 Launcher3 确认添加小组件并点开，也通过应用抽屉长按简账进入快捷页；验证默认类型设为收入时，两条桌面入口仍打开支出表单，正确复用上次支出分类和账户。测试保存 1.23 元后，流水和首页金额同步更新。
- 实际检查默认宽度深色模式、约 320dp 窄屏浅色模式（系统字号 1.3×）；记账按钮未被系统导航栏遮挡。
- 手机真机、第三方桌面启动器、TalkBack 实机读屏未验证。覆盖安装前先保存独立备份，不要卸载旧版。

实现参考：[Android 静态快捷方式](https://developer.android.com/develop/ui/compose/system/shortcuts/creating-shortcuts) · [Android RemoteViews](https://developer.android.com/reference/android/widget/RemoteViews)。
