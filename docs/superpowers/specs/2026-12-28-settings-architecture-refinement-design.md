# 设置体系结构与交互精修设计方案（方案 B）

**日期**：2026-12-28  
**范围**：Android 客户端设置体系（`SettingSpecs` / `SettingSpecScreen` / `ComposeSettingFragment`、`SettingsSearchIndex`、`ConfigActivity`、`MyFragment` / `MySettingsScreen`、二级设置 Fragment、外观中心 / 阅读装饰中心 / 公网转发 / 容器管理等独立设置页）  
**前序基线**：[2026-12-17-settings-hierarchy-streamline-design.md](2026-12-17-settings-hierarchy-streamline-design.md)（已完成空壳三级页打平与轻量页合并）

---

## 1. 背景与目标

2026-12-17 的第一轮精简将一级入口压至 24 行、二级页压至 11 个，但通读全套设置实现后仍存在四类系统性问题：

1. **入口断链与功能孤岛**：
   - `CoverConfigFragment`（`ConfigTag.COVER_CONFIG`，7 项封面加载与规则设置）挂在 `SettingsSearchIndex.pages` 的 `ownerKey = "appearanceKit"` 下，但 `MyFragment.buildSections()` 已移除该行（`handleRowClick` 留有死分支），且 `AppearanceStudioScreen` 内无任何入口，用户仅能通过搜索猜词进入。
   - `ExploreGlassConfigFragment` 已在全仓零调用，材质与倍率已迁入外观中心参数包编辑，但其中的 `PreferKey.exploreGlassHardwareBlur`（Android 12+ 硬件真高斯）与 `PreferKey.exploreGlassAnimatedSolid`（动图壁纸纯色底）没有迁入任何可达页面，等同失联。
   - `SettingsSearchIndex.build()` 过滤 `.filter { it.visible }`，导致受模式切换隐藏的设置项（如 S3 容器、发现套件、发现页布局、订阅列数）在非当前模式下完全搜不到。
   - `RelaySettingsActivity` 未实现 `ActivitySearchSource`；`AppearanceKitActivity`、`ReadingDecorCenterActivity`、`RelaySettingsActivity`、`S3ContainerManageScreen`、`LibraryContainerManageScreen` 顶栏 `AppComposeTopBar` 未传 `subtitle` 面包屑。
2. **父子关系缺少统一协议 + 6 处漏联动**：
   - 现状混用 `visible` 隐藏、`enabled` 置灰与完全无联动三种方式，且 `SettingItemSpec` 缺少视觉缩进层级。
   - 存在 6 处父关子亮：`UiLayoutConfigFragment`（首页开关 → 首页布局）、`CoverConfigFragment`（HTML 封面开关 → HTML 代码入口）、`BackupConfigFragment`（分包备份 → 备份大媒体资产）、`NetworkDnsConfigFragment`（DoH 总开关 → 提供商/自定义地址/按功能开关/域名例外/IPv6/本地域名/回退）、`AiConfigFragment`（Tavily API Key / 开关 → 高级调优）、`ReadingConfigFragment`（预下载数与预读下一章 → 仅 Wi-Fi 预下载）。
3. **控件选型与交互语义割裂**：
   - `ComposeSettingFragment.choice()` / `intChoice()` 默认将当前选中值塞进 `summary`，与 `SettingChoiceSpec` 行尾胶囊复读；`ttsSpeechRate` 同样在 `summary` 与滑杆数值位复读。
   - `AiConfigFragment`（`aiReadToolMode`、`aiTavilyTopic`、`aiTavilySearchDepth`）与 `NetworkDnsConfigFragment`（`dns_provider`）手写弹窗替代 `SettingChoiceSpec`。
   - `SettingActionSpec` 缺少 `valueBadge`（值徽章）与 `danger`（危险清理警示）语义，导致跳页、改值、常规执行、危险清理四类动作外观混淆；复杂子弹窗入口（`KEY_READ_ALOUD_DETAIL`、`videoSetting`、`contentSelectMenuConfig`）缺少 `navigates = true`；`BackupConfigFragment` 把「分包备份」「本地恢复」藏在不可见的 `onLongClick` 中。
   - `SettingChoiceSpec` 点击走 `ModernActionPopup` 浮窗，搜索深链触发 `ComposeSettingFragment.handleItemClick` 却走 `showComposeChoiceListDialog`，行为割裂；大范围滑杆（`mangaEInkThreshold` 0..255）不便精确输入；小范围数字（`aiTavilyMaxResults` 1..10）反用弹窗选择器。
   - `MySettingsScreen.ServiceSwitchRow` 仍用 `.clickable(role = Role.Switch)` 而非 `Modifier.toggleable`；`AudioConfigFragment` 与 `ReadAloudConfigDialog.ReadAloudPreferenceFragment` 重复维护 10 项朗读设置。
