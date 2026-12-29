# 更新日志

## 3.15.2 版（2026-12-29）

设置体系结构与交互精修（UI-SETTINGS-REFINE，方案 B Wave 1–4）：设置引擎父子依赖与搜索回退协议、入口闭环与遗留页清理、7 个常规设置页层级规范、AI / 备份 / 朗读配置重构。**精修/重构 → patch + 1。**

### Wave 1 — 控件底座与搜索回退协议

- `SettingSpecs` / `SettingSpecScreen` 新增 `indentLevel`、`fallbackTargetKey`、`valueBadge`、`danger`、`allowNumericInput`、`shouldUseChoiceListDialog`
- `ComposeSettingFragment` / `SettingsSearchIndex` / `MySettingsScreen` 升级：搜索回退索引与无障碍 `toggleable`
- 搜索命中隐藏项时定位到 `fallbackTargetKey` 并高亮

### Wave 2 — 入口闭环、失联页清理与面包屑

- 封面设置入口闭环，`MyFragment` 死分支清理
- 发现页玻璃性能开关迁入 `AdvancedConfigFragment`，下线 `ExploreGlassConfigFragment`
- 5 个独立 Activity 补面包屑；接通 `RelaySettingsActivity` 搜索索引
- 恢复 R58 冻结词条 `ai_setting_summary`，新增 `ai_setting_entry_summary`

### Wave 3 — 父子联动与控件统一

- `UiLayoutConfigFragment` / `CoverConfigFragment` / `ReadingConfigFragment` / `NetworkConfigFragment` / `NetworkDnsConfigFragment` / `MangaVideoConfigFragment` / `AdvancedConfigFragment` 父子层级规范、枚举改 `SettingChoiceSpec`、数值滑块直输、危险色与角标精修

### Wave 4 — 重点页重整与朗读去重

- `AiConfigFragment` 重排（5 组任务序、折叠默认技能、新增 MCP 入口）
- 新建 `BackupConfigSpecBuilder`，`BackupConfigFragment` 1488→1306 行，备份/恢复单选弹窗
- 新建 `ReadAloudCommonSettingItems`，`AudioConfigFragment` 与 `ReadAloudConfigDialog`（1478→1413 行）去重

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 793 文件 0 违规 / 豁免 23；`check_ui_layout_tokens --baseline` 793 文件 0/0/0；`check_ui_perf_hotspots --strict` 1761 文件 0 违规；`check_compose_theme_coverage` 205/205；`check_file_size` 1761 文件 59 基线 0 违规；`check_work_ledger` 96 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.15.1 版（2026-12-28）

使用流畅度无损优化专项（FLUIDITY-OPT，方案 A Wave 1–4）：封面滑屏去扫盘与内存回收、毛玻璃无损异步/GPU 加速与壁纸零主线程读盘、全仓非冻结 UI 主线程查库清扫与门禁扩展、Baseline Profile 扩展。**纯优化 → patch + 1。**

### Wave 1 — 封面与列表滑屏管线无损加速

- 新增 `CoverThumbnailTrimGate`：`CoverThumbnailCache` 清理节流、单飞与 1024 内存存在性索引
- `CoverMemoryCache` 接入 `App.onTrimMemory` 分级回收
- `BookCoverImage` / `CoverImageView` / `BookListCardComponents` 去除主线程磁盘探测与组合减负

### Wave 2 — 毛玻璃无损异步 / GPU 加速 + 主背景与探索玻璃零主线程读盘

- 新增 `ContentGlassPipelinePolicy`；`GlassLiquidBackdropDrawable` 防未模糊原图直画守卫
- `ContentBackdropHost.prepareContentGlassBackdrop`：API 33+ GPU 模糊，API < 33 后台软模糊立即回填 + 位图释放竞态锁；接入 3 宿主与 3 弹窗（0 改动 `ReadBookActivity`）
- `MainThemeBackgroundLayer` / `ComposeThemeImageLayer` / `ExploreGlassBackdrop` 零主线程读盘 + `App.onCreate` 预热

### Wave 3 — 全仓非冻结 UI 主线程阻塞清扫 + 性能门禁扩展

- 新增 `ReadAloudPanelSnapshotLoader`；清扫 14 个非冻结 UI 文件的 `appDb.*` 主线程调用
- `tools/check_ui_perf_hotspots.py` 新增 `REMEMBER_SYNC_HEAVY_IO` 与 `UI_SYNC_COVER_THUMB_EXISTING` 规则

### Wave 4 — Baseline Profile 旅程扩展

- `BaselineProfileGenerator.mainNavigationAndReading` 覆盖主界面 Tab / 发现 / 搜索 / 书情 / 阅读翻页轨迹

### 测试

- 新增 `CoverThumbnailTrimGateTest` 与 `ContentGlassPipelinePolicyTest`

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 792 文件 0 违规 / 豁免 23；`check_ui_layout_tokens --baseline` 792 文件 0/0/0；`check_ui_perf_hotspots --strict` 1760 文件 0 违规；`check_compose_theme_coverage` 205/205；`check_file_size` 1760 文件 59 基线 0 违规；`check_work_ledger` 95 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.15.0 版（2026-12-26）

UI/UX 美学升级 Wave 1–4（UI-AESTHETIC）：光学玻璃与弹簧物理底座、实体书脊与「在读焦点 Hero」、无界书详头图与阅读悬浮胶囊、Bento 阅读仪表盘与 3 套书摘海报模板。**新特性 → minor + 1。**

### Wave 1 — 光学通透 + 丝滑灵动底座

- 3 项高语义美学偏好真源 + `UiAestheticPolicy` E-Ink / 系统减弱动画降级策略
- 光学级液态玻璃：`OpticalGlassModifiers` 定向高光边 / 暗黑明度微高光 / 边缘渐隐遮罩
- `AppSpringMotion` 全域弹簧物理 Token + 触感按压微形变
- `Haptics` 4 档语义触觉引擎 + `AppSkeletonComponents` 结构化呼吸骨架屏

### Wave 2 — 实体书质感 & 杂志编辑风书架

- `BookCoverCraft` 零解码实体书封面微工艺（书脊折痕 + 1px 内高光 + 2dp 进度微轨 + 单本主角取色钳位）
- 书架顶部「在读焦点 Hero」杂志卡（`BookshelfHeroPolicy` / `BookshelfHeroSpotlight`，配置开关 `uiBookshelfHeroSpotlight`）
- `ComposeFastScroller` 兼容跨列 Hero；封面主题色 LruCache(64)

### Wave 3 — 沉浸式内容驱动色彩与旗舰门面

- 书籍详情「无界氛围头图」+ 折叠吸顶玻璃顶栏（兼容动态排序与横屏双栏）
- 阅读器「真悬浮分离光学玻璃胶囊菜单」+ 实时透视收拢条与排版滑块
- 听书播放器「封面流光引擎 + 歌词焦距层次 + 章节刻度触觉」

### Wave 4 — Bento 阅读馆 & 出版物级书摘分享引擎

- Bento 非对称阅读仪表盘（`ReadRecordBentoDashboard` / `ReadRecordBentoPolicy`，零 DB 改动）
- 出版物级书摘海报内置模板库：3 套离线杂志 / 信笺 / 氛围模板 + 多内置模板注册表
- 视觉设计系统规范同步（`docs/visual-design-system.md`）

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 790 文件 0 违规 / 豁免 23；`check_ui_layout_tokens --baseline` 790 文件 0/0/0；`check_ui_perf_hotspots --strict` 1757 文件 0 违规；`check_compose_theme_coverage` 205/205；`check_file_size` 1757 文件 59 基线 0 违规；`check_work_ledger` 94 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.14.0 版（2026-12-24）

首页模块 11 项功能与体验优化（HOMEPAGE-SUITE）：隐藏书架书、模块快捷菜单、批量重试失败、继续阅读条、配置 JSON 导出导入、长按全网搜、孤儿源清理、缓存清空与鲜度、顶栏过滤与搜书、混合模式来源角标、按集批量显隐清空。**新特性 → minor + 1。**

### 新功能

- **隐藏书架书**：一键过滤「已在书架的书」
- **模块快捷菜单**：模块标题栏原地菜单（单模块刷新 / 编辑 / 隐藏）
- **批量重试**：「一键重试全部失败模块」顶部汇总条
- **继续阅读**：首页顶部迷你入口条（可开关）
- **配置分享**：首页配置 JSON 导出 / 导入（`HomepageConfigCodec`，SAF 读写）
- **长按菜单**：首页书籍长按「全网搜此书 / 搜同作者」
- **孤儿模块**：失效 / 已禁用源模块标红 + 一键清理（顺带删空死集）
- **缓存管理**：首页缓存一键清空 + 模块缓存时间可见
- **顶栏搜书**：快捷搜书入口 + 已加载书籍关键词过滤
- **来源角标**：混合列表模式模块来源角标
- **模块管理**：按集批量显隐 / 清空本集模块
- **测试**：新增 `HomepageConfigCodecTest`，并更新 `HomepageCacheAndTabPolicyTest` 与 `HomepageModulePriorityTest`

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 777 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 777 文件 0/0/0；`check_ui_perf_hotspots --strict` 1743 文件 0 违规；`check_compose_theme_coverage` 205/205；`check_file_size` 1743 文件 59 基线 0 违规；`check_work_ledger` 90 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.13.0 版（2026-12-23）

订阅模块 11 项功能与体验优化（RSS-SUB-SUITE）：Atom / JSON Feed 解析、未读筛选、断点续读、连续切篇、阅读器排版、收藏搜索导出、历史搜索删除、主 Tab 双模式、校验诊断、OPML 与规则同步、扁平 Diff。**新特性 → minor + 1。**

### 新功能

- **默认解析器**：`RssParserDefault.parseAuto` 补齐 Atom 与 JSON Feed 支持（`RssParserByRule` 默认解析分支接入）
- **文章流**：仅看未读 + 一键全部已读（`@Transaction` 两步，保护 `durPos`）+ 本地快速筛选
- **断点续读**：盘活 `durPos` 万分比位置实现长文续读（跳过 `singleUrl == true` 单页网页源）
- **连续切篇**：阅读页「上一篇 / 下一篇」，聚合流沿用所属源分类
- **阅读器排版**：字号 / 行距 / 边距调节（`RssReaderTypography`，尊重 `articleStyle >= 2` 自定义样式边界）
- **订阅收藏**：关键词搜索 + Markdown 导出（`RssFavoritesHelper`）
- **阅读历史**：弹窗搜索 + 单条删除
- **订阅主 Tab 双模式**：未读角标 + 一键刷新 + 跨源聚合流（`RssAggregateFeedPane`，JOIN `rssReadRecords` 取真实已读态）
- **订阅源校验**：失败分类校验 + 调试 3 段诊断条（`RssSourceDiagnosisEngine`）
- **OPML 与规则同步**：标准 OPML 导入导出（`OpmlCodec`，保护本地已有规则）+ 规则订阅一键同步摘要
- **订阅源导入**：扁平 Diff 对比 + 双按钮合并（`RssSourceDiffDialog`，复用 `SourceFieldChangeRow`）
- **测试**：新增 `OpmlCodecTest`、`RssSourceDiagnosisEngineTest`、`RssFavoritesHelperTest`、`RssReaderTypographyTest` 4 组定向单测

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 776 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 776 文件 0/0/0；`check_ui_perf_hotspots --strict` 1742 文件 0 违规；`check_compose_theme_coverage` 205/205；`check_file_size` 1742 文件 59 基线 0 违规；`check_work_ledger` 89 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.12.0 版（2026-12-23）

阅读与书源 7 项功能优化（READSRC-SUITE）：智能换源试读、书源诊断、书内搜索与书签、目录体检、替换规则沙盒、书源导入 Diff、跨源搜书筛选。**新特性 → minor + 1。**

### 新功能

- **智能换源**：`ChangeSourceScorer` 确定性排序 + 免切换正文试读；`ChangeBookSourceViewModel` / `ChangeBookSourceDialog` 处理取消竞态与章节标题定位
- **书源诊断**：四阶段调试诊断条（`SourceDiagnosisEngine`）+ 复用既有 `R.string.misc_*` 故障分组筛选（`BookSourceFailureFilterHelper`）
- **书内搜索与书签**：`ContentSearchFilter` 支持正则 / 大小写 / 按章折叠 / 加入替换；`AllBookmarkFilter` + `BookmarkMarkdownExporter` 全书签筛选与 Markdown 导出
- **目录体检**：`TocHealthAnalyzer` 缺章 / 重名 / 极短章体检 + `BookHelp.getChapterCacheByteSizes` 懒采集缓存字节 + 单章换源回调
- **替换规则**：`ReplaceRuleBenchmark` 实时试跑沙盒（3,000 字上限、500ms 截止熔断、`@js:` 兼容）+ 慢正则体检（`ReplaceEdit*` / `ReplaceRule*`）
- **书源导入 Diff**：`BookSourceDiffEngine` 9 模块差异对比 + `BookSourceDiffDialog` 选择性合并（经 `updateEditedSource` 刷新冲突态）
- **跨源搜书**：`SearchResultFilterEngine` 精准筛选；`SearchModel` 单源子 Job 追踪 / 慢源跳过与禁用
- **测试**：新增 `ReplaceRuleBenchmarkTest`、`BookSourceDiffEngineTest`、`ContentSearchFilterTest`、`TocHealthAnalyzerTest` 4 组定向单测
- **文档**：阅读与书源 7 项功能的设计方案与实施计划定稿（已拍板 + Ponytail 审查修订）

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_visual_tokens --strict` 772 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 772 文件 0/0/0；`check_ui_perf_hotspots --strict` 1736 文件 0 违规；`check_compose_theme_coverage` 203/203；`check_file_size` 1736 文件 59 基线 0 违规；`check_work_ledger` 87 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.11.7 版（2026-12-21）

全链路性能优化 PERF-OPT-A（Wave 1–4）：配置 / 玻璃状态单点监听，Compose 稳定性与 Lazy 优化，日期格式化与正则收口，Room v119→v120 五个索引。**性能优化 → patch + 1。**

### 优化

- **配置与玻璃状态**：新增 `GlassPrefState` 强引用单点监听白名单（含 `key == null`），改造 `GlassPanel`；新增 `AppConfigHotCache` 缓存 8 个标量热键与 6 个不可变 AI JSON 列表快照，`AppConfig` 热字段 `@Volatile` 并补 `key == null` 全量重载
- **Compose**：新增 `app/compose-stability.conf`（仅不可变外部 / 值类）接入 `app/build.gradle`；补齐 Lazy `key=` 与高频 `contentType=`；9 处 `remember { appDb.* }` 迁 `produceState` / `withContext(IO)`；新增 `tools/check_ui_perf_hotspots.py` 门禁并接入 `verify.yml` 与 `AGENTS.md`
- **日期与正则**：新增线程安全 `DateFormatPool`（键含 `timeZone.rawOffset` 与 `lenient`）收口 38 个文件；新增 `EpubFileRegexes`（容量 128 LRU 缓存），提升 `ContentHelp` / `EpubCss` 常量正则
- **数据库**：4 张表补 5 个二级索引（跳过 `ReadRecordDaily`）；新增 `DatabaseMigration120`（v119→v120）与 `120.json` schema 导出
- **评审返工**：3 个弹窗恢复 lifecycle-aware 收集；`SourcePickerDialog` 防双击；删除未用的 `DateFormatPool.parse`；`ObsoleteUrlFactory` 用池不再套 ThreadLocal
- **测试**：新增 5 组定向单测 20 例（作者侧已跑全量 445 类 2858 例 0 失败）

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 15 项静态门禁全绿（`check_ui_perf_hotspots --strict` 1724 文件 0 违规；`check_visual_tokens --strict` 763 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 763 文件 0/0/0；`check_compose_theme_coverage` 203/203；`check_file_size` 1724 文件 59 基线 0 违规；`check_work_ledger` 85 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.11.6 版（2026-12-21）

第二轮 UI 组件化（Wave 1–5）：新增 5 类共享原语并迁移业务层裸控件，4 项 M3 裸控件门禁基线清零。**重构与样式收口 → patch + 1。**

### 优化

- **新原语**：`AppChipComponents` / `AppTextField` / `AppSegmentedTabBar` / `LegadoMiuixSelectionControls` / `AppBottomActionBar`（拆出以守住 `LegadoMiuixComponents.kt` 1391 行基线）；扩展 `ListStatePlaceholder`（`compact`、`AppLoadingSize.Small/Medium`、`label`、`progress`）与 `AppSettingComponents`（`AppManagementIconAction` 的 `enabled` / `iconSize` 与 `content` 重载）
- **业务收口**：`*Chip` / `*Pill` / `*Badge` / `*Tab*` / `*Field` 等迁共享原语；`Checkbox` 20 处、`RadioButton` 3 处、`IconButton` 18 处、空态 `CircularProgressIndicator` 30+ 处；4 个标准底栏迁 `AppBottomActionBar`，2 个阅读器浮层底栏 token 对齐
- **门禁**：`check_ui_layout_tokens.py` 新增 `RAW_M3_CHECKBOX` / `RAW_M3_RADIO` / `RAW_M3_ICON_BUTTON` / `RAW_M3_TEXT_FIELD` 四项规则，初始基线 41 条 → 清零 `{}`，单测 12/12
- 保留 6 类特化组件与聊天 / 规则编辑器的多行 `BasicTextField` 为文档化例外

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 762 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 762 文件 0/0/0；`check_compose_theme_coverage` 203/203；`check_file_size` 1719 文件 59 基线 0 违规；`check_work_ledger` 84 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.11.5 版（2026-12-20）

UI 系统统一收口（Wave 1–4）：新增描边 Token 与动态骨架密度，按钮 / 卡片 / 空态 / 弹窗 / 搜索框 / 独立工具页顶栏统一走共享组件。**以重构与样式收口为主 → patch + 1。**

### 优化

- **描边 Token**：新增 `AppStrokeTokens`（`Hairline 0.5dp` / `Standard 1dp` / `Emphasis 1.5dp`，E-Ink 下强制 ≥ `Standard`）与 `AppLayoutTokens.current*()` 动态骨架密度读取入口；`docs/visual-design-system.md` 补充描边三档契约与共享组件选型表
- **组件收口**：135 处硬编码描边宽度收口到 `AppStrokeTokens`（0 违规）；24 个文件的 68 处 M3 `TextButton` → `LegadoMiuixActionButton`；5 处空态 → `ListStatePlaceholder`；1 处标准 `Surface` → `LegadoMiuixCard`；`AppSettingComponents` / `BookSourceActivity` / `Explore*` / `HomepageScreen` 接入动态骨架密度
- **弹窗**：30 处裸 Compose 弹窗（18 文件）迁到 `AppDialogFrame`，`tools/ui_layout_baseline.json` 清零为 `{}`
- **搜索框与顶栏**：`TocSearchField` 复用 `AppSearchField`；`QrCodeActivity` / `CodeEdit*` / `AudioPlay*` 迁 `ComposeView + AppComposeTopBar`；`styles.xml::ToolbarTitle` 20sp → 18sp，与 `TitleBar` 48dp 最小高度对齐
- **门禁**：`check_ui_layout_tokens.py` 新增硬编码描边与裸弹窗规则，`test_check_ui_layout_tokens.py` 11/11 通过

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 757 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 757 文件 0/0/0；`check_compose_theme_coverage` 203/203；`check_file_size` 1714 文件 59 基线 0 违规；`check_work_ledger` 83 项）
- 按用户说明测试已由其他 harness 完成，本轮不重复单测

## 3.11.4 版（2026-12-20）

RSS 源卡片圆角修正：点击波纹的裁剪形状与卡片圆角统一取面板 `panelRadius`（缺省 12dp）。**仅修复 → patch + 1。**

### 修复

- `ui/main/rss/RssMainScreen.kt` 的 `RssSourceCard`：新增 `cardRadius = palette.miuix.panelRadius ?: 12.dp` 与 `cardShape = RoundedCornerShape(cardRadius)`；`.clip(MaterialTheme.shapes.medium)` 改为 `.clip(cardShape)`，`LegadoMiuixCard.cornerRadius` 由固定 `12.dp` 改为 `cardRadius`，避免面板圆角被改成其他值时点击波纹裁剪与卡片圆角不一致

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 757 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 757 文件 0/0/0；`check_file_size` 1714 文件 59 基线 0 违规；`check_work_ledger` 82 项）
- `:app:testAppDebugUnitTest` → **440 个测试类、2837 例、0 失败、0 错误、0 跳过**

## 3.11.3 版（2026-12-20）

描边贴合续修：统一把描边画在裁剪内（填充全尺寸、描边按半线宽内缩 + 同心圆角），并把顶栏 / 底栏的作用域边框透明度透传到玻璃描边、去掉重复边框。**仅修复 → patch + 1。**

### 修复

- **描边不再被圆角裁剪**：`UiCorner.PanelInsetStrokeDrawable` 填充改为全尺寸、描边单独按半线宽内缩并 clamp 半径；`SurfaceDrawable` 新增内缩 `strokePath`；`GlassLiquidBackdropDrawable`（含 AGSL 液体路径与 `getOutline`）和 `FrostedGlassDrawable` 把圆角半径 clamp 到 `min(w, h) / 2`
- **作用域描边透明度**：`GlassPanel` / `GlassSurface` / `ExploreGlassBackdrop` 新增 `strokeAlphaFraction`（进入 `glassPanelBindKey` 与配置签名，变化会重绑）；`glassStrokeColor(context, fraction)` 按 TOP_BAR / BOTTOM_BAR 的 `borderAlphaFraction` 调整玻璃描边透明度
- **去重边框**：`AppManagementScaffold` 顶栏 / 选择底栏不再在玻璃外叠 `Modifier.border`（回退实底保留 border）；`ModernActionPopup` 壁纸玻璃层不再叠第二层 Surface 边框，非壁纸走 `Surface.border`
- **`AppSurfaceShell`**：`ShellBodyContainer` 统一走 `Surface`（含边框），去掉 `LegadoMiuixCard` 分支

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 757 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 757 文件 0 条；`check_file_size` 1714 文件 59 基线 0 违规；`check_work_ledger` 81 项）
- `:app:testAppDebugUnitTest` → **440 个测试类、2837 例、0 失败、0 错误、0 跳过**

## 3.11.2 版（2026-12-20）

圆角描边贴合修复：玻璃与设置面板的描边改为按半线宽内缩并同心圆角，卡片统一走标准 Surface 圆角描边。**仅修复 → patch + 1。**

### 修复

- **玻璃描边贴合**：`GlassLiquidBackdropDrawable` 的描边路径改为按 `strokeWidth / 2` 内缩并做同心圆角（圆角半径 clamp 到 `min(w, h) / 2`），描边不再被外层圆角裁剪切掉半个线宽
- **发现页玻璃**：`FrostedGlassDrawable` 描边同法内缩 + 同心圆角，`getOutline` 半径同步 clamp
- **设置面板**：`appSettingPanelBackground` 填充使用全尺寸圆角路径、描边使用单独内缩 0.5px 的同心圆角路径
- **`LegadoMiuixCard`**：改统一 `Surface` + `BorderStroke` 绘制填充 / 裁剪 / 描边，去掉 MiuixCard G2 超椭圆与 `RoundedCornerShape` 四角错位；`outline=false` 不描边的语义不变

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 757 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 757 文件 0 条；`check_file_size` 1714 文件 59 基线 0 违规；`check_work_ledger` 80 项）
- `:app:testAppDebugUnitTest` → **440 个测试类、2837 例、0 失败、0 错误、0 跳过**

## 3.11.1 版（2026-12-19）

移植 Legado_Max Wave 2 四项能力（WebDAV 备份过滤、书源「未加入书架」筛选、源编辑页字段快捷定位栏、漫画预加载与宽高比占位），并清理已完成的历史计划文档。**含新特性与修复 → minor + 1、patch 定 1。**

### 新特性

- **书源「未加入书架」筛选**：书源管理新增内置筛选分组「未加入书架」（`BookSourceDao` 查询、`BookSourceViewModel`、`BookSourceActivity` 菜单 + 4 语言文案）
- **源编辑页字段快捷定位栏**：书源 / 订阅源编辑页新增 Compose 原生 `AppFieldQuickJumpBar`，快速跳转到规则字段（`BookSourceEditScreen` / `RssSourceEditScreen`）
- **漫画预加载**：漫画图片下载与书籍缓存合流（`BookHelp` / `OkHttpModelLoader` / `OkHttpStreamFetcher`），新增队列式 `MangaImagePrefetcher`（`concurrency` 可配、`inFlight` 去重、`mangaPreDownloadNum = 0` 关闭预取）；已知宽高比占位 `MangaRatios`（2048 LRU 上限）

### 修复

- **WebDAV 备份恢复列表**：只保留 `.zip` 文件，排除 manifest 等非压缩包
- **漫画缓存**：`responseBody` 读取异常在 Glide 回调前捕获；缓存下载交接加锁、预取切换清理、VH 监听与预取开关边界修复；取消/同步异常不再锁泄漏；`BookHelp.writeImageFile` 锁外写临时文件
- **源编辑页**：点击开关类 Chip 时清除 `focusedFieldKey` 以更新高亮；快捷定位滚动 key 收窄并取消被覆盖的跳转任务

### 文档

- 清理 8 份已完成 / 已合并的历史实施计划文档；`docs/agent-work-ledger.md` 同步来源引用

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 757 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 757 文件 0 条；`check_file_size` 1714 文件 59 基线 0 违规；`check_work_ledger` 79 项）
- `:app:testAppDebugUnitTest` → **440 个测试类、2837 例、0 失败、0 错误、0 跳过**

## 3.10.17 版（2026-12-18）

视觉层级 / 玻璃材质 / 动效 Token 统一收口（VIS-ELEV / VIS-GLASS / VIS-MOTION）。**仅优化 → patch + 1。**

### 优化

- **层级与阴影**：`AppUiTokens.kt` 新增 `AppElevationTokens`（`Subtle=2.dp` / `Card=4.dp` / `Floating=8.dp` / `Overlay=14.dp`，`resolve(tier, suppressed)` 在玻璃让位 / 墨水屏归零）；13 文件 38 处硬编码 `shadowElevation` / `Modifier.shadow`（1–18dp 十余种取值）收口；`check_ui_layout_tokens.py --strict` 启用 `HARDCODED_SHADOW_DP`（754 文件 0 违规）
- **跨页玻璃与模糊材质**：7 处 `StableLiquidGlassView` 全部改走 `contentLiquidGlassSpec` + `applyLiquidGlassSpec`，补 API < 33 / 低内存回退；`GlassSurface` / `GlassSurfaceAvailability` / `ExploreGlassBackdrop` 等补 E-Ink `CLEAR` 红线；阅读菜单 / 阅读 AI 浮窗 / 侧边栏对齐 `CLEAR` 档半透明表面；`AppSurfaceShell` 透传材质覆写
- **动效**：`AppUiTokens.kt` 新增 `AppMotionTokens`（120 / 180 / 240 / 320 / 700ms + 4 组缓动，`tweenSpec` / `currentTween` 自动 E-Ink 0ms）；14 文件 84 处过渡 `tween` 收口；翻卡 560ms 补 `disabled = AppConfig.isEInkMode`
- **测试与门禁**：新增 `AppElevationAndMotionTokensTest`、`GlassSurfaceAvailabilityTest`、`GlassSurfaceModeTest`；`tools/test_check_ui_layout_tokens.py` 9 用例；恢复脚本可执行位

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 13 项静态门禁全绿（`check_visual_tokens --strict` 754 文件 0 违规 / 豁免 25；`check_ui_layout_tokens --baseline` 754 文件 0 条 / 0 基线 / 0 新增；`check_file_size` 1711 文件 59 基线 0 违规）
- `:app:testAppDebugUnitTest` → **435 个测试类、2819 例、0 失败、0 错误、0 跳过**

## 3.10.16 版（2026-12-17）

统一视觉规范并全仓收口视觉 Token；设置层级精简，下级页面合并、旧入口保留兼容重定向。**仅优化 → patch + 1。**

### 优化

- **统一视觉规范**：新增 `docs/visual-design-system.md`；`AppTypography` 9 档字号（`lineHeight ≥ 1.25×`）并入 `LegadoComposeTheme`；新增 `AppLayoutTokens.currentDetailHorizontal()` 支持密度缩放；新增 `tools/check_visual_tokens.py`（`HARDCODED_COLOR` / `HARDCODED_RADIUS` / `HARDCODED_FONT_SIZE`）接入 CI，`--strict` 扫描 754 文件 0 待核查项（25 条显式豁免），`visual_token_baseline.json` 清零 `{}`
- **全仓 Token 清零**：225 个文件硬编码颜色 / 圆角 / 字号收口到 `ResolvedThemeTokens` / `MaterialTheme.typography` / `UiCorner`；`ui/widget/compose/` 共享底座纳入门禁；`AiComposeTheme` 抽离 `resolveAiComposeColors(tokens)` + `rememberAiComposeStyle()` 并接入 E-Ink / 日夜
- **设置层级精简**：发现与订阅并入 `UiLayoutConfigFragment`（按模式联动显隐），书架 / 评论缓存并入 `ReadingConfigFragment`，存储 / 清理并入 `AdvancedConfigFragment`；删除 5 个旧 Fragment 与 `menu/theme_config.xml`，`ConfigActivity` 保留 5 个旧 `ConfigTag` 兼容重定向
- **搜索与门禁**：`SettingsSearchIndex` PageSource 16→11；`check_settings_mapping.py` 自动识别兼容重定向 Tag；新增 `AppTypographyAndLayoutTokensTest` / `AiComposeThemeTokensTest` 单测

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 9 项静态门禁全绿（`check_visual_tokens --strict` 0 违规，`check_ui_layout_tokens --baseline` 新增 0，`check_file_size` 1711 文件 / 59 基线 / 0 违规）
- `:app:testAppDebugUnitTest` → **434 个测试类、2814 例、0 失败、0 错误、0 跳过**

## 3.10.15 版（2026-12-17）

界面细节打磨：阅读装饰中心改版、发现与订阅设置入口归位、发现页 RSS 源两列改横排紧凑卡片。**仅优化 → patch + 1。**

### 优化

- **阅读装饰中心改版**：新增「视觉素材与模板」概览卡（`reading_decor_overview_title`），下分「正文与版式」（气泡包 / 高级标题包 / 页眉模板包 / 页脚模板包）与「加载与分享」（EPUB 加载模板 / 分享笔记模板）两组；条目加图标徽标、当前值 pill（未设置显示「默认」）与独立副标题；抽出 `DecorPanelCard` / `DecorSectionGroup` / `DecorIconBadge` 复用玻璃与纯色分支
- **发现与订阅入口归位**：「发现与订阅」设置入口从「我的」页迁到「外观与界面 › 界面布局与系统栏 › 结构」section（`KEY_DISCOVERY_SUBSCRIPTION`）；配置页分类标题改为外观 + 界面布局；搜索索引 PageSource 改挂 `UI_LAYOUT_CONFIG`；「我的」页移除旧入口
- **RSS 源卡片两列横排**：发现页 RSS 源在 2 列时改用横向紧凑卡片（36dp 图标 / 10dp 圆角 / 14sp 标题 / 不显示右箭头）；单列保持 44dp 图标 + 箭头；三列竖排标题改为最多 2 行

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_ui_layout_tokens` 759 文件 0 待核查；`check_file_size` 1716 文件 / 59 基线 / 0 违规；`check_settings_mapping` 零断链）
- `:app:testAppDebugUnitTest` → **432 个测试类、2808 例、0 失败、0 错误、0 跳过**

## 3.10.14 版（2026-12-16）

UI 大字号适配（W1–W3）：63 处固定高度 / 间距改为可随字体增高、布局巡检基线清零；书源导入分组改为可多选开关并修复筛选。**修复 + 优化 → patch + 1。**

### 优化

- **大字号适配**：朗读 / TTS / 目录 / 书情、搜索、配置列表、AI / 发现页等 63 处固定高度巡检项清零（30 处朗读目录相关 + 25 处其余 + 8 处 8dp 间距）：文本控件 `.height(N.dp)` 改 `.heightIn(min = N.dp)`，保留原最小高度；`ui_layout_baseline.json` 清零 `{}`
- **8dp 间距**：8 处 `Spacer(8.dp)` 改 `AppLayoutTokens.CardGap`；`check_ui_layout_tokens` 的 `SPACER_8DP` 提示改为区分 `TextMetaSpacing`（3dp 主副标题）与 `CardGap`（8dp 卡片 / 区块），补第 7 例自测
- **防撑爆**：朗读播放器 / 书籍详情 / 发现页 / 角色底栏 / 缓存页等多处内层 `fillMaxSize()` 改 `fillMaxWidth().heightIn(min = …)` / `height(IntrinsicSize.Min)`；`ReadAloudPlayerUi.PlayerControlDock` 外层固定 `height(126.dp)` 已登记为真机重点复查点

### 修复

- **书源导入分组**：导入对话框「当前分组」chips 改为逐个开关（`groupOverrides`），按开关保留 / 剔除分组（`isGroupEnabled`）；分组输入支持多分组切换（`mergeGroupInput`）与筛选词提取（`extractGroupFilterKey`），完整选中的分组不再触发过滤（修复点选一个分组后其余分组消失）；`collectCurrentGroups` 合并书源分组与自定义分组（保留 `keepGroup` 语义）
- 新增 `ImportBookSourceViewModelTest` 5 例（多分组切换、筛选词、多个自定义分组、当前分组合并、开关过滤）

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_file_size` 1716 文件 / 59 基线 / 0 违规；`check_ui_layout_tokens` 0 条待核查项，`test_check_ui_layout_tokens.py` 7/7）
- `:app:testAppDebugUnitTest` → **432 个测试类、2808 例、0 失败、0 错误、0 跳过**

## 3.10.13 版（2026-12-16）

修复注入 JS 绑定的原始类型被包成 NativeJavaObject，导致书源 `typeof result === 'string'` 判断失效、正文获取为空的问题。**仅修复 → patch + 1。**

### 修复

- **脚本绑定保持原始类型**：`ScriptBindings.set(key, value)` 改用 `Context.javaToJS(value, this)` 注入，Java String / Number / Boolean 在 JS 里 `typeof` 恢复为 `string` / `number` / `boolean`（不再被 `WrapFactory` 的 `javaPrimitiveWrap` 包成对象），`typeof result === 'string'` 等书源判断恢复生效（如春色书阁正文获取）
- 新增 `RhinoEnginePortingTest` 回归用例 `injected primitives keep javascript typeof`

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_file_size` 1716 文件 / 59 基线 / 0 违规）
- `:app:testAppDebugUnitTest` → **432 个测试类、2803 例、0 失败、0 错误、0 跳过**

## 3.10.12 版（2026-12-16）

移植 Legado_Max 基准审查的 8 处修复（F1–F8）：对象条目规则解析、图片 data URL 二次解密、书籍详情并行刷新、阅读页多窗口安全区、导出文件名清洗、漫画坏图、MPD 临时地址与主题孤儿背景图清理。**仅修复 → patch + 1。**

### 修复

- **对象条目解析**：`AnalyzeRule` 对 Rhino `NativeObject` / Gson `LinkedTreeMap` 对象条目按规则模式分派（字段键 / `@js:` / `@Json:`），多规则链（jsonpath → js / 正则）统一走规则循环，不再只认第一条规则
- **图片 data URL**：data URL 内联的成品图片不再套 `imageDecode`；解密报错或产物不是图片而原始字节是合法图片时回退原图；`<?xml` 只有包含 `<svg` 才当 SVG
- **书籍详情并行刷新**：tocUrl 已缓存时仍并行重拉 bookInfo（失败静默、不改书名）；导航时取消过期刷新并校验 book 身份再写回 / 存库
- **阅读页多窗口安全区**：`PageView` / `ReadView` / `ReadBookActivity` 统一处理顶部窗口 insets
- **导出文件名清洗**：导出文件名与 TXT 图片章节目录清洗非法字符（目录加 1-based 序号前缀）
- **漫画坏图**：`BookHelp` 只对图片书拒绝坏图字节
- **MPD 临时地址**：`VideoPlay` 仅把 http(s) 播放地址写入 `chapter.resourceUrl`
- **主题孤儿背景图**：`ThemeConfig` 删除主题后清理孤儿背景图

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_file_size` 1716 文件 / 59 基线 / 0 违规；按用户 2026-12-16 同意登记本次 +29 / +38 / +66 增长）
- `:app:testAppDebugUnitTest` → **432 个测试类、2802 例、0 失败、0 错误、0 跳过**
- 新增 `AnalyzeRuleObjectItemTest` 并扩充 `ImageUtilsTest`；MAX-FIX-ALL 的评审后续修正 `2bf1b147c`，测试环境修正 `1e7614486`

## 3.10.11 版（2026-12-15）

健壮性兜底修复第二批：云备份换机资产匹配、凭据链路加固、更新检查超时、空 cookie 与重定向边角。**仅修复 → patch + 1。**

### 修复

- **云备份资产匹配**：主包名没有设备后缀（`onlyLatestBackup` 的 `backup.zip`）时，换机后按「任意设备后缀」再匹配一次，字体/封面/主题等分层资源不再被静默跳过；同名 `backup.zip` 取最新、列表按时间倒序去重
- **旧明文 AI key 清理**：迁移到 provider 后移除 `aiApiKey` 偏好，Backup 也不再导出该键
- **Restore 回滚**：文件回滚后让进程单例重读磁盘（ThemeConfig / CoverHtmlTemplateConfig / ReadBookConfig）
- **S3 容器**：显式空列表 `[]` 表示用户已删光，不再回退 legacy 容器
- **S3 上传签名**：SHA-256 改流式 `HashingSink`，导出大书时不再把整个 body 读进内存
- **更新检查超时**：`runCatching` 移到 `withTimeoutOrNull` 外层（原先超时被吞、提示变成英文异常文案）；检查超时 8s→15s、GitHub 查新 15s→20s
- **Cookie 回归**：WebView 拿不到 cookie（null/空白）时不覆盖 OkHttp 持久 cookie，也不清掉已存登录态
- **探索分类缓存键**：RSS 源的探索种类 key 纳入源变量 / 登录信息 / 线路，与 `BookSource.getExploreKindsKey` 同口径
- **重定向章节链接**：`BookChapterList` / `BookInfo` 以实际 URL（redirectUrl）为基准更新 tocUrl 与章节链接

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_file_size` 1715 文件 / 58 基线 / 0 违规）
- `:app:testAppDebugUnitTest` → **426 个测试类、2778 例、0 失败、0 错误、0 跳过**
- 新增 `AppUpdateTimeoutTest`；工作台账新增 G2-RISK2 并记录两个提交（`ca2ce52e9` / `c688b6376`）

