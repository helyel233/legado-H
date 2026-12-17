# 设置层级精简设计方案

**日期**：2026-12-17  
**范围**：Android 客户端设置树（`MyFragment`、`ConfigActivity`、`SettingsSearchIndex` 及相关 `ComposeSettingFragment`）

---

## 1. 背景与目标

当前设置体系在「我的」页下铺开 7 个分区、27 行一级入口和 16 个设置 Fragment，存在三类明显冗余：
1. **空壳三级页**：`DiscoverySubscriptionConfigFragment` 仅含 2 项（发现页模式、订阅页模式），而强关联的「发现套件」「发现页布局」「订阅列数」却在上一级 `UiLayoutConfigFragment`，改一次模式要进出两层，且不生效的布局项一直占屏。
2. **历史遗留重复页污染搜索**：`ThemeConfigFragment` 全部 8 项已迁入 `UiLayoutConfigFragment`（7 项）与 `ReadingDecorCenterActivity`（1 项），`MyFragment` 也已移除入口，但仍挂在 `SettingsSearchIndex` 下，导致搜索「状态栏」「首页」「气泡」出现重复结果。
3. **同级重复与轻量碎片页**：`ReadingConfigFragment` 底部「阅读模板」2 项与同级「阅读装饰中心」完全重复；`BookshelfSettingsFragment`（5 项）、`CommentConfigFragment`（6 项）、`StorageConfigFragment`（5 项）各自体量偏轻，拉长了「我的」页一级列表。

### 目标
- 消除所有空壳三级页、历史重复搜索项和同级双入口。
- 按「方案 2」适度合并轻量二级页，将「我的」页一级入口从 27 行收拢至 24 行，设置 Fragment 从 16 个精简至 11 个。
- 保持搜索深链（`SettingsSearchIndex`）、面包屑（`ConfigActivity.breadcrumbOf`）与旧 `ConfigTag` 路由兼容不崩溃。

### 非目标与反目标
- **不做**：不改动任何 `PreferKey` 持久化键名或默认值；不改动各设置项的底层业务逻辑；不重排「我的」页 7 大分区的顶层结构；不合并体量已经饱满的页面（`AudioConfigFragment` 14 项、`MangaVideoConfigFragment` 6 项独立媒体域、`NetworkConfigFragment`、`AiConfigFragment`、`BackupConfigFragment`）。
- **反目标**：合并后单页不能重新变成早期「其它设置」式的无序大杂烩——每个合入的模块必须保留独立分区标题（`SettingSectionSpec`），且单页总项数控制在 20 项以内。

---

## 2. 方案对比与选型

| 方案 | 做法 | 取舍 |
|---|---|---|
| 方案 1（精准去重） | 仅打平「发现与订阅」、下线 `ThemeConfigFragment` 搜索索引、删 `ReadingConfigFragment` 重复模板入口 | 改动最小，但「我的」页仍维持 27 行与多个 5～6 项轻量二级页 |
| **方案 2（已选）** | 方案 1 全部内容 + 将书架（5 项）、评论缓存（6 项）并入「阅读设置」，将存储清理（5 项）并入「高级设置」 | 一级入口减至 24 行，净减 5 个设置页；每个保留的二级页都有清晰体量与分区 |
| 方案 3（仅打平发现与订阅） | 只合并 `DiscoverySubscriptionConfigFragment` | 遗留搜索重复项与模板双入口问题 |

---

## 3. 具体结构设计

### 3.1 打平「发现与订阅」到 `UiLayoutConfigFragment`
- 在 `UiLayoutConfigFragment` 的「页面结构与套件」（`ui_layout_section_structure`）中，**移除**跳往 `DISCOVERY_SUBSCRIPTION_CONFIG` 的入口行，直接内联：
  1. `KEY_DISCOVERY_MODE`（发现页模式，原 `DiscoverySubscriptionConfigFragment`）
  2. `KEY_DISCOVERY_SUITE`（发现套件，动态显隐：仅当 `AppConfig.discoveryPageMode == "suite"` 时显示）
  3. `PreferKey.discoveryPageLayout`（发现页布局，动态显隐：仅当 `AppConfig.discoveryPageMode == "legacy"` 时显示）
  4. `KEY_RSS_MODE`（订阅页模式，原 `DiscoverySubscriptionConfigFragment`）
  5. `PreferKey.rssSourceLayout`（订阅列数，动态显隐：仅当 `!booleanSetting(PreferKey.modernRssPage, true)` 时显示）
  6. `PreferKey.homepageLayoutMode`（首页布局）与 `KEY_BOOK_INFO_MANAGE`（书籍详情管理）保持不变。
- 切换 `discoveryPageMode` 或 `modernRssPage` 后调用 `refreshSettings()` 刷新显隐，并保留 `EventBus.NOTIFY_MAIN` 通知与 `normalizeTargetKey` 兼容映射。