4. **重点页信息架构反直觉**：
   - `AiConfigFragment` 把未配供应商时置灰的主开关放在顶部第 1 项，而必配项「管理供应商」埋在第 4 分区（滑过 16 项）；MCP 拆成「添加」与「管理」两行。
   - `BackupConfigFragment` 将高频即时动作与 7 项策略开关混排，S3 专属项被通用「书库容器管理」劈开。
   - `UiLayoutConfigFragment` 把触觉反馈（`PreferKey.uiTactileHaptics`）寄居在「页面结构与套件」末尾；`ReadingConfigFragment` 与 `NetworkConfigFragment` 首区为无标题单行区；`MyFragment` 两条一级摘要文案（`web_dav_set_import_old`、`ai_setting_summary`）严重过时。

### 目标
- **入口零断链、路径三源一致**：所有在用 `PreferKey` 有明确可达 UI 入口，搜索面包屑 = 导航路径 = 顶栏 `subtitle`；模式隐藏项在搜索中可命中并引导至父模式项。
- **父子联动统一规范**：确立并全量落地「互斥分支用显隐 + 搜索回退引导；开关从属用 `indentLevel = 1` + `enabled = parentEnabled`」二元协议。
- **控件底座语义清晰**：升级 `SettingSpecs` / `SettingSpecScreen` / `ComposeSettingFragment`，统一 `Choice` 弹窗规则、消除复读 `summary`、补齐 `valueBadge` / `danger` / `indentLevel` 与滑杆点值精确输入、消除隐形 `onLongClick` 核心功能。
- **重点页结构顺应用户操作顺序**：重整 `AiConfigFragment`、`BackupConfigFragment`、`UiLayoutConfigFragment`、共享 `ReadAloud` 基础配置构建器，保持所有超长基线文件（`BackupConfigFragment.kt`、`AppearanceKitActivity.kt`、`ReadAloudConfigDialog.kt`）不突破 `tools/file_size_baseline.json`。

### 非目标与反目标
- **不做**：不改动任何 `PreferKey` 持久化键名或默认值；不改动底层业务引擎（云存储协议、DNS 代理、AI 工具执行、朗读服务）；不重排「我的」页 7 大顶层分区；不把阅读页 `MoreConfigDialog` 的 30+ 项全量外置到「我的」页；不在生产改动批次中删除被现有单测引用的 `ExploreGlassPreview.kt`（仅删零引用的 `ExploreGlassConfigFragment.kt`）。
- **反目标**：禁止在 `BackupConfigFragment.kt`（基线 1488 行，余量 0）、`AppearanceKitActivity.kt`（基线 1508 行，余量 2）、`ReadAloudConfigDialog.kt`（基线 1478 行，余量 2）中出现净行数超基线回归；禁止引入裸 Material3 组件、硬编码阴影/动效或缺失英文/中文双语资源。

---

## 2. 方案对比与选型

| 方案 | 做法 | 取舍 |
|---|---|---|
| 方案 A（止血修补） | 仅补 `CoverConfig` 入口、迁移 2 个玻璃开关并补 6 处漏联动 | 改动最小，但控件语义割裂、复读摘要、AI/备份排版反直觉、隐藏项搜不到与独立页缺面包屑仍长期遗留 |
| **方案 B（已选：体系级精修）** | 4 个独立波次推进：① 控件底座与搜索协议升级 → ② 入口闭环、死页清理与独立页面包屑 → ③ 全量父子联动与控件规范化 → ④ 重点页架构重整与朗读配置去重 | 零 `PreferKey` 破坏、不打乱用户顶层心智，同时把整个设置体系拉齐到同一套设计语言；每波独立过编译与静态门禁 |
| 方案 C（重构信息架构） | 在方案 B 基础上外置阅读页 `MoreConfigDialog` 并压缩「我的」页顶层分区 | 范围膨胀、破坏阅读页就地预览心智，风险远高于收益 |