## 3.10.10 版（2026-12-15）

G3 性能优化 W2/W3：主题编译走签名缓存并随主题变更联动失效；主界面 Tab 保活上限 2、低内存回落 1。**仅优化 → patch + 1。**

### 优化

- **主题编译缓存（G3-W2）**：`ThemeTokenCompiler.compileFromContext` 复用 `ThemeUiSignatureCache` 签名缓存——新增纯 JVM `CompileCacheKey`（调色板签名 / 壁纸可用性 / 玻璃签名 / 日夜 / eInk / 密度）与 `AtomicLong` 代际防并发写脏；命中直接返回解析结果，未命中才读 `scopeOverrides`。`ThemeUiSignatureCache.invalidate()` 内联动 `ThemeTokenCompiler.invalidateCache()`，同时覆盖单键 SP 监听与 `PrefBatchTransaction` 批事务退出，不新增第二套 SP 监听器
- **Tab 保活策略（G3-W3）**：新增纯 JVM `MainTabRetentionPolicy`——`offscreenPageLimit` 由固定 1 改为按 Tab 数取 `tabCount - 1` 并夹在 1..2，`onTrimMemory` 低内存时回落到 1；迁出 Tab 位置解析辅助逻辑（`MainActivity` 1849→1847，净 -2 行）

### 测试与证据

- 新增 `ThemeTokenCompilerTest` 缓存用例与 `MainTabRetentionPolicyTest`
- `./gradlew :app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（`check_file_size` 1714 文件 / 58 基线 / 0 违规）
- `./gradlew :app:testAppDebugUnitTest` → **422 个测试类、2764 例、0 失败、0 错误、0 跳过**
- 工作台账 G3-W2 / G3-W3 已补入库提交号（`4886df3bd` / `e538e2d8e`）与复核证据，状态保持待评审

## 3.10.9 版（2026-12-14）

凭据链路与运行时健壮性兜底批次：备份/存储失败不再清空凭证、缓存写入不再竞态、组件更新失败可见。**含行为变更（TLS 严格默认）→ patch + 1。**

### 修复

- **WebDAV 配置刷新**：拆出取消 / 凭证错误 / 未知异常三条路径——网络类失败只记日志并保留既有凭证，不再整体清空
- **S3 容器凭据**：落本地前用 `AiSecretCipher` 加密、读取时解密；备份加解密失败不再回填明文，改为清空该字段并记日志
- **Restore**：解密失败保留原值，不再用空串覆盖
- **书源互斥锁**：`mutexMap` 改 `ConcurrentHashMap` + `computeIfAbsent`，并发首建不再可能覆盖；探索分类缓存仅在成功时写入
- **RSS 源排序缓存**：只接受有效 JS 结果，`null` / `undefined` / 空白不再覆盖旧值
- **小组件**：阅读目标与阅读排名改用 `goAsync` + 异常兜底，更新失败不再静默
- **AndroidZipFile**：按 EOCD 注释上限（65535 字节）限定倒扫范围，避免非 zip 文件的整文件扫描
- **调试悬浮球**：用 `WeakReference` 记录最近 resumed 的 Activity，开关开启时可正确定位目标页
- **弹幕适配器**：改 `WeakReference` 持有视图、地址改 https 并加 5s 连接/读取超时
- **取消语义**：播放器与验证码弹窗的协程取消不再被当作错误记录

### 行为变更

- `strictSourceTls` 默认值改为 `true`：新装用户默认严格校验书源站 TLS 证书。已手动关闭过的用户保持其设置不变。

### 发版证据

- `:app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（含 `check_file_size` 1712 文件 / 58 基线 / 0 违规）
- `:app:testAppDebugUnitTest` → **420 个测试类、2754 例、0 失败、0 错误、0 跳过**
- 工作台账新增 G2-RISK 并记录两个提交（`64815a1de` / `f5cdeffe8`）

## 3.10.8 版（2026-12-13）

巨型文件解耦（路线 G1）第五波：探索页与外观工作台拆分。**仅重构 → patch + 1。**

### 重构

- **探索页**：`ExploreFragment` 4107→3624 行，视图壳抽为 `ExploreViews`（保留 `MainTopBarView.setBackdropBlur` 兄弟子树玻璃采样），发现分类弹窗内容移入 `DiscoverKindsDialogFragment`，纯标签解析抽为 `ExploreDiscoverTagPolicy`（新增单测）
- **外观工作台**：`AppearanceKitActivity` 2938→1508 行，拆为 `AppearanceKitPolicy`（纯 JVM：封面文件名清洗 / 资源扩展名 / 字体标签 / 包元信息摘要，新增单测）、`AppearanceStudioPreviewCard`、`AppearanceStudioScreen`；主题仍由 Activity 的 `setContent { LegadoComposeTheme { ... } }` 包裹
- `tools/file_size_baseline.json` 进一步压实，`check_file_size` 门禁 1712 文件 / 58 基线 / 0 违规

### 发版证据（最小安全网）

- `./gradlew :app:compileAppDebugKotlin` → RC=0
- 8 项静态门禁全绿（含新增 `check_file_size`）
- `./gradlew :app:testAppDebugUnitTest` → **420 个测试类、2754 例、0 失败、0 错误、0 跳过**
- 工作台账 G1-W5C / G1-W5D 已记录发版复核证据

## 3.10.7 版（2026-12-13）

XML→程序化视图迁移的自审缺陷修复：漫画重试按钮崩溃与圆角双倍、听书歌词留白、原生控件统一 AppCompat、硬编码文案入资源。**仅修复 → patch + 1。**

### 修复

- **漫画页**：程序化重试按钮由 `MaterialButton` 改为 `AppCompatButton` + `GradientDrawable` 背景，不再依赖 Material 主题；`setRadius(2.dpToPx())` 的双倍 dp 改为 `setRadius(2)`（`AccentBgTextView` 内部已按 dp 换算）
- **听书页**：歌词视图补 16dp 左右留白并对齐父容器；`ivCache` 由可空收紧为非空
- **控件统一**：阅读页搜索弹窗、代码编辑（`SwitchCompat` / `AppCompatButton`）、底部评论弹窗（`AppCompatImageButton`）、选词搜索（`AppCompatEditText`）统一换 AppCompat 实现
- **文案入资源**：阅读搜索菜单「上个结果 / 下个结果 / 结果 / 退出」与漫画「重新加载」抽入 `strings.xml`（中英同步，新增 4 条）
- 清理 10 处未使用 import

### 发版证据（最小安全网）

- `./gradlew :app:compileAppDebugKotlin` → RC=0
- 6 项静态门禁全绿（settings-mapping / r58 / glass / compose-theme 196/196 / night-key 62 / ui-component 棘轮）
- `./gradlew :app:testAppDebugUnitTest` → **411 个测试类、2715 例、0 失败、0 错误、0 跳过**
- 工作台账 UI-B1K 已记录用户授权自审（命中 R-1/R-7）与本次发版复核证据

## 3.10.6 版（2026-12-11）

RSS 经典宫格对齐历史交互并修复源图标加载。**仅修复 → patch + 1。**

### 修复

- **源操作菜单**：文案对齐历史 `RssAdapter`（「置顶」/「禁用」/「删除」），不再误用「选中置顶」等不匹配条目
- **卡片交互**：整张卡片短按进列表、长按弹操作菜单（`combinedClickable`），箭头不再单独可点
- **源图标**：补 `OkHttpModelLoader.sourceOriginOption`（按源取 UA / header）、`centerCrop` 与 `image_rss` 占位/错误回退，并用 tag 防重复加载

## 3.10.5 版（2026-12-11）

XML→Compose 路线 A 第 3 波全部落地：弹窗 / 共享管理壳、9 个轻中型业务页、书源全套、搜索与发现展示、书籍详情迁移到 Compose，净删 35 个布局与 16 个菜单。**仅重构 → patch + 1。**

### 重构

- **3A 弹窗与共享管理壳**：11 个管理页去共享壳（删 `activity_theme_manage` / `activity_s3_container_manage`）；`BookGroupSelectDialog` / `BookCollectionSelectDialog` 迁 Compose；`HomepageModuleManageSheet` 迁 Compose（State / Content + 测试），删 8 个 homepage manage 布局；删除零调用 `IntegerInputDialog` 与 `dialog_edit_text`
- **3B 轻中型业务页**：`ImportBookScreen`（导入 / 远程导入 / 基础导入三页收口，补无选态底部导航栏 inset 与选择单测）、`ReadRecordScreen`（记录页与 Fragment 统一，抽共享仪表盘与格式化，保留程序化 MainTopBarView 与热力图 AndroidView）、`AiImageProviderEdit` / `FileManage` / `DictRule` / `ReplaceRule` / `RuleSub` / `TxtTocRule` / `AllBookmark` 去 XML 壳
- **3C-1 书源全套**：`BookSourceActivity` 去壳；`BookSourceDebugScreen`；`BookSourceEditState` + `BookSourceEditScreen`（复用 `ComposeKeyboardToolBar`，6 Tab 67 字段唯一键 + 状态单测）
- **3C-2 搜索与发现**：`SearchScreen` + `SearchActivity` 纯 Compose 化；`ExploreShowActivity` 去 XML 壳
- **3C-3 书籍详情**：`BookInfoUiState`（元数据 / 书型 / 动作矩阵 / 横竖屏策略）+ `BookInfoScreen`（按 `BookInfoComponentConfig` 动态渲染、竖屏单栏 / 横屏双栏）+ `BookInfoActivity` 纯 Compose 化，承接原菜单全部动作与云备份 / 换源 / 目录分支
- 治理基线再收敛，`legacy-xml-activity` 命中降到 2；Wave 3 累计布局 133→98、菜单 54→37

### 测试与文档

- 新增 `ImportBookSelectionTest`、`BookInfoUiStateTest`、`BookSourceEditStateTest`、`HomepageModuleManageStateTest`
- 工作台账补 5 个工作项的提交号（XML-W3A / W3B / W3C1 / W3C2 / W3C3）

### 待真机复核

- 书籍详情横屏双栏、书源编辑 6 Tab 表单、导入页多选态、阅读记录热力图、RSS 顶栏玻璃

## 3.10.4 版（2026-12-09）

修复 Rhino 类快门未放行 `InfoMap`，导致探索页 `infoMap` 读写全部失效。**仅修复 → patch + 1。**

### 修复

- **`InfoMap` 被类快门拦截**：`InfoMap` 是 Legado_Max 移植（`9a0864200`）新引入的类，但 `RhinoClassShutter` 的宿主类白名单没有同步，书源 JS 里的 `infoMap.save()` 与 `infoMap['键']` 一律被快门下、静默拿不到值——探索页下拉筛选、以及分类缓存命中后靠 `infoMap` 副作用自愈的路径全部失效。已把 `io.legado.app.utils.InfoMap` 补进白名单（按字母序）

### 测试

- `ExploreSourceCacheTest` 新增用例：`evalJS` 既能读到绑定进来的 `infoMap`，也能把它标记为需落盘（`needSave`）

## 3.10.3 版（2026-12-09）

探索页下拉筛选修复：选择变化纳入分类缓存键、初始值不在选项时对齐显示、脚本未改分类版本时也刷新。**仅修复 → patch + 1。**

### 修复

- **下拉选择不生效**：`getExploreKindsKey` 纳入 `infoMap` 哈希，下拉筛选变化后探索分类缓存随之失效；选择后先 `infoMap.saveNow()` 再执行脚本
- **初始项对齐**：下拉当前值不在选项列表时，自动对齐到实际显示项并回写 `infoMap`，避免下拉显示与内部状态长期不一致
- **重复触发**：用 `lastSelectedPosition` 替代 `isInitializing`，同一位置不再误触发脚本
- **强制刷新**：脚本未改变分类版本时也按 `forceRefresh` 刷新，避免「选了却不刷新」
- **回调复用**：`jsCallback` 提前定义复用，避免 `SourceLoginJsExtensions` 重建导致 `reUiCount` 丢失
- `reLoginView` 与 `refreshExplore` 一致地失效探索分类缓存；`normalizeExploreActionScript` 提为 `ExploreAdapter` 顶层函数供两处共用

### 测试

- `ExploreSourceCacheTest` 补 3 例：`reLoginView` 分类失效、脚本包裹剥离、`infoMap` 变化影响缓存键；测试注入 appCtx

## 3.10.2 版（2026-12-09）

探索页修复批次：脚本刷新回调切回主线程、按源定位刷新行、脚本动作后强制重载书目，并补齐 `refreshExplore` 的分类缓存失效。**仅修复 → patch + 1。**

### 修复

- **线程违规**：`reUiView` 在 IO 线程执行，adapter 与发现弹窗回调统一切回主线程再刷新；弹窗前校验 `isAdded` / dialog 存活，避免 `CalledFromWrongThreadException` 与视图销毁崩溃
- **刷新行错位**：分类刷新成功后按 `bookSourceUrl` 重新定位行再 `notifyItemChanged`，行复用后不再刷错位置
- **书目缓存**：脚本动作与分类下拉切换后走 `forceReloadBooks`（跳过缓存重拉书目）；下拉切换取消在途任务并记录脚本异常，避免快速切换时旧结果覆盖
- **刷新失效**：书源脚本调用 `java.refreshExplore()` 时补 `invalidateExploreKinds`，探索页不再继续用旧分类

### 清理

- 删除发现弹窗中不再使用的旧控件构造代码（约 140 行死代码）

### 测试

- `ExploreSourceCacheTest` 新增 `refreshExplore` 分类版本失效与回调触发用例

## 3.10.1 版（2026-12-09）

XML 页面大规模迁移 Compose、lint 清零与安装包瘦身：缓存 / 书架管理 / 搜索内容 / RSS / 阅读设置等页面改 Compose 并删除 21 个布局与 10 个菜单；内置阅读背景图转 WebP 并兼容旧 jpg 配置；同时修复探索分类缓存不失效。**新特性 + 修复 → minor + 0.1，patch 定为 1，主版本不变。**

### 新特性

- **内置背景图 WebP 化**：内置阅读背景大图转为高质量 WebP，安装包更小；旧版以 jpg 路径保存的配置自动回退到 webp，升级后背景不丢
- **语言与资源裁剪**：只用 `localeFilters`（替换已废弃的 `resourceConfigurations`）保留支持语言，排除无用转码表与调试元数据

### 重构

- **页面迁移 Compose**：缓存管理、书架管理、搜索内容、RSS 列表 / 排序 / 收藏、阅读设置（高亮规则、段落规则、阅读菜单、资源管理、听书 BGM）等页面迁移 Compose；删除 `CacheAdapter` / `BookAdapter` / `SearchContentAdapter` 与 21 个 layout、10 个 menu
- 新增 `ReadAloudBgmManageScreen`、`RssSortScreen`；`ui_component_baseline` 收敛 19 条

### 修复

- **探索分类缓存**：书源登录信息 / 变量变更后调用 `invalidateExploreKinds`，不再继续显示旧分类
- **lint 清零**：修复 482 条 error（strings `%s` → `%d` 的 `StringFormatMatches` 中英同步、多处 `@RequiresApi` / API 版本守卫），`app/build.gradle` 移除 lint baseline 配置

### 测试

- 新增 `BookCollectionDropTargetTest`；更新 `ExploreSourceCacheTest`、`EpubLoadingOverlayTest`

### 文档

- 删除 3 份已落地计划文档；新增 XML→Compose 收敛计划与 APK 瘦身计划 / 设计

## 3.9.1 版（2026-12-07）

引擎与体验升级：JS 引擎切换 HtmlUnit Rhino 离线版、移植 Legado_Max 的预取与稳定性修复，同时加固外部 Intent 入口与中继唤醒锁。**新特性 + 修复 → minor + 0.1，patch 定为 1，主版本不变。**

### 新特性

- **JS 引擎升级**：Rhino 切换为 `org.htmlunit:htmlunit-core-js` `5.3.0-legado.4-android21.1`（本地离线仓库 `third_party/maven`）；modules/rhino 全部迁到新包名，删除 `VMBridgeReflect` 与 javax.script 适配层，`bindings.prototype` 改 `chainTo`、`optimizationLevel` 改解释模式；`RhinoClassShutter` 新增宿主类 ThreadLocal 放行，判定顺序仍为「protected 黑名单 → host 白名单 → LEGADO 包」；`consumer-rules.pro` / `proguard-rules.pro` 同步 R8 规则
- **jsLib 后台预热**：书源 JS 库新增 `JsLibraryBundle` 与共享作用域预热，减少首次执行等待
- **整书换源缓存迁移**：新增 `SourceChangeCacheMigrator`（257 行）与 `ChapterTitleMatcher`，换源时按章节标题匹配迁移已有缓存，避免重新抓取
- **Legado_Max 移植**：6 项稳定性与性能修复（实体 getter 收敛、ExoPlayer 与音频播放进度策略、书源扩展与订阅源导入等）

### 安全

- 新增 `ExternalIntentSecurityGuard`：拒绝指向应用私有目录的 `file://` 链接，外部文本 / URL 限制 1MB；文件关联、在线导入、书籍详情、分享接收、选词搜索、配置与图片裁剪入口统一接入
- `MainActivity` 改为 `exported=false`，启动路径统一走 Welcome
- 中继唤醒锁按连接状态续期（连接中 / 已连接持有，20 分钟续期、30 分钟超时兜底，其余状态立即释放）

### 优化

- 探索套件配置改 IO 异步加载 + 指纹缓存：重复刷新直接跳过，离开页面取消在途任务，主线程不再读盘
- 主界面移除 bottomScope 快速缓存，统一走 `ThemeTokenCompiler`；EPUB 加载浮层多行文本按行数二分截断
- 首页、书架、RSS、我的与高级标题配置同步做流畅度调整

### 构建与测试

- 移除过期 lint baseline（1712 条 issue 未覆盖实际报错），`app/build.gradle` 同步
- 修复评审气泡与 WebView 桥接单测，删除两个失效的 EPUB 探针测试

## 3.8.2 版（2026-12-06）

性能与可靠性批次：启动任务错峰与每日维护节流、内存压力分级回收、云端阅读进度区分「未找到 / 拉取失败」避免旧进度覆盖本地，探索页玻璃背景加签名复用。**仅修复与优化 → patch + 1。**

### 优化

- **启动错峰**：Cronet 预下载、中文字典预加载、云端进度下载统一延后 2 秒，避开首屏 Room 查询与封面解码高峰
- **每日维护**：新增 `StartupMaintenanceGate`，启动后错峰 4 秒并 24 小时节流一次，集中清理过期缓存、过期搜索记录、无效规则 / 缓存、备份缓存、回收站与阅读背景缓存（手动清缓存不受节流影响）
- **内存回收**：新增 `AppMemoryTrimPolicy`，`onTrimMemory` 按 MODERATE / AGGRESSIVE 分级 trim Glide，严重时 `clearMemory`
- **探索页**：`shouldRebindGlassBackground` 让标题与子控件只在玻璃签名变化时重绑；内存压力时清理 `needSave=false` 的浏览数据

### 修复

- **云端进度同步**：WebDAV 404 改为抛 `ObjectNotFoundException`，进度拉取改为 `ProgressFetchResult`（Found / NotFound / Error）；新增 `CloudProgressSyncPolicy.decide`——远端更靠前才应用，否则只标记已同步，拉取失败留待重试，不再把「没有远端进度」当错误、也不会用旧进度覆盖本地
- 进度上传 / 下载写回 `books.syncTime`；`uploadBookProgress` 改传 `Book` 实体自行取进度（ReadBook / ReadManga 调用点同步）

### 测试

- 新增 `AppMemoryTrimPolicyTest`、`StartupMaintenanceGateTest`、`CloudProgressSyncPolicyTest`、`ExploreGlassBindCacheTest`

### 文档

- 删除 8 份已落地计划文档（书源 UX、fork 移植、玻璃全 App 接入、评论缓存重写、superpowers 两份、v4 架构等），新增「性能与备份可靠性」实施计划并更新 playbook / README 链接

## 3.8.1 版（2026-12-06）

阅读与书源两条主线：阅读页新增跳转历史返回，书源导入支持分组选择与重复检测；同时修复浏览器文件选择、同名不同源进度串用，并把中文断行与探索列表做了性能收口。**新特性 + 修复 → minor + 0.1，patch 定为 1，主版本不变。**

### 新特性

- **阅读跳转返回**：新增 `ReadJumpHistoryStack`（上限 20 条、相邻同位置去重）；目录 / 搜索跳转前记录锚点，阅读菜单与阅读页底部提示条可一键「返回跳转前位置」，退出阅读自动清空
- **书源导入分组**：导入弹窗改为 Compose 实现，新增分组选择弹窗（已有 / 导入分组、过滤输入、恢复已选状态），分组 chip 支持批量全选
- **重复书源检测**：新增 `BookSourceDuplicateFilter`，按 host 与同名聚类重复书源，书源管理页可选择清理冗余副本

### 修复

- **内置浏览器文件选择**：WebView 内 `<input type=file>` 接 `ActivityResultContracts` 打开系统文件选择器，回调只消费一次
- **进度串用**：书身份判定抽为 `isSameBookIdentity` / `shouldCopyExistingProgress`，阅读进度只在 `bookUrl` 一致时复用
- **导入中断**：书源导入忽略上一轮过期的异步结果

### 优化

- **中文断行**：`ZhLayout` 断行逻辑抽为纯函数 `computeZhLineBreaks`（无 Android 依赖、可单测），新增 `ZhLineBreaksTest`
- **探索列表**：新增 `ExploreBindBatchPolicy` 每批 24 条绑定；书源与分类列表加 `LruCache(32)` 与并发去重，行复用时校验位置与源，异步返回不再错行注入

### 测试

- 新增 `ReadJumpHistoryStackTest`、`ImportSourceGroupPickerRestorationTest`、`BookSourceDuplicateFilterTest`、`ExploreSourceCacheTest`、`ZhLineBreaksTest`、`PendingFileChooserCallbackTest`、`BookIdentityTest`

### 文档

- `docs/book-source-ux-plan.md`、`docs/fork-porting-plan.md` 与 `docs/superpowers/plans/` 实施计划入库

## 3.7.3 版（2026-12-05）

安全、书架缓存与书源导入修复。**仅修复与优化 → patch + 1。**

### 安全与修复

- **日志脱敏**：AppLog 与调试日志导出对密码、令牌等敏感信息脱敏
- **TLS 信任链**：移除全局 Cronet TLS 绕过，WebView 与 WebSocket 使用平台证书校验
- **书架缓存**：移除在线书籍时同步清理离线章节缓存
- **书源导入**：过滤空或无效书源；重复导入时重置状态并丢弃过期任务结果

## 3.7.2 版（2026-12-05）

段评快照缓存收口：样式注入统一到 `ReviewSnapshotStore`、缓存计量与统计去掉 DB 往返；并修复 AI 任务唤醒锁不释放的问题。**仅重构、优化与修复 → patch + 1。**

### 重构

- 删除 `ReviewLiteTemplate` 与其单测，样式注入统一由 `ReviewSnapshotStore.injectStyle` 承担；`ReviewDataCapture` 自带 `DATA_TEMPLATE_MARKER` 常量
- `cleanSharedCss` 提为共用函数（抓拍与刷新策略共用），`url()` 清洗保留内联 `data:` 图片，不再把内联封面一并抹掉
- 数据接口抓拍不再走 `prepareSnapshotHtml`（数据接口产物已是干净结构）

### 优化

- 快照内存缓存计量改用 `html.length * 2`，避免每次 put/remove 复制整份 ByteArray
- 样式总字节统计与全量清理改为直接遍历缓存目录，移除 `ReviewCacheDao.cachedBookUrls` 与逐书 `getBook`
- `needsStyleRefresh` 主线程不查盘：未命中内存缓存时返回 true，交由 IO 协程回落校验并预热
- 预取判断改用 `prefetchMeta`（含 `downloadEngine`）与按章 `chapterStats`；前瞻预算在开跑前一次性统计，web 引擎的旧快照会重抓
- `trimSnapshotCacheToEntryLimit` 与 `pruneIfNeeded` 改为一次快照 + `compute` 原子节流，避免并发重复清理

### 修复

- **AI 任务唤醒锁**：`AiTaskKeepAliveService` 改为带 30 分钟超时的 `acquire()` 续期，单个任务异常挂起不再导致整夜不休眠
- **WebView 回退快照**：增加 `isFinishing / isDestroyed` 守卫，`onDestroy` 取消 fallback 超时

### 测试

- `ReviewSnapshotRefreshPolicyTest` 补 CSS 清洗用例；`ReviewWindowPrefetcherPolicyTest` 补前瞻预算判定用例；移除 `ReviewLiteTemplateTest`

## 3.7.1 版（2026-12-05）

评论快照缓存重写：阅读时按章节事件预热评论，支持联网优先与快照优先，并集中管理快照有效期、容量和共享样式。**新特性 + 修复 → minor + 0.1，patch 定为 1，主版本不变。**

### 新特性

- **评论快照预热**：正文缓存完成及章节切换时驱动前瞻预热，窗口最多 10 章并加入批次抖动、单章预算和弹窗期间暂停派发，降低网络突发与无用抓取
- **快照打开模式**：收敛为联网优先（2 秒超时后回退快照并后台续载）和快照优先（立即展示且不后台刷新）；续载按评论数与回复完整性门控，避免较少内容覆盖完整快照
- **缓存保留与共享样式**：新增 1–30 天快照有效期设置；按单书 64MB / 600 条、全局 128MB 与内存 LRU 预算淘汰；共享 CSS 按评论页 host 独立原子保存并注入快照
- **设置与导出**：评论设置页提供有效期选项，阅读页菜单仅保留评论缓存总开关；关闭缓存导出时同时排除快照与共享样式

### 修复与测试

- 旧 `offline` 打开模式配置迁移为快照优先，旧网页引擎快照按新引擎判据刷新
- 后台续载快照清洗时正确保留安全后的内联样式、样式标记及可选回复内容
- 更新打开策略与快照覆盖保护测试

## 3.6.2 版（2026-12-04）

书源登录框重做为自绘 flex 布局：按登录 UI 的 `flexGrow` / `flexBasisPercent` / wrap 语义折行，配合贴边顶栏与密码可见切换；并删除已落地的计划文档。**仅修复与优化 → patch + 1。**

### 修复与优化

- **登录框布局**：新增纯函数 `layoutFlexLines` 与自绘 `LoginFlexLayout`，替换 `FlowRow` 与手工分组；支持同行混排 auto 宽度与百分比控件、`0.5+0.5` / `0.33×3` / `0.25×4` 同行不误折行、剩余空间仅按 `flexGrow` 分配，`wrapBefore` 与整行输入正常换行，`flexShrink=0` 时按基础宽度等比扣减避免右边缘裁切
- **顶栏与尺寸**：弹窗由 Form 改 Wide；顶栏改紧凑图标按钮（确认 / 更多），标题留足空间并下调字号，新增 1dp 分割线；内容区按屏幕高度 72% 限高（下限 320dp）
- **密码可见**：登录字段支持切换明文 / 掩码（新增 `ic_visibility` 图标）
- **测试**：新增 `SourceLoginFlexLayoutTest`，覆盖两半宽、混排 auto+grow、`wrapBefore` 与零 shrink 四种折行

### 文档

- 删除 4 份已落地计划文档（资源备份分层、备份拆分与健壮性、评论缓存红点 / 常规底栏材质、UX 优化 v2）并清理 `Restore` 中失效的注释引用

## 3.6.1 版（2026-12-04）

安全与稳定性批次：WebView JS 桥全量 token 门控、凭据迁入独立加密存储并从系统备份排除、Web 服务图片接口与 HTTPS 信任链收紧；同时删除 5 个遗留管理 Activity（约 4600 行），修复音频包导入、代理地址与若干资源泄漏。**仅修复与重构 → patch + 1。**

### 安全

- **WebView JS 桥**：新增 `SourceBridge` / `CacheBridge` 两个 token 门控桥，替换此前直接暴露给网页的 `BaseSource` 与全局 `WebCacheManager`；进程内 8 处注入点统一改用新桥，token 校验抽为可测纯函数
- **凭据存储**：敏感键（WebDAV 密码、S3 密钥 / 会话令牌、AI Tavily Key、Web 服务口令）从默认 SharedPreferences 迁入独立 `legado_secure_prefs.xml`，并从 `backup_rules` / `data_extraction_rules` 排除，避免系统备份把本机 KeyStore 密文带到新机后永久 401；旧键启动时懒迁移
- **备份 / 恢复**：手工与云端备份按备份密码二次加密写入 `config.xml`，恢复时经 SecurePrefs 用本机 KeyStore 重新加密；WebDAV 鉴权失败清理改走 SecurePrefs
- **登录信息**：书源登录信息加密由 androidId 派生 AES 升级为 KeyStore AES-GCM，旧密文读取时自动迁移
- **Web 服务图片接口**：`getImg` 拒绝绝对路径、`file:` / `content:` 协议与 `..` 穿越
- **HTTPS**：`ObsoleteUrlFactory` 不再注入接受任意证书的 TrustManager，改用平台默认信任链

### 重构

- 删除 5 个遗留 XML 管理 Activity（ThemeManage / TopBarManage / NavigationBarManage / CoverCollectionManage / SmartGroupRule，约 4661 行），功能由外观工作台 `AppearanceKitActivity`、`ThemePackageEditDialog`、`RuleEditDialog` 等承接
- CodeEditViewModel 代码格式化改用 BackstageWebView 的 result 入参，不再经内存缓存传 JS

### 修复

- **音频包导入**：改为先解压到 `.staging_*` 校验、再移入正式目录，最后事务内替换记录并删旧文件，中途失败不会丢库；顺带清理上次中断残留
- **代理地址**：解析抽为纯函数，支持 http / socks4 / socks5、IPv6 方括号主机与 1..65535 端口，用户名密码可含 `@`，无法解析时回退直连而不再抛异常
- **图片缓存**：ImageProvider 淘汰回调不再主动 `recycle()`，避免 IO 线程写缓存时主线程仍在 drawBitmap
- **ZIP**：`ZipFile` 改用 `use{}` 关闭，解压不再设置可执行位，`../` 危险条目不再返回给调用方
- **正文接口**：移除 30 秒章节轮询（阻塞 HTTP 线程），未找到直接返回
- **UI 字号**：4 处固定高度改 `defaultMinSize(minHeight=…)`，大字号下按钮不再裁切
- **书单入口**：`BookCollectionActivity` 注册 singleTop

### 测试

- 新增 `ProxySpecParserTest`、`BookControllerImageSrcTest`；`WebViewRequestLifecycleTest` 补桥 token 拒绝用例；`CacheManagerTest` 同步到 `CacheBridge`

## 3.6.0 版（2026-12-03）

常规底栏重做：接入四态材质与贴底圆角裁剪、显示文字标签并移除闪烁胶囊指示器；评论缓存新增已读自动清理，红点简化为单一实心点。**仅新特性 → minor + 0.1，patch 归零，主版本不变。**

### 新特性

- **常规底栏材质**：standard 模式接入 solid / clear 等四态材质，补齐贴底 layout params（0 边距、贴底全宽、标准高度）、12dp elevation 与顶部分割线；有壁纸时按壁纸圆角裁剪，仅顶角圆角、底边贴平
- **底栏文字标签**：standard 模式由 unlabeled 改为 labeled，图标下方显示文字并跟随主题重算文字颜色；同时移除闪烁胶囊指示器，避免与常规底栏材质叠加
- **`StableLiquidGlassView` 支持 topCornersOnly**：拆分「着色器圆角」与「裁剪圆角」两个字段，实现只顶圆角、贴底方角的液态玻璃底栏
- **评论缓存自动清理**：顺序阅读前进时自动删除当前 2 章之前的段评 / 章评快照（书评豁免）；新增开关「自动清理已读评论缓存」（默认开启），跳章不触发清理，分片删除规避 SQLite 参数上限
- **评论缓存红点**：三层靶子绘制改为单一实心点，`ParagraphBubbleRenderer` 与 `ImageColumn` 同步简化（净减约 103 行）

### 重构

- 常规底栏指示器几何统一：移除 standard 模式分支（该模式下指示器已隐藏，原分支为死代码）
- 方案文档 `docs/review-badge-prune-and-standard-bottom-bar-plan.md`（v4）入库，记录 D1 红点 / D2 清理 / D3 底栏的拆分与验收口径

## 3.5.2 版（2026-12-01）

修复书籍 upsert / replace 链路的并发冲突与同名同作者替换失败问题，补齐 DAO 层回归单测。**仅修复 → patch + 1。**

### 修复

- **并发丢书**：`upsertWithoutCascade` 在插入命中 (name, author) 唯一约束、`updateRaw` 又更新 0 行时（冲突行在插入与查询之间被并发删除），改为按书名与作者回查现有行——`bookUrl` 不同则走 `replace` 迁移子行，回查为空则补插，不再静默丢书
- **同名同作者替换失败**：`replace` 前先把旧书 `name` 临时改写为占位值，释放 (name, author) 唯一索引，使新书得以插入、并在旧书删除前完成收藏项 / 插图等子行迁移；原顺序会因唯一约束冲突导致替换中断
- `updateRaw` 改为返回受影响行数，作为上述冲突分支的判定依据

### 测试与文档

- 新增 `BookDaoReplaceTest`（Robolectric 内存库）：覆盖同名同作者替换的子行迁移与章节插入、`upsertWithoutCascade` 冲突消解两条路径
- `docs/ui-component-convergence-plan.md` 升级至 v4（评审后修订，仅方案设计，未改业务代码）

## 3.5.1 版（2026-11-30）

资源包分层备份与恢复模式落地，补齐大文件通道 / 签名与多包恢复链路。**新特性 + 修复 → minor + 0.1，跳过 .0，主版本不变。**

### 新特性

- **资源包分层**：新增 `AssetLayer` 单一真相源，资源包按字体 / 外观 / 背景与封面 / 可选大媒体分层打包；单层超过 80MB 时按 `entryRoot` 再拆独立包，每层独立指纹去重与上传，只重传变更层；状态栏显示当前层与进度，部分失败汇总为「已备份 x/y 层」
- **大媒体开关**：备份设置新增「备份大体积媒体资源」（默认关），AI 图库 / 听书音效 / 书籍插图默认不进资源包；关闭「资源文件单独备份」时主包仍保留全量媒体语义，WebDAV 413 / 超阈值给出明确提示并可一键开启分层重试
- **分层恢复**：云端与本地资源列表按层显示名称与体积，支持一次选中多层或整组设备包；多设备资源先选设备再恢复，避免跨设备混压；本地资源包恢复新增确认与层标签展示
- **恢复模式选项**：恢复确认弹窗新增「高级选项 → 镜像覆盖」，默认合并；镜像仅对主题包 / 底栏 / 顶栏 / 气泡包 / 封面集合 / 统一外观包与背景图目录生效，`appThemeKits` / `readerAssets` / 高级标题包及 `covers` / `bg` / 字体等仍保持原语义
- 新增 `AssetLayerTest` 覆盖层级映射、文件名解析与陈旧包识别；方案文档升级至 v5，工作区约定补充备份 / 恢复红线

### 修复

- S3 文件上传改用流式 SHA-256 计算 `payloadHash` 并显式传入签名，避免大文件整包读入内存
- 资源包匹配优先同设备分层包并严格排斥旧单包；恢复后仅在全部应传层成功时清理本设备旧单包与废弃层，不触碰其他设备及用户关闭的大媒体历史包
- 多资源包恢复改为首个解压重置目录、后续追加解压；单层下载失败记 warning，全部失败才中断；取消信号透传
- 恢复完成后按实际恢复的层展示提示；移除恢复后清空单值指纹 / 目标记账，避免按层去重状态被误失效
- `readMenuIcons` 固定在外观层，避免主包 `readMenuCustomButtons.json` 引用丢失；临时包按层隔离并在每轮清理，避免并发写同一文件
- 修复云恢复 / 本地恢复的多包筛选与体积展示，补齐中英字符串与设置映射

## 3.4.1 版（2026-11-30）

备份/恢复链路改造：参数包与资源包支持独立备份、独立恢复与自动识别包类型，并修复分包链路的多处健壮性缺陷。**新特性 + 修复 → minor + 0.1，跳过 .0，主版本不变。**

### 新特性

- **分包独立备份**：备份设置页长按「备份」新增「仅备份参数包 / 仅备份资源包」入口（单击仍为备份全部）；资源包支持强制重传、纯本地保存有成功提示
- **分包独立恢复**：恢复时按 zip 文件名与条目自动识别「参数包 / 资源包 / 未知」，资源包直接走单入口 `Restore.restore(assetsOnly)`，不触发全量偏好对账与强制重启；未知包继续可确认为全量恢复；云端资源包支持跨容器桶定位与本地缓存中转

### 修复

- S3 / WebDAV 旧备份清理不再误删 `backup_assets*` 资源包，且只删 `.zip`
- 资源包匹配改为「主包设备名 → 本机期望名 → 无后缀」三级候选，修复 `onlyLatestBackup` 下本地/云端漏匹配带设备名资源包
- 恢复前 `awaitIdle()` 等资源包异步打包落定，封住打包/上传与恢复的并发竞态；`isRestoring` 在锁内置位，双恢复取消不再错置回 `false`
- 恢复失败快照回滚时机与盲区修正，Phase 2 事务提交后不再回滚文件；资源恢复失败改为 warnings 汇总提示（如「恢复完成，N 项资源失败」），不再静默
- 恢复后清理明文临时包，纠偏背景图与 UI 字体路径，资源恢复不联网
- 一批 Robolectric 单测补 `appCtx` 初始化以消除空指针；新增包类型路由与资源包匹配两组单测

### 其它

- 归档删除旧版 glass / reader-dialog / review-prefetch / settings 优化等已废弃方案文档，新增备份分包改造方案 v3


修复批次：云端备份下载改原子写、S3 分页去重与 WebDAV 容错，下载文件名净化，自动任务与 jsLib 并发加固。**仅修复 → patch + 1。**

### 修复