### 3.2 下线历史遗留 `ThemeConfigFragment`
- 从 `SettingsSearchIndex.pages` 移除 `PageSource("appearanceKit", ConfigTag.THEME_CONFIG)`。
- 从 `MyFragment.handleRowClick` 移除死分支 `"theme_setting"`。
- `ConfigActivity` 收到旧 `ConfigTag.THEME_CONFIG` 时重定向到 `UiLayoutConfigFragment`（避免历史外部深链闪退），不再挂载 `ThemeConfigFragment`。

### 3.3 收口 `ReadingConfigFragment`（去重 + 并入书架与评论缓存）
合并后 `ReadingConfigFragment` 保持 5 个清晰分区（共 19 项）：
1. **正文交互**（1 项）：正文选择菜单配置
2. **解析引擎**（2 项）：EPUB 解析引擎、文本阅读引擎
3. **离线预载**（5 项）：预下载章数、预读下一章、仅 Wi-Fi 预下载、默认启用替换规则、自动刷新媒体目录
4. **书架与启动**（5 项，原 `BookshelfSettingsFragment`）：加书提示、自动刷新、只更新已读（联动 `autoRefresh` 显隐）、默认进入阅读、默认主页
5. **评论缓存**（6 项，原 `CommentConfigFragment`）：同步缓存评论、快照过期时间、自动清理旧缓存、打开模式、仅 Wi-Fi 预热、一键清空评论缓存（保留异步统计总大小与二次确认清理逻辑）
- **移除**：底部「阅读模板」区的 `EPUB 加载模板` 和 `分享笔记模板`（统一归口至紧邻的「阅读装饰中心」）。

### 3.4 并入「存储与清理」到 `AdvancedConfigFragment`
合并后 `AdvancedConfigFragment` 保持 4 个分区（共 17 项）：
1. **渲染与性能**（6 项）
2. **存储与清理**（5 项，原 `StorageConfigFragment`）：默认导入目录（保留 `HandleFileContract` 目录选择器）、自动清理过期缓存、清除缓存、清除 WebView 数据、收缩数据库（保留 `ConfigViewModel` 清理与确认弹窗）
3. **隐私与安全**（1 项）：本地密码
4. **系统**（5 项）：语言、划词菜单、自动更新、记录日志、堆转储

### 3.5 「我的」页（`MyFragment`）与路由/搜索对齐
- **「阅读体验」区**（6 行 → 4 行）：阅读设置（更新摘要覆盖正文/书架/评论）、阅读装饰中心、朗读与音频、漫画与视频。
- **「数据与工具」区**（5 行 → 4 行）：书签、阅读记录、缓存管理、文件管理（全部为独立数据管理工具）。
- **`SettingsSearchIndex.pages`**：
  - 移除 `DISCOVERY_SUBSCRIPTION_CONFIG`、`THEME_CONFIG`、`BOOKSHELF_CONFIG`、`COMMENT_CONFIG`、`STORAGE_CONFIG` 5 条旧 `PageSource`（对应设置项均已直接由 `UiLayoutConfigFragment`、`ReadingConfigFragment`、`AdvancedConfigFragment` 产出，搜索不丢项、不重复）。
- **`ConfigActivity` 兼容重定向**：
  - `DISCOVERY_SUBSCRIPTION_CONFIG`、`THEME_CONFIG` → 重定向至 `UiLayoutConfigFragment`（面包屑：`外观与界面`）。
  - `BOOKSHELF_CONFIG`、`COMMENT_CONFIG` → 重定向至 `ReadingConfigFragment`（面包屑：`阅读体验`）。
  - `STORAGE_CONFIG` → 重定向至 `AdvancedConfigFragment`（面包屑：`高级与关于`）。
- **旧 Fragment 文件处理**（我的默认决策）：先删除不再被任何地方引用的 `DiscoverySubscriptionConfigFragment.kt`、`ThemeConfigFragment.kt`、`BookshelfSettingsFragment.kt`、`CommentConfigFragment.kt`、`StorageConfigFragment.kt`（以及未再引用的 `menu/theme_config.xml` 若无其他引用），避免代码库残留死页面。

---

## 4. 风险与验证要点

- **搜索深链完整性**：`MyFragment.verifySubSearchOwners()` 会在 Debug 首帧校验所有 `ownerKey` 必须命中一级行；需确保所有移动后的项 `ownerKey` 与 `ConfigTag` 精确对齐。
- **生命周期与 ViewModel 复用**：`StorageConfigFragment` 依赖 `activityViewModels<ConfigViewModel>()` 与 `registerForActivityResult(HandleFileContract())`，`CommentConfigFragment` 依赖 `viewLifecycleOwnerLiveData` 异步刷新缓存体积，迁入目标 Fragment 时需原样保留，不能丢失回调。
- **模式字符串核对**：实施前核实 `R.array.discovery_page_mode_values` 中经典/现代/套件的实际 value 字符串，确保 `UiLayoutConfigFragment` 联动显隐判断准确。
- **验证方式**：本地执行 `python3 tools/check_ui_layout_tokens.py` + `git diff` 静态核查；交由用户在本地运行 `./gradlew :app:compileDebugKotlin` 并实测「我的」页入口、搜索深链跳转、发现/订阅模式切换显隐与评论/存储清理操作。