---

## 3. 核心设计细则

### 3.1 控件底座与交互契约（Wave 1）

#### A. `SettingSpecs.kt` 数据契约扩展（全部向后兼容默认值）
- `SettingItemSpec` 新增：
  - `val indentLevel: Int = 0`（`0` 为顶格，`1` 为从属子项：左侧缩进 `16.dp` + 细竖引导线，使用 `colors.divider` 或主题强调弱色）
  - `val fallbackTargetKey: String? = null`（仅互斥隐藏项填写其父模式开关 key；`visible == false && fallbackTargetKey != null` 的项仍入搜索索引）
- `SettingActionSpec` 新增：
  - `val valueBadge: CharSequence? = null`（行尾中性胶囊，展示数值或简短状态，与 `SettingChoiceSpec` 强调色胶囊形成视觉区分）
  - `val danger: Boolean = false`（不可逆清理项标题使用 `colors.danger`，按压态与 `MySettingsScreen` 的 `danger` 一致）
- `SettingSliderSpec` 新增：
  - `val allowNumericInput: Boolean = false`（为 `true` 时，右侧数值标签可点击，弹出 `showComposeNumberPickerDialog` 精确输入，默认供大跨度滑杆如 `0..255` 使用）

#### B. `SettingSpecScreen.kt` 与 `ComposeSettingFragment.kt` 统一规则
1. **父子缩进渲染**：`SettingRow` 与 `SettingSliderRow` 当 `item.indentLevel > 0` 时，在内容区左侧绘制 `indentLevel * 16.dp` 缩进及 `2.dp` 垂直引导条（位于左侧 `RowPaddingHorizontal` 内侧），禁用态下引导条与文案同步降为 `colors.disabledText` / 低透明度。
2. **`SettingChoiceSpec` 单一弹窗判定**：新增纯函数 `shouldUseChoiceListDialog(item: SettingChoiceSpec): Boolean`：
   - 满足以下任一条件走 `showComposeChoiceListDialog`（列表对话框）：`options.size > 5` 或存在非空 `description` 或存在非空 `iconName`；
   - 否则（<=5 项纯文本枚举）走 `ModernActionPopup`（锚点浮窗）；
   - `SettingRow` 点击与 `ComposeSettingFragment.handleItemClick`（搜索直达）共享同一判定逻辑（当搜索直达且需浮窗但尚未拿到 `choiceAnchor` 时回退 `showComposeChoiceListDialog`，保证永不静默失败）。
3. **消除 `choice()` / `intChoice()` 默认复读**：`ComposeSettingFragment.choice()` 与 `intChoice()` 不再把 `choiceDisplayLabel(options, selectedValue)` 作为 `summary` 兜底，改为 `summary = summary`（未传则 `null`），因为行尾胶囊已展示当前选中值；同步扩展 `switch()` / `choice()` / `intChoice()` / `numberAction()` 支持可选 `enabled: Boolean = true`、`indentLevel: Int = 0`、`fallbackTargetKey: String? = null`；`numberAction()` 接受可选 `valueBadge: CharSequence? = null` 并在未显式传 `summary` 时不强制把数值硬塞进说明文案。
4. **`SettingActionSpec` 尾标与危险态**：
   - `danger = true` 时标题用 `colors.danger`，`appSettingRowDecoration` 传入 `danger = true, dangerColor = colors.danger`；
   - `valueBadge != null` 时在行尾绘制中性胶囊（背景 `Color(colors.slot)`、文字 `if (item.enabled) colors.secondaryText else colors.disabledText`），位于可选右箭头左侧；
   - `SettingSliderRow` 当 `item.allowNumericInput && item.enabled` 时，右侧数值位包装为可点击胶囊并回调 `onItemClick(item)`，由 `ComposeSettingFragment.handleItemClick` 弹出 `showComposeNumberPickerDialog` 并调用 `item.onValueChange` + `item.onValueChangeFinished`。