- **云端下载原子写**：S3 / WebDAV 下载统一改走 `FileUtils.writeStreamAtomically`（同目录唯一临时文件 + rename），中途失败不再留下半截文件或覆盖完好旧文件；补齐 3 组单测（分页去重、文件名净化、原子写）
- **S3 列表分页**：提取 `paginate` 统一处理续页 token，加 200 页上限与重复 token 去重，避免服务端异常返回续页 token 时无限循环；`listFiles` / `listAllObjects` 共用同一实现
- **WebDAV 容错**：`PROPFIND` 响应改用 `use` 正确关闭；`href` 节点用 `firstOrNull` 跳过空条目，避免个别 WebDAV 服务返回缺失 href 时列表崩溃
- **下载文件名净化**：`DownloadService` 新增 `sanitizeDownloadFileName`，去除路径分隔符 / NUL / 首尾空白与 `.`/`..`，临时文件名加 URL 哈希隔离，防止恶意文件名目录穿越与同名任务互相覆盖
- **自动任务调度**：手动触发改为排队等锁而非直接丢弃，避免连续点击丢失任务；Android O+ 闹钟改用 `getForegroundService` 满足后台启动限制；运行计数与 `latestStartId` 保证最后一个任务结束才停服；提取 `scheduleAlarm` / `cancelAlarm` 到伴生对象统一闹钟管理
- **jsLib 加载**：`SharedJsScope` 按 key 加锁避免并发重复下载同一 jsLib，改用 `newCallResponse` 校验 HTTP 状态码并正确关闭响应，下载流加 2MB 体积上限，防止超大脚本耗尽内存
- **Web 服务**：无网络时通知显示「网络连接不可用」而非对空地址列表取 `first()` 崩溃；移除未使用的 `WebService.serve()`

### 其它

- `HttpServer` / `WebSocketServer` 清理无效空行


修复批次：弹窗 WebView 拦截超时兜底、报错提示统一分类并补日志、搜索与冷启动交互问题，另补无障碍标注。**仅修复 → patch + 1。**

### 修复

- **BottomWebViewDialog**：主框架 JS 拦截加 15 秒超时回退，避免个别站点拦截停摆时评论页 / 正文永久白屏
- **报错提示统一（`UiErrorMapper`）**：阅读正文、缓存管理、文件管理、笔记模板、顶栏包 5 条链路的错误提示改走统一分类（网络 / 超时 / 解析格式 / 书源失效 / 文件 IO / 不支持 / 未知）与可重试判定；各 `onFailure` 补 `AppLog.put` 落盘，`CancellationException` 一律透传，取消不再当错误提示
- **搜索**：切换「全部书源」时补一次重搜，返回键先收起键盘再退出，加载圈改为响应式驱动
- **冷启动**：默认进阅读改为查询完成后再联合入栈，消除先落书架再跳阅读的闪屏
- **恢复备份**：成功提示补充「即将自动重启」，避免用户误以为卡死
- **无障碍**：目录页、管理脚手架、设置组件中无可见文字的可点击图标补 `contentDescription`

### 其它

- `Coroutine.onError` 补 KDoc：取消不进入该回调，仅 `timeout()` 触发的超时异常会进入
- 新增纯 JVM 单测 `UiErrorMapperTest`（分类优先级与重试策略 4 例）
- `docs/ux-optimization-plan.md`：UX 优化方案 v2 草案入库（按 P0–P4 严重度重排，行号按 3.3.2 重钉）

## 3.3.2 版（2026-11-29）

首页模块拆除多余分层、备份恢复改为单事务整库回滚，图片处理依赖瘦身；Web 静态资源与接口层修复若干并发与边界问题。**仅重构与修复 → patch + 1。**

### 架构重构

- **首页模块去 Gateway**：删除 `HomepageModulesRepository`（160 行）与 `HomepageModulesGateway`（60 行）及冗余 DTO `ModuleItem` / `CustomSetItem`，`HomepageViewModel` 与 `HomepageModuleBuilder` 直接使用 Room DAO 与 `HomepageModule` / `HomepageCustomSet` 实体；`displayTitle` 交由实体提供
- **自定义集删除收敛为事务内级联**：新增 `HomepageCustomSetDao.deleteWithModules`，移除 `HomepageModuleDao.deleteByCustomSetId`
- **备份恢复三段式**：`Restore.restore()` 拆为 Phase 1（文件 / 外观包，事务外）、Phase 2（单个 `appDb.withTransaction`，失败整库回滚）、Phase 3（索引 / 运行时 / 偏好收口）；资源目录拷贝与 AES 解密移出事务，事务内失败改为抛出（不再吞异常），`CancellationException` 透传

### 修复与优化

- **依赖瘦身**：移除 `renderscript-intrinsics-replacement-toolkit`，`Bitmap.resizeAndRecycle` 改用 `Bitmap.createScaledBitmap`，模糊固定走纯软件 StackBlur，消除 Android 15+ 16KB 页 native dlopen 失败风险
- **主题壁纸模糊**：模糊背景按半尺寸解码，`scaledBlurRadius` 按实际解码宽度等比缩放半径，内存与耗时减半且视觉等效
- **Web 静态资源**：MIME 推断修正——无扩展名或目录名带点时不再抛 `StringIndexOutOfBoundsException`，回退 `application/octet-stream`；路径归一化并拒绝 `..` 穿越
- **HTTP 服务**：异常响应返回真实状态码（文件不存在 404、其它 500），不再一律 200
- **并发与事务**：`BookController` 去掉进程级 `book` / `bookUrl` 缓存，默认封面缓存改同步 Map；`ReadBook` 预下载任务取消后同步置空；`AiMcpClient` 会话 / 工具缓存改 `ConcurrentHashMap`，分页游标去重并加 20 页上限，失败不再缓存空工具列表；`LocalBook` 旧章节目录删除与新元数据写入合并进同一事务
- **接口**：`ReaderProvider` 新增 `book/progress/insert` URI，`onCreate` 返回 `true`
- **协程**：`Coroutine.onFinally` 文档对齐实现（取消也会执行），`Error`（如 OOM）不再被 catch 吞掉；`TextChapterLayout` 移除未使用的 `isCompleted`
- **构建**：APK 复制目标改为仓库内 `output/`（原复制到仓库上级目录）

### 测试

- 新增纯 JVM 单测 `BlurRadiusScaleTest` 与 `AssetsWebTest`，覆盖模糊半径换算、资产路径归一化与 MIME 推断

## 3.3.1 版（2026-11-28）

阅读页弹窗与内容域玻璃收口：新增共享背板协议 `ContentBackdropHost`，让通用 Compose 弹窗 `AppDialogFrame` 在非壁纸域页面也能透出内容磨砂玻璃；全仓旧 `selector()` 迁移为锚定弹窗 `ModernActionPopup` 与 Compose 选择列表，阅读页设置弹窗拆成独立文件。**新特性 + 重构 → minor + 0.1，patch = 1。**

### 新增

- **内容域玻璃背板协议（`ContentBackdropHost`，`ui/glass/`）**：两方法接口由阅读页、书籍详情、朗读页三个非壁纸域页面实现，通用弹窗组件经 `Context.findContentBackdropHost()` 取宿主，避免 `ui/widget/compose` 反向依赖具体页面
- **共享背板构建**：抽取 `captureViewBackdrop` / `buildContentGlassBackdrop` 到玻璃子目录，统一 BOTTOM/CENTER 裁切、缩放与软件模糊；`isContentGlassAllowed` 按 glass 档位与采样域守卫，solid/clear 档直接降级；bitmap 在 `DisposableEffect` 中回收
- **阅读弹窗拆分（`ReaderActionDialogs.kt`）**：下载章节等设置弹窗从 `MoreConfigDialog` / `ReaderComposeComponents` 抽离为独立 Compose 弹窗（表单、开关、日期等），两个旧文件分别瘦身 184 / 76 行

### 重构与迁移

- 全仓 68 处旧 `selector()` 调用迁移为锚定弹窗 `ModernActionPopup`、Compose 选择列表 `showComposeChoiceListDialog`（76 处）与确认弹窗 `showComposeConfirmDialog`（9 处），覆盖 38 个 Activity/Fragment/Compose 组件；`AndroidSelectors.kt` 六个重载标记 `@Deprecated`，引导到新弹窗 API
- `AppDialogFrame` 优先复用内容域玻璃背板，桌面色随玻璃态切换，未命中宿主时回退原纯色卡片
- 施工单 `docs/reader-dialog-glass-plan.md` 定稿归档（方案 B：薄宿主协议 + 三处消费方收口）

## 3.2.1 版（2026-11-27）

段评快照链路增强：预热窗口跟随 `preDownloadNum`（上限 3 章）并改用 `CONFLATED` 调度，新增纯快照模式（未命中严格零联网），缓存优先支持过门后自动切换并回写快照，预热入口增加无网守卫。**新特性 + 修复 → minor + 0.1，patch = 1。**

### 新增

- **预热窗口与调度（`ReviewWindowPrefetcher`）**：预热窗口扩展为当前章起 `min(preDownloadNum, 3)` 章（当前章优先），改用 `Channel.CONFLATED` 常驻消费者调度，避免翻章打断整轮预热；跨书切换自动丢弃过期窗口，`cancel()` 覆盖清理在途刷新
- **纯快照模式（`ReviewOpenMode.OFFLINE`）**：阅读页三点菜单与评论设置页同步新增「纯快照」模式；未命中本地快照时严格零联网并提示，命中但过期时保留受总闸与仅 WiFi 约束的后台预热与补抓
- **自动切换与快照回写**：缓存优先拿到新页面后经内容门（`ReviewSnapshotRefreshPolicy.isCommentPage`，校验 `[data-comment-id], .comment-card`）自动切换并保留滚动位置，同时清洗回写 `ReviewSnapshotStore`
- **无网守卫**：预热入口检查 `NetworkUtils.isNetworkAvailable()`，断网时不触发抓拍与 5 分钟冷却

### 修复与单测

- 抽离 `ReviewOpenModePolicy` 纯 JVM 模式归一逻辑，修复页面重建离线态丢失，删除未使用的 `oldClickImg`
- 切换门复用防截断、`NO_CHANGE` 分支前置并按 key 去重过期刷新；未过门回落顶部更新横幅，JS 忙态超时安全回退并保护楼中楼回复层，中英文案对齐
- 新增并扩充 `ReviewWindowPrefetcherPolicyTest`、`ReviewOpenModePolicyTest`、`ReviewSnapshotRefreshPolicyTest`

## 3.1.2 版（2026-11-27）

壁纸取景几何重构：预览与渲染共用同一套边界计算，新增取景框与按模式独立的缩放区间，平铺与偏移行为对齐真机；并清理过期 UI 架构归档。**仅优化与重构 → patch + 1。**

### 优化

- 壁纸变换缩放区间按模式独立：裁切 / 适应屏幕 100%–400%、等比例 50%–400%、平铺 25%–400%，旧配置超出区间时加载自动钳制
- 新增取景预览框：按槽位真实屏幕比例绘制，高亮框为实际显示区域、外部暗区为原图范围，带九宫格辅助线、四角标记与半透明原图底衬
- 拖动 / 双指缩放 / 方向按钮 / 偏移滑杆统一走 `computeWallpaperPanBounds` + `applyWallpaperPan`，预览所见即列表与页面实际渲染结果
- 方向已贴合边界时按钮与滑杆自动禁用并给出提示，偏移步进由 5% 提到 10%
- 平铺模式下偏移按单元尺寸环绕（±1 循环），基准改为视口宽度约 35%，缩放调密度、拖动调相位
- 切换显示模式重置为该模式默认变换，避免跨模式残留的缩放与位移
- 槽位列表预览重排：宽条槽（顶栏 / 底栏）整宽预览，其余槽改为行式缩略图并展示当前模式名与说明；无图时不再渲染空预览框

### 文档

- 删除过期 UI 架构 v2 / v3 方案、归档目录与玻璃备选方案等 15 份文档，playbook 的架构索引收口到 v4
- `docs/release-process.md` 保持唯一发版规范，`development-playbook.md` 同步链接

## 3.1.1 版（2026-11-27）

段评快照链路整体重写为 Room 单表真相源，缓存与通知链路大幅瘦身；主题新增六槽壁纸变换与日夜键，包预设支持导入导出。**新增特性 → minor + 0.1，跳过 3.1.0。**

### 架构重构

- 段评快照：新建 ReviewCache 表 / DAO / 数据库迁移 119 作为唯一真相源，ReviewSnapshotStore 收敛为 Room 读写与淘汰，支持旧 JSON 快照只读导入
- 删除十余个旧段评组件（ReviewWorkerAdapter、ReviewPreheatCoordinator、ResourceStore/Index/Merger、reviewoutbox 全套等）与配套状态弹窗，移除 REVIEW 缓存阶段，缓存链路只保留正文 / 媒体 / TTS
- 新增轻量模板注入日夜样式、指纹判定的 SWR 重绘策略，以及本章 + 下一章预取、点击缓存与单飞冷却的窗口预取器
- 段评抓拍改为直拉干净 DOM、不再内联资源；设置项从 25 项精简到 4 项

### 新增功能

- 主题壁纸变换：六槽（顶栏 / 底栏 / 欢迎页 / 全局背景 / 书籍详情 / 面板）各支持四种缩放与位移，日夜独立，缓存按解码键复用
- 包预设：统一包编解码 / 模型 / 仓库支持壁纸变换导入导出，兼容旧 panelScaleType；美术图点击归一为联网 / 缓存优先两种模式

### 修复与稳定性

- 浏览器与评论链路：BottomWebViewDialog 改用模板渲染、移除离线发评与图片代理；ReadBookActivity 移除离线评论入口；阅读菜单与 WebView 设置同步收敛
- 主题与控件：UiCorner / SurfaceDrawable / GroupPanelImageDrawable 等收口圆角与表面绘制，NightKeyPairs 补登记六组变换日夜键
- 测试：移除对应已删实现的 6 个旧单测，新增 ReviewCache 键、轻量模板与窗口预取策略三个定向测试；UI token 基线同步为 69 条零新增

## 3.0.2 版（2026-11-26）

修复批次：段评快照的并发状态一致性、评论页抓拍回退与登录态补齐，调整资源下载要求的默认值，并把正式包构建提速（lintVital 移交 CI 单独跑）。

### 修复与稳定性

- 段评快照状态一致性：章节状态文件写入加锁，预热写回时结合磁盘完整快照过滤已被点击缓存补齐的失败按钮；点击/刷新成功后增量清除失败记录，消除「缓存管理仍显示失败」的状态撕裂
- 段评局部重试：跳过已有完整快照的按钮并给出提示，不再因部分按钮已完成而整批失败
- 评论页抓拍：短 HTML 壳页允许进入 WebView 继续渲染；showBrowser 带回无效 HTML 时回退 URL 抓取；补齐登录态 Cookie 与请求头（含 UA 大小写兼容），并对序列化 DOM 增加有效性校验
- 资源完整性：虚拟图与段评 TEXT 按钮不再计入正文离线图片完整性，避免误判缺图
- 书源 JS 安全：ClassShutter 仅放行派生自白名单宿主类（SourceLoginJsExtensions）的对象，收紧继承链访问
- 默认配置：段评资源下载的头像、图片、字体要求默认关闭，CSS 保持开启

### 构建

- 本地正式包构建跳过 lintVital（CI 新增 lint-vital 作业单独执行），worker 提至 6，启用 Gradle 构建缓存

## 3.0.1 版（2026-11-26）

3.0 首个版本：朗读播放器用 Compose 重写，EPUB 直读 Web 层拆分重构，Web 服务与备份加密安全加固，并清理大批死代码与冗余依赖。**重大改版 → +1.0.0，跳过 3.x.0。**

### 新增

- 朗读播放器 Compose 重写：`ReadAloudPlayerUi` / `ReadAloudRoleUi` 提供竖屏与横屏面板、沉浸/歌词/场景舞台、可拖拽胶囊及目录/定时/引擎面板，支持角色预览与按段落指定音色
- 书库云同步接入阅读页：`ReaderLibraryCloudController` 提供章节版本列表、下载/删除、会话状态与调试查看
- 选区分享重做：`ReaderSelectionShareCoordinator` 整合分享图片预览/生成、模糊背景与进度标签组装，替换旧模板选择弹窗
- EPUB 直读 Web 层：新增资源拦截器（章节/模板脚本/字体，HEAD 与 Range 支持、失败日志限流）与模板注入器（chrome 配置/JS 注入），从 `EpubDirectWebLayer` 拆出
- 下载网关：新增 HEAD 与 Range 断点续传（206 / Content-Range）、JSON 令牌校验、错误分级状态码与版本解析修正，限流移交 WAF

### 修复与稳定性

- 段评缓存重试：清理失联僵尸任务、等待旧任务停稳后再重试，消除「取消并重试」死循环并补齐对应提示文案
- Web 服务安全：新增 `WebServiceGuard`（Bearer/Cookie/token、常量时间比较、fail-closed）与跨域源拒绝；ReaderProvider 改签名级权限；JS Bridge 全面令牌校验
- 备份加密升级为 PBKDF2 + AES-256-GCM（v2，兼容旧格式），未设密码时跳过凭据导出
- 书库搜索索引：FTS4 语法转义与按书事务原子重建，避免中途取消清空整库
- 段落规则修正 JS vars 持久化并支持 `paragraph_rule_` 源键；段评抓拍增加看门狗超时、评论页预取与无效页校验

### 内部清理

- 删除死代码：`EventMessage`、`ALiYun`、`WelcomeConfigFragment`、粒子动画包、`LockableViewPager`、`RandomColor`、`SyncedRenderer`、`ConstraintModify` 等
- Rhino 删除 1.4MB 内置 jar，统一走 Maven 依赖；移除冗余依赖与插件（activity/fragment 基础包、media3-session、glide-compiler/avif、kotlin-reflect、kapt 等），简化 release 变体应用名
- `ReadBookActivity` 将选区分享与书库云会话职责委托给新控制器，自身保留生命周期、翻页、菜单与面板协调

## 2.0.2 版（2026-11-26）

修复段评快照的重试与展示链路：失败按钮精确记账、重试结果分型提示、阅读页点击优先命中已缓存快照，并校正资源完整性判定与缓存并发保护。**仅修复/优化 → patch+0.1。**

### 修复

- 段评快照重试失败项精确记账：预热阶段记录解析失败/超时/部分成功的按钮源，写入章节快照状态（失败数 + 按钮源列表），状态未变化时跳过重复落盘；已有在途任务时不重复提交重试单元
- 重试结果结构化为五态（已启动 / 开关关闭 / 书籍不支持 / 任务进行中 / 无可重试项），缓存管理页给出对应文案，不再把各类失败统一提示为「不可重试」
- 阅读页点击 `style=TEXT` 评论按钮时，当前章直接尝试打开已缓存快照；未命中再走原有异步解析路径，图片信息保留原始按钮源供命中判定
- 段评快照资源完整性按类别开关判定：头像/评论图片/CSS/字体未开启完整性要求时，剔除的外部引用不再计入 dropped，避免快照被误判为部分成功并触发无谓重试
- 修复评论缓存消费循环重启后丢失异常处理器、任务绑定冲突判定误伤已完成单元；段评诊断日志按文本/音频书籍区分段落规则处理

### 优化

- 缓存管理页无状态章节显示「已缓存 / 已预热」而非「状态异常」，移除失效的状态异常布局与文案；新增 4 条中英文本地化文案

## 2.0.1 版（2026-11-25）

2.0 首个版本：外观配置体系整体收口——配置职责拆分、日夜键单一注册表、玻璃运行时单一来源与参数草稿隔离，并把「区域材质档位」贯通到书架/搜书/发现列表卡片。**按用户要求启用 2.0 主版本，沿用跳过 `2.x.0` 的惯例定 2.0.1。**

### 新增

- 区域材质覆写：GlassPanel / GlassSurface / ExploreGlassBackdrop 全链路新增 `modeOverride`，列表卡片可按 `BOOKSHELF_CARD` Scope 独立选择实底/透明/磨砂/玻璃档位，不影响页面级材质；bind key 纳入覆写值，切档时宿主不会残留旧玻璃
- 日夜键单一注册表 `NightKeyPairs`：PreferKey 的 55 对日夜键集中登记，`ThemeRuntimeKeys` / `BackupConfig` / `PARAM_LIVE_SNAPSHOT_KEYS` 三处消费方均从注册表派生，新增键不再需要手工同步多处
- 玻璃运行时单一来源：`GlassRuntimeWriter` + `GlassModeRuntime` 收口外观编辑链路的写入与解析，避免参数包套用、主题切换、编辑器预览各自写一套
- 参数草稿隔离 `UnifiedPackageDraftStore`：编辑器实时预览使用草稿快照，未确认的调参不污染已生效配置；新增共享包操作行 `PackageActionRow`
- 新增两道静态门禁并接入 CI：`check_night_key_pairs.py`（日夜键零遗漏）、`check_ui_layout_tokens.py --baseline`（UI 空间 token 只减不增）

### 优化与修复

- 配置职责拆分：`AppAiConfig` 从 `AppConfig` 拆出（1612 行），AI 相关偏好与主题偏好不再混在同一文件；`PreferKey` 补齐日夜配对
- 探索玻璃大文件拆分：`ExploreGlassBackdrop` 拆为 `ExploreGlassConfig` / `ExploreGlassDrawables`，材质档位与绘制实现解耦
- 列表卡片观感统一：书架/搜书/发现/发现「查看更多」四类列表统一在页面级计算玻璃签名后逐行传入，卡片表面色、边框透明度、圆角、阴影统一由 `*Scope` 解析；搜书预览浮层改用对话框边框色，不再借列表行边框
- `UiCorner.borderLineColor` / `panelBorderColor` 支持显式透明度百分比覆写，避免调用方再自行叠 alpha；搜索结果卡封面阴影不再要求「自定义覆盖」才生效
- 六项静态门禁全通过（设置映射 / R58 资源 / 玻璃位运算 / 日夜键 / Compose 主题覆盖 / UI token 基线）

## 1.40.1 版（2026-11-25）

参数设置包新增「材质氛围预设模板」单一来源（实底/透明/磨砂/玻璃 4 档），与底层渲染引擎解耦；预设 ID 与匹配标记按日夜分离持久化，捕获/套用参数包时显式传 isNight，避免日夜串档。**特性 → minor+0.1、跳过 1.x.0。**

- 新增 ParamStylePreset：4 档 `@atmosphere` 参数模板单一来源，统一清单应用、运行时偏好读写与不变量守护解析（有效预设 ID / 摘要标签 / 自定义标记），与 GlassMaterialPreset 4 档光学渲染管线解耦
- 统一包 SurfaceGlobalParams 新增 stylePresetId 字段并纳入编解码（含 known 键白名单），参数包可携带并还原风格预设
- 修复日夜串档：captureParamFromCurrent / captureSurfaceGlobal / captureLayoutParams 显式 isNight 参数，默认日夜参数快照分别以 false / true 捕获；套用参数包时按目标日夜写入 paramStylePresetId(/N) 与 glassPresetMatched(/N)
- 偏好键新增 glassPresetMatchedN / paramStylePresetId / paramStylePresetIdN，并纳入备份白名单（BackupConfig）与探索玻璃「恢复默认」清除集合
- 外观中心与统一包编辑器接入风格预设快速切换与摘要展示；探索玻璃设置页预设清除同步覆盖新键
- 新增 docs/development-playbook.md：沉淀项目规则生效时序、协作硬规则、改动/交付/发版纪律与返工案例索引

## 1.39.1 版（2026-11-24）

备份/恢复体系增强：新增美术/封面资源异步独立备份包（主包保持轻量、变更后后台增量同步），恢复侧补全多表覆盖与跨 ID 重映射，并对账本地 UI 资源防止恢复后出现悬空引用。**特性+修复 → minor+0.1、跳过 1.x.0。**

- 新增 AssetsBackupManager：字体/背景/头像/外观包/气泡包/标题包/封面/阅读背景等资源收集为独立包，主线程只落主包、资源包后台异步同步（检查→打包→上传状态机 + 通知 + 并发变更处理），sha256 比对未变更则跳过
- 备份开关 backupAssetsSeparately 默认开启，主包成功后异步补传资源包；新增一批资源同步状态文案（检查/打包/上传/跳过/成功/失败）
- AppCloudStorage 新增资源包匹配/存在性判断/WebDAV 上传与封面路径规范化，S3 索引扫描定位资源包
- 恢复侧大幅补全：书单/段评规则/朗读 BGM 与音源/阅读记录/AI 记忆/段评/插图/菜单自定义按钮/首页模块/待审评论等表的备份与恢复，批量 all/insert DAO 方法支撑整表恢复
- 跨 ID 安全重映射：书单/段评规则/菜单按钮恢复后 remap 引用 ID，同步改写偏好中的按钮布局配置，避免断链
- 恢复防悬空引用：恢复前快照本地 UI 状态，对账统一包 ID，字体/背景偏好校验为有效路径或可读 URI，否则回退或清除；封面/阅读背景/插图恢复自备份目录
- RestoreSnapshot 补齐封面 HTML 模板、书源配置、插图/菜单图标/朗读音频/AI 图片目录；AI 密钥字段随备份 AES 加解密
- 设置页 BackupConfigFragment 接入资源包异步同步状态展示，UI 层汇总备份状态



封面收藏体系扩展 + eInk 开关入口迁移 + 包作用域三档：收藏封面支持按组名匹配与日夜分组封面双槽，统一包新增 day/night groupCoverPath 编解码与对称回退，eInk 渲染降级开关从外观中心迁到「我的」页独立开关。**特性 → minor+0.1、跳过 1.x.0。**

### 新增
- 封面收藏分组匹配：CoverCollectionManager 新增 matchGroupCoverByName（大小写/空格/扩展名/混合分隔符归一），mode/target/revision 收口到 getMode/getTarget 单一真相源，selectionKey 纳入 target；分配落盘改 200ms debounce + generation 防旧写覆盖
- 日夜分组封面双槽：CoverSlot 新增 dayGroupCoverPath/nightGroupCoverPath，Codec 编解码/资源引用/哈希白名单全链路接入，Repository 用 `resolveSymmetricGroupCoverPath` 单一真相源做对称回退（本槽优先 → 对槽 → 旧 groupCoverPath），保持旧包兼容
- 洗牌种子持久化：新增 PreferKey.coverCollectionShuffleSeeds，CoverCollectionManager 加载/落盘收口，同步纳入 BackupConfig 与 UiPackageBackup 名单，备份/恢复不丢收藏洗牌状态
- 预加载协调：UnifiedPackage 初始化与包激活后异步预加载收藏分配（CoverCollectionManager.preloadSelectedAssignmentsAsync / preloadAssignmentsAsync），减少首屏封面空窗

### 优化与修复
- 包作用域三档：新增 CoverSlotApplyTarget(groups/books/both) + applyTarget 字段，三出口写入 targetDay/Night；美术包默认封面不再回填（与封面包正交）
- eInk 开关迁移：从外观中心移到「我的」页独立 ServiceSwitchRow，复用 eInkMode 独立布尔键 + themeMode=="3" 升级兼容，统一经 AppConfig.setEInkModeEnabled 写入；中英文案补齐
- 工具：check_settings_mapping special_rows 补 eInkMode（ServiceSwitchRow 独立回调特殊行）

## 1.37.1 版（2026-11-23）

阅读体验与底层稳定性大批次：段评快照持久化、字体预览体系、封面槽位包三轨落地，配合阅读排版引擎收口（两端对齐纯函数化 + 特殊字符单一真相源）、章节加载单飞与翻页预热稳定性、缓存与性能批次治理。本批 173 文件 +20298/−2678，新增 60+ 纯逻辑单测类。**特性 + 优化/修复 → minor+0.1、跳过 1.x.0。**

### 新增
- 段评快照持久化：review 目录落盘 / 内存 LruCache / 资源 blob / 目录索引四层收口，Inventory 有界缓存（索引 length+lastModified 校验），清书缓存联动四层失效；段评按钮用原始 src 做快照 key，角标主题色 + 对比描边（无假玻璃）
- 字体预览体系：FontPreviewSupport（字体魔数 / SFNT name 表校验 + system:/@font:/content:// 协议解析 + 双层有界 LruCache 异步解码）+ ArtFontPreviewComponents 实时排版卡 / 候选选择器，Typeface 缓存统一 UiTypefaceCache（MAX=8）
- 封面槽位包：PreferKey 新增 6 键，UnifiedPackage 新增 COVER_SLOT 第三轨（Codec/Models/Repository），备份导出 active_prefs.json + 恢复 reapply，覆盖优先级由 coverSlotLocked 决定；双轨名单真相源统一
- 章节加载协调：BookSessionLoadCoordinator（book-info/TOC single-flight + 30s TTL handoff）+ ChangeSourceTextAnchorHelper + TocEarlyChapterDispatchPolicy，内容抓取复用 ChapterFetchCoordinator 不另起单飞
- 阅读加载：ChapterFetchCoordinator（single-flight + 引用计数取消）作为阅读器抓取单飞真相源，ReadBookContentLoader 布局漂移/陈旧请求哨兵（独立布尔态），ChapterLoadGuard 三态判定
- 翻页预热：PageTurnPrewarmPolicy（6 条件门控）+ FloatPageScroller（浮点滚动消除整数累积误差），全部 PageDelegate 子类接线 + generation 防过期回调；DoublePageSimulation 从 Bitmap 迁 CanvasRecorder 降内存
- 朗读协调：HttpReadAloudSupport（SystemTtsSynthesisCoordinator，并发安全 pending/seq/released），HttpReadAloudService 接入
- 正文缓存 + 段评快照双进度展示，底层真相源 ReviewSnapshotStore + EventBus 增量

### 优化与修复
- 阅读排版引擎收口：TypographyJustification 纯 JVM 两端对齐（中英文标点压缩 + 有效空格数分配 + 溢出行标点分级压缩），TextChapterLayout 内联逻辑改调纯函数 + 越界回退自然布局；特殊字符（袮/꧁/零宽锚点）常量收敛单一真相源
- 快速绘制：TextLine 新增 hasCustomColumnLayout 门控（标点压缩后自定义列回退逐列绘制），补 drawThinStroke 快速路径 + needsPerColumnThinStroke 防误伤字形；ZhLayout 标点集扩展 + cnCharWidthCache 线程安全双检索
- 缓存稳定性：ACache key→文件映射 hashCode 改 sha256 + legacy 双文件名过渡迁移 + clearEpoch/activeWrites 线程安全；CacheManager/ChapterContentCache/BookHelp 统一 memoryDeadlines 单一真相源 + Long 防溢出 + 精确驱逐替代全局 clear
- DiffUtil 修复：RecyclerAdapter useDiffUtil/isDiffActive + upResumed 主线程同步，5 个 XML Adapter 接入并核对 equals 渲染字段；AnalyzeRule 三处缓存迁 companion object + 双检锁 + 不可变集合
- 主界面：ViewPager→ViewPager2（稳定 ID + DiffUtil），MainTabDiff + BookshelfTabRegistry + RssTabIdRegistry 收敛 tab ID 单一真相源，删除 MainFragmentInterface；UiPerfMetrics 锁粒度收敛逐 bucket
- 其他：OkHttpStreamFetcher/BlurTransformation/BackstageWebView 失败 URL 处理 + disk cache key 含 radius + 删除全局 webview_result key；封面 fallback 描边色 Compose/XML 双轨同步；玻璃位置追踪共享化（N 行共享 1 个 Scroll/PreDraw 监听器，渲染管线未动）；BookHelp durIndex 修比例方向反转 + Long 防溢出；ReadBook.msgIsError 独立布尔态（upMsg 显式 isError 优先）；骨架屏过渡态前缀白名单

## 1.36.2 版（2026-11-22）

修复主题模式与独立墨水屏（eInk）开关在多入口间的状态不同步：统一主题模式选择的单一写入口，移除外观中心重复的模式切换控件，「我的」页切换日/夜/跟随系统时同步清除 eInk 状态，恢复此前非墨水屏偏好。**仅修复 → patch+0.1。**

### 修复

- **主题模式/eInk 单一真相源（`AppConfig.setThemeModeSelection` / `resolveDisplayThemeMode`）**：新增统一的主题模式选择入口，选墨水屏时记忆此前非 eInk 偏好，切回日/夜/跟随系统时一次性写入 `themeMode` + `eInkMode` + `lastNonEInkThemeMode`，保证内存态与磁盘态在同一次提交内同步；`resolveDisplayThemeMode` 统一「eInk 开启或 themeMode==3 即显示墨水屏」的口径。
- **外观中心移除重复模式切换**：删去外观工作台内的主题模式段控件（`StudioModeSwitcherSection`），只保留独立正交的 eInk 开关，避免「外观中心切模式」与「我的页切模式」两套入口写出不一致状态；`MyFragment` 改为经统一入口切换，并监听 `themeMode`/`eInkMode` 两个键刷新显示。
- **eInk 开关日夜状态同步**：外观中心切换 eInk 时同步刷新美术包/参数包的日夜槽状态（仅在日夜真的变化时），避免开关后编辑的是错误的槽。
- **清理与测试**：移除 4 个不再引用的外观工作台字符串资源（中英文）；新增 `ThemeModeEInkSyncTest`（3 例）覆盖「外观中心开 eInk → 我的页退出」「我的页选 eInk → 外观中心关闭恢复旧模式」「外观中心正交开关保留底层日/夜偏好」三条路径；五项静态门禁全部通过。

## 1.36.1 版（2026-11-22）

本版重做首页模块体系：新增聚合主页 SWR 缓存、按源串行的并发优先级调度器与模块构建器，重构排名 tab 状态与模块管理对话框（移除独立的分类选择 Sheet），配套新增缓存/调度/tab 三个定向测试类；并让美术包编辑器接入统一调色盘，支持日夜分槽编辑与自定义取色。**新功能 + 重构 → minor+0.1，跳过 1.x.0。**

### 新功能

- **聚合主页 SWR 缓存（`HomepageCacheStore`）**：Stale-While-Revalidate 策略，10 分钟新鲜窗口 + 7 天磁盘上限；复用发现页 512KB 单行字节上限与 `SearchBook` 字段裁剪，避免 Room CursorWindow 溢出；模块/按钮/榜单 tab 分键存储 + LRU 索引，单模块最多缓存 40 本、全局 80 条。
- **首页模块并发调度器（`HomepageLoadScheduler`）**：全局最大并发 3，同一书源串行排队防止单站被打爆或限流；三级优先级（首屏可见 > 预加载 > 后台 SWR 刷新），按 `visibleKeys` 动态升降排队任务优先级（滑入提升、滑出回基准）。
- **模块构建器（`HomepageModuleBuilder`）**：统一书源/RSS 模块的分类与榜单构建、书源配置自动同步与自动布置，收敛原先散落在 ViewModel 的构建逻辑为纯函数 + 明确结果类型（`SyncSourceResult` / `AutoSetupResult`）。
- **美术包编辑器统一调色盘**：新增纯 JVM `ColorPaletteHelper`（HEX/十进制 ARGB 解析、RGB↔HSV 往返、18 色系×10 色阶 + 纸墨中性色、对比色），新增 `ColorPalettePickerDialog`（预设色板 + SV 面板/色相滑条/HEX 双向自定义取色）；美术包 12 个颜色字段与玻璃描边色全部接入，默认只改当前日/夜槽，可勾选同步双槽，修此前日夜同值覆盖。

### 优化 / 收口

- **首页结构与交互重构**：`HomepageViewModel` 收敛为缓存 + 调度 + 构建分层，排名 tab 状态独立化；移除 `HomepageKindSelectSheet` 与 `dialog_homepage_kind_select.xml`，分类选择内联进模块管理；管理/编辑对话框与首页布局、项布局同步调整，中英文资源补齐。
- **测试与门禁**：新增 `HomepageCacheAndTabPolicyTest` / `HomepageLoadSchedulerTest` / `HomepageRankingTabStateTest`（20 例）与 `ColorPaletteHelperTest`（6 例）；五项静态门禁（玻璃治理 / 设置映射 / Compose 主题覆盖 / r58 资源 / UI 空间契约巡检）全部通过。

## 1.35.1 版（2026-11-22）

本版落地 UI 架构 v4：三层正交解耦（数据层 / 编译层 / 呈现层），新增统一包仓库与美术包/参数包双包分离、级联 Scope Token、快照转场，并完成 v4.1 双槽激活、CoW 增量包与备份恢复收口，配套 P0 性能修复与墨水屏独立轴。**新功能 + 优化/修复 → minor+0.1，跳过 1.x.0。**

### 新功能

- **UI 架构 v4 基础层（P1–P4）**：新增 `PackageIoKernel` 原子写（`.tmp` + `.bak`）与 ZIP 安全解压；`UnifiedPackageCodec` / manifest（schemaVersion=1 + unknownFields 透传）与 `LegacyPackageMigrator` 静默拆解旧包为美术/参数双包；`ThemeTokenCompiler` 支持全局 + 4 Scope（顶层 / 底栏 / 书架卡片 / 弹窗）级联派生与密度缩放，8 路显式接线；`WindowSnapshotTransitionController`（PixelCopy + 输入拦截 + 首帧绘制门控 + 600ms 兜底 + 墨水屏 0ms 直切）包裹 recreate。
- **美术包 / 参数包双槽激活（v4.1）**：新增 activeDay/Night Art/Param 四个分槽键，保留 `current*` 兼容读；`AppearanceKitActivity` 重写为美术/参数双槽管理 + 回滚开关面板。
- **CoW 增量包 + 包编辑器**：子包 manifest 记 `basePackageId` 只存增量替换，overlay→base 解析；`clonePackageCoW` 纯增量克隆，导出物化为自包含 ZIP（去 base + 重算 hash），带路径穿越防护与内容 hash 去重；新增 `UnifiedPackageEditorDialogs`（命名/删除/美术包/参数包四类对话框），草稿停留 Compose 局部态、单一 onSave 出口。
- **eInk 独立轴**：新增 `eInkMode` 独立布尔键 + `lastNonEInkThemeMode` 记忆进入墨水屏前的日/夜偏好，`themeMode=="3"` 仅作升级兼容回退。

### 优化 / 收口

- **P0 性能修复**：新增 `UiPerfMetrics` 基线度量；壁纸异步预解码 + 模糊 LruCache；全树字体递归优化；玻璃 4 连发定时器收敛为布局稳定一次性监听。
- **备份恢复收口**：Backup / Restore / RestoreSnapshot / `UiPackageBackup` 接入统一包仓库；AppCloudStorage / S3 / WebDav 备份通道对齐。
- **安全与红线**：两个 Kill Switch 偏好键单一写入；墨水屏三层强制熔断；严禁跨 Window 隐式继承（`updateActiveRuntimeOverride` 默认不再反写 theme.json，仅回滚开关开启时走旧路径）；下线四个旧管理 Activity 的 Manifest 注册与设置搜索白名单。
- **测试与门禁**：新增 PackageIoKernel / LegacyPackageMigrator / UnifiedPackageCoW / UnifiedPackageCodec / ThemeTokenCompiler / WindowSnapshotTransitionPolicy / UiPerfMetrics 等定向单测；五项静态门禁（玻璃治理 / 设置映射 / Compose 主题覆盖 / r58 资源 / UI 空间契约巡检）全部通过。

