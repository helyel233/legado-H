# 阅读与书源 7 项功能优化 Implementation Plan（已拍板 + Ponytail 审查修订）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不触碰 6 个冻结文件、不升级 Room 数据库版本的前提下，用最小必要改动落地 7 项彼此解耦的阅读辅助与书源效率增强功能。

**Architecture:** 每项功能均拆分为「纯 Kotlin 领域模型/算法（100% JVM 单测覆盖）」+「Compose/ViewModel 薄接线层（复用 3.11.6 既有共享 UI 原语与 3.11.7 性能规范）」，并优先复用仓库既有基础设施（`CheckSourceService` 的 `R.string.misc_*` 标签、`utils/RegexExtensions.kt`、`BookHelp`、`ReplaceEditActivity`、`ImportBookSourceViewModel.updateEditedSource`、`SearchModel`）。

**Tech Stack:** Kotlin 2.3.10、Jetpack Compose (BOM 2025.10.00)、Coroutines/Flow、Room 2.7.1、JUnit4。

**Spec:** `docs/superpowers/specs/2026-12-22-reading-source-feature-suite-design.md`

## Global Constraints

- 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
- 严禁暂存、修改或还原 `.dsh/dsh-memory/`。
- 不升级 Room `AppDatabase` 版本（保持 `v120`）。
- 所有新增 Compose UI 必须复用既有共享原语（`AppDialogFrame`、`AppBottomSheetFrame`、`AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppSegmentedTabBar`、`LegadoMiuixCard`、`LegadoMiuixActionButton`、`AppStrokeTokens`、`DateFormatPool`），严禁引入 M3 裸控件、`remember { appDb.* }`、硬编码色值/字号/圆角/描边。
- 严格遵守 E-Ink 红线：`0ms` 动画（`AppMotionTokens.currentTween()`）、实底与高对比边框（`AppStrokeTokens.current(...)`）。
- 未获显式授权不执行 `git push`。

## Review Focus

- **免切换试读竞态、标题错位与状态隔离（Q1）**：快速连点两个候选源或中途关闭弹窗时旧请求必须取消且绝不写库；章节定位标题模糊匹配优先、索引兜底，严禁后台自动预拉（Task 1）。
- **书源诊断日志多异常归类与既有分组零冲突（R1）**：复用 `CheckSourceService` 既有 `R.string.misc_*` 标签不造第二套分组，调试跳转 `initialRuleTab` 越界安全钳位（Task 2）。
- **目录章号解析防误报与零首帧拖慢（Q3 / R5）**：卷标题/序章/番外/中文大数不误报；缓存字节大小统一经 `BookHelp.getChapterCacheByteSizes` 在 IO 懒采集，本地书直接跳过（Task 4）。
- **替换规则沙盒 3,000 字上限、500ms 熔断与 `@js:` 兼容（Q4 / R4）**：运行期复用 `utils/RegexExtensions.kt` 超时机制与 `@js:` 替换支持，非法正则或回溯超时不崩溃不卡主线程（Task 5）。
- **书源 9 模块 Diff 与全局导入开关优先级（Q5 / R6）**：单条 Diff 合并结果明确优先于 `BookSourceImportOptions`，经 `updateEditedSource` 刷新冲突态，未勾选本地字段 100% 保留（Task 6）。

---

### Task 1: 智能换源 + 免切换正文试读（方向 1，已锁 Q1）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeSourceScorer.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/changesource/ChangeSourceScorerTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeSourceComposeItems.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceDialog.kt`

**Interfaces:**
- Produces:
  - `enum class ChangeSourceSortMode { RECOMMENDED, FASTEST, LATEST_CHAPTER }`
  - `object ChangeSourceScorer { fun rank(items: List<SearchBook>, currentLatestTitle: String?, mode: ChangeSourceSortMode): List<SearchBook>; fun matchChapterIndex(chapters: List<BookChapter>, targetTitle: String, fallbackIndex: Int): Int }`
  - `data class SourceChapterPreviewState(val sourceName: String, val chapterTitle: String, val snippet: String, val loading: Boolean, val error: String?)`
  - `ChangeBookSourceViewModel.previewChapter(searchBook: SearchBook, currentChapterIndex: Int, currentChapterTitle: String)`（单槽 `previewJob` 取消前一次请求，仅手动点击触发，只读拉取不写库）

- [ ] **Step 1: 编写 `ChangeSourceScorerTest.kt` 失败单测**
  - 覆盖 3 档排序模式、`matchChapterIndex`（精确标题、去空白/标点模糊匹配、错位偏移匹配、无匹配回退 `fallbackIndex.coerceIn`）。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ChangeSourceScorerTest*"`