5. **搜索命中隐藏互斥项的回退定位**：
   - `SettingsSearchIndex.Entry` 新增 `val fallbackTargetKey: String? = null`；`SettingsSearchIndex.build()` 索引条件改为 `it.visible || it.fallbackTargetKey != null`；
   - `MyFragment.handleRowClick` 跳转 `ConfigActivity` 时若 `searchTarget.fallbackTargetKey != null`，附带 `putExtra("fallbackTargetKey", ...)`；
   - `ComposeSettingFragment.consumeMissingTarget()` 在 `findItem(targetKey)` 未命中可见项时，优先尝试通过 `intent.getStringExtra("fallbackTargetKey")`（或全 spec 的 `fallbackTargetKey` 映射）定位并高亮父模式项，同时 `toastOnUi` 提示「请先切换对应模式以启用此设置」。
6. **无障碍修复**：`MySettingsScreen.ServiceSwitchRow` 从 `.clickable(role = Role.Switch)` 改为 `Modifier.toggleable(value = state.checked, role = Role.Switch, onValueChange = onCheckedChange)`，与 `SettingSpecScreen` 对齐。

---

### 3.2 入口闭环、死页下线与全独立页面包屑（Wave 2）

1. **封面设置入口闭环（P0）**：
   - 在 `AppearanceStudioScreen.kt` 的 `5_cover_slot_packages`（书架封面包）区块 `headerExtra` 中，于 `CoverSlotFollowModeBanner` 下方增加一条轻量导航入口行「封面加载与规则设置」（副标题 `R.string.cover_config_summary`，尾标右箭头），通过新回调 `onOpenCoverConfig: () -> Unit` 回调至 `AppearanceKitActivity` 启动 `ConfigActivity(ConfigTag.COVER_CONFIG)`。
   - 为确保 `AppearanceKitActivity.kt` 不超 1508 行基线，将 `openCoverConfig()` 写作单行 lambda 或精简同文件冗余空行，使改动后总行数 `<= 1508`。
   - `ConfigActivity.breadcrumbOf(ConfigTag.COVER_CONFIG)` 更新为 `listOf(R.string.config_category_appearance, R.string.appearance_studio_title)`（显示「外观与界面 › 外观中心」），与 `SettingsSearchIndex` 的 `ownerKey = "appearanceKit"` 完全一致（同步核对 `tools/check_settings_mapping.py` 第 5 项校验取 `parents[0]` = `config_category_appearance`，天然通过）。
   - 清理 `MyFragment.handleRowClick` 中不再存在的 `ConfigTag.COVER_CONFIG` 死分支。
2. **玻璃性能开关迁移与死页下线（P0）**：
   - 将 `PreferKey.exploreGlassHardwareBlur`（仅 Android 12+ 可见，`Build.VERSION.SDK_INT >= Build.VERSION_CODES.S`）与 `PreferKey.exploreGlassAnimatedSolid` 迁入 `AdvancedConfigFragment.buildPageSpec()` 的「渲染与性能」分区（`R.string.perf_rendering_section`），复用既有双语字符串 `R.string.explore_glass_hardware_blur*` 与 `R.string.explore_glass_animated_solid*`；在 `AdvancedConfigFragment.onSettingPreferenceChanged` 中监听这两个键并触发 `postEvent(EventBus.RECREATE, "")` 或刷新相关配置缓存（按原 `ExploreGlassConfigFragment` 偏好变更行为核对）。
   - 删除零引用的 `app/src/main/java/io/legado/app/ui/config/ExploreGlassConfigFragment.kt`。
   - **明确保留** `ExploreGlassPreview.kt`（因其内部函数被 `app/src/test/java/io/legado/app/ui/config/ExploreGlassPreviewPipelineTest.kt` 引用），避免破坏单测编译；将其后续清理记入测试/评审方可选余项。
3. **独立设置页补齐搜索自述与面包屑**：
   - `RelaySettingsActivity` 的 `companion object` 实现 `ActivitySearchSource`，自述「公网 Web 转发」及关键配置别名（`Cloudflare`、`Worker`、`公网`、`配对`、`分享链接`），注册进 `SettingsSearchIndex.activitySourceRegistry`（`ownerKey = "publicWebRelay"`）。
   - 为 5 个独立设置 Activity 顶栏 `AppComposeTopBar` 统一补上 `subtitle` 面包屑（严格同源引用 `R.string.config_category_*`）：
     - `AppearanceStudioScreen`：`外观与界面`（`R.string.config_category_appearance`）
     - `ReadingDecorCenterScreen`：`阅读体验`（`R.string.config_category_reading_experience`）
     - `RelaySettingsScreen`：`网络与同步`（`R.string.config_category_network_sync`）
     - `S3ContainerManageScreen`：`网络与同步 › 备份与恢复`
     - `LibraryContainerManageScreen`：`网络与同步 › 备份与恢复`