## 1.34.1 版（2026-11-21）

本版继续 UI 架构收口：新增 UI 空间 token 契约（统一页面/卡片/行高/控件的空间度量与同心内边距公式）与 L3 内嵌控件底色派生，并完成第四轮 UI 布局打磨（统一 12dp 外边距基准、列表节奏、主题项样式收口），配套新增 UI 空间契约巡检脚本。**新功能 + 优化 → minor+0.1，跳过 1.x.0。**

### 新功能

- **UI 空间 token 契约 + L3 内嵌控件底色派生（M1–M4）**：新增 `AppLayoutTokens` 统一空间度量（页面/详情/区块/卡片/网格/行高/控件三档）与同心内边距公式，替换散落的裸 dp；`SurfaceHierarchyDerivation` 新增纯函数 `deriveL3ControlColor`（日间提亮 / 近白保底 / 深色微提 / 玻璃 alpha 补正 / 墨水屏纯白旁路）与 `resolveConcentricCardPaddingDp`，纯 JVM 可测。
- **`LocalMiuixContainerSurfaceColor` 容器色作用域**：仅当控件与宿主底色同色时才派生 L3 色，避免无依据叠加第二描边；覆盖按钮/选择行/下拉/开关/滑杆/输入框/卡片。`AppManagementCard` 支持 `outerPadding` 与 `inCard` 模式，统一卡片去外边距后的行间距补偿。

### 优化 / 收口

- **第四轮 UI 布局打磨**：新增 `main_top_bar_tag_margin_horizontal=12dp` 作为顶栏/瀑布流外缘基准，顶栏标题行补等量内缩使图标与内容对齐；书籍详情/搜索/发现/书架列表圆角卡片外边距 8→12dp、项间距 4→8dp；底栏 Spacer 改按实测高度自适应，替代硬编码 116dp。
- 设置/我的/阅读装饰中心行高统一 56dp + 摘要间距 3dp，Decorator 行接入按压/分隔线与面板裁剪消除首末行方角；外观工作台分组标题收敛为本地 `StudioSectionTitle`；对话框输入框改 `BasicTextField` 自绘统一聚焦/边框/底色口径；设置搜索定位变量语义化，书籍详情竖横屏按钮 padding/radius 微调。
- 新增 `tools/check_ui_layout_tokens.py`（report-only UI 空间契约巡检，可选 `--strict`）扫描 743 文件 / 67 条待核查项（固定高度控件大字号裁切风险等提示，不阻断构建）。

### 单测 / 门禁

新增 6 个 L3/间距纯逻辑单测（`SurfaceHierarchyDerivationTest` 扩充 130 行），定向单测 65 例全绿；交付前自跑五门禁全 PASS：glass 治理、设置映射零断链、Compose 覆盖 136/136、r58 资源 629 节点、UI 空间契约巡检。versionCode 29862310。

## 1.33.1 版（2026-11-20）

本版是一次 UI 配置系统大迭代：外观方案管理升级为「外观中心」，新增阅读装饰中心 / 界面布局中心，设置搜索支持路由直达管理页；同时完成 UI 架构 v2（单一色彩数据源 + 上游 L1/L2 派生）与 v3（一体化工作台 + UI 配置域 Compose 收口）两轮重构，并新增 Compose 主题覆盖率门禁。**新功能 + 重构（含修复）→ minor+0.1，跳过 1.x.0。**

### 新功能

- **外观中心落地**：`AppearanceKitActivity` 升级为外观方案管理中心（重命名 / 覆盖保存 / 删除 + 六槽位跳转 + `dirtySlots` 判脏提示），`AppearanceKitManager` 新增 `renameKit`/`createFromCurrent`/`overwriteKitFromCurrent`/`computeDirtySlots`/`currentSlotSummaries`；删除旧逐项编辑 `AppearanceKitEditActivity`，改「从当前配置回填覆盖保存」模型。新增 `ReadingDecorCenterActivity`（阅读装饰中心）与 `UiLayoutConfigFragment`（界面布局与系统栏），`MyFragment` 加两个入口行并接 Manifest / 设置搜索索引。
- **设置搜索路由化（M4）**：新增 sealed `SearchDestination`（ConfigFragment / Activity），搜索结果不再只能跳二级配置页、也可直达独立管理 Activity；`SettingsSearchIndex` 维护 10 个管理页白名单（`isAllowedActivityDestination`），未登记目标 debug 抛错 / release 拦截，防搜索注入任意 Activity；新增 `ActivitySearchSource` 接口，10 个管理页伴生对象自述标题/摘要/别名，索引从硬编码影子文案改为各页自述并按 destination 去重；删旧 `PageLayoutConfigFragment`（三项布局归并到 `UiLayoutConfigFragment`）；我的页一级分组改「阅读体验 / 外观与界面」。
- **UI 架构 v3 一体化工作台**：控件层新增 `LegadoSegmentedControl` + 纯 Compose 更多按钮；顶栏层 `AppComposeTopBar` 统一 UI 配置域顶栏（ConfigActivity + 12 管理 Activity + 5 手写 Row 页）；编辑弹窗 Compose 化（`ThemeEditDraft` 27 字段 + `onSaveInstanceState` JSON 往返 / `ThemePackageEditDialog` / `NavigationBarEditDialog`）；外观中心工作台 `updateActiveRuntimeOverride` 单一写入路径 + 亮暗模式切换 + 材质直调卡（拖动期零 SP 写入）。

### 重构 / 架构

- **UI 配置系统 M0–M2b**：M0 新增 `AppearanceEnv`/`ResolvedThemeTokens`/`ThemeTokenCompiler` 把主题色/圆角/玻璃参数编译成不可变 Token，`LegadoComposeTheme` 升级注入 colorScheme+shapes+typography+LocalLegadoTokens（嵌套幂等守卫）；M1a 外观方案 v2（`kitVersion=2` + 六槽位 + `AppearanceKitDiff` 判脏/版本校验/导入合并 + `BuiltinAppearanceDefaults`）与批量事务 `PrefBatchTransaction`（批内仅抑制视觉缓存、批末重算 signature 自愈）；M1b 批量事务生产接入 + 布局骨架/玻璃材质解耦 + 内置方案归一；M2a 设置页/配置页接统一 Token、玻璃签名单一真相源；M2b 66 个 Compose `setContent` 页面接入统一主题（136/136 覆盖）。
- **UI 架构 v2 方案 B**：新增纯函数引擎 `SurfaceHierarchyDerivation`（L0 画布→L1 卡片→L2 凹槽同色相派生 / 柔和描边 / 3dp 同心圆角退让 / 墨水屏旁路 / 透明色防呆），View 侧与 Compose 侧共享同一上游、删除 `ThemeTokenCompiler` 私有副本；顶/底栏包剥离越界布局与重复颜色字段，形态/搜索/筛选开关迁入界面布局中心，新增三个全局开关 `topBarFloatingChrome`/`topBarExpandFilters`/`topBarHideFilterToggle`（旧顶栏包行为一次性迁移，`legacyBehaviorMigratedKey` 守卫不覆盖用户选择）；外观中心新增快照胶囊条与主题编辑器高级色折叠。

### 门禁 / 文档 / 单测

- 新增 `tools/check_compose_theme_coverage.py`（Compose 主题契约覆盖门禁，136/136）；归档旧设计稿到 `docs/archive/`，新增 UI 配置重构 v3 / 架构 v2 方案 B / v3 定稿（含 v2 R2-M3 Superseded 声明）。
- 新增多组纯逻辑单测：`AppearanceKitDiffTest`(8)、`ThemeTokenCompilerTest`(4)、`PrefBatchTransactionTest`、`SurfaceHierarchyDerivationTest`(7)、`SettingsSearchRoutingTest`(2)、`AppearanceStudioSpecTest`、`NavigationBarEditSnapshotTest`、`ThemeEditDraftTest`、`LegadoSegmentedControlTest`、`AppearanceKitM1bTest`、`UiPackageBackupTest` 扩充。
- 交付前自跑四门禁全 PASS：glass 治理、设置映射零断链、Compose 覆盖 136/136、r58 资源 629 节点；versionCode 29862306。

## 1.32.1 版（2026-11-19）

本版把书籍详情页玻璃底图从「逐卡截图 + 后台裁剪」重构为「整页共享单图 + 绘制期按实时屏幕坐标采样」，从根消除材质跳变；阅读页顶栏接入悬浮圆角 chrome，状态栏图标极性跟随正文。**特性 + 修复 → minor+0.1。**

### 新功能

- **阅读页顶栏接入悬浮圆角 chrome**：`ReadMenu` 顶部菜单跟随 `TopBarChromeSpec`（圆角半径 + h/v 三向内边距），悬浮态用圆角 Surface 卡片包住标题栏+操作栏、去各自边框并加分隔线；玻璃矩形 `extendBottom=false` 严格贴合面板边界、不因圆角下推。`LiquidGlassSpec.glassPanelRect` 新增可选 `extendBottom`（默认 true 保持既有行为），`configSignature` 驱动 chrome 重算、圆角在定尺寸后再施加避免首帧胶囊闪烁。
- **状态栏图标极性跟正文走**：新增纯函数 `resolveReadMenuStatusBarLight`——悬浮态状态栏透出正文，图标极性跟正文走（普通书取 `pageStatusIconDark`，EPUB 星空模板强制浅色图标、其余跟随）；非悬浮保持原逻辑逐值不变。`BaseReadBookActivity` 两处 `setLightStatusBar` 收口到该函数。

### 重构 / 修复

- **详情页玻璃底图整页共享单图（从根消除材质跳变）**：废弃「7 张卡片各自 `captureBackdropSnapshot` + 后台 `stackBlurSoftware` 裁剪」管线；Glide 投递终图后 `renderDrawableToBackdropBitmap` 生成单张 1/3 全屏底图整页共享，`draw()` 时按宿主实时屏幕坐标经 `rowSampleTransform` 映射采样域 + GPU 硬件模糊，底图不再依赖 `bg_book` 布局/placeholder 状态，材质=f(路径) 与时机彻底解耦。同一能力单一实现（R2）：采样映射复用 `RowGlassLiquidSpec.rowSampleTransform`、模糊半径复用 `exploreHardwareBlurPx`、shader 仍唯一 `RowGlassLiquidRenderer`、材质参数唯一 `GlassMaterialPreset`，删除 `backdropCropParamsValid`/`normalizePagerHorizontalOffset` 等旧纯函数与后台裁剪协程。`GlassLiquidBackdropDrawable.backdrop` 改 var + `updateBackdrop` 原地换图不重建，签名判重（玻璃配置+顶栏配置+两半径）避免幂等重铺，`vwBg` 注册滚动监听刷新可见卡片采样坐标。
- **详情页卡片材质确定性收敛**：新增 `isBookInfoBgLoading`/`bookInfoBackdropFacesApplied`，终图异步加载期间禁对 `bg_book` 截图（避免把 thumbnail 占位封面色烧进卡片材质），加载失败/成功/无图/EInk 各路径均复位；重铺时机移到 `bookInfoPager.doOnLayout` 之后确保卡片挂载并测量；顶栏玻璃面几何走 chrome 单一真相源（新增 `TitleBar.applyPageOwnedSurface` 唯一写者，修「悬浮内缩了却不是圆角」双写，自动入口对已接管顶栏整体让位消除每帧 resume 你铺我撕循环）；`loadBlur` 加 `dontAnimate` 使投递即终态、消除 crossfade 竞速跳变；删零调用点 `bookInfoComposeGlassAlpha`/`bookInfoComposeGlassStroke` 统一到 `bookInfoComposeCardAlpha`/`CardStroke`。
- **CLEAR 档一致性**：Compose 详情页卡面 alpha 与描边同 CLASSIC 路径口径（`CLEAR_SURFACE_ALPHA=0.86` + 描边），glass 配置签名变更触发重算。

### 单测

新增 `ReadMenuStatusBarTest`（3 例）、`computeCenterCropBounds` 真值表、`pageOwnedTitleBarRadius`/`backdropCropParamsValid`/`bookInfoComposeCardAlpha+Stroke` 用例；compileAppDebugKotlin 全量重编通过，相关单测全绿，`check_glass_governance.py` / `check_settings_mapping.py` 均 PASS。

## 1.31.1 版（2026-11-18）

本版新增「悬浮圆角顶栏」（顶栏包 opt-in，存量视觉零变化），并把玻璃材质从旧手绘软件管线彻底收拢为 AGSL 单管线；同时补上手动备份完成提醒、若干页面玻璃化收口，并把一个月复盘沉淀的位运算反模式做成 CI 硬门禁。**特性 + 修复 → minor+0.1。**

### 新功能

- **悬浮圆角顶栏（floating chrome）**：顶栏包新增独立布尔 `floatingChrome`（禁止由 `cornerScale>0` 反推——直角档是用户主动选择；存量包缺字段默认 false、视觉零变化，包作者 opt-in）。新增 `TopBarChromeSpec` 纯函数几何层——半径只来自 `config.cornerScale`（钳制到半高避免变胶囊）、悬浮态只来自 `config.floatingChrome`，二者互不反推，并从半径纯推导悬浮卡片三向内边距（左右/底 0.6×半径、顶 0.5×半径，不新增 dimens）。`TitleBar`/`MainTopBarView` 接线悬浮卡片表面与系统栏 inset 重算，新增 `titleBarChromeSurface` 纯决策（GLASS/PACKAGE/LEGACY 三态，非悬浮逐字节回归历史行为）与签名（含半径与悬浮态，修 KEEP 命中旧半径 drawable）。设置页加「悬浮圆角顶栏」开关（中英文案），半径进玻璃签名。
- **手动备份完成提醒**：设置页手动备份成功/失败按「用户是否离开」分流——前台弹对话框、后台发通知（`NotificationId.BackupComplete`，autoCancel 自动消失），明确只服务手动触发、不打扰自动备份；不前台保活（进程被回收则中断，边界已注）。

### 修复 / 收口

- **玻璃材质收拢为 AGSL 单管线**：删除旧手绘磨砂管线 `GlassFrostDrawable`/`GlassFrostSpec`（及 `GlassFrostSpecTest`），仅保留仍被阅读设置弹窗/界面弹层/书籍详情页取壳层色的纯函数 `glassFrostSurfaceRgb` 到新文件 `GlassSurfacePalette`；`GlassLiquidBackdropDrawable` 收口。杜绝「同一能力两套实现只改其一」。
- **页面玻璃化收口**：`SourceLoginDialog` 背景/控件改 `GlassSurface.dialogBackground` + 主题描边；`BookSourceEditActivity`/`RssSourceEditActivity` 书源编辑页 tab 布局、适配器和 `TextInputLayout` 接统一边框口径；`MoreConfigDialog`、`AppManagementScaffold`、`BookInfoBackdropSurface` 同步收口。
- **CI 玻璃治理门禁**：新增 `tools/check_glass_governance.py`，拦「带 alpha 的十六进制常量再 `shl 24`」反模式（曾让全 App 软件玻璃静默失效一个月、模糊位图 alpha 恒 0），接入 `.github/workflows/verify.yml`；并新增 `docs/change-safety.md`（一个月返工复盘的可执行改动清单，对应项目级 change-safety 技能）。

### 单测

新增 `TopBarChromeSpecTest`（14 例）、`TitleBarChromeSurfaceTest`（7 例）、`TopBarConfigFloatingChromePersistenceTest`（3 例）；`check_glass_governance.py`、`check_settings_mapping.py` 均 PASS。

## 1.30.2 版（2026-11-17）

本版聚焦三处「静默丢数据 / 状态栏」修复与一处仓库治理：备份端补齐 UI 美术资产包导出（修复换机时主题包/图标包/顶栏包/封面集合静默丢失），修复「内容被铺进状态栏」的全局根因（新增全局「覆盖状态栏」开关），冻结废弃的 v5 分支以确立 main 唯一主线。

### 修复

- **备份端补齐 UI 美术资产包导出**：历史上备份端从未导出主题包/底栏图标包/顶栏包/封面集合，而恢复端 `Restore.restoreThemePackages`/`restoreNavigationIcons`/`restoreTopBarPackages`/`restoreCoverCollections` 早已实现还原，换机时只能靠云同步兜底（默认关闭），导致用户自定义的美术资产静默丢失。新增纯逻辑 `UiPackageBackup`（单一真相源目录名常量 + `dirVisible` 过滤临时/缓存/隐藏/内置包 + `copyVisiblePackages` 复制），`Backup.exportVisualResourcePackages` 与 zip 打包白名单一并补齐这四类目录，备份自包含；`Restore`/`RestoreSnapshot` 改引同一常量，杜绝「备份写 A 目录、恢复读 B 目录」。
- **修复「内容被铺进状态栏」全局根因**：`fullScreen()` 旧实现同时打开 `setDecorFitsSystemWindows(true)` 又设 `LAYOUT_FULLSCREEN`，互相覆盖导致内容是否铺进状态栏因机型/API 而异。现改为由全局开关 `overlapStatusBar`（覆盖状态栏）单点决定，`decorFit` 与 `LAYOUT_FULLSCREEN` 严格同向；新增 `Activity.applyGlobalStatusBarInset()` 应对 targetSdk 36 / Android 15+ 强制 edge-to-edge（content 加状态栏高度 topPadding + 扣掉继续下发的 top inset + decor 顶层铺等高实色 backdrop）；`setStatusBarColorAuto` 不再按 `fullScreen` 分叉取半透明 `status_bar_bag`，壁纸不再透进状态栏。沉浸式页面（阅读器正文、EPUB 全屏预览）通过 `applyGlobalStatusBarInsetEnabled=false` 自管，避免打架。

### 其它

- **仓库治理**：确立 main 唯一主线并冻结 v5 分支——v5 于 10-16（`876e8781e`）停止更新、不合并不发版仅归档，记录 versionCode 与 v5 脱钩；删除指向已失效上游的 `stale.yml` 与只构建废弃分支的 CircleCI 配置。
- **工具**：新增 `tools/architecture_guide.py` 从源码实时生成新人导读（顶层枢纽类/策略类索引/术语映射/隐式契约注释锚点，只读零依赖、不落盘不腐烂），README「使用文档」段加用法；`.gitignore` 排除 `/output/`。

### 单测

新增 `UiPackageBackupTest`（5 例，锁目录名对称性与 `dirVisible` 过滤真值表）；`tools/check_settings_mapping.py` 仍 PASS。

## 1.30.1 版（2026-11-16）

本版在 1.29.1 的「全 App 玻璃材质接入」基础上继续收口：材质样式新增「透明无玻璃（clear）」第四档，把磨砂与液态玻璃抽成可复用的 drawable 基础设施，并把书籍详情页接入同一套壁纸域玻璃管线；同时修正搜索栏与 RSS 收藏分组菜单的两处收口。底层四档降级仍由同一管线单点决定，仅新增 1 个与渲染解耦的展示状态键。

### 新功能

- **材质样式新增「透明无玻璃」档**：`GlassMaterialPreset` 四档从 `solid / glass / frosted` 扩为 `solid / clear / glass / frosted`。`clear` 取主题包表面色 + 固定 `CLEAR_SURFACE_ALPHA=0.86` 的半透明层——能透出背后内容，但不模糊、不折射、无色散，且不受玻璃强度/墨水屏/低内存影响；替换原「无玻璃」语义为「不透明无玻璃」，字符串/预览同步。
- **磨砂与液态玻璃 drawable 化**：新增 `GlassFrostSpec`（纯函数，从 `GlassMaterialPreset.Params` 算壳层起止/中心/边缘 alpha 与色散强度、表面色、边缘内缩/宽度）、`GlassFrostDrawable`（软件磨砂底图 + 壳渐变 + 边缘高光，支持 outline 圆角裁剪）与 `GlassLiquidBackdropDrawable`（液态玻璃底图 + 壳渐变），把材质从「内联在具体宿主里」收拢为共享 drawable，供后续表面复用。
- **书籍详情页玻璃**：`BookInfoActivity` 新增 `BookInfoBackdropSurface`（封面底图采集与降采样、`panelBackground`/`actionBackground`/`titleBarBackground`/`readButtonBackground`/`sectionBackground` 五类背景、对比度与按钮文字色纯函数）与 `BookInfoComposeGlass`（Compose 侧玻璃 alpha/描边判定）；标题栏、阅读按钮、分区卡等按「背景图可用且玻璃启用」口径接壁纸域玻璃，无背景图/墨水屏回落实底。
- **搜索栏收口**：`SearchView` 玻璃背景改用 `wallpaperGlassSignature` 签名缓存、`glassDomain` 显式声明采样域（`applyGlassDomain(WALLPAPER)` 才走玻璃）；clear 档铺主题表面色半透明壳、无玻璃档先判否回实底药丸，不再误拿管线产物。
- **RSS 收藏分组菜单改 `ModernActionPopup`**：`RssFavoritesActivity` 的「分组」菜单从平台子菜单改走 `ModernActionPopup`（玻璃相位），与全 App 浮层口径一致。

### 修复

- **预设/自定义误判**：设置页「材质样式」胶囊此前用「当前强度 == 预设固定值」反推是否仍显示已选预设，但两个全局强度键会被底栏主题包在启动时用 `config.opacity` 覆盖（真机实测 70→60），数值反推必然误判为「自定义」。新增独立状态键 `glassPresetMatched`（选档置 true、手动拖滑杆置 false），判定与可被外部覆盖的数值彻底解耦；渲染仍读被覆盖后的值，效果不变。

### 实现要点

- 材质/四档降级/描边/采样坐标沿用底层管线，无第二套参数；仅新增 1 个展示状态偏好键 `glassPresetMatched`，`tools/check_settings_mapping.py` 仍 PASS。

### 单测

新增 `BookInfoBackdropSurfaceTest`（13 例）、`GlassFrostSpecTest`（8 例）、`BookInfoComposeGlassTest`（6 例）、`ReaderPanelGlassTest`（2 例）；`LiquidGlassSpecTest`/`GlassSurfaceModeTest`/`ExploreGlassHardwareBlurTest` 共 +4 例；glass+widget 单测全绿。

## 1.29.1 版（2026-11-12）

本版将全 App 玻璃材质接入从「已有宿主」继续深化到首页模块、设置配置页、RSS、阅读页更多设置对话框、缓存管理与书签页、书架等面，并把「顶栏自动玻璃化」「弹层/首页重铺」「签名驱动重铺」做成通用机制，底层材质与四档降级仍由同一管线单点决定，**不新增任何偏好键**。逐项方案与偏差见 `docs/glass-appwide-adoption-plan.md`。

### 新功能

- **首页模块玻璃 + 重铺机制**：`HomepageAdapter`/`HomepageBooksAdapter`/`HomepageGridRankingPagerAdapter`（榜单/排行等模块）各卡片与模块壳接壁纸域玻璃；新增「重铺（resurface）」机制——壁纸/档位/强度变化且页面可见时按签名增量重铺（不重建宿主），由 `HomepageResurfaceWiring`/`HomepageGlassResurface` 锁定装配与重铺时机，避免列表滚动期逐帧重绘。`HomepageModuleManageSheet` 模块管理页同步接入。
- **设置/配置页根背景透壁纸**：`AppearanceKitActivity`（外观套件管理）、`ThemeManageActivity`、`BookInfoManageScreen`、`CoverCollectionManageScreen`、`BubbleManageScreen`、`LibraryContainerManageScreen`、`RelaySettingsActivity`、`S3ContainerManageScreen`、`AdvancedTipManageScreen`、`AdvancedTitleManageScreen`、`ComposeSettingFragment`、`SettingSpecScreen`、`CoverHtmlActivity` 等——这些页根布局透出壁纸、分区卡与顶栏按「页面背后真是壁纸」口径接 `GlassPanel(WALLPAPER)`；无背景图/墨水屏保持原观感，复用 P5 的 `GlassSurfaceCard`/`dialogGlassAllowed` 同源判定。
- **RSS 标签与文章行玻璃**：新增 `RssTabsGlass`（分类标签条壁纸域玻璃，纯函数 `tabsGlassRelayoutRequired` 锁重铺时机）；`BaseRssArticlesAdapter`/`BaseRssArticlesAdapterRowScope` 文章行按可见行走逐行玻璃（与发现页书源名行同源 drawable），`RssArticlesAdapter3`、排序/管理页 `RssSortActivity` 一并接入。
- **阅读页「更多设置」对话框玻璃**：`MoreConfigDialog` 整体玻璃化（`ReaderDialogWindow` 提供对话框窗口级玻璃背景与让位），与 P5 弹窗统一宿主同一口径。
- **缓存管理与书签页卡片玻璃**：`CacheManageScreen`/`CacheBookCard`/`BookCacheExportScreen`（缓存管理）、`AllBookmarkScreen`（书签页）按 `GlassSurfaceCard` 接玻璃；命中玻璃用 `GlassPanel` 垫底、卡片填充让位透明，未命中原样实底。
- **书架玻璃**：`BooksFragment`/`BookshelfFragment2`/`BookshelfComposeItems`/`BookshelfTagManageScreen` 书架列表与标签管理接壁纸域玻璃（封面卡片行因解码成本仍不逐行玻璃化，与历史口径一致）。
- **顶栏自动玻璃化收口**：`TitleBar` 把 P5 的显式 opt-in 提升为「透明档 + 非墨水屏 + 页面确有可用背景图 + 祖先非不透明」自动判定（保留调用点自声明语义），新增纯函数与 30 例单测锁自动玻璃/回退/让位优先级真值表。
- **弹层重铺与收口**：`ModernActionPopup` 新增重铺/释放路径（面板 `GONE`/关闭期间不绘制不采样），与 P4 面板玻璃口径统一。

### 修复

- **重铺时机与回退**：壁纸/档位切换时玻璃按签名增量重铺而非重建；`TitleBarGlassRollback`/`GlassSurfaceTrackingRelease` 锁定关闭/切页/无可用源时的回退与位置追踪器释放（避免收起后仍在每帧录制整页）。
- **让位优先级**：`TitleBarGlassYieldPrecedence`/`GlassSurfaceMode` 锁定玻璃激活与面板让出实底的优先级（玻璃未量到有效尺寸/未激活时面板保持实底，杜绝透明空面板）。
- **StackBlur 透明通道**：`StackBlurAlphaTest` 锁 StackBlur 在带 alpha 位图上的透明通道处理（修复低内存/墨水屏回退路径上的潜在色偏）。

### 实现要点

- **签名驱动重铺**：`GlassViewBackground`（新）提供 `View.applyWallpaperGlassBackground` 扩展与 `glassSignatureWithWallpaper`/`wallpaperGlassSignature` 纯函数，把「壁纸是否可用 + 档位签名」编码进 drawable 身份，窗口重新可见/档位变化仅重绑不重建。
- 材质/四档降级/描边/采样坐标全部沿用底层管线，无第二套参数；不新增任何偏好键。

### 单测

新增 11 个纯 JVM 测试文件 + homepage/rss 两个测试目录共约 104 例（`GlassAvailabilitySignal`/`GlassPanelKey`/`GlassSignatureWithWallpaper`/`GlassSurfaceMode`/`GlassSurfaceTrackingPath`/`GlassSurfaceTrackingRelease`/`GlassViewBackground`/`TitleBarAutoGlass`/`TitleBarGlassRollback`/`TitleBarGlassYieldPrecedence`/`StackBlurAlpha` + `HomepageBooksCardSurface`/`HomepageGlassResurface`/`HomepageResurfaceWiring`/`RssTabsGlass`/`BaseRssArticlesAdapterRowScope`），`LiquidGlassSpecTest` 增 3 例；glass+widget+homepage+rss 单测全绿；`tools/check_settings_mapping.py` 仍 PASS（零新增偏好键）。

## 1.28.1 版（2026-11-11）

本版完成全 App 玻璃材质接入的 **P5** 阶段：把壁纸域玻璃从「已有宿主」扩展到设置/About 根背景与分区卡、`ConfigActivity` 顶栏、目录页（搜索框/三标签/底部跳转条/空状态卡/章节行）、共享 `TitleBar` 显式 opt-in（17 个二级页调用点）、页面内卡片壳 `GlassSurfaceCard`、Compose 弹窗统一宿主 `AppDialogFrame`（46 点）与 View 弹窗入口（`BaseDialogFragment`/`AndroidAlertBuilder`）、独立卡片式弹窗，以及 `AppManagementCard` 玻璃分支接管管理列表行。底层材质与四档降级仍由同一管线单点决定，**不新增任何偏好键**。逐项方案与偏差见 `docs/glass-appwide-adoption-plan.md`。

### 新功能

- **设置/About 根背景透壁纸 + 分区卡/顶栏玻璃**：`SettingSpecScreen` 全部分区卡、`FileManageScreen` 页根 + 顶栏、`ReadRecord` 等 About 页改 `glassPageBackgroundColor` 透出壁纸（背景图可用且非墨水屏时），无背景图/墨水屏保持原观感。
- **`ConfigActivity` 顶栏（`ConfigTopBar`）**：所有 `ComposeSettingFragment` 二级页共用，程序化根布局无背景、顶栏背后即壁纸，按**壁纸域**接 `GlassPanel(WALLPAPER, 圆角 0)`（贴边矩形避免顶部缺口），判定 `rememberHasUsableBgImage() && !isEInkMode`，一处改动覆盖约 20 个二级页。
- **目录页 `TocComposeScreen`**：浮于章节列表之上的搜索框/三标签/底部跳转条/空状态卡统一接壁纸域玻璃；新增页面局部 helper `TocGlassSurface`（不改共享 `AppManagementCard`，保持爆炸半径最小）；章节行用圆角 0 的玻璃替原半透明行底、书签行走 `AppManagementCard(glassSurface = 签名 != null)`。
- **共享 `TitleBar` 显式 opt-in `applyWallpaperGlass()`**：仅当顶栏处于透明档（`!opaque && context.transparentNavBar`）、非墨水屏、页面确有可用背景图时，把背景换成 `GlassSurface.panelBackground(this, WALLPAPER, 0f)`；判定抽成纯函数 `titleBarWantsWallpaperGlass`，5 例 JVM 单测锁定真值表。**17 个调用点**：首批 4（搜索内容/全库搜索/所有书签/阅读记录），第五批 13（缓存管理/缓存章节/缓存导出/导入书籍基类/书架收藏/规则回收站/RSS 收藏/RSS 文章/高亮规则/阅读器资源/AI 图库/发现查看更多/年度报告）。不做全局 TitleBar 改造（62 个布局引用，背景非壁纸页过多，显式 opt-in 让调用点自声明）。
- **页面内卡片壳 `GlassSurfaceCard`**：命中玻璃时用 `GlassPanel` 垫底、`LegadoMiuixCard` 填充让位透明；未命中时原样铺实底卡。只声明采样方式（页面卡片按根视图对齐、对话框按屏幕对齐）。落点：阅读记录 4 张统计小卡 + 6 个面板、搜索输入帮助卡、规则回收站条目卡、书架标签管理卡。
- **弹窗/浮层玻璃化**：`AppDialogFrame`（46 调用点）整体玻璃化（`GlassPanel(WALLPAPER, screenAligned = true)` 垫底、卡片填充与 14dp 阴影让位、按面板圆角裁剪）；View 弹窗两处统一入口——`BaseDialogFragment` 窗口背景改 `GlassSurface.dialogBackground(view)`、`AndroidAlertBuilder` 两处 `setBackgroundDrawable` 改走 `decorView` 采样；独立卡片式弹窗 `WaitDialog`/`BackupProgressDialog`/`NumberPickerDialog`/`SourceSelectDialog`/`BookshelfConfigDialog` 改 `GlassSurfaceCard(screenAligned = true)`。判定 `dialogGlassAllowed`，阅读页/书籍详情等壁纸不可见页弹窗保持实底。
- **管理列表行玻璃（范围修正）**：按用户要求推翻第六批「长列表逐行 AndroidView 违反性能边界」的排除——`AppManagementCard`/`AppManagementListRow` 新增 `glassSurface`（默认 true）与 `glassSignature`，签名由 `AppManagementScaffold` 按页提供一次（行卡片只读不算，不新增偏好监听）；卡片走 `GlassPanel(requireWallpaperHost = true)` 同一份「页面背后真是壁纸」口径。自动覆盖书源/订阅源/订阅规则/替换规则/词典/TXT 目录规则/定时任务/书架标签管理。保持实底：弹窗内卡片、未提供签名的设置资源列表页（主题包/气泡/封面/存储/AI 提供商/分享模板/顶栏方案）。

### 修复

- **采样前提误接防护**：`GlassSurface` 新增 `dialogGlassAllowed`/`pageGlassAllowed` 同源判定，采样前提上提为 `BaseActivity.showsWallpaperBehindContent`（与 `applyRootBackgroundPolicy` 同源）；音频播放/视频播放/书籍详情三页自铺不透明内容、覆盖为 false，避免从这些页弹出的对话框/卡片采到用户看不见的壁纸（错误管线）。
- **目录章节行视觉**：圆角 0 玻璃替原半透明行底，逐行采样同一张壁纸视觉上等价于整片玻璃，保持行几何与吸顶卷标题不变；当前章/按压高亮仍叠在玻璃之上。

### 实现要点

- **阴影让位纪律延续（第八轮定稿）**：`AppDialogFrame` 卡片 `shadowElevation` 14dp 会绕玻璃外缘画黑边 → 玻璃激活让出底色时阴影归零（与 P3 底部菜单 `glassPanelShadowElevationDp` 同因）。
- **长列表行性能边界**：列表可见行数由组合窗口天然有界（一屏 10–20 行），滚动期每行只做壁纸局部采样与材质绘制，不录制列表子树、不在行内放 `StableLiquidGlassView`。
- 材质/四档降级/描边/采样坐标全部沿用底层管线，无第二套参数；不新增任何偏好键。

### 单测

新增 `TitleBarGlassTest` 5 例（`titleBarWantsWallpaperGlass` 真值表）、`LiquidGlassSpecTest` +2 例；glass + widget 单测全绿；`tools/check_settings_mapping.py` 仍 PASS（零新增偏好键）。真机观感部分已在 vivo V2417A（Android 16）adb 截图核验（目录/配置页顶栏/弹窗/卡片透壁纸），部分（书源管理卡片、列表行滚动、部分顶栏黑色壁纸不明显）待补。

## 1.27.1 版（2026-11-11）

本版完成全 App 玻璃材质接入的 **P3 顶部菜单 + P4 面板与弹层** 阶段：把液态玻璃 / 硬件高斯 / 实底壳四档降级管线从「发现页 + 底栏 + 顶栏」扩展到阅读页（顶/底菜单、搜索菜单、漫画菜单、AI 浮窗与章节摘要浮窗）、订阅页（顶部浮层 + 订阅源卡片 + RSS 阅读标题栏）、共享搜索栏、主界面侧边导航面板、统一弹层宿主 `ModernActionPopup`；内容域复用顶栏同款 `StableLiquidGlassView` + 兄弟子树采样（`selfOrAncestorContains` 守卫），壁纸域复用 `GlassSurface.rowBackground/panelBackground` 同源 drawable；顶栏 `TopBarGlassSpec` 收拢为跨包 `LiquidGlassSpec` 单一来源，**不新增任何偏好键**。逐项方案与偏差见 `docs/glass-appwide-adoption-plan.md`。

### 新功能

- **内容域（兄弟子树采样，API33+ 液态、否则硬件高斯/实底壳）**：阅读页顶部菜单、搜索菜单底部面板、漫画阅读菜单（底部控制条 + 顶部标题栏）、阅读页 AI 浮窗与章节摘要浮窗、订阅页顶部浮层（`RssFragment.MainTopBarView` 补齐同型缺口、Web 渲染模式按无源降级、classic 布局显式解绑）——与发现页行/底栏/顶栏同一 `contentLiquidGlassSpec` 启用判定与材质入口。
- **壁纸域（复用 `GlassSurface` 同源 drawable + `GlassPositionTracker` 绝对坐标对齐）**：订阅源卡片（`RssAdapter.item_rss`，1–3 列宫格/单列列表同套，墨水屏/低内存回退 `bg_ai_surface_panel`）、RSS 阅读页标题栏（`ReadRssActivity`，贴边全宽矩形、无玻璃档/墨水屏早退）。
- **面板整体玻璃化**：`ModernActionPopup`（发现页弹层/各页行菜单统一宿主，一次接入落掉 P4 弹层项；无 scrim 故无补偿层）、主界面侧边导航面板（整体玻璃化 + 0.42 scrim 补偿层，自定义侧边背景图时按 `sidebarGlassSourceAllowed` 否决）。
- **共享搜索栏 `SearchView` 玻璃化**：背景解析收进控件内部（`updateSearchBackground`），显式 `glassDomain`（默认 PANEL、由各宿主 `applyGlassDomain` 声明壁纸域），已接入 RSS/发现/我的/搜索/导入/搜索内容/书架管理/各类调试页等 12+ 宿主；弹窗窗口与已改 Compose 顶栏的源管理页明确排除。
- **架构收口**：`TopBarGlassSpec`/`topBarGlassSpec` 删除，改为跨包 `io.legado.app.ui.glass.LiquidGlassSpec` + `liquidGlassSpec`/`contentLiquidGlassSpec`（启用判定纯函数：无合法源 / API<33 / 低内存 / 墨水屏四项否决、solid 档自身返回 null），顶栏与阅读页菜单共用同一份参数与降级。

### 修复

- **阅读页底部菜单玻璃/磨砂档背景消失（真机）**：玻璃层以 `LayoutParams(0,0)` 加入致父容器测不到尺寸、内部玻璃子 View 停在 0×0 整层空绘制——定位时把 `LayoutParams` 同步为目标尺寸并按 `EXACTLY` 测量一次；面板只在「玻璃已激活且完成一次定位」时让出底色（纯函数 `glassPanelFillYielded`）。
- **阅读页底部菜单导航栏区域（真机，第六轮 e2e 定稿）**：decor 内容被布局在导航栏上方，菜单下方一段永远够不到——玻璃激活且非分屏时窗口切 edge-to-edge（纯函数 `readerGlassMenuWantsE2e` 判定 + 单测），玻璃层与面板延伸到屏底由真实磨砂覆盖；菜单关闭重设旗标与 navColor。
- **「我的」页/全库搜索页错误管线**：原先铺不透明页色盖住壁纸（接玻璃采到看不见的壁纸）→ 背景图可用且非墨水屏时页面背景透明（纯函数 `glassPageBackgroundColor`）。
- **订阅页顶栏缺口**：`MainTopBarView` 同型控件只在书架/发现页接线，订阅页从未接 → 补齐 `fl_rss_content` 兄弟子树采样，Web 渲染/空态/列表切换后重算。