- [ ] **Step 3: 实现 `ChangeSourceScorer.kt`**
- [ ] **Step 4: 在 `ChangeBookSourceViewModel` 新增按需 `previewChapter` 与排序状态**
  - 严格仅手动点击「试读」触发，不做后台批量预拉；单槽 `previewJob?.cancel()` 防连点竞态；通过 `WebBook.getBookInfoAwait` / `getChapterListAwait` / `getContentAwait` 只读拉取目标章前 300 字纯文本，不写 `appDb`、不碰 `ReadBook`。
- [ ] **Step 5: 在 `ChangeSourceComposeItems` / `ChangeBookSourceDialog` 接入 UI**
  - 顶部增加 `AppChoiceChip` 排序条（推荐 / 最快 / 最新）；行项显示耗时 `AppStatusBadge` 与「试读」入口；点击弹出 `AppBottomSheetFrame` 展示正文片段并提供「直接切换到此源」按钮。
- [ ] **Step 6: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ChangeSourceScorerTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(changesource): add smart source ranking and on-demand chapter preview`

---

### Task 2: 书源四阶段诊断条 + 既有病因分组筛选（方向 2，已按 R1 精简）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/source/SourceDiagnosisEngine.kt`
- Create: `app/src/test/java/io/legado/app/help/source/SourceDiagnosisEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt`

**Interfaces:**
- Produces:
  - `enum class DebugStage { SEARCH, BOOK_INFO, TOC, CONTENT }`
  - `enum class SourceFailureReason { NONE, TIMEOUT, HTTP_BLOCKED, EMPTY_RESULT, JS_ERROR, NETWORK_ERROR }`
  - `data class StageDiagnostic(val stage: DebugStage, val status: StageStatus, val elapsedMs: Long?, val reason: SourceFailureReason, val summary: String)`
  - `object SourceDiagnosisEngine { fun parseStage(logLine: String, stateCode: Int): StageDiagnostic?; fun classifyError(message: String): SourceFailureReason; fun editTabFor(stage: DebugStage): Int }`
  - `BookSourceEditActivity` 新增 `Intent` extra `initialRuleTab: Int`（`coerceIn` 合法 tab 范围，传给 `BookSourceEditState.selectTab`）。
- Consumes: `CheckSourceService.kt:L154-331` 既有写入的 `R.string.misc_*` 故障分组标签（**不修改 `CheckSourceService`、不造第二套 `校验:*` 标签**）。

- [ ] **Step 1: 编写 `SourceDiagnosisEngineTest.kt` 失败单测**
  - 覆盖 4 阶段日志状态与耗时追踪、复合异常优先级归类、`editTabFor` 映射到 `BookSourceEditState` 合法 tab 索引。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*SourceDiagnosisEngineTest*"`
- [ ] **Step 3: 实现 `SourceDiagnosisEngine.kt`**
- [ ] **Step 4: 接入调试页四阶段诊断条与编辑页直达**
  - `BookSourceDebugModel` 暴露 `stageDiagnostics: StateFlow<List<StageDiagnostic>>`；
  - `BookSourceDebugScreen` 顶部用 `LegadoMiuixCard` + `AppStatusBadge` 展示 4 阶段条，点击失败阶段携带 `initialRuleTab` 直达 `BookSourceEditActivity`。
- [ ] **Step 5: 在 `BookSourceActivity` 筛选菜单直接复用 `R.string.misc_*` 故障分组**
  - 筛选菜单增加「校验故障筛选」快捷项，直接按 `CheckSourceService` 既有的 `misc_validation_timed_out` / `misc_js_broken` / `misc_domain_broken` / `misc_search_broken` / `misc_content_broken` / `misc_table_contents_broken` 过滤。
- [ ] **Step 6: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*SourceDiagnosisEngineTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(source): add 4-stage diagnosis bar, edit deep-link, and existing failure-group filters`

---

### Task 3: 书内全文搜索增强 + 全部书签筛选与 Markdown 导出（方向 3，已按 R2 修正入口）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/searchContent/ContentSearchFilter.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/searchContent/ContentSearchFilterTest.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/bookmark/AllBookmarkFilterTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/searchContent/SearchContentActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/searchContent/SearchContentViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkActivity.kt`