4. **更新过时顶层摘要**（中英同步）：
   - `R.string.web_dav_set_import_old`：中文更新为「WebDAV / S3 云存储、分包资产与本地备份恢复」，英文更新为 `"WebDAV / S3 cloud storage, split assets and local backup"`。
   - `R.string.ai_setting_summary`：中文更新为「供应商、模型、工具技能、隐私预算与联网搜索」，英文更新为 `"Providers, models, tools, privacy budget and web search"`。

---

### 3.3 全量父子联动规范与单页控件精修（Wave 3）

按二元法则逐页对齐（**互斥分支用 `visible` + `fallbackTargetKey`；开关从属用 `indentLevel = 1` + `enabled = parentEnabled`**）：

1. **`UiLayoutConfigFragment`**：
   - **归位寄居项**：将 `PreferKey.uiTactileHaptics` 从「页面结构与套件」移至第 3 分区（分区标题升级为「图标、状态栏与触觉」/ `"Icons, Status Bar & Haptics"`），让「页面结构与套件」纯粹管理页面结构。
   - **补父子联动**：`PreferKey.homepageLayoutMode` 设为 `enabled = homepageVisible, indentLevel = 1`（跟随 `KEY_HOMEPAGE_VISIBLE`）；`KEY_DISCOVERY_SUITE` 与 `PreferKey.discoveryPageLayout` 保持 `visible` 互斥并补 `fallbackTargetKey = KEY_DISCOVERY_MODE`；`PreferKey.rssSourceLayout` 保持 `visible = !useModernRss` 并补 `fallbackTargetKey = KEY_RSS_MODE`；顶栏/底栏/侧边栏 5 个预设子项补 `fallbackTargetKey = PreferKey.mainLayoutPreset`。
   - **去复读摘要**：`KEY_DISCOVERY_MODE`、`KEY_RSS_MODE` 去掉把选中值重复写入 `summary` 的做法（改为简洁说明或 `null`）。
2. **`CoverConfigFragment`**：
   - **补父子联动**：`KEY_COVER_HTML_CODE` 设为 `enabled = coverHtmlEnabled, indentLevel = 1`。
   - **清晰分区**：拆为「封面加载」（仅 Wi-Fi、高清、阴影、封面规则）与「默认与自定义封面」（使用默认封面、启用 HTML 封面 + 缩进 HTML 代码）。
3. **`ReadingConfigFragment`**：
   - **补首区标题**：顶部 `contentSelectMenuConfig` 归入标题「正文交互」（`R.string.reading_content_interaction_section`），且标 `navigates = true`。
   - **补父子联动 + 统一切换策略**：
     - `PreferKey.preDownloadNum` 用 `valueBadge = "${AppConfig.preDownloadNum} 章"`（或数字格式化）；
     - `PreferKey.preDownloadWifiOnly` 设为 `enabled = AppConfig.preDownloadNum > 0 || booleanSetting(PreferKey.prefetchNextChapter, true), indentLevel = 1`；
     - `PreferKey.onlyUpdateRead` 改为 **保持可见 + `enabled = autoRefreshEnabled, indentLevel = 1`**（取代旧的 `visible = autoRefresh`，永不从搜索消失）；
     - 评论缓存区 `PreferKey.reviewSnapshotTtlDays`、`PreferKey.autoPruneOldReviewCache`、`PreferKey.reviewPreheatWifiOnly` 改为 **保持可见 + `enabled = cacheEnabled, indentLevel = 1`**；
     - `PreferKey.reviewSnapshotTtlDays` 与 `PreferKey.reviewOpenMode` 去掉复读的 `summary`；
     - `KEY_CLEAR_ALL_REVIEW_CACHE` 标 `danger = true`。