### 实现要点

- 让出底色纪律统一为纯函数 `glassPanelFillYielded`（阅读页菜单/漫画/搜索菜单）/ `sidebarGlassFillYielded`（侧边面板）/ `overlayGlassFillYielded`（弹层）——玻璃层量到有效尺寸面板才转透明，链路失败也不出透明空面板（与 1.25.11 同一失败形态，三处前置拦截）。
- 绑定时机 = 菜单/面板/抽屉可见期（`runMenuIn` 绑定、`runMenuOut`/动画结束解绑、可见性兜底解绑），阅读/漫画过程不付每帧整树录制开销。
- 形状：贴边全宽矩形玻璃 `setCornerRadius(0)`（顶栏/标题栏/面板，避免屏幕顶角挖缺口）；控制条/药丸取控件半径。
- 共享搜索栏 `onLayout` 按 `GlassSurface.configSignature` 缓存 drawable，从设置页返回窗口可见时再比签名重挂，杜绝布局频繁冲掉玻璃。

### 单测

新增 `LiquidGlassSpecTest` 40 例：液态参数换算 / 四项否决 / 面板矩形 / 三处让位纪律 / 侧边资格；与既有玻璃测试合计 159 例全绿。`tools/check_settings_mapping.py` 仍 PASS（零新增偏好键）。

## 1.26.1 版（2026-11-10）

本版把玻璃材质从「发现页专属」升级为**全 App 统一接入**：新增 `ui/glass` 包作为跨页面玻璃入口（显式采样域 + 纯函数判定表），侧边导航面板、阅读页菜单、选择模式底栏、覆盖式弹层等宿主接入同一条「液态 AGSL → 硬件高斯 → 软件模糊 → 实底壳」四级降级管线；同时完成两笔材质口径收拢——四个倍率滑杆（模糊/着色/壳层/描边）改为**全局单一来源**（`GlassMaterialPreset.current()` 同一输出喂给底栏、顶栏、发现页行，不再各宿主各算一份），预设参数按**四条可见维度拉开透明玻璃与磨砂玻璃的差异**（模糊 3–6dp vs 20–32dp、白色着色 0.004–0.014 vs 0.18–0.28、色散 0.24–0.36 vs 0.04–0.08、折射几何高 24–36dp/偏 46–72dp vs 高 12–15dp/偏 20–32dp），旧取值下两档切换真机差异不足的问题就此解决，且不新增任何偏好键。方案全文见 `docs/glass-appwide-adoption-plan.md`。

### 新功能

- **跨页面玻璃入口 `ui/glass` 包**：`GlassSamplingDomain`（WALLPAPER / PANEL / CONTENT，调用方显式声明宿主视觉后方是什么）→ `glassBackdropSource` 纯函数表（壁纸域 → 壁纸位图 drawable；面板域 → 保持实底壳；内容域 → 兄弟子树采样），结构上堵死「面板内折射用户看不见的壁纸」「行内录制 View 子树」两类错误管线。`GlassSurface` 提供 `panelBackground` 等 drawable 入口（非壁纸域返回 null），`GlassPanel` 提供 Compose `AndroidView` 桥（签名含材质 signature + 采样域 + 圆角）。
- **接入点**：主界面侧边导航面板（液态玻璃 + 描边，自定义侧边背景图时自动不接）、阅读页菜单顶部 / 底部玻璃（`StableLiquidGlassView` 兄弟子树采样，显式测量纪律 + 让位判定）、`ModernActionPopup` 覆盖式弹层（玻璃层后挂、尺寸回填后才让底色）、书架选择模式 `SelectActionBar`（壁纸域 drawable）、书库搜索页 / 「我的」页 / 设置规格页等 Compose 页面根背景（背景图可用时透出壁纸层，玻璃采样源才真实）。
- **设置页实时预览**：`ExploreGlassConfigFragment` 新增预览面板——壁纸底上并排放一条书源名行与一颗底栏药丸，两块玻璃走与生产完全相同的入口与降级判定（`ExploreGlassPreviewPipeline` 纯函数逐条同源于 `ExploreGlassBackdrop.glassDrawable()`），拖任何滑杆即时重建；材质参数以十进制明细列出。预设选择改为「坐标化」：选中某档即把该档参数回写进各倍率键，偏离后自动显示「自定义」。
- **重置范围归位**：设置页「重置发现页玻璃」只清发现页自己的键 + 底栏两个强度键（本版起强度已收拢为全局口径），不再误清其他页面偏好。

### 修复

- **`RowGlassLiquidRenderer.ensureNodePosition`**：`beginRecording` 不设置 RenderNode 包围盒，空包围盒下 `drawRenderNode` 静默不画——本版补上节点尺寸定位，液态行首帧即正确出图。
- **发现页行滚动错位**：RecyclerView 的 change 动画用 translation 移动 item，不触发 layout / scroll 回调，玻璃行背景会与壁纸错位；新增 `GlassPositionTracker` 在 `OnPreDrawListener` 逐帧比对屏幕坐标，位置变化即让玻璃层重采样。
- **Android 5.x 崩溃（P1）**：`MainActivity` 侧边导航玻璃两处 `View.setForeground` 调用（API 23+）无 SDK 守卫，minSdk 21 上切页即 `NoSuchMethodError`；两处均已加 `Build.VERSION.SDK_INT >= M` 守卫（描边只在玻璃激活即 API 33+ 时设置，低版本跳过清理即可）。

### 实现要点

- 材质唯一来源仍是 `GlassMaterialPreset`：新增 `MAX_TINT_ALPHA / MAX_SHELL_ALPHA / MAX_STROKE_ALPHA` 上限收进 `scaled()`、`solidSurfaceFillColor` / `solidShellStroke` 实底壳兜底纯函数、`DEFAULT_FROSTED_LEVEL=70 / DEFAULT_LIQUID_LEVEL=68` 默认档。
- 让位纪律三处统一为纯函数：`glassPanelFillYielded`（阅读页菜单）/ `sidebarGlassFillYielded`（侧边面板）/ `overlayGlassFillYielded`（弹层）——玻璃层拿到有效几何前不透明面板不让底色，杜绝「透明空面板一帧闪现」（1.25.11 菜单背景消失的同类形态在三个接入点全部前置拦截）。
- `LiquidGlassSpec` / `contentLiquidGlassSpec` 把内容域液态启用判定（无采样源 / API < 33 / 低内存 / 墨水屏四项否决）与像素换算收拢为纯函数，四个接入点不再各抄一份。

### 单测

新增 4 个纯 JVM 测试文件：`GlassSamplingDomainTest`（采样域 → 来源映射表）、`GlassSurfaceAvailabilityTest`（入口可用性判定含设备降级顺序）、`LiquidGlassSpecTest`（液态参数换算 / 四项否决 / 面板矩形 / 三处让位纪律 / 侧边资格）、`ExploreGlassPreviewPipelineTest`（预览管线判定与生产降级矩阵同源）；与既有玻璃测试（`RowGlassLiquidSpecTest` 等改造后）合计 119 例全绿。移除随 rim 叠加层一并退役的 `RowRimSpectrum` 及其测试。

## 1.25.11 版（2026-11-09）

本版修复 1.25.10 发现页书源名行液态玻璃「同一档参数却比底栏更白、更厚」的观感不一致。根因有两处：着色器 tint 被钉成 0、改由行内额外 `tintPaint` 层负责并叠加行可见度增益（等于双重上色）；采样源用已预模糊的 `blurred` 位图，GPU 不再模糊，但主题背景模糊偏好仍会二次作用（等于双重模糊）。本版让液态路径与底栏逐层 1:1：着色器负责 tint、GPU 高斯负责模糊、tint/rim/A1 叠加层在液态成功时全部让位。静态降级管线（API < 33）保持原样，行可见度标定只服务于它。

### 修复

- **tint 交还给着色器**：`RowGlassLiquidUniforms` 新增 `tintAlpha`，取 `RowGlassLiquidStyle.tintAlpha`（= 该档预设 `tintAlpha` 经 tint 滑杆缩放），与底栏 `StableLiquidGlassView` 同口径；`ROW_LIQUID_TINT_ALPHA` 常量删除。液态成功时不再绘制行内 `tintPaint` 层，消除双重上色。
- **模糊改为 GPU 真高斯，与底栏同一条链路**：采样源改用未预模糊的 `GlassBackdrop.raw`，`RenderEffect` 改为 `createChainEffect(createRuntimeShaderEffect(...), createBlurEffect(...))`（先着色器、后模糊，与底层库顺序一致），sigma = 该档 `blurDp × density`，上限沿用 `HARDWARE_BLUR_MAX_PX`；raw 不可用时退回 `blurred` 并令 sigma = 0，避免双重模糊。effect 以「shader 实例 + 位图 + sigma（0.01 容差）」为缓存键，静止帧只重录一条 `drawRect`。
- **叠加层按路径让位**：新增纯函数 `rowGlassOverlayPlan(liquidDrewGlass, pseudoLiquidEnabled)`——液态成功时 tint / rim / A1 拟液态三层全部不画（画面 = 着色器含 tint + shell 渐变 + 描边，与底栏逐层一致）；未成功时三层按原静态逻辑兜底。shell 三色与描边 alpha 同样按路径取值（液态取 `liquidStyle`，静态取行标定后的 `render`），`shellShader` 缓存键纳入三色 alpha，描边每帧重设并记入 `activeStrokeAlpha` 供 `setAlpha` 联动。

### 实现要点

- 新增 `RowGlassLiquidStyle` 与纯函数 `rowGlassLiquidStyle(material, blur/tint/shell/strokePercent)`：只做「预设 × 四倍率滑杆」，**不乘** `ROW_TINT_GAIN / ROW_SHELL_GAIN / ROW_RIM_GAIN`（这些增益仅属于静态降级管线），滑杆为 100 时与底栏逐值相等；描边上限 `ROW_LIQUID_MAX_STROKE = 0.42`，与底栏 `shellAlphas().stroke` 的既有上限一致。
- `GlassMaterialPreset` 新增纯函数 `scalePercent(base, percent)`（0–200 钳制）与 `scaled(params, ...)`；`scaledGlassParam` 改为委托 `scalePercent`，缩放口径收拢为单一来源。
- `rowLiquidUniforms` 入参由 `Params` 改为 `RowGlassLiquidStyle`，圆角额外钳到行高一半（与 `StableLiquidGlassView.effectiveShaderCornerRadius` 同口径）；`offset` 与材质量（tint / 色散 / 对比度 / 白点 / 色度）统一在 `applyUniforms` 写入，uniform 签名纳入 `tintAlpha`。
- 渲染器不再自行持有材质量；`ensureShader` 只建 shader 与内容 `BitmapShader`，effect 由 `ensureEffect` 独立维护，换 shader 时明确失效。

### 单测

`RowGlassLiquidSpecTest` 27 → 32 例：新增默认滑杆下液态口径与预设 9 项逐值 1:1、四个滑杆只缩放各自维度（色散/折射几何不参与）、描边上限 0.42、圆角钳到行高一半、签名随 tint 变化、液态成功时三层让位/失败时保留。新增 `GlassSurfaceScaleTest` 5 例：100% 恒等、各维度独立缩放、0% 关闭、越界钳制、`scalePercent` 契约。

## 1.25.10 版（2026-11-07）

本版把**发现页书源名行接入液态玻璃观感**，并首次**真正启用顶栏液态玻璃**。

需要明确交代一句：**1.25.9 已回退 1.25.8 的行内液态管线**（1.25.8 把 `StableLiquidGlassView` 用在 `RecyclerView` 的 item 里，采样源是列表自身，导致切到发现页即 native 闪退），**本版是重新设计的安全方案**，不是把 1.25.8 拿回来：新的行内管线**完全不使用底层库的 Java 宿主**（不 `bind`、不 `beginRecording` 任何 `View`），只复用它的 AGSL 着色器源码（MIT），采样源是**一张已经算好的降采样壁纸位图**。录制的内容永远只有「我们自己画的一条 `drawRect`」，1.25.8 的崩溃路径在结构上不存在。

### 新功能

- **发现页书源名行接入液态玻璃观感（API 33+，真折射 + 色散）**：从依赖 `com.qmdeve.liquidglass:core:1.0.3` 的 AAR 内复制 AGSL 到 `app/src/main/res/raw/glass_row_liquid.agsl`（**保留上游 MIT 版权头并追加本项目改动说明**，着色器数学逐字节未改；来源与许可见 `docs/third-party/AndroidLiquidGlassView-MIT.md`），由新增的 `RowGlassLiquidRenderer` 通过 `RuntimeShader` + `RenderEffect.createRuntimeShaderEffect` 自行驱动：内容源是仓库里早就存在的降采样壁纸位图 `GlassBackdrop.blurred`（IO 线程构建、按 key 缓存，**不新增任何 Bitmap、不做 GPU→CPU 回读、不每帧 upload**），按行在窗口中的位置平移采样矩阵。玻璃层之外的 tint / shell 三色渐变 / rim 边光 / 描边**一行未改**，只在 `FrostedGlassDrawable.draw()` 里替换了「画玻璃层」那一笔。
- **折射强度按行高标定（不沿用底栏全参数）**：底栏是一条 56dp 高的 pill，预设 `refractionHeightDp=22~34dp` 约等于半高；行只有 ~32-40dp 高，直接套用会让 `-sd < refractionHeight` 恒成立、整行落进 7-taps 折射带（表现为整行被拉花 + 满负荷取样）。新增纯函数 `rowRefractionBandPx`（`min(预设, 0.42×行高)`，0.42 与 `StableLiquidGlassView.effectiveRefractionHeight` 的 pixelSafePill 口径一致）与 `rowRefractionAmountPx`（`≤ 1.6×带宽`），`cornerRadii` / `depthEffect=0.3` / `chromaMultiplier=1` / `contrast=0` / `whitePoint=0` 与底栏逐值对齐；**着色器的 tintAlpha 恒传 0**（白色着色仍由既有 `tintPaint` 层负责，避免双重上色）。
- **拟液态兜底（方案 A1，只在本行没走成 A2 时叠加）**：新增纯函数 `RowRimSpectrum` / `rowChromaEdgeColors`，在既有 rim 层之上**叠加**顶部高光带、底部厚度内阴影与两侧色散彩边（亚像素错位 ≤ 1px，颜色由全局描边色做饱和度/亮度偏移得出，浅色/深色主题下都不过曝）。叠加强度只由预设的 `dispersion` 派生，因此透明玻璃档明显强于磨砂档，**没有引入第二套档位系数表**，既有模糊公式与 `ROW_*GAIN` 口径零改动。适用场景是「API < 33」与「A2 当帧不可用/失败」；API 33+ 且 A2 成功的行不叠 A1（否则会比底栏更重，也观察不到纯 A2 效果）。
- **顶栏液态玻璃启用**：`MainTopBarView.setBackdropBlur` 在 1.25.7 就已参数化，但两个宿主一直传 `null`（玻璃层恒 `GONE`）。本版在**覆盖式布局**下真正启用：发现页传 `fl_discover_books`、书架页传 `view_pager_bookshelf`。⚠ 关键约束：**采样源必须是顶栏的兄弟子树**——顶栏在 `content_container → view_pager_main → fragment_explore → ll_modern_discovery` 之内，把这些祖先（包括文档里一度写过的 `swipe_refresh_layout`，`top_bar` 也在它内部）当采样源会复现 1.25.8 的同类 native 崩溃；`setBackdropBlur` 内用 `LiquidGlassSourceGuard.selfOrAncestorContains` 同一份守卫再拦一次（纵深防御），非法源直接按 `null` 处理。classic 布局与 API < 33 保持 `null`（非覆盖布局兜底，观感不变）。

### 降级与回滚

- **四级降级矩阵**（纯函数 `rowLiquidCapability` / `rowLiquidDrawableNow`，逐条单测覆盖）：`SDK<33` → A1 静态管线；用户关掉「全局毛玻璃效果 → 硬件模糊」→ 静态管线；墨水屏 / 低内存 / 强度 0 → 与既有判定一致；**非硬件加速 Canvas（软件 layer / 截图）→ 当帧**退软件位图（不置持久故障位，下一帧自动恢复）；**AGSL 编译或绘制抛异常 → 置进程级故障位**，全进程退回静态管线（`try/catch` 兜住 `Throwable`，真正无声降级，日志全进程只打一条，不随行复用重试）。该故障位只在**进程内**持久——用户杀进程重开 App 会重新尝试 AGSL（若该机型确实编译不过，会很快再次置位、日志仍只打一条）；不写任何持久化存储，不跨升级残留。
- **两个正交的编译期总闸**（不新增用户可见偏好键）：
  | `ROW_LIQUID_ENABLED`（A2） | `ROW_PSEUDO_LIQUID_ENABLED`（A1） | 结果 |
  |---|---|---|
  | true（默认） | true（默认） | API 33+ 走 A2 真折射；API < 33 走 A1 拟液态 |
  | **false** | true（默认） | **全设备纯 A1**——用户做「A2 开/关」观感对比的对照组 |
  | false | false | **逐像素回到 1.25.9** 静态模糊渲染（最快回滚） |
  A1 只在**本行没走成 A2** 时才叠加（`rowPseudoLiquidEnabled` 纯函数判定），因此 API 33+ 且 A2 成功的行不会有「真折射 + 拟液态」双重叠加。
- **零新增用户可见偏好键**：按项目约定不新增独立参数键，`python3 tools/check_settings_mapping.py` 依然 PASS；运行期给用户的兜底开关复用既有的 `exploreGlassHardwareBlur`。彻底回滚把两个总闸都置 `false` 重新打包即可。
- **无新增崩溃面**：本方案路径上没有对任何 `View` 的 `beginRecording` + `View.draw()`，没有调用 `com.qmdeve.liquidglass` 的 `LiquidGlass` / `bind`；底栏与顶栏的既有用法（兄弟子树采样源）不受影响。

### 单测

- 新增 4 个纯 JVM 测试文件、共 55 例：`RowGlassLiquidSpecTest`（27 例）锁行高带宽标定（36dp 行高 × 7 种密度）、位移 1.6 倍钳制、退化输入不为 0/负、uniform 与底栏逐值一致（`depthEffect=0.3` / `contrast=0` / `whitePoint=0` / `chromaMultiplier=1` / `tintAlpha=0` / `chromaticAberration=dispersion`）、采样矩阵与既有内联实现逐值一致；`RowGlassLiquidDrawDecisionTest`（9 例）锁绘制期三条件真值表、1536 种输入的全组合性质（**只有「全绿」那一格能得到液态**）、两个总闸默认都为 true、`ROW_PSEUDO_LIQUID_ENABLED=false` 时不叠 A1、以及「关 A2 不连带关 A1」的正交性；`RowRimSpectrumTest`（10 例）锁拟液态单调性、上限、彩边 ≤1px 与颜色通道不溢出；`TopBarLiquidSourceTest`（9 例）用真实层级复刻锁「采样源必须是宿主非祖先」不变量（`content_container` / `swipe_refresh_layout` / `ll_modern_discovery` 全部必须被拒）。既有 `ExploreGlassHardwareBlurTest`（26 例）、`LiquidGlassSourceGuardTest`（7 例）、`TopBarGlassSpecTest`（4 例）零改动零回退，本包 99 例全绿。

> 前提交代：`ll_title` 背后**没有列表内容**（行与行不重叠），只有主题壁纸层，所以行内「真折射」折射的必然是壁纸——这与 1.25.8 用整树录制拿到的内容其实是同一个东西，但代价从「每帧 N 次全屏子树录制」降到「一条 drawRect + 共享静态纹理」。**主题壁纸为纯色底时，行内折射无高频内容可弯折，视觉增量 ≈ 0**（色散与边光也几乎无感），这是物理前提而非缺陷；顶栏在覆盖式布局下折射的是**真实滚动内容**，观感最明显。

## 1.25.9 版（2026-11-07）

本版修复 1.25.8 引入的**致命缺陷**：发现页书源名行误用了底栏同款 `StableLiquidGlassView`，把采样源绑定到列表 `RecyclerView` 自身（而玻璃视图本身就位于该 `RecyclerView` 的 item 内）。底层库每帧按采样源整树录制 `RenderNode`，行内使用时采样源与宿主互相嵌套绘制，导致 RenderNode 重入录制被 hwui 直接 abort——**切到发现页即 native 闪退，且 Java 侧无任何崩溃堆栈**。

### 修复

- **回退发现页行液态玻璃管线**：`ExploreAdapter` 不再在 `onBindViewHolder` 里装配 `StableLiquidGlassView`，书源名行恢复**静态模糊管线**（`ExploreGlassBackdrop.rowBackground`）作为唯一背景，固态档 / 强度 0 / 设备降级回落沿用既有逻辑；`item_find_book.xml` 从 `FrameLayout(StableLiquidGlassView + ll_title)` 改回原 `LinearLayout(ll_title)` 直接铺 `bg_find_book_group`。`ExploreGlassBackdrop` 中整条液态行管线（`supportsExploreLiquidPipeline` / `ExploreLiquidRowSpec` / `resolveExploreLiquidRowSpec` / `liquidRowParams` / `liquidRowShellDrawable` / `bindRowGlass` / `releaseRowGlass` / `detachRowGlassTracker`）一并删除。
- **新增采样源合法性守卫（防回归）**：新增纯 JVM 文件 `LiquidGlassSourceGuard`，导出 `selfOrAncestorContains(self, target, parentOf, maxDepth=256)`——沿 parent 链向上（含自身）判定 `target` 是否为宿主的自身或祖先，命中即表示该采样源会让 `target.draw()` 重入录制，必须拒绝。`StableLiquidGlassView` 在 `bind` / `ensureGlass` / `applyConfig` 三条入口统一调用 `rejectIfAncestorSource`：采样源是自身或祖先时当场解绑并移除玻璃层（宁可不显示玻璃也不让进程 abort），覆盖「先绑合法源、之后视图被移到源内部」或「调用方绕过 `bind` 守卫」这类绕路。类注释明确标注「禁止用于 RecyclerView / ListView / ViewPager 的 item 内部」。

### 单测

- 删除 `ExploreGlassHardwareBlurTest` 中随液态行管线移除的 3 个断言（`liquidRowSpecMirrorsBottomBarParamsWithoutRowGains` / `liquidRowSpecMapsEveryScaleSlider` / `liquidPipelineGateFollowsApiAndStrength`）；新增 `LiquidGlassSourceGuardTest`（7 例）：直接/跨层祖先拒绝、自身即采样源拒绝、兄弟与子孙采样源放行、null 与断链终止、环状脏链在预算内终止且仍命中、256 深度预算对真实 View 树余量充足。编译无新增告警；全量单测零新增失败用例（基线 48 个失败均为既有 Robolectric / `appCtx` 环境问题）。

> 说明：1.25.8 的「发现页行向底栏液态玻璃看齐」目标因底层库的录制模型与列表项结构天然不兼容而撤销，改由静态模糊管线承载行背景。底栏 / 顶栏的液态玻璃不受影响（采样源为与宿主平级的 `contentContainer`，符合守卫约束）。

## 1.25.8 版（2026-11-07）

本版把发现页书源名行正式接入与底栏同款的液态玻璃管线（API 33+），并把底栏材质档位键彻底收拢为全局单一来源、新增全局描边色。发现页行、底栏、顶栏三处现在读同一份 `GlassMaterialPreset` 参数表与同一对液态强度键，强度在 API 33+ 上不再区分日夜间。无新增用户必知破坏性改动，升级用户由启动时幂等迁移固化旧底栏档位。

### 新功能

- **发现页书源名行液态玻璃管线（API 33+）**：与底栏同款 `StableLiquidGlassView`，参数集合与绑定方式逐参数对齐底栏 `setupLiquidGlassView`（blur / refraction / dispersion / tint 进液态着色器，壳层三色 + 描边进叠在玻璃层之上的壳层渐变）；布局 `item_find_book.xml` 改为 `FrameLayout` 容器包 `StableLiquidGlassView` + 原 `ll_title` 线性栏。`ExploreAdapter` 在 `onBindViewHolder` 调用 `liquidRowParams` 判定是否走液态：固态档 / API < 33 / 墨水屏 / 低内存 / 液态强度 0 一律回落静态模糊或无玻璃实底；采样源绑定发现页列表 `RecyclerView`，随适配器 attach/detach 生命周期维护，切档降级主动解绑旧位置监听。液态管线强度与底栏同源（`GlassMaterialPreset.current` 读全局两个液态强度键），做到「发现页行向底栏看齐」。
- **全局描边色**：新增设置项「描边颜色」（`glassStrokeColor`，ARGB 十进制字符串，空 = 不描边），色板对话框取色，可覆盖默认「surfaceColor × strokeAlpha」着色；三档材质（含无玻璃实底壳层）与底栏壳层描边统一走该来源（非空时覆盖默认描边）。废弃底栏包 `borderColor` / `borderAlpha` 字段（Gson 静默忽略、导出不再写、不写兼容回写），移除 `bottom_bar_border_color` / `bottom_bar_border_alpha` 中英文案。

### 重构

- **底栏档位键收拢为全局单一来源**：`AppConfig.bottomBarEffectMode` 标记 `@Deprecated`（仅迁移链路可读，setter 无生产调用方）；`MainLayoutPresetConfig` 预设沿用「标准布局 → 无玻璃、其余 → 玻璃」旧语义、改写全局 `exploreGlassEffectMode`；`NavigationBarIconConfig` 用新增全局读取入口 `resolvedExploreGlassMode()` 取档位，移除包字段 `borderColor` / `borderAlpha` 全部读写；新增一次性幂等迁移 `migrateLegacyBottomBarEffectModeLocked`（旧 `bottomBarEffectMode` 写过但全局档位从未写过的老用户，把旧档位固化进全局档位，写 `exploreGlassModeUnifiedMigrated` 标记），由 `MainActivity` 启动时早于任何 UI 调用。评注 `resolvedExploreGlassMode()` 为全局档位唯一读取入口（显式档位 > 旧总开关 false → solid > 默认磨砂）。
- **强度不再区分日夜间（液态管线）**：API 33+ 上强度滑杆同时写 `frostedGlassLevel` / `liquidGlassLevel`（同值），即时驱动底栏与发现页行；日夜间分离仅由静态兜底管线（API < 33）使用，summary 文案同步更新。

### 纯函数化与单测

- 新增 `resolvedExploreGlassMode()` / `resolveGlassStrokeColor()` / `supportsExploreLiquidPipeline()` / `ExploreLiquidRowSpec` + `resolveExploreLiquidRowSpec()` / `liquidRowParams()` / `liquidRowShellDrawable()` / `bindRowGlass()` / `releaseRowGlass()` / `detachRowGlassTracker()` / `glassStrokeColor()` 纯函数与液态行管线装配；`FrostedGlassDrawable` 与实底壳层新增 `strokeColor` 入参（全局描边色非空时覆盖默认描边，保留自身 alpha）。`ExploreGlassHardwareBlurTest` 新增 `migrateLegacyBottomBarEffectModeLocked`（双固化与幂等）、`resolvedExploreGlassMode`、`resolveGlassStrokeColor`、`supportsExploreLiquidPipeline`、`resolveExploreLiquidRowSpec`、`liquidRowParams`（API 门槛 / 固态档 / 降级 / 强度 0 回落）等断言（+159 行）。编译无新增告警，全量单测与 1.25.7 同为基线既有 Robolectric / `appCtx` 环境问题，本版零新增失败用例。

### 验证

- 构建即编译（`build-signed.sh` / `assembleAppDebug`），正确性由构建保证；本次改动已纳入双包版本 `H.1.25.8`（versionCode 29862274，严格大于 1.25.7 的 29862273）。

## 1.25.7 版（2026-11-06）

本版把分散在三处、各写各参数的毛玻璃彻底收拢为「全局毛玻璃效果」单一来源：顶栏 `MainTopBarView` 首次真正接入全局 `GlassMaterialPreset`（此前是硬编码 18dp / 0.10 固定值、不跟随任何设置），「跟随底栏材质」开关废弃并一次性迁移固化。三处（顶栏 / 底栏 / 发现页）现在只读同一份 `GlassMaterialPreset` 参数表，双管线（硬件 `RenderEffect` + 软件 `stackBlur`）降级矩阵不变。无新增用户可见开关，无新增依赖。

### 重构

- **顶栏毛玻璃接入全局预设**：`MainTopBarView.setBackdropBlur` 原先写死 `blurRadius=18dp / tintAlpha=0.10 / dispersion=0.10 / refractionHeight=14dp / refractionOffset=26dp`，与「全局毛玻璃效果」设置完全无关。新增纯函数 `topBarGlassSpec`：solid 档返回 `null`（不激活玻璃层，由顶栏既有实底分支兜底），glass/frosted 档与 `GlassMaterialPreset` 逐值 1:1（dp 乘屏幕密度、tint/dispersion 无量纲直传），不重定义任何公式；顶栏样式签名 `topBarGlassSignature` 纳入档位与日夜间两个全局强度键，保证「全局改档 / 改强度 → 返回主界面 → 顶栏即时生效」。圆角仍取 `TopBarConfig`，与材质无关。
- **废弃「跟随底栏材质」开关**：设置页移除该开关与其联动逻辑（`ExploreGlassConfigFragment` 删 10 行相关 `SettingSwitchSpec`、`enabled` 置灰、跟随态 summary 分支）；`resolveExploreGlassMode` / `readExploreGlassConfig` / `exploreGlassMaterial` / `configSignature` / 底图缓存 key 全部去掉 `followBottomBar` / `bottomBarMode` 入参，渲染路径不再有 follow 分支。`MainActivity.onActivityCreated` 启动即调用一次性幂等迁移 `migrateLegacyExploreGlassFollow`：旧键 `exploreGlassFollowBottomBar=true` 的用户，把底栏当前档位与强度（frosted→frostedGlassLevel / 否则 liquidGlassLevel）双固化到显式 `exploreGlassEffectMode` + 日夜间 `themeExploreGlassBlur/N` 两键，再删旧键、写 `exploreGlassFollowMigrated` 标记；`false`/缺失则不动任何值。迁移早于任何 UI/渲染读取，首帧即用固化后的档位与强度。
- **旧包 JSON 字段废弃**：`ThemeConfig.Config.exploreGlassBlur`、`NavigationBarIconConfig.Config.effectMode` 标记废弃（Gson 对未知字段静默忽略，导出侧 `toMap` 不再含该字段，不写读取兼容 / 回写代码）；`NavigationBarManageActivity` / `ThemeManageActivity` 删除两处手写玻璃配置（-39 / -49 行），毛玻璃完全收拢为全局设置，不再随主题包 / 底栏包导入导出。

### 设置页归域

- 「我的 › 发现页毛玻璃」→「**全局毛玻璃效果**」，摘要改为「调整顶栏与发现页毛玻璃的材质预设、微调与渲染方式」；`ConfigActivity` 归类从「内容与规则」上提到「阅读与界面」，`MyFragment` 入口从「内容与规则」区挪到「界面域」尾部（与主题、封面同组）；中英文案成对更新，删「跟随底栏材质」相关 4 条字符串。

### 纯函数化与单测

- 新增 `ExploreGlassPrefStore` 偏好读写最小抽象（可注入内存实现）+ `migrateExploreGlassFollowLocked` 纯函数（迁移逻辑纯 JVM 可测，逐值断言双固化与幂等）；`TopBarGlassSpecTest`（4 例）锁住顶栏参数与预设 1:1、solid 返回 null、density 线性换算。`ExploreGlassHardwareBlurTest` 移除 follow 相关断言并新增迁移锁口断言；`resolveExploreGlassMode` 7 组既有解析断言改为无 follow 入参签名。编译无新增告警，全量单测与 1.25.6 同样为基线既有 Robolectric / `appCtx` 环境问题（本版零新增失败用例）。
- 新增 `docs/glass-refactor-class-diagram.mermaid`（类图）、`docs/glass-refactor-sequence-diagram.mermaid`（迁移时序）、`docs/system_design.md`（全局毛玻璃效果系统设计），记录三处共用单一来源的架构与迁移契约。

### 验证

- 构建即编译（`build-signed.sh` / `assembleAppDebug`），正确性由构建保证；本次改动已纳入双包版本 `H.1.25.7`（versionCode 29862273，严格大于 1.25.6 的 29862272）。

## 1.25.6 版（2026-11-06）

本版修复 1.25.5 真机反馈的三条发现页毛玻璃缺陷：「无玻璃」档仍是半透明、透明玻璃与磨砂玻璃看不出差别、主强度与四个倍率滑杆改完返回发现页没有观感变化。三档材质仍只有 `GlassMaterialPreset` 一份参数来源，底栏 `MainActivity` 的调用点与取值公式逐值未动；发现页只补「行可见度标定」与「设置落盘即重绑」，双管线与降级矩阵保持完整。需说明的是：行可见度标定是两档共用的一组增益，故发现页最终绘制值不再与底栏逐值相等，但三档取值唯一来源仍是同一份预设，也不是按档位分支的系数表。

### 修复

- **无玻璃档改为完全不透明的纯色块**：1.25.5 把图标包 `config.opacity`（内置 default 76、`Config` 默认 72）原样传给 `createSolidShellDrawable`，经 `solidOpacity` 得 0.72~0.76 的 alpha，行背景仍透出壁纸。新增 `GlassMaterialPreset.solidAlpha/solidColor` 与 `forceOpaque` 参数（默认 false），发现页「无玻璃」档传 true，把填充色 alpha 钉死为 255；底栏两个实底壳层调用点都不传该参数，逐值保持 1.25.5 观感。同时把实底判定提到墨水屏 / 低内存降级之前：实底不采样、不模糊，这些设备上也仍是一块纯色。
- **透明玻璃 / 磨砂玻璃肉眼可辨**：1.25.5 删掉系数体系后，两档在行上只剩「模糊半径 11 vs 17.4dp」（无壁纸时底图是纯色、模糊不产生可见差异）、「白色着色 9 vs 20/255」与「边缘高光 35 vs 17/255」这类低于可分辨阈值的差别，而且壳层三色与描边两档同值。新增纯函数 `resolveExploreGlassRenderParams`：仍只读共享预设，统一按「一行文字高」标定可见度（两档共用同一组增益常量，差异完全来自预设自身的 blurDp / tintAlpha / dispersion / refractionHeightDp），并用预设的 tintAlpha 派生壳层厚度差。结果：磨砂档更奶白厚实（着色 61/255、壳层中心约 0.40），透明玻璃档更透且边缘高光更亮（着色 27/255、亮边 62/255），模糊、壳层、着色、高光至少四处真实生效。硬件 `RenderEffect` 半径与软件 `stackBlurSoftware` 半径都改读同一份 `ExploreGlassRenderParams.blurDp`，底图缓存 key 随之更新。
- **主强度与四个倍率滑杆即时生效**：`FrostedGlassDrawable` 原先在类内散落缩放调用，且刷新只靠 `ExploreFragment.onResume` 比较 `configSignature`——设置页在独立 Activity、发现页处于 STARTED 时这条链路不可靠。现在四个倍率与强度全部在 `resolveExploreGlassRenderParams` 里一次落到最终绘制值（绘制层只读结果）；`ExploreFragment` 用 `EXPLORE_GLASS_PREF_KEYS` 注册偏好监听，滑杆落盘当下就合并成一次 `notifyDataSetChanged()` 重绑行背景，`onResume` 签名比较保留为兜底。跟随底栏开启时主强度滑杆仍按设计置灰（强度取底栏），四个倍率滑杆继续生效。

### 实现要点

- 新增 `ExploreGlassRenderParams` / `resolveExploreGlassRenderParams`（纯函数）与 `ExploreGlassBackdrop.exploreSoftwareBlurRadius`（纯函数）；`FrostedGlassDrawable` 由「共享预设 + 配置」两个入参收敛为一份 `render`，绘制层不再自行推算任何观感参数。
- `GlassMaterialPreset` 只新增 `solidAlpha` / `solidColor` 与带默认值的 `forceOpaque`；`params()` / `shellAlphas()` / `opacityLevel()` / `current()` 与底栏全部调用点未改，底栏观感不变。
- `EXPLORE_GLASS_PREF_KEYS` 汇总 14 个影响行观感的键（含日夜间强度、跟随开关、底栏档位与两个强度键），监听在视图创建时注册、`onDestroyView` 注销并移除在途回调，无生命周期泄漏；滑杆连续拖动用 `removeCallbacks + post` 合并成一次重绑。
- 降级矩阵不变：玻璃档强度 0 / 墨水屏 / 低内存仍回原透明背景；动图壁纸、API 21–30、RenderEffect 异常、非硬件 Canvas、位图缺失等分支照旧；仅「无玻璃」档不再被设备级降级改回透明。
- 成对中英文文案：三档逐档说明与四个倍率滑杆摘要同步改为「经书源名行标定后的原值」，并如实说明无玻璃档为不透明纯色块。

### 收尾加固（QA 独立回归后）

QA 对 1.25.6 三项修复独立回归判定 NoOne（修复链路闭合、红线未回归、零新增测试失败），本轮不改已验证的观感方案与双管线降级矩阵，只补三处工程防护：