**Interfaces:**
- Produces:
  - `data class ContentSearchOptions(val useRegex: Boolean = false, val ignoreCase: Boolean = true, val cachedOnly: Boolean = false, val groupByChapter: Boolean = false)`
  - `object ContentSearchFilter { fun matchPositions(content: String, query: String, options: ContentSearchOptions): List<IntRange>; fun groupByChapter(results: List<SearchResult>): List<ChapterSearchGroup> }`
  - `enum class BookmarkSortMode { TIME_DESC, CHAPTER_ASC }`
- Consumes: `ui/replace/edit/ReplaceEditActivity.kt`（通过 `Intent` 传入预填 `pattern` 与当前书 `scope`）和 `help/export/BookmarkMarkdownExporter.kt`。

- [ ] **Step 1: 编写 `ContentSearchFilterTest.kt` 与 `AllBookmarkFilterTest.kt` 失败单测**
  - 覆盖普通/正则/大小写敏感匹配、非法正则安全降级、按章分组统计、书签按书筛选与时间/章节排序。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ContentSearchFilterTest*" --tests "*AllBookmarkFilterTest*"`
- [ ] **Step 3: 实现 `ContentSearchFilter.kt` 并接入 `SearchContentActivity` / `SearchContentViewModel`**
  - 增加 `AppChoiceChip` 开关条（正则 / 区分大小写 / 仅已缓存 / 按章折叠）及结果项「一键加入替换净化规则」（启动 `ReplaceEditActivity` 并预填关键词与当前书 `scope`）。
- [ ] **Step 4: 完善 `AllBookmarkViewModel` / `AllBookmarkScreen` / `AllBookmarkActivity`**
  - 顶部增加书籍筛选 `AppChoiceChip` 行 + 排序切换 + 顶栏「导出 Markdown」复用既有 `BookmarkMarkdownExporter`。
- [ ] **Step 5: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ContentSearchFilterTest*" --tests "*AllBookmarkFilterTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(reading): enhance in-book search with regex/replace-shortcut and bookmark filter/export`

---

### Task 4: 目录缺章 / 重名 / 极短章体检 + 联动单章换源（方向 4，已锁 Q3 + R5）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/toc/TocHealthAnalyzer.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/toc/TocHealthAnalyzerTest.kt`
- Modify: `app/src/main/java/io/legado/app/help/book/BookHelp.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocComposeScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocActivity.kt`

**Interfaces:**
- Produces:
  - `BookHelp.getChapterCacheByteSizes(book: Book, chapters: List<BookChapter>): Map<Int, Long>`（复用内部 `getContentFileCandidates` 做 `File.length()`，本地书 `book.isLocal` 直接返回 `emptyMap()`）
  - `enum class TocIssueType { MISSING_GAP, DUPLICATE_TITLE, SHORT_CACHED }`
  - `data class TocIssue(val chapterIndex: Int, val type: TocIssueType, val detail: String)`
  - `object TocHealthAnalyzer { const val DEFAULT_SHORT_BYTES = 600L; fun parseChapterNumber(title: String): Int?; fun analyze(chapters: List<BookChapter>, cachedByteSizes: Map<Int, Long>, shortByteThreshold: Long = DEFAULT_SHORT_BYTES): List<TocIssue> }`

- [ ] **Step 1: 编写 `TocHealthAnalyzerTest.kt` 失败单测**
  - 覆盖阿拉伯数字、中文大数（`第一百零二章`、`第两千零五章`）、防误报（卷标题/序章/番外/无编号）、缺章断点、连续重名与 `cachedByteSizes[idx] < 600L` 极短已缓存章检测。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*TocHealthAnalyzerTest*"`
- [ ] **Step 3: 实现 `TocHealthAnalyzer.kt` 并在 `BookHelp.kt` 增加 `getChapterCacheByteSizes`**
- [ ] **Step 4: 接入 `TocViewModel` / `TocComposeScreen` / `TocActivity`**
  - 在目录首帧渲染完成后于 `Dispatchers.IO` 懒调用 `BookHelp.getChapterCacheByteSizes` 与 `TocHealthAnalyzer.analyze`，零首帧延迟；
  - 增加「异常体检 (N)」`AppChoiceChip` 过滤，异常行展示 `AppStatusBadge` 并直通既有 `ChangeChapterSourceDialog`。
- [ ] **Step 5: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*TocHealthAnalyzerTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(toc): add lazy TOC health check via BookHelp cache sizes and chapter-source link`

---

### Task 5: 替换净化规则实时试跑沙盒 + 慢正则体检（方向 5，已锁 Q4 + R2 + R4）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/replace/ReplaceRuleBenchmark.kt`
- Create: `app/src/test/java/io/legado/app/help/replace/ReplaceRuleBenchmarkTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/edit/ReplaceEditActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/edit/ReplaceEditViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleActivity.kt`