4. **`NetworkConfigFragment` & `NetworkDnsConfigFragment`**：
   - `NetworkConfigFragment`：顶部 `networkDns` 归入「域名解析」分区（或移入「连接与请求」首行，推荐并入「连接与请求」首行以消除单行孤儿区）；`webServiceCopyAddress` / `webServiceOpenBrowser` 补 `indentLevel = 1, fallbackTargetKey = PreferKey.webService`；`webPort` / `threadCount` 补 `valueBadge`；`checkSource` / `uploadRule` 标 `navigates = true`。
   - `NetworkDnsConfigFragment`：
     - `dns_provider` 从 `SettingActionSpec + showComposeChoiceListDialog` 改为标准 `SettingChoiceSpec`（含预设选项 + 选中态，自定义 URL 时用 `labelOverride = str(R.string.dns_provider_custom)`）；
     - `config.enabled` 关闭时，`dns_provider`、`dns_custom`、所有 `dns_scope_*`、`dns_rule_*`、`dns_ipv6`、`dns_local`、`dns_fallback` 统一 `enabled = config.enabled`（其中首区 `dns_provider` / `dns_custom` 另加 `indentLevel = 1`）；`dns_test_host`、`dns_benchmark`、`customHosts`、`dns_help` 与 DoH 开关独立，保持 `enabled = true`。
5. **`MangaVideoConfigFragment` & `AdvancedConfigFragment`**：
   - `MangaVideoConfigFragment`：`PreferKey.mangaEInkThreshold` 设 `indentLevel = 1, allowNumericInput = true`；`mangaFooterConfig`、`mangaColorFilter`、`videoSetting` 标 `navigates = true`；`mangaPreDownloadNum` 补 `valueBadge`。
   - `AdvancedConfigFragment`：`cleanCache`、`clearWebViewData`、`shrinkDatabase` 标 `danger = true`；`bitmapCacheSize`、`imageRetainNum`、`sourceEditMaxLine` 补 `valueBadge`；首区新增迁入的 `exploreGlassHardwareBlur`（API 31+）与 `exploreGlassAnimatedSolid`。

---

### 3.4 重点页架构重整与朗读配置去重（Wave 4）

1. **`AiConfigFragment` 重排与控件升级**：
   - **按配置顺序重排为 5 个清晰分区**：
     1. **模型与供应商**（置顶！解决首开主开关置灰却找不到供应商入口的痛点）：`KEY_MANAGE_PROVIDERS`、`KEY_DEFAULT_MODEL_SETTINGS`、`KEY_IMAGE_PROVIDER_MANAGE`、`KEY_IMAGE_GALLERY`。
     2. **AI 助手与交互**：`PreferKey.aiAssistantEnabled`（主开关）+ 从属项（`indentLevel = 1, enabled = aiEnabled`）：`PreferKey.aiEnterToSend`、`PreferKey.aiThinkingToolbarEnabled`、`KEY_CONTEXT_COMPRESSION`、`KEY_AI_WORKSPACE`。
     3. **工具、技能与知识**（全部从属 `enabled = aiEnabled`）：`PreferKey.aiSkillPrompt`（技能管理，并在管理弹窗顶部提供「导入默认技能」按钮，移除顶层冗余行 `KEY_IMPORT_DEFAULT_SKILL` 或将其保留为技能弹窗内动作）、`KEY_MANAGE_NATIVE_TOOLS`、`PreferKey.aiAgentMaxToolRounds`（补 `valueBadge`）、`PreferKey.aiReadToolMode`（改为标准 **`SettingChoiceSpec`**，去掉手动 `" ✓"`）、`KEY_WORLD_BOOK_MANAGE`、`KEY_MANAGE_MCP_SERVERS`（合并原 `KEY_ADD_MCP_SERVER` 至管理弹窗的新增入口，与供应商/技能/世界书统一）。
     4. **隐私与用量**：`KEY_CONTENT_CONSENT`、`KEY_USAGE_BUDGET`。
     5. **联网搜索（Tavily）** + 折叠的高级调优区：
        - `PreferKey.aiTavilyApiKey` 置于开关前或同区首位；`PreferKey.aiTavilyEnabled` 在 `aiTavilyApiKey.isBlank()` 时 `enabled = false`（防止空 Key 误开）；
        - 折叠高级区中：`aiTavilyTopic`、`aiTavilySearchDepth` 改为标准 **`SettingChoiceSpec`**；`aiTavilyMaxResults`（1..10）改为 **`SettingSliderSpec`**；四项统一受 `enabled = tavilyEnabled` 联动。