- **实底不透明的决策与实参链路上锁**：新增纯 JVM 纯函数 `exploreSolidShellForcesOpaque()` / `exploreSolidShellColor()`，把「发现页无玻璃档强制完全不透明」从 Android 侧调用点的布尔实参变成具名可测决策；`GlassMaterialPreset` 新增只接收**已算好填充色**的 `createSolidShellDrawable` 重载作为唯一构造实现，原重载委托到它（底栏两个实底壳层调用点与 `MainActivity` 零改动，仍走默认 `forceOpaque=false`、逐值不变）。生产侧 `solidShellDrawable()` 只能把 `exploreSolidShellColor()` 的结果交给填充色重载，Android 层只做 Drawable 薄映射。新增 1 条单测锁住决策为 true、7 组图标包 opacity 与底色自带半透明 alpha 时填充色恒 alpha=255 且 RGB 不变，并同时锁住底栏 false 路径的 0.72 / 0.76 与 183 / 193。
- **偏好键改为单一来源 + 反向断言**：新增 `ExploreGlassConfigKeys` 作为发现页毛玻璃全部键名的唯一声明处；`readExploreGlassConfig` 抽出可注入 `ExploreGlassPrefSource` 的纯 JVM 重载，生产侧仍按当前主题给出日夜间强度键、按 `AppConfig` 给出底栏档位。`EXPLORE_GLASS_SETTING_KEYS`（设置页「恢复默认」`resetKeys` 直接使用）、`EXPLORE_GLASS_BOTTOM_BAR_KEYS` 与 `EXPLORE_GLASS_PREF_KEYS`（即时重绑监听）三处集合全部由它派生，不再各写一份清单。新增 1 条反向断言单测：用记录型 `TrackingPrefSource` 跑日夜两条读取链路，断言所有实际读取键、设置页写入键 ⊆ 监听集合，监听集合恰好等于「写入键 + 底栏联动键」，并用 `ThemeRuntimeKeys.themeExploreGlassBlur(false/true)` 静态兜底两键映射。QA 第 2 轮判定其中 4 组集合代数断言为恒真（生产集合全由同一份声明派生，漏登记新键仍会成立），已在下方「最终闭合」段改为独立手写基准逐值比对。
- **切档 / 降级时的位置监听显式解绑**：`GlassPositionTracker` 新增 `detach(host)`，复用既有 `TrackerBinding.detach` 的 View-detach 路径（移除 attach / layout 监听、卸载 RecyclerView / NestedScrollView 滚动监听、清空 tag 释放旧 drawable 引用），在 `solid` 档、墨水屏 / 低内存降级、强度 0 三个不会走 `attach` 的分支 return 前调用。不注册任何新监听、不新增对象引用，重复调用是 no-op；玻璃档 `attach` 仍是先 detach 再挂新 binding，行为逐值不变。这是 1.25.6「落盘即重绑」提高切档频率后对基线既有短期滞留的最小改动兜底，未改动降级矩阵。

### 最终闭合（QA 两轮回归后）

QA 两轮独立回归均判定 `NoOne`、源码层面可交付；同时指出三处「本可在本环境动手而未动手」的项。本轮闭合其中与本版直接相关的两处，第三处属独立测试环境治理、不在本版范围：

- **恒真断言改为独立手写基准逐值比对**：`everyActuallyReadOrWrittenPrefKeyIsCoveredByRebindListener` 原先的 `readKeys - PREF_KEYS`、`SETTING_KEYS - PREF_KEYS`、`SETTING+BOTTOM == PREF`、`PREF - readKeys - SETTING == BOTTOM` 四组断言都是集合代数恒等式（生产集合全由 `ExploreGlassConfigKeys` 派生），即便新增键漏登记也照样成立。现在测试里声明一份只从 `PreferKey` 常量构造、完全独立于生产声明的手写基准（11 个读取/写入键 + 3 个底栏联动键 + 14 个监听键），把生产读取链路实际记录的键、`EXPLORE_GLASS_SETTING_KEYS`、`EXPLORE_GLASS_BOTTOM_BAR_KEYS`、`EXPLORE_GLASS_PREF_KEYS` 逐值与之比较；新增读取键、设置页漏键或监听漏登记都会失败。原正向手写清单也复用同一基准，避免两处清单各自漂移。
- **实底填充色的生产实参锁口**：新增 `ExploreSolidShellSpec` / `resolveExploreSolidShellSpec()` / `withExploreSolidShellSpec()`（纯 JVM），把主题底色、图标包 opacity、描边、圆角、描边宽度一次性算成完整构造规格。`solidShellDrawable()` 只收集 Android 侧参数并走这一个出口，函数体只对规格做字段展开交给 `createSolidShellDrawable` 的填充色重载，不再有任何可漏传或可改写的「是否强制不透明」实参。新增 1 条单测注入 `{ it }` 拿回同一份规格，断言 6 组图标包 opacity 与底色自带半透明 alpha 时填充色恒 alpha=255、RGB 不变、与共享预设 `forceOpaque=true` 逐位一致，并同时锁住底栏 false 路径仍为 183 / 193。纯 JVM 无法覆盖的最后一层 Android Drawable 薄映射，仍属 code review 项。
- **未纳入本版**：全量单测里 48 个基线既有的 Robolectric / `appCtx` 未初始化失败（19 个测试类）属独立测试环境治理，本版只确认零新增，未改动测试基建。

补充验证：`:app:compileAppDebugKotlin` + 过滤单测 `GRADLE_EXIT=0`、`BUILD SUCCESSFUL in 5m 46s`，XML `tests="21" skipped="0" failures="0" errors="0"`（21/21 全过，纯函数单测 12→21 条）；`tools/check_settings_mapping.py` PASS（17/17 四处映射、零断链），`git diff --check` 干净。全量 `:app:testAppDebugUnitTest` 任务仍报 `BUILD FAILED`（基线既有失败），但与 QA 独立 `git worktree` 生成的基线报告（283 份 XML）逐份对照：`tests 1985→1994（+9，正好等于本版累计新增 9 条单测）`、`failures 48→48（+0）`、`errors 0→0`、`skipped 3→3`；失败类集合两边同为 19 个且完全一致（HEAD 独有 0、基线独有 0），错误分布同为 `ActivityThread CNFE 27 / appCtx 11 / 派生 AssertionError 10`，无任何 explore/glass 相关类失败。

### 验证

- `./gradlew --stop` 后统一用 `GRADLE_OPTS="-Xmx4g -XX:MaxMetaspaceSize=1g" ./gradlew --no-daemon <task>` 运行（`-Xmx4g` 不能作为 Gradle CLI 参数直接传，gradle.properties 的 `org.gradle.jvmargs` 已含同值）。
- `tools/check_settings_mapping.py`：PASS，17 个 ConfigTag 全覆盖、零断链、分区归属一致（改动前后各跑一次）。
- `:app:compileAppDebugKotlin`：`BUILD SUCCESSFUL`（首轮 `in 4m 52s`、定稿复验 `in 5m 20s`，43 actionable tasks: 14 executed, 29 up-to-date）；仅既有告警（含 `ExploreGlassBackdrop.getOpacity()` 弃用告警），无新增告警；`DnsBenchmarkLiveTest` 未出现编译阻断。
- `:app:testAppDebugUnitTest`（收尾加固前的两轮全量运行）：分别为 `1991 tests completed, 48 failed, 3 skipped` 与 `1991 tests completed, 51 failed, 3 skipped`，任务均报 FAILED——失败全部是本仓库基线既有的 Robolectric / `appCtx` 未初始化问题（`ClassNotFoundException: android.app.ActivityThread`、`appCtx has not been initialized!`），集中在阅读资源、朗读、气泡、EPUB 共 19 个测试类，与本次改动无关。为确认这一点，把改动 `git stash` 后在未修改的 HEAD(6a5785cae) 跑同一命令：`1985 tests completed, 51 failed, 3 skipped`，同样是那 19 个类。即：改动只多了 6 条用例、没有新增失败用例（失败数 48~51 是这批 Robolectric 用例本身的波动），`ExploreGlassHardwareBlurTest` 的 XML 报告为 `tests="18" failures="0" errors="0"`，18/18 全过。
- 纯函数单测由 12 条补到 20 条（含收尾加固 2 条），新增覆盖：实底档 alpha=255 且底栏口径不变、两档渲染参数可辨差、四个滑杆逐项进入渲染并限幅、主强度单调影响着色/壳层/高光/模糊、即时重绑键集合完整，以及实底不透明决策链路与偏好键反向断言。
- 收尾加固复验：`:app:compileAppDebugKotlin` → `BUILD SUCCESSFUL`（增量复验，无新增告警）；`:app:testAppDebugUnitTest --tests "io.legado.app.ui.main.explore.ExploreGlassHardwareBlurTest"` → `BUILD SUCCESSFUL`，XML 报告 `tests="20" failures="0" errors="0" skipped="0"`；`python3 tools/check_settings_mapping.py` → PASS（17 个 ConfigTag / 17 覆盖 / 零断链）。当时全量单测未重跑（QA 已用 worktree 做过 base..HEAD 对照，48 个失败为零新增基线问题）；最终闭合段已补跑 HEAD 全量并与同一份基线报告做逐份集合对照。
- **边界**：本环境无法真机 / GPU 观感验证；以上仅为编译、纯函数单测与静态校验结果，运行时观感仍需用户真机复核。

## 1.25.5 版（2026-11-06）

本版给「我的 › 发现页毛玻璃」补上与底栏**逐值一致**的三档材质自动预设，并把 1.25.4 的独立总开关收敛为「无玻璃」档。三档不是「在发现页原有观感上乘系数」，而是与底栏 `solid / glass / frosted` 共用同一份参数表 `GlassMaterialPreset`：模糊、着色、色散、折射、壳层三色、描边与强度键全部取同一实现。默认档为磨砂玻璃。

### 新增

- **共享单一来源 `GlassMaterialPreset`**：把 `MainActivity.setupLiquidGlass()` 与 `createLiquidGlassShellDrawable()` 里分散的三档公式抽成纯函数，底栏改为调用它，发现页每档预设也取它，杜绝两处硬编码漂移。玻璃档 `8+l*10`dp / `0.02+l*0.05` 着色 / 色散 `0.20+l*0.24` / 折射 `22+l*12`dp；磨砂档 `12+l*18`dp / `0.05+l*0.10` / 色散 `0.10+l*0.12` / 折射 `14+l*8`dp；壳层三色与描边 alpha 两档同式。强度映射 `level/200`（上限 0.5），磨砂档读 `frostedGlassLevel`、玻璃档读 `liquidGlassLevel`。
- **三档材质**：无玻璃（`solid`）走底栏同款实底壳层（bottomBackground + config.opacity + 描边），不再是透明背景；透明玻璃（`glass`）取底栏玻璃档的轻模糊/弱着色/强色散，边缘高光由该档 dispersion 与折射高度派生（行渲染器没有折射 shader）；磨砂玻璃（`frosted`）取底栏磨砂档的强模糊与同款壳层/描边。两档的壳层与描边 alpha 与底栏逐值一致，不再另设系数。
- **跟随底栏材质**：进阶区开关，默认关闭。开启后档位与强度都取底栏当前预设（`GlassMaterialPreset.current`），本页档位行显示当前联动档位并置灰，强度滑杆也置灰；本页存的原档位保留，关掉跟随即恢复。
- **旧总开关平滑迁移**：1.25.4 的独立「启用发现页毛玻璃」开关从 UI 移除，避免两个控件控制同一件事；旧值仍被读取——从未设置过档位且旧开关为 false 的用户自动落到「无玻璃」，升级后不会被默认档重新打开；显式选档优先于旧开关。
- **成对中英文文案**：三档标签、逐档说明（选择弹窗内展示）、跟随开关文案与联动态提示。

### 实现要点

- 新增 `exploreGlassEffectMode` / `exploreGlassFollowBottomBar` 两个全局偏好键，仍不进 `ThemeRuntimeKeys` 与 `BackupConfig.themePrefKeys`，备份全量导出自动覆盖。档位值改用 `solid / glass / frosted`（与底栏同值），1.25.5 早期存的 `none` 由 `resolveExploreGlassMode` 归一为 `solid`。
- `MainActivity` 的模糊/着色/色散/折射/壳层/实底壳层全部改为调用共享对象，公式逐值未变（底栏观感不变）；两个不透明度换算也收敛到共享实现。发现页删除系数体系，`exploreGlassMaterial()` 产出共享 `Params`，硬件 `RenderEffect` 半径、软件 `stackBlurSoftware` 半径、tint / shell 三色 / 描边全部由它驱动；`exploreHardwareBlurPx` 改为接收预设的 `blurDp`，不再自行推算公式。
- 四个倍率滑杆只在预设原值之上线性缩放，100 = 预设原值、0 关闭该维度、200 加倍，切档不清空微调值。
- 底图缓存 key 纳入 `Params.blurDp`、档位、跟随态与底栏两个强度键；`configSignature()` 同样纳入，底栏改档或改强度后返回发现页即重绑行背景。
- 降级矩阵不变：强度 0 / 墨水屏 / 低内存返回原透明背景；动图壁纸、API 21–30、RenderEffect 异常、非硬件画布等仍按 1.25.3 既有规则兜底。

### 验证

- `tools/check_settings_mapping.py`：17 个 ConfigTag 全覆盖、零断链、分区归属一致，PASS。
- `:app:testAppDebugUnitTest`：两轮均通过（首轮 `BUILD SUCCESSFUL in 5m 22s`、定稿复验 `in 4m 59s`），毛玻璃参数单测 12 个用例全过（覆盖底栏两档公式逐值、壳层补偿与选中增强、档位/强度换算与限幅、旧值与跟随解析、共享预设接线、硬件半径与边缘高光）；仅剩 1.25.2 基线既有的 `getOpacity()` 弃用告警，无新增告警。

## 1.25.4 版（2026-11-06）

本版把发现页毛玻璃从「编辑主题页里一根强度滑杆」扩展为「我的」页可直达的完整设置页，共 9 个设置项。所有倍率默认 100，默认观感与 1.25.3 完全一致。

### 新增

- **「我的 › 内容与规则 › 发现页毛玻璃」一级行与二级设置页**：新增 `EXPLORE_GLASS_CONFIG` 标签，按项目四处映射约定接入 ConfigActivity 分发、面包屑、一级行跳转与设置搜索索引；每项带口语搜索别名，进阶分区默认折叠。
- **9 个设置项**：启用发现页毛玻璃（总开关）、玻璃强度（0–100，与编辑主题页共用日夜间分离键）；模糊程度 / 底色遮盖 / 白色着色 / 边缘描边（四个 0–200 倍率滑杆，100 = 默认口径）；硬件真高斯（API 31+ 可见）、动图壁纸使用纯色底（两个渲染 / 兼容开关）；恢复默认（清除本页全部设置，含强度的日间与夜间键）。
- **即时生效链路**：`ExploreGlassConfig` 一次性读取全部偏好；`configSignature()` 把所有参数纳入签名，`ExploreFragment.onResume` 据此刷新经典行背景，后续新增细项不必逐个补监听。
- **成对中英文文案**：新增 `values/strings_explore_glass.xml` 与 `values-zh/strings_explore_glass.xml`。

### 实现要点

- 四个倍率经纯函数 `scaledGlassParam(base, percent, upperBound)` 缩放并限幅，各自守住既有上限（描边 0.42 / shell 0.88 / tint 1）；越界值先钳到 `[0, 200]`，避免备份恢复写入异常值导致 alpha 越界。
- 模糊倍率同时作用于硬件 `RenderEffect` 半径与软件 `stackBlurSoftware` 半径，并纳入底图缓存 key，改值后会重建底图；动图壁纸开关也进 key，避免两种模式复用同一份缓存。
- 总开关关闭 / 强度 0 / 墨水屏 / 低内存仍返回原透明背景；动图壁纸纯色底默认开启，1.25.3 的降级行为不变。
- 新增细项键是全局偏好，不进入 `ThemeRuntimeKeys` 与 `BackupConfig.themePrefKeys`：与既有全局 UI 键同体系，备份走全量导出自动覆盖，主题包仍只管总强度。

### 验证

- `tools/check_settings_mapping.py`：17 个 ConfigTag 全覆盖、零断链、分区归属一致，PASS。
- `:app:testAppDebugUnitTest`：`BUILD SUCCESSFUL`，毛玻璃参数单测 6 个用例全过（新增倍率限幅与硬件半径倍率两组断言）；无新增编译告警。

## 1.25.3 版（2026-11-05）

本版落地发现页毛玻璃的「治本」改动：API 31+ 改用系统 `RenderEffect` 硬件真高斯，同时把已验证的软件近似管线完整保留为降级基线。零新增依赖，API 21–30 与所有异常场景的既有行为不变。

### 新增 / 重构

- **硬件真高斯管线（API 31+）**：玻璃层录进独立 `RenderNode("ExploreGlassBackdrop")`，只对该节点设置 `RenderEffect.createBlurEffect(radiusX, radiusY, CLAMP)` 交给 GPU；不模糊整行 View，书源名文字、箭头、加载动画与 tint / shell / 描边都不受影响。半径沿用底栏 frosted 同款 `blurDp = 12 + glassLevel * 18` 换算为屏幕像素并限幅 `1..80px`；因用的就是 GPU 真高斯，不再乘软件管线专用的 1.4 等效系数。
- **双份底图缓存 `GlassBackdrop(raw, blurred)`**：一次异步构建同时产出未模糊 `raw`（硬件采样源）与 `stackBlurSoftware` 预模糊 `blurred`（软件采样源兼即时降级源）。利用 `stackBlurSoftware` 返回全新 Bitmap、不改动入参的特性共存；缓存 key、在途去重、IO 线程构建与 `GlassPositionTracker` 位置缓存全部复用，两条管线共用同一 `shaderMatrix` 保证位置对齐。
- **半径口径单测**：把 `blurDp = 12 + glassLevel * 18` 乘屏幕密度并限幅 `1..80px` 的换算抽成不依赖 Android 运行时的纯函数 `exploreHardwareBlurPx`，新增 4 条 JUnit 断言覆盖密度线性换算、不误乘软件管线 1.4 系数、上下限钳制、强度单调性。这类口径错误不会导致编译失败，只会让观感或低端 GPU 开销悄悄偏离，故用确定性断言锁住（复用项目既有 JUnit 设施，无新增依赖）。

### 修复 / 优化

- **降级零等待**：硬件失败当帧即可切到已缓存的 `blurred` 重画，不重新触发异步构建，不会闪一下纯实底或透出清晰壁纸。
- **降级矩阵收紧**：level<=0 / 墨水屏 / 低内存 / 动图壁纸 / API 21–30 / RenderEffect 构造失败均走既有软件管线或纯 shell；非硬件加速 Canvas 只当帧降级（不置持久故障位，下一帧自动恢复真高斯），硬件 Canvas 上 `drawRenderNode` 抛异常才置位永久降级；`raw` 缺失直接让位软件管线避免双重模糊，`blurred` 缺失则只画 shell。`stackBlurSoftware` 构建异常时不再像 1.25.2 那样把 `blurred` 兜底成 `raw`（那会透出清晰壁纸），改为留 null 由 shell 遮盖，硬件管线仍可用 `raw` 正常出图。
- **Canvas 状态安全**：硬件层的 `beginRecording/endRecording` 与 `save()/translate()/clipPath()/restoreToCount()` 一律用 `try/finally` 闭合，异常降级时同帧后续的 tint / shell / 描边不会错位绘制。
- **`setColorFilter()` 补 `invalidateSelf()`**：滤镜变更立即触发重绘，硬件层 paint 同步生效。
- **编译告警清理**：`draw()` 中恒真条件改为 `activeLayer` 单次判定；`getOpacity()` 的弃用告警为 1.25.2 基线既有（项目另有两处同款），本版未改动。
- **恢复单测源码集编译**：`DnsBenchmarkLiveTest` 引用了不存在的 `result.name`（`DnsProbeResult` 只有 `provider / hostname / samples`），使 `:app:testAppDebugUnitTest` 整体编译失败、连带其它单测无法运行；改为 `result.provider?.id ?: "system"`（`null` 表示系统解析器）。此为既有基线问题，仅修一行。

## 1.25.2 版（2026-11-05）

本版为发现页毛玻璃与动图壁纸的两处观感修复，无新增功能。

### 修复 / 优化

- **毛玻璃降采样提精度（6→3）**：发现页背景玻璃的降采样比例由 6 收紧到 3，采样更细、更接近原图，显著减少此前大块色块 / 摩尔纹；屏幕等效模糊半径由 `backdrop` 的 radius 公式按 `DOWNSCALE` 反比例换算，观感强度不变，代价是构建位图变大、软件模糊耗时略升（构建已放 IO 线程且只在首次 miss 时执行一次，无持续开销）。
- **动图壁纸玻璃脱节降级**：`buildBitmap` 用 `BitmapFactory.decodeFile` 只能取首帧，动图（gif/webp）壁纸由背景层逐帧播放时会与静止的玻璃产生「壁纸在动、玻璃不动」的错乱；现动图壁纸直接返回 `null` 走纯 shell 实底，玻璃层不再采样静止帧，与背景层动画脱钩。

## 1.25.1 版（2026-11-05）

本版落地「软件使用体验 + 发现页体验」优化（P0/P1/P2 三档），覆盖异常去技术化、相对时间本地化、发现页主线程减负与四态降级、三形态无缝切换与滚动快照恢复、玻璃与背景衬底统一、设置搜索别名互链等，并补一批稳定性加固。

### 新增 / 重构

- **全应用共享异常映射层 `UiErrorMapper`**：任意 `Throwable` 归类为 `TIMEOUT / NETWORK / FILE_IO / SOURCE_INVALID / PARSE_FORMAT / FILE_UNSUPPORTED / NO_DATA / UNKNOWN`，统一产出非技术文案，全量接入读页 / 发现 / 书架等处的错误展示（异常去技术化）。
- **相对时间本地化 `TimeUtils.toTimeAgo`**：14 套中英模板，英文走 plurals 正确复数（中文统一 other）。
- **发现页经典主线程减负（P0）**：行绑定重活下放 IO、在途去重、毛玻璃位置缓存、低内存自动降级；新「四态降级」（无书源 / 全失效 / 网络 / 超时）给出明确文案与动作。
- **现代 / 套件列表超时兜底**：`withTimeoutOrNull` 包 `withPermit` 不饿死并发；列表内容签名 diff 避免无谓重组。
- **三形态无缝切换（P1）**：列表 / 网格 / 套件三形态交叉淡入（260ms）+ 进程内滚动快照恢复，切换后回到原位置。
- **设置搜索别名互链**：`searchKeys` 别名（如「沉浸」「EPUB」）与 `summary` 互链，索引更贴合习惯。
- **视觉统一**：玻璃参数统一、`StableLiquidGlass` 防 post 堆积、背景图衬底统一（`imageBgAdaptiveScrim`）、书架项复用统一衬底。

### 修复 / 优化

- **错误分类顺序修复**：`FileNotFoundException` 先于 `IOException` 判定，文件读取失败不再误报「网络不可用」；`retryable` 对确定性失败（`FILE_UNSUPPORTED` / `SOURCE_INVALID` / `NO_DATA`）不再提供重试入口。
- **经典发现空态语义修正**：搜索 / 筛选无匹配时不再误报「暂无书源」引导去书源管理（沿用旧行为隐藏空态）；仅在确实无书源 / 全失效时展示引导。
- **滚动恢复加固**：列表 / 网格 / 套件恢复目标只在首次组合捕获、恢复消费前屏蔽首帧空列表 `(0,0)` 回写，防止进程内快照被覆盖导致恢复丢失 / 回弹顶部。
- **玻璃监听防泄漏**：`GlassPositionTracker` 重挂先卸载旧滚动目标防重复注册；`NestedScrollView` 监听打标只清自己装的，不动 host 业务监听。
- **evalUiJs 去重键修复**：`cacheKey` 含 `infoMap` 哈希，选择变更后重绑不再误复用变更前的在途任务拿回旧 UI。
- **设置搜索 CI 门禁**：新增 `verify.yml` 校验设置搜索索引完整性。
- 事件双保险（事件 + onResume 重读）、EventBus 关键常量补 KDoc。

## 1.24.1 版（2026-11-05）

本版把「设置搜索索引」从解析遗留 XML 偏好改为直接由 Compose 设置 spec 生成，并据此补齐大量此前完全搜不到的设置项；同时把多个混在阅读 / 界面设置里的域拆成独立二级页，删除失去存在意义的 15 个遗留 XML 偏好文件，并做了一次死代码清理与 i18n 模块化拆分。

### 新增 / 重构

- **设置搜索索引重构（spec 驱动）**：`SettingsSearchIndex` 不再解析 `res/xml/pref_*.xml`，改为遍历各二级设置页的 `SettingItemSpec` 生成索引——新增设置项自动可搜、`searchKeys` 别名（如「沉浸」「EPUB」）随之进搜索范围，索引完整性由编译器保证。据此补齐一批此前完全游离于搜索之外的项：朗读弹窗四大 Tab 内的多角色 / 配乐 / 提示词 / 发言人等 30+ 项（带 key 命中后由 AudioConfigFragment 重开弹窗并切到对应 Tab）、菜单编辑 / 高亮规则 / 段落规则、书架设置、评论设置、发现 / 订阅页模式、以及归拢后的页面布局设置。
- **独立设置页拆分**：新增 `BookshelfSettingsFragment`（把原散在阅读设置的「书架启动 5 项」与书架页弹窗的「显示 13 项」合并到同一书架域）、`AudioConfigFragment`（朗读与音频，从阅读页菜单 / 弹窗提到一级）、`CommentConfigFragment`（评论抓取从高级设置拆为独立二级页）、`MangaVideoConfigFragment`（漫画与视频）、`PageLayoutConfigFragment`（归拢发现页布局 / 订阅列数 / 首页布局三处分散的同语义设置）。
- **删除遗留 XML 偏好文件**：删除 15 个 `pref_config_*.xml` 与 `pref_main.xml`。这些 XML 早已不是页面本体（设置页全部是 Compose spec），只剩「给搜索提供标题」一个用途；索引改为 spec 生成后它们失去存在意义，删之避免「spec 加了但 XML 没加 → 搜不到 / 删了但 XML 留着 → 死结果」的双写漂移。

### 修复 / 优化

- **A 层死代码清理**：删除零引用的死键 `PreferKey.cacheManage` / `updateSourceStrategy`；删除 5 个零引用的遗留字符串分类名；修正拼写错误的 `editTemeAuto` → `editThemeAuto`（保留原字符串值，零数据迁移）；封面硬编码的裸字符串 key 改回 `PreferKey` 常量。
- **发现 / 订阅页模式归位**：`DISCOVERY_SUBSCRIPTION_CONFIG` 从「界面设置 › 模板」上提到「内容与规则」一级，ownerKey 随之改，避免语义错位。
- **i18n 模块化拆分**：新增 40+ 个按模块拆分的 `strings_*` 资源文件（便于分模块翻译与审阅），并配套 `tools/i18n_batch.py` 批处理与 `i18n_batches/`。
- **一级行 RowSpec 收敛**：一级行 key 与 ConfigTag 双轨收敛为统一 `RowSpec` 驱动（`buildSections` 与 `handleRowClick` 同一列表），移动页面时不再需要四处手工同步映射。

## 1.23.2 版（2026-11-01）

本版修复一处重建 / 切主题时偶发的崩溃：离屏书架 Fragment 的 View 已被 ViewPager2 销毁，却仍被 `MainActivity` 反向调用 `upSort()` 而抛 `IllegalStateException`。

### 修复 / 优化

- **重建 / 切主题时离屏书架崩溃**：`MainActivity.recreate()` 里反向调书架 `upSort()` 前先过 `BaseBookshelfFragment.isViewReady()`（`isAdded && view != null`）守卫——ViewPager2 销毁离屏页 View 后 `fragmentMap` 仍持有旧实例，原路径会撞 `binding` / `viewLifecycleOwner` 抛 `Can't access the Fragment View's LifecycleOwner ... when getView() is null`。`BookshelfFragment1.upSort()`（仅 `notifyDataSetChanged`）与 `BookshelfFragment2.upSort()`（`initBooksData` 写 `binding.titleBar`、起 viewLifecycleOwner 作用域协程）同步加 `isViewReady()` 守卫，View 已销毁整段跳过，下次 `onFragmentCreated` 重新初始化。
- **同实例重复重建防护**：`MainActivity` 新增 `recreateRequested` 标志，同一实例只允许请求一次 `recreate()`，避免「切主题 + 改外观套件」短时间连投两次 RECREATE、第二个正好落在「Fragment 已 onDestroyView、Activity 还没 onDestroy」窗口内于重建路径上撞已销毁 Fragment；漏掉的重建由 1.5s 安全网补发（`recreatePending` 复位时一并放开 `recreateRequested`）。

## 1.23.1 版（2026-11-01）

本版重做「我的」设置页的交互与分区：主题模式改为行内分段控件一次点击直达，Web 服务行把开关与「复制地址/浏览器打开」拆成恒定可预测的两套手势，设置分区按用户任务域重新归并，并给设置内搜索加上命中高亮。

### 新增

- **主题模式行内分段控件**（替代原弹窗二次选择）：`MySettingsScreen.ThemeModeRow` + `ThemeSegmentedControl`，当前项高亮、一次点击直达；整行不抢手势，长标签（如「E-Ink(墨水屏)」）跑马灯兜底。
- **设置内搜索命中高亮**（`highlightMatches`）：搜索时把标题 / 摘要里命中的片段染成强调色，20+ 行结果里一眼看出「这行为什么被搜出来」；区分大小写只用于定位、染色按 query 长度算，并对全 Unicode 小写会变长（`İ → i̇`）的情况直接降级为不染色，避免 `addStyle(start>end)` 抛异常。
- **设置分区重组**（按用户任务域而非代码模块）：
  - 「阅读」+「外观」合并为「阅读与界面」（字号 / 行距 / 背景与界面设置本就是同一件事的两半，拆两区后字号常要在两处找）；
  - 书签 / 阅读记录从「阅读」区移到「数据与工具」区（与缓存 / 文件同属本机数据域，也让原「阅读」区不至于只剩 3 行独占标题）。

### 修复 / 优化

- **Web 服务行交互契约可预测化**：约定「整行点击 = 切换开关，行为恒定」，不再因服务是否在跑而改变点击语义；服务运行中的「复制地址 / 浏览器打开」收进 Switch 左侧的「⋯」入口（`moreVisible`），独立于整行开关手势。
- **搜索深链断链拦截**（debug 包）：`verifySubSearchOwners()` 进页面时校验一次「子项 ownerKey 必须命中一级行 key」，断链当场崩溃并打印缺口 key，避免搬行 / 改名时一边改一边忘、等到用户搜不到才发现；release 包不校验，避免线上无谓崩溃。
- **搜索过滤 remember 化**：`visibleSections` 加 `remember(sections, subSearchItems, searchQuery, webServiceState, autoTaskServiceState)`，开关状态 / 主题切换重组不再每次重跑全量过滤。
- **配置与文案**：`strings.xml` 新增 `config_category_reading_ui` / `config_category_data_tools`；`appearance_kit_summary` 重写说明预设包一键套用；`ServiceSwitchRow` 补 `Role.Switch` 无障碍语义。

## 1.22.1 版（2026-11-01）

本版把「评论打开方式」扩为四模式、新增离线评论模式与快照保鲜期，段评预热退避表落盘持久化，并强化 WebView 评论页的加载看门狗与失败自救。

### 新增

- **评论打开方式四模式**（原三模式扩展，`AppConfig.reviewOpenMode`）：
  - 网络优先（快照秒开）：该按钮有**保鲜期内**快照且能构造后台刷新器时，先用快照 0 秒可见，同时后台解析真实评论页覆盖（在线是终态）；无新鲜快照仍走原链路，语义不变。
  - 纯联网（不用快照）：打开这一步不接受任何快照，始终走 click/js 加载在线页；仅在线失败/超时且有本地快照时才切快照兜底，给「不接受先看到离线内容」的用户留出口。
  - 快照优先 / 仅快照：语义同前（先看缓存 / 完全不联网）。
- **快照保鲜期**（`reviewSnapshotTtlDays`）：过期快照在徽标标注「已过期」并退出「网络优先秒开」通道；快照优先 / 仅快照模式不受限（语义就是先给能看的内容）。
- **离线评论模式**：无网或不想即时发评时可记录为离线评论，三点菜单统一「发送离线评论（N）」、并支持导出与清空；离线快照浮「这是离线快照（不联网）」提示，发评前开模式即可统一发送。
- **段评预热失败退避表落盘持久化**（新增 `ReviewBackoffStore`，落 `filesDir/review_preheat_backoff.json`）：退避表原是纯内存、进程重启即清零，对「源规则坏了」这类持续性失败每个 App 启动都要重抓最近几章；落盘后跨启动生效，配合指数退避真正压住无效抓取，读坏文件按空表处理不阻塞预热。
- **段评跨段多选**：选区跨多段时「段评」菜单标注「· 第 N 段」；命中即用，与气泡直点同一主线程内存热命中通道（网络优先保鲜期内快照同样先 0 秒可见、后台刷在线页）。

### 修复 / 优化

- **WebView 评论页加载看门狗**（`BottomWebViewDialog`）：主文档进度 <100 且超过 12s 无进度推进判定卡住，触发失败页（重试 / 关闭 / 复制详情，JS 桥回原生），不再无限白屏；快照提示延迟 1.2s 浮出，避免秒开闪一下。
- **在线页覆盖前恢复阅读位置**：整页替换最新评论前记住原 scrollY（从页面内取 CSS px，避开 devicePixelRatio 偏移），换页后 `window.scrollTo` 回到原处，不再「正读着被弹回顶部」；覆盖时明示一次「已更新为最新评论」避免误以为页面自刷新。
- **快照徽标**：段评对话框顶部浮「快照 · N 前」/「· 已过期」，在线覆盖或失败页时收起，明确当前看到的是非实时快照。
- **快照热命中与缓存治理**：`ReviewSnapshotResourceStore` 仍先判 blob 存在再读索引（清空快照连 resources.json 一起删时不会因索引缺失抛异常）；段评气泡 / 锚点命中走主线程内存查询、命中即弹。
- **评论缓存压缩导出**（`BookCacheZip`）：离线评论 / 缓存导出走统一压缩，配套菜单入口。
- **配置与文案**：`AppConfig` / `LocalConfig` 新增保鲜期与离线评论开关持久化；`strings.xml` 补齐四模式、离线评论、快照徽标、失败页等文案；补 `ReviewBackoffPolicy` / `ReviewErrorPage` / `ReviewPreheatCoordinator` / `ReviewBubbleCacheMark` 单测。

## 1.21.1 版（2026-10-29）

本版给评论快照加上「清空 / 占用统计」与「快照 · 非实时」来源标识，并修复日 / 夜切换后部分页面停留旧主题的问题。

### 新增

- **评论快照手动清空 + 占用统计**：「缓存管理 → 评论快照状态」对话框新增统计行「已缓存 X 章 · 占用 Y」与「清空」入口，确认后删除本书全部评论快照（含章节状态文件）并失效内存计数；阅读时重新联网加载、也可重新缓存。配套 `ReviewSnapshotStore.totalBytes` / `clearAll`。
- **「快照 · 非实时」来源标识**：段评对话框显示缓存快照内容时浮出顶部徽标（在线覆盖 / 加载失败页时收起），让用户明确当前看到的是非实时快照而非实时页面。

### 修复 / 优化

- **日 / 夜切换后页面停留旧主题**：`ThemeConfig.applyDayNight` 三步（applyTheme / initNightMode / upDefaultCover）各自容错，任何一环异常都不阻断末尾 `MAIN_THEME_BACKGROUND_CHANGED` 与 `RECREATE` 事件投递（否则 View 版页面如经典发现页书源框停留旧主题）；`MainActivity` 的 `recreate()` 改到脱离系统配置分发同帧后再 `post` 执行（避免被 ActivityThread 合并丢弃），1.5s 安全网在事件后本实例仍存活时补发一次、`isFinishing/isDestroyed` 时不再 `recreate`（不遮挡退出流程）。`ExploreFragment` 订阅主题背景变化事件并自行 `refreshClassicRowTheme`（书源框及其内选项框实时换色），后台切换日 / 夜回到页面也补刷。
- **清空快照后不崩**：`ReviewSnapshotResourceStore.open` 先判 blob 文件是否存在再读索引，清空快照连 resources.json 一起删掉时仍在途的图片请求按「资源不存在」走网络，不再因索引缺失抛异常。

## 1.20.1 版（2026-10-28）

本版新增凭据静态加密存储（AndroidKeyStore + AES-GCM），并配套加固 Web 服务鉴权与若干健壮性 / UX 修复。

### 新增

- **凭据静态加密存储**（新增 `SecurePrefs`，附 `docs/hardening-and-ux-plan.md`）：WebDav 密码、S3 密钥 / SessionToken、AI Tavily Key、Web 服务访问口令此前以明文存于 SharedPreferences（设备遗失或越权读取 root / adb backup / 同签名应用即可拿到全部凭据），现改用 AndroidKeyStore 里的密钥做 AES-GCM 加密落盘（格式 `[前缀]+Base64(version|ivLen|iv|ciphertext)`，每条独立 IV）。兼容与降级：不带前缀的明文按原样返回（兼容历史数据）；KeyStore 异常（密钥丢失 / 硬件异常）时降级写明文不丢功能；密文解不开（典型是换了设备恢复备份）返回 null 按未设置处理、用户重填即恢复，绝不会把密文当明文导致认证永远失败。API < 23 无 KeyStore AES-GCM 直接明文（与旧行为一致）。`webServiceToken` 读取在 `[lock]` 内缓存解密结果与 SecretKey，避免每个 HTTP 请求多次 IPC 串行。

### 修复 / 优化

- **Web 服务无口令时仅本机可访问**：未设置访问口令时 `HttpServer` / `WebSocketServer` 绑回环地址 `127.0.0.1`，防止同局域网设备在无鉴权状态下增删书源、删书、读取登录态（设口令后才绑所有网卡放开局域网）；新增提示「未设置访问口令，Web 服务仅本机可访问」。`WebServiceGuard.isEnabled()` 改为看「键是否存着」而非「能否读出明文」——密文解不开时不再 fail-open 全部放行（已设口令却取不出明文一律拒绝）。
- **崩溃 UX**：`CrashHandler` 后台线程不再 `Looper.loop()`（原会二次抛 "No Looper" 把进程判死），直接安静退出、与吸收语义一致；未捕获异常不再弹完整堆栈（暴露路径信息且对普通用户是噪音），改为简短提示「应用遇到错误，崩溃日志已记录，可在关于页查看详情」，详细日志已落盘、下次启动有崩溃提示。
- **书源评分删除前缀关系修复**：`SourceConfig.removeSource` 原用 `startsWith(origin)`，源 URL 存在前缀关系（a.com 与 a.com.cn）时会误删他源评分，现按最长源 URL 匹配归属、无法无歧义判定的 key 保守保留（宁剩孤儿 key 不误删）。
- **弹幕图文加载治理**：`DanmakuAdapter` 把「每条弹幕裸起一个 Thread」（原 FIXME 遗留）换成共享 IO 协程 + LruCache(8) + 在途 URL 去重，高频图文弹幕不再爆线程、重复 URL 不重复下载。
- **并发可见性**：`WebService.isRun` / `hostAddress` 加 `@Volatile`（服务线程写、网络回调线程读）。

## 1.19.2 版（2026-10-28）

本版是一轮缓存 / 媒体 / 漫画 / 并发相关的修复与内存治理，无新特性。

### 修复 / 优化