**Interfaces:**
- Produces:
  - `data class ReplacePreviewResult(val output: String, val hitCount: Int, val elapsedMs: Long, val timedOut: Boolean, val error: String?)`
  - `data class ReplaceRuleHealthItem(val ruleId: Long, val ruleName: String, val elapsedMs: Long, val hitCount: Int, val isSlow: Boolean, val timedOut: Boolean, val error: String?)`
  - `object ReplaceRuleBenchmark { const val MAX_SAMPLE_CHARS = 3000; const val SLOW_THRESHOLD_MS = 30L; const val RULE_TIMEOUT_MS = 500L; fun preview(...): ReplacePreviewResult; fun auditAll(sample: String, rules: List<ReplaceRule>, executor: ReplaceExecutor = defaultExecutor, ...): List<ReplaceRuleHealthItem> }`
- Consumes: 运行期通过 `ReplaceExecutor` 复用 `utils/RegexExtensions.kt:L27` 既有超时替换（自动兼容 `RegexTimeoutException` 与 `@js:` 替换规则），纯 JVM 单测注入纯 Kotlin 执行器验证回溯超时与慢规则排序。

- [ ] **Step 1: 编写 `ReplaceRuleBenchmarkTest.kt` 失败单测**
  - 覆盖 3,000 字截断、普通/正则替换命中计数、非法正则安全返回 `error`、超时标记 `timedOut = true`、`> 30ms` 标记 `isSlow = true` 与按耗时降序排列。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ReplaceRuleBenchmarkTest*"`
- [ ] **Step 3: 实现 `ReplaceRuleBenchmark.kt`**
- [ ] **Step 4: 接入 `ReplaceEditActivity` 试跑沙盒与 `ReplaceRuleActivity` 慢规则体检**
  - `ReplaceEditActivity` 支持粘贴样本或「拉取最近阅读章原文」（IO 只读 `BookHelp.getContent`，截断前 3,000 字），在 `Dispatchers.Default` 实时试跑展示前后差异与命中数；
  - `ReplaceRuleActivity` 顶栏菜单增加「规则耗时体检」，弹出 `AppDialogFrame` 列出慢规则/超时/报错规则并提供「一键禁用」。
- [ ] **Step 5: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ReplaceRuleBenchmarkTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(replace): add live preview sandbox in ReplaceEditActivity and slow-regex health audit`

---

### Task 6: 书源导入 9 模块 Diff 对比与选择性合并（方向 6，已锁 Q5 + R6）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/association/BookSourceDiffEngine.kt`
- Create: `app/src/test/java/io/legado/app/ui/association/BookSourceDiffEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceDialog.kt`

**Interfaces:**
- Produces:
  - `enum class SourceDiffSection(val displayName: String) { BASIC("基础信息"), GROUP("分组"), HEADER("请求头"), LOGIN("登录规则"), EXPLORE("发现规则"), SEARCH("搜索规则"), BOOK_INFO("详情规则"), TOC("目录规则"), CONTENT("正文规则") }`
  - `data class SourceSectionDiff(val section: SourceDiffSection, val fieldChanges: List<SourceFieldChange>)`
  - `enum class SourceMergePolicy { OVERWRITE_ALL, KEEP_LOCAL_RULES_UPDATE_META, SELECTIVE_SECTIONS }`
  - `object BookSourceDiffEngine { fun diff(local: BookSource, incoming: BookSource): List<SourceSectionDiff>; fun merge(local: BookSource, incoming: BookSource, policy: SourceMergePolicy, selectedSections: Set<SourceDiffSection> = emptySet()): BookSource }`
- Consumes: `ImportBookSourceViewModel.updateEditedSource(index, mergedSource)`（`L373`）与 `prepareBookSourceForImport`（`L78`）——明确**单条 Diff 合并结果（`manualMergedIndices`）优先于全局 `BookSourceImportOptions`**，入库时跳过全局 `importKeepName`/`importKeepGroup` 覆写。

- [ ] **Step 1: 编写 `BookSourceDiffEngineTest.kt` 失败单测**
  - 覆盖 9 个语义模块归组、null/空串等价归一化、只输出真实变更模块、`KEEP_LOCAL_RULES_UPDATE_META` 与 `SELECTIVE_SECTIONS` 合并后未勾选本地字段 100% 保留。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*BookSourceDiffEngineTest*"`