2. **`BackupConfigFragment` 三区重排 + 消除隐形长按 + 严守 1488 行基线**：
   - **抽离 `BackupConfigSpecBuilder.kt`**（新建同包辅助类，承接 `buildPageSpec()` 的 3 分区构建），将 `BackupConfigFragment.kt` 从 1488 行显著压降至 ~1300 行以内，彻底解除 0 余量基线风险。
   - **重排为 3 个任务分区**：
     1. **备份与恢复操作**（高频操作置顶）：备份路径、`KEY_WEB_DAV_BACKUP`（点击在开启分包备份时弹出清晰选择「完整备份 / 仅备份资产包」，不再把分包备份藏在不可见长按中，同时保留 `onLongClick` 兼容习惯用户）、`KEY_WEB_DAV_RESTORE`（同理点击区分「云端恢复 / 本地恢复」或当无云端账号时直达本地，保留 `onLongClick` 兼容）、导入旧版本数据。
     2. **云存储与同步**（按类型聚合，不再穿插打断）：云存储类型 → [WebDAV 专属：`KEY_WEB_DAV_ACCOUNT_MANAGE`、`webDavDir`（`fallbackTargetKey = cloudStorageType`）] / [S3 专属：`KEY_S3_CONTAINER_MANAGE`、`autoSwitchS3Container`（`fallbackTargetKey = cloudStorageType`）] → 通用云端项：`webDavDeviceName`、`KEY_LIBRARY_CONTAINER_MANAGE`、`webDavDeleteOldBackup`、`webDavBackupCover`、`syncThemePackages`、`syncBookProgress` + `syncBookProgressPlus`（`indentLevel = 1, enabled = syncBookProgress`）。
     3. **备份与恢复策略**：`restoreIgnore`、`backupBookFiles`、`backupAssetsSeparately` + `backupLargeMediaAssets`（**`indentLevel = 1, enabled = backupAssetsSeparately`**）、`onlyLatestBackup`、`autoCheckNewBackup`、`autoBackupOnShelfChange`、`overwriteShelfOnRestore`。
3. **`AudioConfigFragment` 与 `ReadAloudConfigDialog` 去重**：
   - 新建同包轻量共享构建器 `ReadAloudCommonSettingItems.kt`（或置于 `ui/config/`），集中构建两边重复的 10 项朗读基础/播控 `SettingItemSpec`（含 `pauseReadAloudWhilePhoneCalls` 的 `indentLevel = 1, enabled = AppConfig.ignoreAudioFocus`、`ttsSpeechRate` 的 `indentLevel = 1, enabled = !AppConfig.ttsFlowSys` 且去除复读 `summary`）。
   - `AudioConfigFragment` 标 `KEY_READ_ALOUD_DETAIL` 的 `navigates = true`；`ReadAloudConfigDialog.kt` 删除重复构建代码，行数进一步下降（< 1478 基线）。

---

## 4. 风险、边界与验证策略

- **基线红线**：`BackupConfigFragment.kt`（<=1488）、`AppearanceKitActivity.kt`（<=1508）、`ReadAloudConfigDialog.kt`（<=1478）三文件均在 `tools/file_size_baseline.json` 中，实施后必须过 `python3 tools/check_file_size.py`。
- **映射与搜索红线**：每波改动必须过 `python3 tools/check_settings_mapping.py` 与 Debug 期 `MyFragment.verifySubSearchOwners()`；新增 `ActivitySearchSource`（`RelaySettingsActivity`）同步注册至 `SettingsSearchIndex.activitySourceRegistry`（并告知测试方同步 `SettingsSearchRoutingTest`）。
- **双语与视觉治理红线**：所有新增/修改文案同步更新 `values/strings.xml`（英文）与 `values-zh/strings.xml`（中文），过 `check_r58_resources.py`、`check_ui_component_governance.py`、`check_ui_layout_tokens.py --strict`、`check_ui_perf_hotspots.py --strict`、`check_visual_tokens.py --strict`。
- **角色分工（遵循 `docs/harness-test-contract.md`）**：
  - Antigravity 负责全部生产代码改动、`:app:compileAppDebugKotlin` 编译检查与全部 Python 静态门禁；
  - 独立测试/评审方（或用户本地）负责补充/同步纯 JVM 单测（`SettingsSearchRoutingTest`、新增 Choice 弹窗判定与隐藏项回退单测）、运行全量 `:app:testAppDebugUnitTest`、打 Debug APK 真机验收与 Git 提交。