- **漫画进度监听按身份移除**：`MangaVH` 记录当前进度监听器引用与图片地址，回收 / 失败时按引用相等移除（`ProgressManager.removeListener`，新增），不再按 URL 无条件删除——避免误删同一地址在其它 VH 或重试后新注册的监听导致进度条停死；`MangaAdapter` 复用之。
- **评论快照章数计数并发修复**：`ReviewSnapshotManager` 给「取 set + 标记已计数」与失效加同一把锁，否则 invalidate 在两步之间插入会留下永不回填磁盘的孤儿 set、计数长期偏低；`ReviewSnapshotStore` 在按龄 / 按总量两条删除路径之后都统一失效内存计数，尺寸回收删掉的快照不再让计数虚高。
- **内存与缓存防无界增长**：`CacheManager` 容量淘汰时同步清掉 `memoryDeadlines` 条目（否则无界慢涨）；`AnalyzeRule.splitSourceRuleCacheString` 加列表上限 16，避免异常长规则串列表撑大单次解析任务内存；`VideoPlay.chapterLinkCache` 原本只按 TTL 过滤从不删除、条目滞留到进程结束，现每次写入顺手清掉过期条目；`RuleUpdate` 规则导入中转缓存新增 30 分钟 TTL，用户点了更新却取消导入时条目不再一直滞留。
- **取消语义修正**：`CacheBook` 下载被取消（用户停止）时真正上抛取消，不再继续走云回退把「用户停止」当下载失败（计入重试预算、在已取消协程里继续网络请求）；`LibrarySearchViewModel` 被新搜索取代的取消复位 `_searching` 后向上抛，避免把新搜索刚写入的结果闪成空列表。
- **插图编辑对话框读图移 IO**：`IllustrationEditDialog` 选择媒体后读字节放 IO 线程（避免整文件读进内存卡主线程 / ANR），并用代际号丢弃快速连续选择时的过期结果、对话框已关时不再对空 context 抛异常。
- **并发可见性**：`AiReadAloudUsageRecordActivity` 的 `selectedIds` 改到主线程读写（与 bind/toggle 主线程访问竞争）；`Debug.isChecking` / `startTime` 加 `@Volatile` 保证校验线程写、UI / log 读可见。

## 1.19.1 版（2026-10-28）

本版新增「评论缓存静默通知」开关，并把评论缓存从前台服务改为进程内抓取（不再常驻通知栏）；同时把一批易崩 / 易膨胀的逻辑抽成纯函数策略并配单测。

### 新增

- **评论缓存静默通知**（高级设置新增 `cacheReviewSilent`，默认开）：开启后评论缓存的进度、完成与失败都不再出现在通知栏，仅正文 / 媒体缓存任务继续正常通知。仅在「同步缓存评论」开启时显示。判定逻辑抽到 `CacheNotificationPolicy`——静默时评论任务从通知可见列表剔除，仅剩评论任务在跑（或刚跑完）就不再打扰，正文 / 媒体完成通知照旧。
- **评论缓存改为进程内抓取**：删除前台服务 `ReviewCacheService`，改由进程内 `ReviewCaptureHost` 完成抓取。Android 规定前台服务必须挂一条通知，改后评论缓存默认不再产生任何持久通知；进程被回收时任务状态落盘，下次启动把 RUNNING 恢复成 INTERRUPTED 再由 `CacheWorkerDispatcher` 重新派发，评论不会丢、只是重跑一轮。

### 优化 / 修复

- **策略逻辑纯函数化 + 单测**（新增 9 个 Policy / Host + 对应测试，边界可锁定）：
  - `SqliteInQueryPolicy`：IN 查询参数分片（上限 999、取 500），一次传上千 bookUrl/id 不再抛 SQLiteException；`BookCollectionDao`/`LibrarySearchIndexer` 等改用之。
  - `CacheExpiryPolicy`：内存缓存层此前不看 deadline，导致「设了 TTL 的缓存」在内存命中时一直返回过期数据（TTL 形同虚设），统一两层判定（MEMORY_HIT / MEMORY_EXPIRED / DISK_HIT / MISS）。
  - `CoverThumbnailPolicy`：封面缩略图目录原来只增不减会无限膨胀，按保留期 + 大小上限回收；`CoverThumbnailCache` 接入之。
  - `CacheRetryPolicy`：终态副作用重试设上限 20，避免无上限每 15 秒空转常驻协程。
  - `ReviewBackoffPolicy`：退避键改用 `bookUrl|chapterUrl`（原用章节序号，换源后同一序号指向另一章被旧章退避白白跳过）；`ReviewPreheatCoordinator` 接入。
  - `ReviewPaginationPolicy`：评论分页页数上限 200，防止接口一直 `has_more=true` 且 cursor 不重复的死循环占住唯一 worker；`ReviewDataCapture` 接入。
  - `IconSampleSizePolicy`：底栏 / 主题图标（用户自备大图）先按 2 的幂降采样，避免主线程解码几十 MB 卡 UI。
  - `ReadBookChapterIndexPolicy`：承接 `BookHelp.clampChapterIndex`（目录变短时夹回章节号），阅读 / 漫画 / 听书统一调用。
- **并发安全**：`ReadBook.preDownloadTask` 加 `@Volatile`，后台 executor 写入、主线程换书 / 退出读取，避免读到过期值漏取消留下孤儿 Job。

## 1.18.3 版（2026-10-28）

本版是一轮防御性加固：把各处「坏偏好值 / 目录变短 / 导出途中目录变短 / 超时与取消语义」会引发的崩溃都兜住，并修一个缓存文件名正则 bug。

### 修复 / 优化

- **偏好坏值防御**：`AppConfig` 多处把会崩的 `require` 改为降级夹取——`threadCount` 夹 1–999（0 抛异常、负数死锁）、`downloadChapterIntervalMillis` 非负、`mangaAutoPageSpeed` ≥1、`mangaEInkThreshold` 夹 0–255、`reviewOpenMode` 白名单回退网络优先。设置页的 min/max 只护 UI，旧备份/手工改 SP 的坏值由这里兜住。
- **数据修复新增坏值夹取**：`ReaderDataRepair` 把「按序号取枚举/布局」的 `bookshelfSort`(0–5)、`bookshelfLayout`(0–6)、`chineseConverterType`(0–2)、`systemTypefaces`(0–2) 统一夹回合法区间，坏值不再让书架排序/繁简转换/系统字体落到未定义分支；`REPAIR_VERSION` 112→113（新规则必须递增，否则已修复设备不再跑等于白加）。
- **目录变短章节号越界**：`BookHelp` 新增 `clampChapterIndex`（目录变短、换源删章、模拟章节数变化时把持久化 `durChapterIndex` 夹回有效范围），`ReadBook`/`ReadManga`/`AudioPlay` 进入阅读态前夹取（不再「下一章永远翻不动 / 越界报错」），`CacheManageActivity` 打开缓存章节时按当前目录长度夹取再写回；`AudioPlay.next/prev` 在目录未到位（`chapterSize==0`）时退出，避免 random 空区间、`%0` 抛异常。
- **段评 / WebView / AI 超时与取消语义修正**：`ReviewDataCapture`、`BottomWebViewDialog` 内层 `withTimeout` 的超时（TCE）按「网络获取失败」走快照兜底，只有真正取消（离开页面）才向上抛；`AiToolExecutor` 用户点「停止」产生的真正取消必须上抛，不再降级成 `{"ok":false}` 让 agent 继续下一轮（内层超时仍按超时处理）。
- **导出优化与健壮性**：`ExportBookService` 章节收集够了即 `break`（原 `return@forEachIndexed` 只跳过当次迭代、白跑整目录）；导出途中目录变短时 `subList(from>to)` 会越界，端点按真实条数 `coerce` 夹取。
- **缓存文件名正则 bug**：`BookHelp` 误写双反斜杠 `\\d`（在 raw string 里匹配字面 `\d`），导致带序号的缓存文件名（`%05d-…nb`）识别不到，改回单反斜杠。

## 1.18.2 版（2026-10-27）

本版修复离线缓存起点章节错判（跳章后从第一章重抓）与目录变短后的反向区间。

### 修复

- **离线缓存起点用实时阅读进度**：阅读页缓存对话框与缓存页「继续缓存」，当缓存对象正是当前在读书籍时，起点取内存实时进度 `ReadBook.durChapterIndex`（此前用落库进度 `book.durChapterIndex`，本次会话跳章后未必已同步、仍显示第 1 章），避免跳章后离线缓存 / 评论增量缓存从第一章重抓。`CacheActivity` 与 `BaseReadBookActivity` 两处同步修复。
- **末章 clamp 防反向区间**：起点与末章按目录长度夹紧，目录刷新变短后 `durChapterIndex` 越界导致的反向区间（提交直接报错）不再出现。

## 1.18.1 版（2026-10-27）

本版新增「预取下一章」与「仅 WiFi 预下载」开关、正文加载骨架屏，并完善目录抓取完整性与进度提示。

### 新增

- **预取下一章**（阅读设置新增开关 `prefetchNextChapter`，默认开）：当前章正文就绪后后台抓取下一章并落盘，翻到下一章直接命中本地缓存、不用等网络（新增 `ChapterPrefetcher` / `ChapterPrefetchPolicy`）。同一时刻只保留一个预取任务，翻章快时旧任务直接取消不堆积；无网络 / 已缓存 / 正在下载 / 本地书 / 加载失败章节都不会预取。
- **仅 WiFi 预下载**（阅读设置新增开关 `preDownloadWifiOnly`，默认关）：移动数据下不自动预下载整本正文，避免和首屏抢带宽。

### 优化 / 修复

- **正文加载骨架屏**：`TextPage` 新增 `isSkeleton` 骨架占位页（`SkeletonLayout` 按固定宽度序列画线，同一页每次重绘形状一致），正文未就绪时显示灰色骨架条、替代「整页只有一句加载文案」的空白页，消除正文到达时的整页闪烁。
- **目录完整性保护**：`BookChapterList` 分页抓取失败（残缺目录）时，若库里已有更完整目录（新目录更短、或缺失旧章 url），沿用旧目录而非覆盖（`TocIntegrity` 纯函数判定）；目录单页失败按 2 次递增间隔重试。目录加载进度 / 无网络有文案（「正在加载目录 X/Y 页…」「已加载 N 章…」「当前无网络连接」）。
- **正文内存缓存**（新增 `ChapterContentCache`）：按字符数 LRU（上限 4M 字符 ≈ 8MB），key 带文件长度 + 修改时间、文件变化自动失效；翻章、排版重算、滚动预览、缓存检查反复读同一章时免去全量读盘。

## 1.17.1 版（2026-10-27）

本版新增发现页首屏快照缓存（秒开），并修复章节加载卡死、发现页刷新圈卡死与 RSS 清缓存误删。

### 新增

- **发现页首屏快照缓存（秒开）**（新增 `ExploreShowCache`）：进入经典发现分类列表时先展示上次浏览到的内容（含已翻过的页），后台网络加载从快照记录的下一页续拉并覆盖合并。缓存 30 天 TTL、单源最多 120 条（超长会话保留最新条目，保证快照尾部与续拉页码连续）；`exploreUrl` 变化自然换新缓存；任何读写失败静默放弃，绝不影响主流程。`ExploreShowViewModel` 进页 `restoreFromCache()`、每次增量/下拉刷新后 `saveSnapshotToCache()`。

### 修复 / 优化

- **章节加载卡死自愈**：`ReadBookContentLoader` 新增 stalled 检测——某章下载卡死 / 排版任务丢失 / 登记未释放，导致后续同章请求永远被挡成 `already_loading`、界面停在占位页时，超过阈值 `CONTENT_LOAD_STALL_TIMEOUT_MS` 强制丢弃登记并重试（`recoverStalledLoad` + `contentRetryCounts` 重试计数）；`ChapterLoadRegistry` 记录每章在途加载起始时间（`loadingStartedAt`）供判定。
- **发现页刷新圈卡死修复**：跳页会作废在途（含下拉刷新）请求，结果不走成功/失败回调，现主动收起刷新圈，避免下拉刷新与跳页连续操作时转圈卡死。
- **RSS 清缓存加确认**：`RssSortActivity` 清缓存删掉该源全部已缓存文章且不可恢复，现弹确认框，确认后 toast「已清空文章缓存」。
- **发现页空态**：分类未解析到内容时显示「未解析到分类」。

## 1.16.1 版（2026-10-26）

本版新增订阅源批量校验，并完善 RSS 管理页与阅读页的反馈与空态。

### 新增

- **订阅源批量校验**（新增 `CheckRssSource`）：订阅源管理页多选后点「校验」，逐源拉取默认分类页并解析文章列表，成功/失败（含耗时）显示在每行副标题，顶部显示「校验中 已完成 X/Y」。页面级轻校验（并发 4），离开页面即停，区别于书源校验的前台服务；复用书源校验超时配置，只认「校验成功/校验失败」终态，避免命中解析链路中间消息虚高进度。

### 优化 / 修复

- **批量操作有反馈**：订阅源管理页的启用 / 禁用 / 置顶 / 置底 / 加入分组 / 移出分组 / 删除，操作后即时 toast 数量（如「已启用 N 个订阅源」）；筛选菜单中当前生效项标「（当前）」，分组用打开时快照索引取原始名，避免标签加后缀后反推筛选条件错位。
- **空态更清晰**：订阅源管理页区分「还没有订阅源（引导导入）」与「搜索无结果（引导换关键词）」；RSS 收藏页空分组显示「这个分组还没有收藏，长按文章可加入收藏」，删除收藏给撤销窗口（undo snackbar）；RSS 文章页新增空态 TextView。
- **小提示补全**：订阅源编辑保存后 toast「已保存」；RSS 文章排版切换后 toast「文章样式：第 N 种」；`SourceHelp` 新增带撤销的订阅源删除（删除后回调完整实体供撤销）；「切换到经典布局」入口补足；`MainTopBarView` RSS 模式下显示更多按钮。

## 1.15.1 版（2026-10-26）

本版让书源管理页记住你上次的排序与分组方式，并改善空态提示，修复冷启动空态闪烁。

### 新增

- **书源排序 / 分组记忆**：`BookSourceActivity` 进入页面时通过 `restoreViewStates()` 从 `LocalConfig` 恢复上次的排序方式（`bookSourceSortName`）、升/降序（`bookSourceSortAscending`）与是否按域名分组（`bookSourceGroupByDomain`）；切换排序/分组后即时持久化。排序是高频习惯（常按更新时间/权重看源），不再每次进页面被重置回手动排序。`LocalConfig` 新增上述三项；存枚举 name 而非 ordinal，成员增删不会错位，空值/历史遗留非法值经 `parseBookSourceSort` 静默回退手动排序，绝不让坏偏好炸掉书源页。

### 优化 / 修复

- **空态提示更清晰**：`BookSourceScreen` 新增 `emptyHint` 入参——无书源时显示「还没有书源，点顶栏 + 新建，或从 ⋮ 菜单导入」，搜索无结果时显示「没有匹配的书源，换个关键词或清除搜索再试试」（新增两字符串）。
- **冷启动不闪空态**：新增 `isListLoading` 标志——首批书源数据（哪怕为空）到达前不渲染「还没有书源」空态，避免 Room 查询未返回时先闪一下误导性空态再变成列表。

## 1.14.6 版（2026-10-25）

本版完善段评系统的失败处理与健壮性，并补齐评论图片压缩的设置入口，无新功能。

### 新增 / 完善（体验）

- **段评加载失败页**（新增 `ReviewErrorPage`）：原来失败直接把异常堆栈糊到用户脸上，现按原因分六类（网络 / 超时 / 规则失效 / 空内容 / 快照缺失 / 未知）给出人话说明；「重试」只在有意义时出现——快照缺失是本地压根没这份数据，重试必然还是失败，故不给重试按钮。失败页经 JS 桥回原生触发重试。
- **加载较慢提示**：长时间无首帧时骨架屏上方显示「加载较慢，仍在努力…」，网络没连上时 toast「网络没连上，先显示本地缓存的段评」并回退快照。

### 修复 / 重构（健壮性）

- **评论引擎不再硬失败**：`ReviewDataCapture.supports` 原对未知协议 `require` 把整次抓取炸掉，现返回 false 让上层回退网页引擎（协议是书源侧声明，不该成崩溃点）；显式选「数据接口」但当前评论类型不支持时回退网页并记录日志（自动模式才静默回退，强制数据接口仍保留失败原因便于定位书源）。
- **快照自动清理**（新增 `ReviewSnapshotStore.prune`）：按保鲜期（天）+ 离线资源库上限（字节）淘汰过期/超额快照，每本书限频（避免每写一章都扫目录）；内存缓存以文件存在性为准，删后命中即失效。

### 优化

- **抓取结果复用窗口**：`ReviewDataCapture` 新增最近结果 LRU（15s、最多 4 条、单条超 512KB 不进窗口），同一评论页短时间内被多个入口（跨书同章节、预热 + 打开）抓取时直接复用，避免重复请求放大堆峰值。
- **高级设置补齐**：`AdvancedConfigFragment` 暴露「压缩评论图片」开关与「头像 / 评论图片压缩上限（KiB）」两个数值项（此前已在 AppConfig 生效但未进 UI）；顺手把源码编辑行数上限、数值设置上限从 `Int.MAX_VALUE` 收敛到合理区间。

## 1.14.5 版（2026-10-25）

本版修复「我的」页若干设置项图标崩溃，无功能变化。

### 修复

- **「我的」页图标崩溃**：`MyFragment` 里 RSS 订阅管理、阅读记录、AI 设置三个入口的图标原指向 `<selector>` 双态 drawable（`ic_bottom_rss_feed` / `ic_bottom_read_record` / `ic_bottom_ai`），被 Compose `painterResource` 加载 `<selector>` 时抛 `IllegalArgumentException`，会崩掉整个「我的」Tab。现改用单态矢量（`*_e`）。`MySettingsScreen.SettingsLeadingIcon` 补注释说明 iconRes 必须传 vector/位图，选择器不可直接喂给 `painterResource`。

## 1.14.4 版（2026-10-25）

本版重构设置页（原「其它设置」30+ 项平铺拆成四个分类页），并加固评论压缩/重试的健壮性，无新功能。

### 重构 / 优化

- **设置页拆分与归组**：删除 `OtherConfigFragment` 与 `pref_config_other.xml`，按主题拆为「阅读 / 网络 / 存储 / 高级」四个分类页（`ReadingConfigFragment` / `NetworkConfigFragment` / `StorageConfigFragment` / `AdvancedConfigFragment`，对应 `ConfigTag` 与 `pref_config_*.xml`）。`ConfigActivity` 顶栏新增面包屑（`parentPath`），进入子页显示路径。评论下载、DNS、主题等内部再按主题分节（评论缓存 / 抓取引擎 / 评论数据 / 楼中楼 / 网页快照 / 离线资源 / 重处理 / 超时重试 / 完整性；DNS 按功能 / 域名例外 / 测速 / 高级）。
- **共用声明式 helper**：`switch` / `choice` / `intChoice` 等各设置页共用的写法抽到 `ComposeSettingFragment`，新页面直接继承，不再每份各抄一份。

### 修复

- **评论压缩阈值下限钳制**：`reviewAvatarCompressionMaxKb` / `reviewImageCompressionMaxKb` 读写两侧钳到 `MIN_REVIEW_COMPRESSION_KB`（=1 KiB），历史坏值（0/负）读取时自动修正，避免压缩判定失效。
- **坏配置降级而非崩溃**：`ReviewSnapshotCapture` 阈值非正时按「不压缩」处理，不再 `require` 抛异常——坏配置只该降级，不该让整次抓取失败。
- **未知退避方式不再 error**：`ReviewDownloadConfig` 移除 `else -> error("未知评论重试退避方式")` 的硬失败分支。
- **折叠分区不静默失效**：`SettingSpecScreen` 过滤 `visible` 后重建 `SettingSpec` 时透传 `collapsible` / `collapsedByDefault`；带 `scrollTargetKey` 定位进来时 `forceExpanded`，否则目标项不在列表里定位会静默失败。

## 1.14.3 版（2026-10-24）

本版聚焦段评弹窗的打开速度与加载反馈，纯性能与体验优化，无新功能。

### 优化

- **加载骨架屏**（新增 `ReviewLoadingSkeletonView`）：弹窗从「点下」到 WebView 首帧之间原本是透明空壳、无任何「正在加载」反馈，主观上像卡住。现用几条与评论列表同构的灰条占位，内容出现后淡出。用自绘（仅一次 `onDraw`）而非塞子 View，避免骨架在弹窗打开动画期间参与测量/布局。
- **快照 HTML 内存直传**（`htmlDirect`）：热点路径把快照 HTML 直接从内存交给对话框渲染，不再同步写临时文件、不过 Bundle，构造即渲染；未走 `htmlDirect` 的调用方（网络失败回退快照）仍写盘作进程重建兜底。进程重建身份改为按 `chapterUrl + buttonSrc` 重读本地快照。
- **首屏图片让位**（新增 `ReviewSnapshotPageStyle`）：快照页图片是 `review-resource://` 自定义 scheme，每张都要跨进程回调取字节，若参与首屏布局与解码，正文就得等图片排完。现注入 `content-visibility:auto` + `contain-intrinsic-size:auto 160px`，视口外图片不解码不布局、文字先出来；`auto <fallback>` 让浏览器记住已渲染真实高度，回滚不二次跳动。注入幂等。
- **WebView 复用与预热**：新增页面内容指纹 `reviewPageIdentity(html, nightMode, textZoom)`——除 HTML 本身，夜间模式与文字缩放也会改写绘制/布局，任一项变化即判定为不同页面，避免拿到上一种配色/字号的成品页。配合 `PooledWebView` / `CommentWebViewSession` 的复用与预热（延迟 1.2s 预热），热点命中当前章时 `tryOpenCachedSnapshotImmediately` 立即打开。
- 新增 `ReviewSnapshotPageStyleTest` 锁样式注入与指纹判定行为。

## 1.14.2 版（2026-10-24）

本版修复段评/评论设置在阅读页不可达的问题，并收拢菜单逻辑，无新功能。

### 修复 / 重构

- **段评/评论设置搬到阅读页三点菜单**：1.13.1/1.14.1 加在 `book_read.xml` optionsMenu 里的「缓存评论 / 评论打开方式 / 段评快照保鲜期 / 仅 WiFi 预热 / 离线评论模式」在阅读页没有 UI 入口，等于点不到。现统一迁入真实入口——阅读页三点菜单的溢出操作（`ReadMenuComposeComponents.buildOverflowActions`），EPUB 直读模式按 `isEpub` 与图片样式/段落规则一致隐藏。
- **菜单逻辑收拢**：`ReadBookActivity` 移除对 `book_read.xml` 里这些菜单项的 `onPrepareOptionsMenu`/`onMenuItemClick` 处理，改由 `ReadMenu.CallBack` 的 `toggleCacheReview` / `togglePreheatWifiOnly` / `toggleOfflineReviewMode` / `showReviewOpenModeDialog` / `showReviewSnapshotTtlDialog` 统一转调；「离线评论模式」原来两份切换逻辑合并为 `toggleOfflineReviewMode()`，避免双份漂移。
- **新增提示文案**：缓存评论开关开/关的 toast（开启即恢复段评预热、关闭即停预热）。

## 1.14.1 版（2026-10-24）

本版补齐段评/评论缓存的可视化设置，并加固点击与预热链路的健壮性。

### 新增

- **设置页「评论缓存」分区**（`OtherConfigFragment`）：总闸「缓存评论」（默认开，关闭即停段评预热、已缓存仍可离线看）；其下「自动下载评论」（阅读/书架刷新时按预下载窗口自动抓，默认关）、「缓存楼中楼回复」（默认开）、「缓存评论头像」（默认开）、「缓存评论图片」（默认开）、「压缩评论者头像」（默认开）。
- **阅读菜单新增两个对话框**：「评论打开方式」（网络优先 / 快照优先 / 仅快照，段评图标直点与选中文字菜单共用此值，`reviewOpenMode` 由只读改可写）；「段评快照保鲜期」（预设 1 / 3 / 7 / 30 天 / 不保鲜）。菜单标题实时显示当前选项。

### 修复 / 完善

- **段评点击更稳**：快照文件损坏 / 身份不符（读取 `require` 抛错）按「无快照」处理，按各自模式回落网络或提示，不让一个坏文件卡死点击链路；规则已删除 / 点击值解析失败时立即以「无 URL」收场，不再空转等满超时。
- **预热超时处理**：`ReviewPreheatCoordinator` 的解析 / 抓取超时（`TimeoutCancellationException`）不再被当作协程取消静默吞掉——单按钮超时按失败计入退避，避免一个慢按钮中止整轮预热导致本章剩余按钮与后续章节永远预热不到；「刷新单个按钮快照」也纳入同一套门控（缓存总闸 + 仅 WiFi）。
- **三模式语义统一**：`BookImgClick` 统一「网络优先 / 快照优先 / 仅快照」在图标直点与选中文字菜单下的行为一致。

## 1.13.1 版（2026-10-24）

本版新增「段评预热」能力并完善段评点击链路，含少量正确性修复。

### 新增

- **段评预热**：阅读页排版完成后，后台抓取「上一章 / 本章 / 下一章」的评论快照（新增 `help/review/ReviewPreheatCoordinator.kt`），翻章时自动取消在途任务，同时最多一轮三章预热在跑。使用户点段评图标时本地已有快照，在「快照优先 / 仅快照」模式下 0 秒可见。与既有章节缓存任务互补，不抢其租约；两边以 `hasComplete` 跳过，重复抓取幂等。
- **仅 WiFi 预热开关**：设置项「仅 WiFi 预热段评」（阅读菜单内可切），开启后预热只在 WiFi/以太网下进行，不影响用户主动点击时的打开方式；移动数据与 VPN 均视为计流量网络（新增 `NetworkUtils.isWifi()`）。关闭限制后立即补一次预热。
- **段评快照保鲜期**：设置项「快照保鲜期（天，默认 3）」，过期不删除——点击时仍先用旧快照保证 0 秒可见，同时后台刷新覆盖；预热时对过期快照按「需重抓」处理。设为 0 表示永不过期。

### 修复 / 完善

- **段评图片点击源键一致**：快照打开与网络打开统一用 `paragraph_rule_<id>` 源键加载规则宿主（页内 ajax / 发表评论都走规则登录态），修复两者源键不一致导致弹窗行为漂移。
- **段落规则 pclick 支持**：段评按钮新增 `pclick` 字段，快照抓取与用户点击走同一 `ParagraphRuleProcessor.evalClick` 执行环境（传入当前协程上下文，翻章取消 / 超时可穿透进脚本），不再只支持旧 `click`/`js`。`ReviewSnapshotManager` 相应重构。
- **测试锁行为**：新增段评点击规则 id 提取、按钮提取、预热策略（窗口 / 退避 / 保鲜）单测，固化正确性。

## 1.12.9 版（2026-10-24）

本版包含两部分：一是 1.12.7/1.12.8 之后的一轮 review 修复（正文缓存与分章/读正文并发、书架「已更新」角标、全库搜索懒索引、分章进度与节流、编码切换单例），二是段评点击性能的编译缓存优化与两处相关修复。无新用户特性。

### 优化

- **段评点击编译缓存**：Rhino 处于解释模式，每次 `eval` 都会把整段脚本（兼容层 + jsLib + 点击脚本）重新解析并生成 IR，段评点击热路径每次点击都全量重编译，是点击响应慢的主要框架开销。现将固定文本按内容哈希缓存 `CompiledScript`，重复点击只执行不再编译（ctx 前缀仍每次求值，行为与原「一次拼接求值」一致，已用单测锁住）。新增 `ParagraphRuleCompiledScriptCacheTest` 覆盖缓存命中、分段求值语义一致性。

### 修复

- **正文缓存失效与真 LRU**：章节正文缓存原来存在失效/非严格 LRU 的问题，已修正为失效即清、按访问顺序真淘汰。
- **缓冲边界判断**：读取边界判断修正，避免跨界读取时多读/少读。
- **分章与读正文共锁**：分章（重分割）与读取正文共享锁，避免分章过程中读正文的数据竞争。
- **书架「已更新」角标漏赋值与查询缓存**：修复角标漏赋值，列表查询走缓存避免重复计算。
- **索引存在性改内存键集合**：全库搜索懒索引的存在性判定由查库改为内存键集合，避免重复建索引。
- **无规则分章进度**：没有分章规则时也能正确显示分章进度。
- **进度节流**：分章进度回调节流，避免频繁刷新 UI。
- **编码切换清单例**：`TextFile` 单例在切换编码时正确刷新 charset（此前要杀进程重进才生效）。
- **点击脚本取当前章**：点击脚本改用 `currentChapterForClick()` 取当前章，修复点击时使用的章节索引可能已过期、定位到错误章节。
- **目录缓存状态图标**：目录每章都显示缓存状态（已缓存打勾、未缓存云朵），此前仅当前章打勾、其余不显示。

## 1.12.8 版（2026-10-23）

本版聚焦「阅读本地 txt 书籍」的体验优化：修复跨界章节内容可能被截断的隐患，首次打开大文件时分章有进度反馈，编码误判会主动提示，并补上书架文件更新提示、详情页编码切换入口、已读章节内存缓存与本地书全库搜索懒索引。

### 修复

- **跨界章节内容可能被静默截断**：`TextFile.getContent` 里 `InputStream.skip()`/`read()` 均信任返回值，而二者都允许少读/少跳——章节跨越 8MB 缓冲边界时只读一次可能丢内容、skip 少跳则整章内容错位。已改为循环读满/跳满；同时不再依赖 `available()`（content:// 流的 `available()` 不保证返回文件总长，用它算缓冲大小可能把缓冲切小甚至异常），改为固定 8MB 循环读、读多少算多少。
- **切换编码后仍按旧编码解码**：`TextFile` 是按 bookUrl 复用的单例，`charset` 字段只在「探测编码」时刷新；用户在阅读菜单改过编码后单例被复用，`charset` 不刷新导致内容仍按旧编码解码（要杀进程重进才生效）。已在目录解析入口检测编码变化并刷新字段、清空正文缓存。
- 去掉分章结束时的 `System.gc()`/`System.runFinalization()` 强制 GC（掩盖内存峰值且阻塞 IO 线程数百毫秒）。

### 新增

- **大 txt 首次打开分章有进度**：按 512KB 解析块以 1% 粒度上报，阅读页正文区显示「正在解析目录 45%」——原来几十 MB 文件要白屏卡几分钟无任何反馈；换编码/换目录规则重分割同样受益。
- **编码误判主动提示**：自动检测编码后对前 512KB 解码样本统计替换符比例，超过 1% 时提示「检测到文件编码可能不正确，如乱码可在阅读菜单中切换编码」。
- **书架「已更新」角标**：本地 txt 文件在磁盘上被改动过（相对上次解析目录的时间）时，网格封面右下角显示「已更新」、列表项显示「本地文件已更新」提示行；打开这些书时阅读器本就自动重新分割目录，现在用户能事先看见。
- **详情页编码切换入口**：本地 txt 的「更多」菜单新增「切换编码（当前编码）」，候选与阅读菜单一致（UTF-8/GB2312/GBK/Unicode 等），切换后正在读这本书会立即重载，否则落库等下次打开生效。
- **本地 txt 全库搜索懒索引**：本地 txt 正文不落盘，网络书靠 saveText 钩子建的全库索引对本地书不生效；现在读到每一章时补建索引（有存在性守卫，不重复建），全库搜索可以搜到本地 txt 的已读章节。
- **已读章节内存 LRU 缓存**：`TextFile` 增加正文缓存（最近 12 章、单章上限 30 万字符），翻回看过的章节不再重复读文件+解码。

### 说明

- 章节标题净化对本地 txt 原本就已生效（普通引擎走 `getDisplayTitle` 替换规则、Epub 引擎走直读管线替换规则），本版无改动；真正跳过标题净化的是 EpubCore 模式下的 epub 书，属另一链路，留待单独处理。
- 本地 txt 懒索引在文件被外部改动且章节标题不变时不会自动重建，需要时在设置里手动重建全库索引。

## 1.12.7 版（2026-10-23）

本版继续为朗读（Read Aloud）子系统补全纯逻辑回归网，把音效预筛与 BGM 播放器中的可测纯逻辑抽到可单测的函数并锁定行为。全部为内部重构，无用户可见的功能变化。

### 重构（行为保持，靠新增单测锁行为）

- **音效预筛黑盒回归网**：`ReadAloudSoundEffectPreprocessor.process`（公开入口，纯函数）新增单测，覆盖空输入、cue 模式 trim/blank 过滤与去重、单命中字段正确性、同 cue 重复出现、段落偏移移位、exclude 上下文过滤（正反）、上下文字符数 `coerceIn(8,120)` 边界、结果按段落与位置排序。
- **BGM 播放器纯函数抽取**：`ReadAloudBgmPlayer` 中 cueKey 构造（`"$bookUrl|$chapterIndex|$cueIndex"`）与 bgm/sfx 两处音量计算（`(a*b*scale).coerceIn(0f,1f)`）抽为文件级 `internal` 纯函数 `buildCueKey` / `computeVolume`，新增单测覆盖格式与音量边界（满量程、半量、负量收敛、超量收敛、零量程）。

全量单测 1814 用例 0 失败（较 1.12.6 的 1792 +22）。

## 1.12.6 版（2026-10-23）

本版为朗读（Read Aloud）子系统补全纯逻辑回归网，把语音规划、响度/压限、角色预处理中的可测算法抽到可单测的纯函数并锁定行为。全部为内部重构，无用户可见的功能变化。

### 重构（行为保持，靠新增单测锁行为）

- **响度/压限算法抽为可测纯函数**：`ReadAloudSpeakerLoudnessManager` 中的 `rmsToDb`/`dbToRms`/`dbToGain`/`dbForGain`/`medianDb`/`speakerKey`/`parse`（含 legacy `rms` 字段推导与零计数过滤）提为 `internal`，新增单测覆盖 dB 互逆换算、说话人键分支、JSON 解析与旧格式兼容。
- **语音规划纯逻辑抽为可测**：`ReadAloudSpeechPlanner` 中的角色名归一化、段补全（越界收敛）、相邻段合并、对话左右侧分配（主角优先右侧）提为 `internal`，新增单测覆盖各分支。
- **朗读角色预处理建黑盒回归网**：`ReadAloudRolePreprocessor.process`（公开入口）新增单测，覆盖旁白/对话/冒号提示/跨段引用/心理活动/配置回退。
- **语音引擎配置 JSON 往返建回归网**：`SpeechRoute` 的 `fromJson`/`toJson`/`fromTtsEngineValue`（含 `toneId` 别名兼容、损坏容错、配置判定）与 `SpeechVoiceCatalogParser` 分组解析新增单测。

全量单测 1792 用例 0 失败（较 1.12.5 的 1748 +44）。

## 1.12.5 版（2026-10-23）

本版修复 Epub 排版中 rem 单位失效的问题，并继续把阅读器与 Epub 子系统的解析逻辑抽成可单测的纯逻辑、消除重复实现。发布前经两个独立代理交叉审查，全部存疑项与 git 历史逐字比对落锤。

### 修复

- **Epub 的 rem 间距失效**：解析 CSS 长度时先判 `endsWith("em")`，而 `"2rem"` 同样以 `"em"` 结尾，会先命中 em 分支并把 `"2r"` 当作数值解析失败，导致 rem 分支永远不可达——**用 rem 写的 margin/padding 实际被忽略**。已把 rem 判定提到 em 之前，并用测试锁定顺序（防再次被颠倒）。这是本版唯一的用户可见变化。

### 重构（行为保持，靠新增单测锁行为）

- **Epub CSS 值解析抽为纯对象**：`TextChapterLayout` 中 14 个私有的颜色/长度/间距/盒简写解析函数抽为 `EpubCssValues`。原实现依赖 `android.graphics.Color.parseColor`（无法在纯 JVM 单测中使用），改为手写 ARGB 打包，行为与 `Color.parseColor` 逐个取值比对一致，从而可在 JVM 上直接单测。`TextChapterLayout` 只保留一行委托，调用点零改动（行 2869→2859）。
- **消除 Epub 子系统的重复副本（−200 行）**：同一套 CSS 解析此前被复制到 `EpubFile`/`EpubLayoutEngine`/`EpubBoxBuilder`/`EpubDomBuilder`。逐函数比对确认行为完全等价后统一到 `EpubCssValues`；顺带修正层级倒挂（`EpubCssValues` 从 ui 层移到 model 层，避免 model 依赖 ui）。**hsl 差异保守处理**：`EpubLayoutEngine` 支持 hsl、`TextChapterLayout` 不支持，本次不擅自增删任一侧的 hsl 能力。
- **书籍显示样式决策抽为纯策略**：`upWebBook` 中的"图片样式默认值 / 翻页动画重置"规则抽为 `BookDisplayStylePolicy`（9 个单测）。
- **锁竞态窗口补测并关闭**：ReadBook 拆分时加载状态由一把锁拆到多把锁，跨锁安全靠世代号守卫。新增 `ChapterLoadRegistry` 并发测试（8 线程交替 begin/finish/cancel + 常驻 clearLoads）与"旧世代结果不得复活加载记录"用例，实证该窗口安全。
- **Epub CSS 解析基础建回归网**：`EpubCss`（906 行纯 Kotlin）新增 24 个单测，覆盖括号/引号内分隔符不被误切、`!important` 剥离、引号归一、`@font-face` 解析、规则与选择器拆分等边界。

### 审查

- 对 1.12.4 之后的全部提交做交叉审查：两个独立代理并行审 + git 历史逐字落锤，结论零隐藏 bug；修复唯一发现的求值时机差异（`getContentRule()` 恢复为仅在样式为空时调用）。

全量单测 1748 用例 0 失败。

## 1.12.4 版（2026-10-22）

本版完成 `ReadBook` 的拆分重构，并修复一个预下载越界问题。发布前经独立交叉审查，全部存疑项与 git 历史逐字比对落锤。

### 修复

- **预下载章节索引越界**：预下载选章的前向区间用 `min(当前章+预下载数, 总章数)` 作闭区间上界，会把并不存在的"第总章数章"加进下载计划；后向区间没有下限，会加入负索引。下游缓存提交不做范围校验，会为一个不存在的章节建缓存任务。已把索引夹到合法范围（选章逻辑同时抽为 `PreDownloadPlan` 纯函数，6 个单测覆盖边界）。

### 重构（行为保持，靠新增单测锁行为）