- [ ] **Step 3: 实现 `BookSourceDiffEngine.kt`**
- [ ] **Step 4: 接入 `ImportBookSourceViewModel` 与 `ImportBookSourceDialog`**
  - 冲突条目增加「对比差异 (N)」入口，弹出 `AppDialogFrame` 按 9 模块展示可展开 Diff 与 `LegadoMiuixCheckbox` 勾选，顶部提供一键「保留本地规则，仅更新域名与分组」；确认合并后经 `updateEditedSource` 写回并记录进 `manualMergedIndices`。
- [ ] **Step 5: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*BookSourceDiffEngineTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(import): add 9-section BookSource diff viewer and selective merge`

---

### Task 7: 跨源搜书精准筛选 + 慢源卡顿一键跳过（方向 7，已锁 Q6 + R3）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/search/SearchResultFilterEngine.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/search/SearchResultFilterEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/webBook/SearchModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchResultScreen.kt`

**Interfaces:**
- Produces:
  - `data class SearchFilterState(val exactTitleOnly: Boolean = false, val multiSourceOnly: Boolean = false, val sourceGroup: String? = null)`
  - `data class PendingSlowSource(val sourceUrl: String, val sourceName: String, val elapsedMs: Long)`
  - `object SearchResultFilterEngine { fun apply(items: List<SearchBook>, query: String, state: SearchFilterState): List<SearchBook> }`
  - `SearchModel`: 维护 `ConcurrentHashMap<String, ActiveSourceSearch>`（含单源子 `Job` 与起始时间），新增 `getPendingSlowSources(thresholdMs: Long = 3000L): List<PendingSlowSource>` 与 `skipSource(sourceUrl: String)`（取消单源子协程并释放并发槽位）。
  - `SearchViewModel`: 透传 `pendingSlowSources: StateFlow<List<PendingSlowSource>>`、`skipSource(sourceUrl)` 与 `disableSource(sourceUrl)`（IO 写 `enabled = false` 并调用 `skipSource`）。

- [ ] **Step 1: 编写 `SearchResultFilterEngineTest.kt` 失败单测**
  - 覆盖精确书名匹配（忽略首尾空格与大小写）、高收录多源筛选（`origins.size >= 3`）、分组过滤与组合叠加。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*SearchResultFilterEngineTest*"`
- [ ] **Step 3: 实现 `SearchResultFilterEngine.kt`**
- [ ] **Step 4: 在 `SearchModel.kt` 追踪单源子 `Job` 与耗时并支持 `skipSource`，由 `SearchViewModel` 透传**
- [ ] **Step 5: 在 `SearchScreen` / `SearchResultScreen` 接入筛选芯片与慢源浮层**
  - 结果页顶部增加 `AppChoiceChip` 筛选条（精确书名 / 高收录 / 分组）；
  - 搜索中进度条旁展示「慢源 (N)」`AppStatusBadge`，点击弹出 `AppBottomSheetFrame`，主按钮「本次跳过」、次级按钮「禁用此源」（伴提示反馈），顶部支持「一键跳过全部慢源」。
- [ ] **Step 6: 运行单测、编译并提交**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*SearchResultFilterEngineTest*" && ./gradlew :app:compileAppDebugKotlin`
  - Commit: `feat(search): add exact/multi-source filters and SearchModel slow-source skip/disable`

---

## Final Verification（全部 Task 完成后统一执行，不可跳过单测）

```bash
# 1. 全部静态门禁 0 违规
python3 tools/check_visual_tokens.py --strict
python3 tools/check_ui_layout_tokens.py --strict
python3 tools/check_ui_perf_hotspots.py --strict
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py

# 2. Debug 编译
./gradlew :app:assembleAppDebug

# 3. 7 项功能全部 8 个纯 JVM 单测类全绿（不可跳过）
./gradlew :app:testAppDebugUnitTest \
  --tests "*ChangeSourceScorerTest*" \
  --tests "*SourceDiagnosisEngineTest*" \
  --tests "*ContentSearchFilterTest*" \
  --tests "*AllBookmarkFilterTest*" \
  --tests "*TocHealthAnalyzerTest*" \
  --tests "*ReplaceRuleBenchmarkTest*" \
  --tests "*BookSourceDiffEngineTest*" \
  --tests "*SearchResultFilterEngineTest*"

# 4. 红线核验（不含 6 个冻结文件与 .dsh/dsh-memory/）
git status --short
git diff --name-only c17bd2940..HEAD
```