- **ReadBook 拆分**：章节内容管线（缓存优先取正文 → 书源下载 → 装进前后章节槽位，含加载竞态守卫与三个槽位锁）整体搬到新类 `ReadBookContentLoader`（约 982 行）；在途加载记录收拢为 `ChapterLoadRegistry`；排版键计算、进度同步决策分别抽为 `ChapterLayoutKey`、`ReadProgressSyncPolicy` 纯函数。`ReadBook` 由 2080 行减到 1362 行（−35%），对外调用面零改动。

## 1.12.3 版（2026-10-22）

本版是阅读页 F/G 区拆分重构的收尾，纯内部重构，无用户可见的功能变化。

### 重构（行为保持，靠新增单测锁行为）

- **F 区章节标题装载抽离**：将 `PageView` 中的 F 区章节标题装载逻辑（主流程、提交/延迟提交、恢复路径、兜底绘制、滚动模式全块、预热、就绪判定、全部槽位状态与 `ScrollAdvTitle`）整体搬到新类 `AdvancedTitleLottieController`（约 1034 行），`PageView` 由 2074 行减到 1200 行（最初 2821 行，累计 −57%）。控制器只通过新增宿主接口 `AdvancedTitleHost`（18 个方法）接触外部。本次完成 F/G 区拆分（G 区页眉页脚动效装载已在 1.12.2 抽为 `AdvancedTipLottieController`）。
- **只搬不改**：代码逐字复制，关键长注释随代码一起搬移；`PageView` 仅保留 `dispose` 编排、`freeze/resume` 动画、`setContent` 调度骨架、`flushPending` 编排。阅读页包 111 个单测全绿，全量 1637 用例 0 失败。

## 1.12.2 版（2026-10-21）

本版是阅读页的一次纯内部重构，无用户可见的功能变化，主要为提升可维护性与可测试性。

### 重构（行为保持，靠新增单测锁行为）

- **PageView 拆分为纯逻辑模块**：将阅读页庞大的 `PageView`（减少约 782 行）进一步拆分——F 区槽位状态收拢进 `AdvancedTitleSlotState`；G 区页眉页脚动效装载抽出为 `AdvancedTipLottieController`（含请求门控 `AdvancedTipRequestGate`、动画冻结 `AdvancedTitleAnimationFreeze`、几何计算 `AdvancedTitleGeometry`/`AdvancedTitleScrollGeometry`、缓存 `AdvancedTitleLottieCache`、页面键 `AdvancedTitlePageKeys`、留存策略 `AdvancedTitleRetentionPolicy` 等）。
- **章节加载竞态守卫**：抽出 `ChapterLoadGuard` 纯规则（先于 `ReadBook` 内联逻辑），并补 `ChapterLoadGuardTest` 覆盖竞态场景。
- **阅读进度百分比计算**：抽出 `ReadProgressCalculator`（含 99.9% 特判）为独立实体并补单测。
- **验收与文档**：补真机验收清单（动效续播、进度 100%、重排、竞态）与遗留项现状；更新 `2026-10-18-refactor-plan.md`。

## 1.12.1 版（2026-10-19）

本版新增 Web 服务可选访问口令（堵住同局域网任意人可增删书源、读取登录态的安全缺口），并修复一轮 review 抓出的口令相关缺口与体验问题。

### 新增

- **Web 服务可选访问口令**：局域网 Web 服务现在可设访问口令，未授权连页面都打不开。口令可为空（默认，旧行为逐字节不变）。`AppConfig.webServiceToken` 控制，新增 `web/WebServiceGuard.kt` 统一守卫，支持 `Authorization` / `Cookie` / URL `?token=` 三种来源任一通过即放行；`HttpServer.serve` 统一校验（含静态资源）；返回页面时种 `Set-Cookie`，前端零改动。其它设置页新增「访问口令」入口，25 个单测覆盖分支。期间还修了一个真 bug：原按小写 `headers["cookie"]` 取值而浏览器发的是 `Cookie`，导致口令对不上，已改大小写不敏感取值。

### 修复

- **Web 口令 review 缺口（6 处）**：WebSocket（端口+1 的握手）原本完全无口令校验，`/bookSourceDebug` 等于把远程代码执行面暴露给同网段，已接入守卫；`HttpServer` 口令校验原在 `try` 内、守卫异常会被 `catch` 变 200 放行（fail-open），移到 `try` 外 fail-closed；口令保存时校验字符集（字母数字与 `_.@-`、4–64 位），避免含 `&=; ` 空格或中文时地址解析出的 token 与设置对不上、用户被锁在 401 外且无提示；调试日志对 query 里的 token 脱敏，明文口令不再落盘；`OPTIONS` 预检放行口令校验，避免启用口令后跨域 CORS 协商被 401 卡死且读不到错误；改口令后重启 Web 服务刷新地址（否则复制出的还是旧 token 地址）；口令比较改 `MessageDigest.isEqual` 常量时间比较。
- **401 返回 HTML 说明页**：口令启用后浏览器直接打开地址原本只返回 `{"msg":"unauthorized"}`，而前端对 401 与网络失败走同一拦截器统一提示「后端连接失败」，用户会以为服务没开。改为按 `Accept` 协商：浏览器请求（含 `text/html`）返回 HTML 说明页写清原因与解法（用通知里带 `?token=` 的完整地址），API 请求仍返回 JSON。
- **补文案**：补抽 `ReadAiFloatingPanel` 漏掉的两处 toast（「没有可用 Skill」「没有已启用 MCP」）。
- **RSS 适配器结论固化**：将 `RssArticlesAdapter1-4`「布局互不相同、ViewBinding 类型各异、无法泛型合并」的评估结论固化为注释。

### 优化

- **PageView 拆分第一轮**：先补 45 个单测锁行为，再把 Lottie 标题逻辑搬到 `LottieTitleJsonStyler.kt`、图片逻辑搬到 `LottieImageAssetDecoder.kt`（去 inner、改构造注入），`PageView` 由 2821 行减到 2465 行，`StyledLottieJsonCache` 随迁。
- **硬编码文案抽取**：抽出 `App.kt` 通知渠道名、朗读悬浮窗 13 处、AI 悬浮面板 7 处硬编码中文。

## 1.11.2 版（2026-10-18）

本版新增书架封面冷启动预热与 baseline profile 基线，并修复一轮自查 review 抓出的崩溃、数据回归与竞态问题。

### 优化

- **书架封面冷启动预热**：列表数据 collect 到、首帧渲染之前，先把前 12 本「磁盘上已有缩略图」的封面解码进进程缓存；首屏组合时直接命中缓存，避免默认封面先铺满再逐个补上（tab 切回/视图重建后尤其明显）。只解磁盘小图，不打网络、不解原图；新书维持原异步加载，落盘后下次即被命中。
- **baseline profile 基线模块**：新增 `baselineprofile` 模块采集冷启动与书架滚动两条轨迹，配合已有的 profileinstaller，缩短冷启动与首屏滚动的 interpreter 阶段。

### 修复

- **书源回收站撤销数据回归（1.9.1 引入）**：删除书源/RSS 源不再立即清掉源变量与源评分；改为「入回收站只删源本身、真删除（彻底删除/清空回收站/7 天过期）时才清附带数据」，撤销回来的书源登录态、JS 变量、评分不再归零。
- **书源编辑器编辑保存误清数据**：「URL 未变」的重存分支误加了 `deleteSourceVariables`，导致每次保存都清掉登录态/JS 变量，已回滚；并修正改 URL 时漏清 cache 表源变量的不一致。
- **回收站关闭时残留**：回收站功能关闭（无撤销窗口）时删除书源仍不清理附带数据，现按 `sourceRecycleBinEnabled` 分流，关闭即真删除并照旧清理。
- **恢复与过期清理竞态**：条目恰好过期的瞬间点「恢复」，`cleanupExpired` 会把它的变量/评分清掉、恢复出裸源；`cleanupExpired` 增加 `excludeId` 排除正在恢复的条目。
- **基线采集包名错配**：生成任务给 `:app` 装的是 release 变体（`io.legado.app.LegadoH`），`TARGET_PACKAGE` 却写的 `.debug`，导致 `generateBaselineProfile` 必然超时失败，已修正。
- **崩溃路径加固**：崩溃摘要写 `SharedPreferences` 由 `apply` 改 `commit` 同步落盘（`apply` 异步在进程被杀时会丢，导致下次启动没有崩溃提示）；`SimpleDateFormat` 共享实例非线程安全改为每次新建；`saveCrashInfo2File` 加 `runCatching`，崩溃收尾不因单点异常中断。
- **书架预热协程崩溃**：两个书架 Fragment 的封面预热在协程里调 `requireContext()`，collect 带 delay、Fragment 在窗口期销毁会抛 `IllegalStateException` 直接崩；改用 `appCtx`。
- **诊断导出健壮性**：`DiagnosticExporter` 临时文件改 `finally` 统一清理、logcat 子进程加 `destroy`、写目标失败时清掉可能留下的半截 zip。

## 1.11.1 版（2026-10-18）

本版新增外观套件删除与分组封面清除，并修复书籍信息组件拖拽排序错乱。

### 新增

- **外观套件删除**：导入的主题套件卡片新增删除按钮（仅对「导入主题」类型显示），可直接移除已导入的主题，此前只能编辑或长按、无法删除。
- **分组封面清除**：分组编辑弹窗的封面旁新增「清除」按钮，可清空已设置的分组封面，此前只能选图、无法去掉。

### 修复

- **书籍信息组件拖拽排序错乱**：组件排序改为「按条目身份 + 偏移量」在最新状态上重排，不再用拖动期间的过期列表快照。此前拖动过程中列表实时重排，同一帧内连续移动会基于旧索引计算，导致排序跳位、错乱。

## 1.10.2 版（2026-10-18）

本版修复目录章节整行点击失效的问题。

### 修复

- **目录整行点击**：`TocChapterRow` 此前点击只在子文本区域生效、整行空白处点不动；改为在行 `Row` 上直接挂 `clickable(onClick)`，整行任意位置点击都能跳转对应章节（保留 `interactionSource` 以便后续高亮态扩展）。

## 1.10.1 版（2026-10-18）

本版新增字体导入、书架阅读进度与视频跳过片头片尾，并修复字体路径、目录加载与 Android 17 局域网访问三方面的问题。

### 新增

- **字体导入**：字体选择弹窗新增「导入字体文件」，可多选 ttf/otf 直接复制进应用字体目录。部分 ROM 的系统文件夹选择器返回的目录 URI 查不到任何条目（列表为空且无任何提示），这条路径只用单文件授权、不需要目录授权，任何 ROM 都能用，复制后也不再需要保留授权。
- **书架阅读进度**：书架配置新增「显示阅读进度」开关（默认关，保持现有观感），开启后书籍行显示已读百分比。
- **视频跳过片头片尾**：视频设置新增总开关与片头/片尾秒数（默认 30 秒）。片头只在非续播时跳过，避免把续播进度一起跳掉；片尾在剩余时间不足设定值时自动进入下一集；片尾区间必须明显短于整集，避免短视频一开播就被判定为片尾而连续跳集。

### 修复

- **file:// 字体路径静默回落**：应用私有字体目录扫出来的字体是 `file://` 形式，旧代码直接交给 `Typeface.createFromFile` 会被当成不存在的相对路径，表现为「字体列表里勾选生效、正文却没有任何变化」。已补 `file://` 分支，字体文件夹被记成该形式时也能正常扫描。
- **字体文件夹读不出来没有提示**：授权失效或 ROM 返回空结果时，旧逻辑只给一个空列表，用户无法自愈；现在会说明原因并回退到应用内置字体目录。
- **目录加载失败无法继续阅读**：目录拉取失败或书源缺失（被删除/被禁用）时，优先沿用已有的章节记录，没有再从本地缓存反推一份，可离线阅读已缓存正文；URL 被改写导致缓存目录尚未迁移的情况无从恢复，照常报错。
- **Android 17 局域网访问**：Android 17（API 37）起「本地网络保护」会静默丢弃未授权应用的局域网流量，表现为连接超时而非报错。现在 Web 服务开启前会申请本地网络权限，未授权则提示并停止（避免开关开着、其它设备却连不上）；书源、WebDAV、本地 AI 等出站请求被拦时也会提示补授权。

## 1.9.4 版（2026-10-17）

本版修复阅读页与视频播放页跟随系统切换日/夜间模式时界面不刷新的问题。

### 修复

- **阅读页/视频页切日/夜不刷新**：这两个页面在 Manifest 声明了 `uiMode` 自行处理，系统切日/夜时框架只走 `onConfigurationChanged` 而不重建，AppCompat 的 `setDefaultNightMode` 也会跳过声明了 `uiMode` 的 Activity，使二级页那套「自动重建」机制在此失效——标题栏、XML 控件与旧主题弹窗会停留在旧配色，直到杀进程重进才恢复。改为像 `MainActivity` 一样监听 `EventBus.RECREATE` 主动 `recreate()`；阅读进度与朗读服务、视频播放进度均不因此丢失。

## 1.9.3 版（2026-10-17）

本版是一轮 RSS 与列表相关的稳定性修复与性能优化，并修复书架封面切换闪烁。

### 修复

- **RecyclerView 尾视图崩溃**：`RecyclerAdapter` 的 DiffUtil 对头/尾位置按「同为头/尾才匹配」处理，旧写法会把普通条目误判成尾视图，导致 `ViewHolder views must not be attached when created` 崩溃；同时修正条目/头尾为空时 `areItemsTheSame` 的返回值误判。
- **订阅规则重复与数据覆盖**：`RuleSub.id` 默认值改为 0 以真正触发 Room 自增（旧默认 `System.currentTimeMillis()` 使同毫秒新增互相 REPLACE 覆盖）；`maxOrder` 改为 `max()` 聚合，避免空表新增插到列表中段；新增 `insertIfNotDuplicate` 事务（查重+插入），防止连点保存、或与自动更新并发时产生重复 url 行。
- **RSS 解析健壮性**：新增 `extractJsFromRule` 统一解析 `<js>…</js>` 与 `@js:` 规则，旧写法在 `<js>` 缺结尾 `<` 时 `substring(4, -1)` 直接崩溃或静默丢失分类；JS 执行失败现在记入调试日志而非静默吞掉。
- **订阅源导入**：修复配置变化/恢复后重复导入；`selectStatus` 与 `allSources` 不等长时越界防御；多个 url 逐条导入，单条失败不再整体丢失已成功的来源。
- **RSS 阅读页**：`onSuccess` 回调改回主线程，修复 IO 线程弹 `DialogFragment` 的 `IllegalStateException`；`onReceivedSslError` 与上游一致继续加载，避免自签证书订阅源打不开；预加载 JS 拦截增加超时上限，避免阻塞 WebView 网络线程。
- **WebView 池**：销毁 scope 时只销毁闲置/重置中的实例，不再误拆使用中的共享实例（修复跨页、后台抓取时白屏与回调丢失）。
- **规则更新重试**：订阅规则拉取失败时回退检查时间，避免该订阅在后续周期不再重试。

### 优化

- **书架封面闪烁**：新增进程级封面位图缓存 `CoverMemoryCache`，tab 切回、组合重建时先用缓存位图做初值，避免整屏封面先回落默认封面再异步加载的闪烁；缩略图文件已在磁盘时本地解码后入缓存，省去 Glide 往返。
- **RSS 文章加载**：批量查询已存在文章链接替代逐条 count，一页 N 篇从 N 次查询降为 1 次；文章流收集用 `repeatOnLifecycle(STARTED)` 门控，页面不可见时不触发 DiffUtil 与 RV 更新。

## 1.9.2 版（2026-10-17）

本版修复跟随系统切换日/夜间模式时界面主题切换延迟与不一致的问题。

### 修复

- **系统切日/夜主题切换不一致**：跟随系统切换日/夜间模式时，改为先同步切换主题并即时重建界面，再异步投影外观套件。此前需等待耗时的套件投影（读取 `kits.json`、解析主题包、写入偏好）完成才切换，六个 Tab 会明显迟于系统栏与已自行重建的二级页；且投影中途的 `ThemeStore` 写入会让 Compose Tab 先换色、View Tab 等重建才换色，出现「部分 Tab 切换不一致」。
- **避免无谓重建**：外观套件投影新增本模式主题身份快照（主题名、目录名、主色、强调色、背景色、底栏色、背景图），只有真的改写本模式主题时才补发刷新与重建，未变化时不再触发重复重建。

## 1.9.1 版（2026-10-16）

本版新增书源删除撤销、书架空态引导与列表空态占位等体验改进，并修复目录替换半写、弹幕解析中断等问题。

### 新增

- **书源删除可撤销**：删除书源时弹出撤销提示条，点击「撤销」即可恢复被删书源；撤销同时清掉回收站中的对应副本，避免已恢复的书源仍留在回收站。
- **书架空态引导**：书架空时点击空态文案，直接提供「导入书源 / 添加本地书籍」两个入口，缓解新用户装完不知道从哪开始的问题。
- **列表空态与加载占位**：新增通用 `ListStatePlaceholder` / `ListLoadingIndicator`，搜索结果、RSS 源等 Compose 列表统一展示加载中、空态（如「没有找到相关书籍」）与错误态，并可带重试动作。
- **触觉反馈**：新增统一触觉反馈入口 `Haptics`，在组件层注入，长按等操作带震动反馈（设置中可后续扩展全局开关）。

### 修复

- **目录替换半写状态**：目录「先删后插」改为事务内完成（`BookChapterDao.replaceByBook`），避免中途失败留下半写目录；本地书、导出、漫画、视频、Web API 等调用点统一切换。
- **弹幕解析中断**：B 站弹幕解析改为安全类型转换（防 `ClassCastException`）；单条弹幕字段异常时只丢弃该条、不中断整体解析，失败计入调试日志。
- **默认数据导入**：默认 HTTP TTS、目录规则、RSS 源导入改为事务执行，避免导入中断留下残缺数据。
- **协程取消语义**：`VideoPlay` 预加载下一集失败时不再吞掉 `CancellationException`，避免破坏协程取消。

## 1.8.3 版（2026-10-16）

本版是一次全面的渲染与启动性能优化，并修复对话框在自定义背景下的文字可读性问题。

### 优化

- **启动提速**：数据库预热从主线程移至 IO 线程；`MainActivity` 的 ViewPager 仅保留相邻页常驻，不再一次性实例化全部 Tab 的 Fragment，降低首帧耗时与内存占用。
- **列表滚动流畅度**：`RecyclerAdapter` 引入 DiffUtil 增量刷新；首页、缓存章节、书管理等多个适配器改用 payload 局部刷新（勾选态、加载更多只刷对应控件，避免长列表整表重绑）；书架列表项标记 `@Immutable`，使 Compose 跳过未变化项的重组。
- **绘制/测量缓存**：EPUB 背景图、电量与信息栏文本宽度、阴影布局 Paint 等按需缓存，避免每帧重复解码与测量；`ShadowLayout` 仅在 padding 真正变化时才 `requestLayout`。
- **图片加载**：书籍封面恢复内存缓存；RSS 文章图补充磁盘缓存。
- **主题色板缓存**：`ThemeUiPalette` 增加进程级签名/色板缓存，避免每个列表项重复读取偏好与文件 `stat`。
- **默认开启渲染优化**：`optimizeRender` 默认值改为开启（仅在支持的设备上生效）。
- **Baseline Profile 安装器**：引入 `androidx.profileinstaller` 依赖，为后续 AOT 预热做准备。

### 修复

- **对话框文字可读性**：对话框文字颜色改为按实际背景明暗推导（而非全局夜间标志），修复自定义背景/卡片色下可能出现的深底深字、浅底白字。

## 1.8.2 版（2026-10-16）

本版修复阅读页打开时的崩溃。

### 修复

- **阅读打开崩溃**：`ChapterProvider` 的字体缓存字段 `typefaceCache` 声明位置调整到类初始化 `init` 之前，修复因 `<clinit>` 按声明顺序执行导致 `upStyle`→`getTypeface` 读取未初始化字段而触发的 `NullPointerException`（打开书籍必崩）。

## 1.8.1 版（2026-10-16）

本版修复若干稳定性与崩溃问题，并持续优化 Compose 状态收集。

### 修复

- **阅读并发安全**：下载章节的已完成/失败计数容器改为并发安全实现（`ConcurrentHashMap` / `newKeySet`），并配套加锁写入与线程安全合并，修复多线程下载时 `ConcurrentModificationException` 与数据损坏。
- **导入替换规则兼容**：`ReplaceAnalyzer` 支持根节点为单条规则对象（非数组 JSON）的导入，并跳过空项，避免导入失败。
- **空参数崩溃**：`PermissionActivity`（未传入权限列表）、`ExportBookService`（缺少 `bookUrl` / `exportPath` / `exportType`）改为安全处理并给出明确提示，不再空指针崩溃。
- **资源泄漏**：`ReviewSnapshotResourceHandle` 实现 `Closeable`，关闭时释放底层输入流。
- **重组重复订阅**：书源/替换/分组管理等多个对话框用 `remember` 包裹 Flow 收集，修复重组时重复订阅导致的数据重复与资源浪费。

### 优化

- 持续将 Compose 状态收集由 `collectAsState` 迁移到 lifecycle 感知的 `collectAsStateWithLifecycle`（含书架、发现、搜索、阅读、AI 等页面）。

## 1.8.0 版（2026-10-16）

本版将「自定义背景图下的文字可读性」从书架推广为全站通用能力。

### 新增

- **通用背景可读性组件 `BackgroundReadability`**：抽出自适应文字投影与行/卡半透明衬底逻辑，背景图模式下自动生效、普通主题零影响；已应用于书架、发现、目录、阅读记录、RSS 文章列表、搜索与首页等页面，复杂背景图下文字均清晰可读。

## 1.7.7 版（2026-10-16）

本版优化书架在自定义背景图下的可读性，并修复复制超大文本导致的崩溃。

### 优化

- **书架标签可读性**：自定义背景图模式下，书籍名标签增加自适应衬底条（浅色文字配深底、深色文字配浅底），普通主题观感不变；封面下书籍名增加轻投影兜底，复杂封面排版时文字更清晰。

### 修复

- **复制超大文本崩溃**：`sendToClip` 写入前先截断超大文本（如巨型崩溃栈），并对写入兜底异常，避免 `TransactionTooLargeException` 导致应用崩溃。

## 1.7.6 版（2026-10-16）

本版修复 JS 聚合源解析崩溃，并改善 RSS 纯文章源在主题下的可读性。

### 修复

- **JS 聚合源解析崩溃**：`AnalyzeByJSonPath.getObject` 显式指定 `read<Any?>`，修复 `$.data` 取回 JSON 对象时被错误强转为 `String` 导致的 `ClassCastException`（光遇聚合.json 等大量 JS 聚合源命中「详情页出错」的根因）。
- **RSS 纯文章源对比度**：纯文章源（`articleStyle<2`）文章态强制注入主题纯色底（`!important` 覆盖源背景图），保证日夜主题下正文清晰可读；图片样式源保持源样式不动。

## 1.7.3 版（2026-10-08）

本版增强订阅图文渲染体验，并修复图片加载与封面提取的若干可靠性问题。

### 新增

- **无图正文回退原网页**：新增 `rssNoImgIframe` 开关，图片样式订阅源（双列/三列）正文提取不到图片时，直接加载原网页由站点自身 JS 渲染图片；阅读菜单可切换，默认开启。

### 修复

- **图片加载兜底**：Glide 图片请求缺失 `Accept`/`User-Agent` 时补默认请求头，修复部分 CDN/WAF 图床因校验浏览器头而不返回图片的问题。
- **封面提取兜底**：订阅列表规则命中多个 img（返回多行 url）时，封面只取首个有效 url，避免封面错取。

## 1.6.2 版（2026-10-08）

本版增强气泡包与 RSS 能力，并扩展旧版数据导入来源，同时修复若干稳定性与安全问题。

### 新增

- **气泡 SVG 导入净化（`BubbleSvgPolicy.repair`）**：自动去除创作工具导出 SVG 的 `<?xml?>` 声明与 `<!DOCTYPE>`（含外部实体风险），并映射常见占位符为渲染器支持的 `${num}`/`${color}`，提升在 AndroidSVG 的渲染兼容性；导入与规整时自动 repair，校验与安全检查仍执行。
- **RSS 源收藏与分享**：订阅排序页新增「收藏源」「分享源」菜单。
- **旧版数据导入支持压缩包与单文件**：`ImportOldData` 重构为支持数据目录、旧版备份 zip、单个旧版 json（myBookShelf.json 等）三种来源，返回汇总消息并在异常时记录日志；备份设置页选择器支持选择 zip/json，导入过程加等待对话框与后台协程。
- **气泡交互完善**：气泡管理/编辑/快捷切换对话框与阅读页补充颜色选取等交互。
- **RSS 网页态收藏回查**：阅读页按当前网页地址回查收藏状态，星标显示与收藏库一致。

### 修复

- **网页态星标与收藏源**：修复网页态（无文章对象）星标状态陈旧、收藏源只增不减。
- **SVG 事件处理器校验**：收紧气泡 SVG 事件处理器校验，降低注入风险。

## 1.5.1 版（2026-10-08）

本版增强 AI 能力的安全性与可观测性，并修复若干稳定性问题。新增章节正文外发授权闸门、AI 配置敏感字段本地加密、全局请求限流与用量追踪；同时修复授权误放行、限流器死循环与 RSS 列数切换不刷新等缺陷。

### 新增

- **AI 正文外发授权闸门（`AiContentConsent`）**：阅读页问 AI、章节总结、多角色朗读等将章节正文发往第三方 AI 前弹窗告知并请求授权，支持「每次询问 / 始终允许 / 始终禁止」，可在「AI 设置 - 正文隐私授权」调整。
- **AI 敏感字段本地加密（`AiSecretCipher`）**：apiKey、自定义请求头等敏感配置经 AndroidKeyStore AES-256-GCM 加密存储，密钥不随备份导出；低版本或 Keystore 不可用时退化为明文。
- **AI 全局请求限流与退避（`AiRateLimiter`）**：令牌桶 + 指数退避，避免并发场景（agent 多轮 + 朗读多角色 + 总结）同时打满上游触发 429。
- **AI 用量追踪（`AiUsageTracker`）**：按日统计输入/输出 token 与请求数，并在 AI 设置页展示。
- **AI 书架工具增强（`AiBookshelfTool`）**：扩展书架相关 AI 工具能力。

### 修复

- **正文授权误放行**：移除进程内「仅本次允许」内存标记，避免误放行与状态不一致，统一以持久化首选项为准。
- **限流器死循环**：`acquire` 增加 `permits` 边界校验，防止超过桶容量时陷入无限自旋。
- **RSS 列数切换不刷新**：布局标签按列数判断，修复 2↔3 列切换时文字大小不刷新的问题。

## 1.4 版（2026-10-07）

本版修复备份/恢复数据丢失隐患、我的页偏好与主题切换崩溃，并修复订阅/发现页多处隐藏 bug，重构协程默认作用域。

### 修复

- **备份/恢复安全修复**：修复备份归档解包与配置读取时的数据丢失隐患，新增偏好文件备份与解密兜底，恢复流程加事务保护。
- **我的页与主题**：修复我的页偏好读取与主题切换导致的崩溃。
- **订阅与发现页**：修复订阅与发现页多处隐藏 bug，并重构协程默认作用域，修正并发与生命周期相关问题。
- **对话框回归**：修复近期改动引入的对话框显示回归。

## 1.3 版（2026-10-07）

本版聚焦稳定性，修复更新检测、书源解析引擎与并发/资源安全等多处隐藏 bug。

### 修复

- **更新检测更可靠**：修正 ABI 后缀匹配与 Content-Type 门禁，避免「有更新却提示已是最新」；过滤与代理转换空安全。
- **解析引擎容错增强**：JsonPath/XPath/正则/章节列表对非法输入（节点不存在、注入正则、空响应体、组合符空串）降级处理，修复多处崩溃。
- **并发安全加固**：封面失败 URL 集合改用线程安全结构；WebDav 主线程初始化改为异步；书架匹配器启动守卫原子化。
- **资源泄漏修复**：ContentObserver、ViewTreeObserver 监听正确反向注册；冻结检测循环加启动守卫。
- **空安全与清理**：多处 `!!`/`as` 强转改为安全调用与兜底；清理死代码与乱码串。

## 1.2 版（2026-10-07）

本版是一次发布流程回归与渠道收敛版本：发布改回本机构建双包，彻底移除 CI 发布与 Gitee 渠道。

### 优化

- **发布流程回归本机双包**：正式版（arm64-v8a，LegadoH 签名）与调试版（全 ABI，debug 签名）恢复由本机构建并上传 GitHub Release；构建与发布脚本参数化（版本号 H.x.y，versionCode 自动按基线偏移 + 提交数计算），修正包可直接重跑重传。
- **加速管理界面精简**：移除「更新通道」选项区（更新固定走 GitHub Releases），界面仅保留 GitHub 加速代理管理。

### 修复

- **Gitee 渠道彻底移除**：删除 Gitee 同步脚本、CI 同步任务与更新策略常量，检查更新仅剩 GitHub Releases 单通道。
- **本地构建兜底 versionCode 统一**：未显式传参时的兜底 versionCode 改为与正式发布一致的基线偏移方案（29860000 + 提交数）。

## 1.1 版（2026-10-07）

本版是一次面向独立发布的清理与修复版本：全面移除继承自上游 archive 的品牌、社群与发布残留，重构发布工作流，修复多个隐患。

### 优化

- **发布提速**：正式包（arm64-v8a + armeabi-v7a）与调试包改为并行异步构建，缩短整体发布时长；调试包与正式包同版本号打包进同一 Release，应用内检查更新可自选正式/调试下载。

### 修复

- **品牌与链接 H 化**：清理全部用户可见的「阅读Archive」残留文案（含 7 种语言），分享与关于信息统一指向 legado-H 仓库；移除无引用的上游 QQ 群/频道、收款码与作者邮箱字符串；本地调试兜底版本号改为 `H.dev.` 前缀，不再出现 `3.` 版本。
- **更新通道收敛**：移除指向第三方仓库的 Gitee 更新通道遗留代码，应用内检查更新收敛为 GitHub Releases 单通道，消除误拉上游安装包的风险。
- **Web 界面自动同步修复**：修复 Web 构建工作流仓库判断错误，导致 Web 前端产物不会自动提交的问题。
- **调试发布不再破坏正式包**：调试工作流改为只替换 Release 中旧的 debug 包，保留正式签名 APK，并不再覆盖 Release 更新说明。
- **版本号方案统一**：私有构建与调试构建的 versionCode 统一为基线偏移方案，避免 2027 年后时间戳数值越界干扰版本判定；私有构建不再抢占 latest 标记。
- **Gitee 同步脚本健壮性**：仓库地址改为环境变量配置，兼容低版本 Python。

## 1.0 版（2026-10-07）

### 新增

- **HTML 封面模板**：「我的 → 界面设置 → 封面」新增「自动生成封面」开关与「自动生成封面代码」入口。无真实封面地址的书籍可用 HTML 模板生成封面，模板渲染在固定 600x900 的 WebView 中，支持 `{{bookName}}`/`{{author}}` 变量；内置紫色渐变默认模板，支持多模板管理（新建、编辑、重命名、预览、删除、选用），模板变更后自动刷新书架封面（移植自 Max）。
- **发现页更多菜单**：现代发现页顶栏新增三点菜单，提供「编辑书源」「搜索书籍」两个动作，作用于当前选中的发现书源，与旧版长按书源菜单一致（移植自 Max）。

### 修复

- **封面加载自动重试**：封面请求失败或长时间无响应（挂起）时自动重试，单次请求 12 秒超时、最多尝试 2 次、间隔 1.5 秒，仍失败才回落默认封面；不再因网络抖动或请求挂起导致封面永久停留占位图（移植自 Max）。
- **目录加载失败回退本地缓存**：详情页拉取在线书目录失败时，若存在旧缓存目录则展示旧目录与原书籍信息，并提示「目录加载失败，已使用本地缓存目录」；无缓存时维持原有行为（移植自 Max）。

## 第十五版（2026-09-24）

本次更新带来四套内置阅读主题、固定画框的滚动阅读和独立加载模板，并集中改善 EPUB 分页、翻页响应及书籍详情页体验。更新内容覆盖第十四版之后的累计改动。

### 新增

- **四套内置阅读主题**：Minecraft、明日香、诡秘之主和哆啦 A 梦，分别呈现像素世界、赤色驾驶舱、塔罗牌阵和未来口袋。主题所需素材随应用内置。
- **滚动模板**：每章连续阅读，不区分首页与续页。哆啦 A 梦主题采用固定页眉、页脚和两侧装饰，只有中央正文框滚动；滚动模板的翻页方式固定为滚动。
- **模板翻页设置**：分页模板可保存自己的翻页方式，切换主题时一并应用。
- **EPUB 加载模板**：在「我的 → 界面设置 → EPUB 加载模板」中预览、切换、复制编辑及导入导出。内置「山茶花」和「极光航迹」，默认使用「山茶花」，背景延伸至状态栏并适配日夜模式。

### 优化

- **模板统一排版**：普通正文的 EPUB 模式由页面模板决定字体、配色、背景、页眉页脚和布局，隐藏不适用的原生排版入口。先建立模板及正文区域，再组合高亮并测量分页。
- **主题细节**：Minecraft 物品栏随页码九格循环，续页工具跟随切换，小白固定射箭；诡秘之主使用内置塔罗牌面与章节牌阵。部分主题配色随本地时间变化，精简诡秘之主等主题的持续动画以降低绘制负担。
- **翻页准备与缓存**：优先准备当前页和相邻页，复用前后页快照与有效的本地缓存；拖动期间优先处理当前翻页，减少后台预取、重复绘制和截图复制带来的等待。
- **详情页加载**：加载与刷新时保留已有封面、书名和简介，目录状态独立显示，失败可重试；减少重复请求和网页简介重载，后台页面及时暂停自身任务。
- **详情页操作**：调整定时任务入口，去掉单独占行的按钮；改善简介图片、展开状态与弹窗的加载和资源释放。

### 修复

- 修复引号、反引号和部分行尾符号被提前切到下一页，导致当前页留下大片空白的问题；同时校正带段评图片的行内分页。
- 修复部分模板首页正文空间未充分利用，以及滚动模板误报正文尺寸超限的问题。
- 修复加载或渲染失败后无法打开阅读菜单的问题，失败时可打开菜单更换模板。
- 修复连续翻页、回拖取消和跨章切换时部分截图衔接迟滞；保留翻页超时恢复，减少翻页卡住的情况。
- 移除内置加载模板「星海之门」。原先选中它的用户升级后自动使用「山茶花」，已有自定义副本继续可用。

页面模板用于普通正文的 EPUB 模式；加载模板单独设置。滚动主题保持整章连续正文，分页主题保留首页与续页设计。

## 第十四版（2026-09-17）

本次集中更新正文排版、高亮规则、页面模板与共用素材，并继续优化 EPUB 连续翻页和章节切换体验。更新内容覆盖第十三版之后的累计改动。

### 新增

- **普通正文支持 EPUB 渲染**：TXT 和书源正文可选择原生或 EPUB 排版，分别保存阅读设置，并保留原书目录、书签和阅读进度。
- **Reeden 高亮规则**：支持导入本地 `.red` 文件，提供搜索、启停、排序、编辑、预览、作用范围设置，以及全部或搜索结果导出。
- **高亮字体与图片选择**：可从素材库选择字体和背景图片，选择字体后自动更新样式中的 `font-family`。
- **自定义页面模板**：普通正文的 EPUB 模式可编辑首页 HTML、续页 HTML、CSS 和 JavaScript，支持预览、导入导出与独立备份。
- **内置横排、竖排示例**：提供「星幕月相」和「古籍竖排」，可复制后继续修改。
- **统一阅读素材管理**：支持浏览本地文件夹、导入图片和字体、搜索分类、预览、重命名、导出及复制引用；高亮规则和页面模板可以共用素材。
- **网络与 DNS 设置**：支持按功能选择 DoH 或系统 DNS，提供域名例外、预设与自定义服务及测速。

### 优化

- **优先保证翻页流畅**：扩大相邻章节预加载和页面缓存，流畅模式最多预热 4 章，极致模式最多预热 6 章，减少切换章节时的等待。
- **减少重复排版**：同章相邻页复用已排版的 WebView，减少长章节翻页时的重复文字扫描；手指按下时暂缓启动新的后台章节排版。
- **改善页面上下衔接**：优先接入能够完整放下的下一行，再均匀调整剩余间距，减少页底忽高忽低、末段间距突兀和内容裁切。
- **完善图片与气泡显示**：兼容更多行内图片、SVG、动态图片及软件气泡，优化缩放比例、资源加载和文字对齐。
- **完善模板与动效**：首页章名适配长标题和大字号，动效随当前页面状态暂停、恢复与清理。
- **改善详情页设置**：定时检测更新的文字和点击区域更清晰，沉浸式详情页提供入口；编辑书籍信息和标签弹窗支持完整滚动。

### 修复

- 修复沉浸式详情页自定义标签漏显、数量截断、长标签显示不完整，以及部分主题下对比度不足的问题。
- 修复多行高亮图案头尾缺失、边缘错位，以及标点或引号换行时左侧不齐的问题。
- 修复部分图片气泡偏大、偏下，或与对应文字被拆到两页的问题。
- 修复合法 JPG 素材被误报缺少结束符的问题。
- 修复高亮规则筛选排序、旧编辑结果覆盖新状态、已删除规则重新出现，以及重复导入未修复缺失图片的问题。
- 修复异常高亮匹配、损坏资源和失败恢复对现有阅读配置的影响；完善素材引用检查，减少误删仍在使用的图片或字体。
- 修复部分段评 WebView 关闭与复用时影响正文，以及切书后迟到的图片或排版结果覆盖当前页面的问题。

### 使用说明

- 高亮规则通过本地 `.red` 文件导入；复杂图片图案与 CSS 效果使用 EPUB 渲染，原生正文支持基础文字高亮。
- 普通正文的 EPUB 模式当前不启用段落规则与 `pclick`；原始图片 `click` 和替换净化继续支持。
- 页面模板用于普通正文的 EPUB 模式，提供独立备份；短章末页、强制分页和复杂插图保留自然布局。
- DoH 默认关闭，修改后需重启应用生效；WebView 网页自身请求和系统／第三方 TTS 不会自动使用原生网络分流设置。

本次提供 arm64-v8a 安装包。已完成自动化回归、浏览器渲染比较及安装包校验，尚未完成 Android 真机显示与触控手感验收。

## 历史记录

- [2026 年 7 月更新记录](docs/changelog/2026-07.md)
- [上游历史日志](docs/changelog/upstream-2022.md)
- [已经公开的版本](https://github.com/Rimchars/legado/releases)
