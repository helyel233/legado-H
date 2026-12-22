# 阅读与书源功能优化 Implementation Plan（评审修订版）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> 本次修订只改设计方案、实施计划与工作台账；产品代码、构建与测试尚未执行。

**Goal:** 以三个可独立验收的批次交付阅读辅助、搜书效率、来源与规则体检六项功能；不触碰冻结文件、不升 Room 版本，不承诺未核实的覆盖率。

**Architecture:** 纯 Kotlin 算法（排序、过滤、章号、诊断状态机、正则沙盒）与薄 UI/ViewModel/Service 接线分开。批次 A = Task 1–3，批次 B = Task 4，批次 C = Task 5–6；原书源导入 Diff 移入“暂缓”一节，不进入实施与验证清单。

**Tech Stack:** Kotlin、Jetpack Compose、Coroutines/Flow、Room 现有 v120、JUnit4。

**Spec:** `docs/superpowers/specs/2026-12-22-reading-source-feature-suite-design.md`

**基线:** `c17bd2940`（3.11.7）。文档中引用的代码位置均为“文件 + 符号名”，行号为实测附注，实施前以符号定位为准。

## Global Constraints

- 禁止修改冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。禁止暂存/修改/还原 `.dsh/dsh-memory/`。未获授权不 `git push`。
- 不升 Room `AppDatabase` 版本（保持 v120）；只允许新增查询/局部更新，不新增表列。书内搜索、试读、诊断不写阅读进度。
- UI 复用现有 `AppDialogFrame`、`AppBottomSheetFrame`、`AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppStrokeTokens` 等共享原语；不新增 M3 裸控件、`remember { appDb.* }`、硬编码色值/字号/圆角。E-Ink 动画保持 `AppMotionTokens`/0ms。
- 用户可见文案同时加到 `app/src/main/res/values/strings.xml`（英文）与 `app/src/main/res/values-zh/strings.xml`（中文）。`校验:*` 分组标签是持久化数据，沿用中文标签值。
- 每个批次完成后：执行 `./gradlew :app:compileAppDebugKotlin --offline`、该批次定向单测和适用静态门禁；全量回归与设备验收在最后统一补跑。当前仓库是 13 个 `tools/check_*.py`，不是 15 个。
- 不把“纯 Kotlin 有单测”写成“100% 覆盖”；涉及 `Debug` 阶段事件、`SearchModel` 取消、DAO 局部更新与 Activity 接线的部分，必须在步骤中写人工/设备验收。

### 批次边界

| 批次 | Task | 交付 |
|---|---|---|
| A 阅读辅助 | 1 换源试读、2 书内搜索/书签、3 目录体检/单章换源 | 可独立评审上线 |
| B 搜书效率 | 4 搜书筛选 + 慢源跳过/禁用 | 独立于 A/C |
| C 来源与规则体检 | 5 书源诊断/校验标签、6 替换规则试跑/慢正则 | 共用 Task 2 的 `RegexSandbox` |
| 暂缓 | 书源导入 Diff | 不实现、不测试、不计入验收 |

---

## Task 1: 智能换源：确定性排序 + 免切换正文试读

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeSourceScorer.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/changesource/ChangeSourceScorerTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeSourceComposeItems.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- Create `enum class ChangeSourceSortMode { RECOMMENDED, FASTEST, LATEST_CHAPTER }`.
- Create `enum class SourcePreviewError { TIMEOUT, EMPTY, LOAD_FAILED }`; `data class SourceChapterPreviewState(val sourceName: String, val chapterTitle: String, val snippet: String, val loading: Boolean, val error: SourcePreviewError?)`.
- `object ChangeSourceScorer`:
  - `fun rank(items: List<SearchBook>, currentLatestTitle: String?, mode: ChangeSourceSortMode): List<SearchBook>`：`FASTEST` 按 `respondTime` 升序（`<= 0` 视为未知，排后面）；`LATEST_CHAPTER` 按 `latestChapterTitle` 与 `currentLatestTitle` 的标题匹配度降序、再按耗时升序；`RECOMMENDED` 先匹配度、再耗时、再 `origins.size`；所有排序保持稳定并以来源名作最终稳定键。
  - `fun matchChapterIndex(chapters: List<BookChapter>, targetTitle: String, fallbackIndex: Int): Int`：标题规范化（忽略空白、标点与大小写）后精确/包含匹配优先，未命中则 `fallbackIndex` 夹在有效索引内。
- `ChangeBookSourceViewModel.previewChapter(searchBook: SearchBook, currentChapterIndex: Int, currentChapterTitle: String)`：单槽 `previewJob` + 递增 `previewGeneration`；每次调用取消旧 Job，挂起返回后只有当前代号可更新 State，仅手动调用、只读、不写库、不碰 `ReadBook`。`dismissPreview()` 取消并清空状态。

- [ ] **Step 1: 写 `ChangeSourceScorerTest` 并先看到失败**
  - 覆盖三档排序、未知耗时、稳定并列、标题精确/去空白标点匹配、无匹配回退与越界索引。运行：
    `./gradlew :app:testAppDebugUnitTest --offline --tests "*ChangeSourceScorerTest*"`
- [ ] **Step 2: 实现纯 Kotlin `ChangeSourceScorer`**
  - 不在评分器里访问 Android、数据库或 `WebBook`；只接收数据类，便于 JVM 测试。
- [ ] **Step 3: 实现 ViewModel 单槽试读与竞态保护**
  - `previewChapter` 在 `viewModelScope` 中启动，先 `previewJob?.cancel()`、递增代号并设置 loading；通过现有 `WebBook` 目录/正文接口只读取目标章（正文接口传 `needSave = false`），定位用 `matchChapterIndex`，片段取纯文本前 300 字。
  - 捕获超时/空内容/失败并映射为 `SourcePreviewError`；取消不等同失败，不写 state；所有结束后再次检查代号。实现 `onCleared` 取消 Job。
- [ ] **Step 4: 接入换源 UI**
  - 在 `ChangeSourceComposeItems` 加 `AppChoiceChip` 排序条；列表项展示 `respondTime` 的 `AppStatusBadge` 与“试读”按钮。
  - 在 `ChangeBookSourceDialog` 加 `AppBottomSheetFrame`，展示来源名、匹配章节、片段、“切换到此源”按钮；只有最后按钮调用现有换源回调。“切换到此源”不改变当前书/进度，直到既有切换动作完成。
  - 关闭弹层或切换书源时调用 `dismissPreview()`；文案走资源，E-Ink 无过渡动画。
- [ ] **Step 5: 验证、人工验收、提交**
  - 运行编译 + 定向单测；人工验证：连续点两个候选，只有后一个结果出现；关闭后旧请求返回不弹结果；列表排序与耗时展示符合定义；`appDb`/阅读进度未变化。提交建议：`feat(changesource): add source ranking and read-only chapter preview`。

---

## Task 2: 书内搜索增强 + 书签筛选/导出（含共享正则沙盒）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/regex/RegexSandbox.kt`
- Create: `app/src/test/java/io/legado/app/help/regex/RegexSandboxTest.kt`
- Create: `app/src/main/java/io/legado/app/ui/book/searchContent/ContentSearchFilter.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/searchContent/ContentSearchFilterTest.kt`
- Create: `app/src/main/java/io/legado/app/ui/book/bookmark/BookmarkFilter.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/bookmark/BookmarkFilterTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/searchContent/SearchContentViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/searchContent/SearchContentActivity.kt`
- Modify: `app/src/main/java/io/legado/app/help/export/BookmarkMarkdownExporter.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkActivity.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- `enum class RegexFailure { INVALID_PATTERN, TIMED_OUT }`；`sealed interface RegexSandboxResult<out T> { data class Success<T>(val value: T, val elapsedMs: Long) : RegexSandboxResult<T>; data object InvalidPattern : RegexSandboxResult<Nothing>; data object TimedOut : RegexSandboxResult<Nothing> }`。
- `object RegexSandbox`（纯 JVM）：
  - `fun findAll(pattern: String, input: CharSequence, ignoreCase: Boolean = false, timeoutMs: Long = 500L): RegexSandboxResult<List<IntRange>>`
  - `fun replace(pattern: String, replacement: String, input: CharSequence, timeoutMs: Long = 500L): RegexSandboxResult<RegexReplaceResult>`，其中 `data class RegexReplaceResult(val output: String, val hitCount: Int, val elapsedMs: Long)`。
  - 用可中断 `CharSequence` 在 `charAt` 检查截止时间；`Regex` 的语法异常映射 `InvalidPattern`，超时映射 `TimedOut`。保留 Kotlin/Java 正则的 `$1` 捕获替换语义；**不执行 `@js:`**（调用方识别并标记不支持）。测试使用短超时（如 50ms）和灾难性回溯样例 `(a+)+b` 验证及时返回。
- `data class ContentSearchOptions(val useRegex: Boolean = false, val ignoreCase: Boolean = true, val groupByChapter: Boolean = false)`。不添加 `cachedOnly`：`BookHelp.getContent` 已只读缓存，未缓存返回 `null`，现有行为不变。
- `object ContentSearchFilter`：`fun search(content: String, query: String, options: ContentSearchOptions): ContentSearchOutcome`；`ContentSearchOutcome` 至少区分命中、非法正则、超时；`fun groupByChapter(results: List<SearchResult>): List<ChapterSearchGroup>`（`ChapterSearchGroup` 含章节索引、标题、结果数、明细）。
- `enum class BookmarkSortMode { TIME_DESC, CHAPTER_ASC }`；`object BookmarkFilter { fun apply(bookmarks: List<Bookmark>, bookFilter: String?, sort: BookmarkSortMode): List<Bookmark> }`。`bookFilter` 用现有 `bookName`/`bookAuthor` 的稳定键；`TIME_DESC` 按 `time`，`CHAPTER_ASC` 按 `chapterIndex` 再 `chapterPos`、`time`。
- `BookmarkMarkdownExporter`：保留 `export(book: Book): ByteArray?`（先取该书全部书签再委托），新增 `export(bookName: String, bookAuthor: String, bookmarks: List<Bookmark>): ByteArray?`；所有 Markdown 文本来自传入列表，不重新查全量。

- [ ] **Step 1: 先写 `RegexSandboxTest`、`ContentSearchFilterTest`、`BookmarkFilterTest`**
  - 覆盖正常替换/命中数、`$1` 替换、非法正则、超时、3,000 字截断在上层测试、普通搜索忽略大小写、正则搜索分组计数、书签按书筛选与两种排序、非法正则/超时 UI 结果类型。
  - 运行：`./gradlew :app:testAppDebugUnitTest --offline --tests "*RegexSandboxTest*" --tests "*ContentSearchFilterTest*" --tests "*BookmarkFilterTest*"`，确认失败。
- [ ] **Step 2: 实现 `RegexSandbox` 与 `ContentSearchFilter`**
  - 大小写规则显式传给 `Regex` 或 `indexOf(startIndex, ignoreCase)`；不要依赖当前 `SearchContentViewModel.searchPosition` 的隐式行为（它现在固定精确匹配）。
  - 超时测试用短 timeout，不依赖真实 500ms 等待；主线程调用方必须在协程中切到后台再把结果交给 UI。
- [ ] **Step 3: 接入书内搜索**
  - `SearchContentViewModel.searchChapter` 接收 `ContentSearchOptions`，正则走 `RegexSandbox.findAll`；超时/非法正则不要吞成“0 条”。`SearchContentActivity` 加正则/忽略大小写/按章折叠 `AppChoiceChip`；错误用资源展示。删除对已不存在的 `cachedOnly` 开关的设想，不在本任务引入网络搜索。
  - 结果项“建替换规则”复用 `ReplaceEditActivity.startIntent(context, pattern = query, isRegex = options.useRegex, scope = book.name)`；不新增规则创建 Dialog，不改替换规则生效逻辑。
  - 分组折叠使用 `ContentSearchFilter.groupByChapter`，按章节索引顺序展示组头与命中数。
- [ ] **Step 4: 书签筛选与导出**
  - `AllBookmarkViewModel` 从已有书签数据暴露筛选书/排序状态；纯过滤排序调用 `BookmarkFilter`。`AllBookmarkScreen` 加书选择 `AppChoiceChip`、排序切换和导出入口；`AllBookmarkActivity` 导出时传当前列表。
  - `BookmarkMarkdownExporter` 仅新增显式列表重载并让原入口委托它；导出文件内容必须只包含当前筛选后书签，不重新查库。
- [ ] **Step 5: 验证、人工验收、提交**
  - 编译 + 三组定向单测；人工验证：普通/正则/忽略大小写搜索、按章折叠计数、错误提示、预填跳到替换编辑页、无缓存章节不出结果、书签导出内容与当前筛选列表一致；E-Ink 下无动画。提交建议：`feat(reading): enhance book search and filtered bookmark export`。

---

## Task 3: 目录体检 + 单章换源联动

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/toc/TocHealthAnalyzer.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/toc/TocHealthAnalyzerTest.kt`
- Modify: `app/src/main/java/io/legado/app/help/book/BookHelp.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocComposeScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/changesource/ChangeChapterSourceDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- `enum class TocIssueType { MISSING_GAP, DUPLICATE_TITLE, SHORT_CACHED }`；`data class TocIssue(val chapterIndex: Int, val type: TocIssueType, val expectedNumber: Int? = null, val actualNumber: Int? = null)`，不放本地化 `detail: String`。
- `object TocHealthAnalyzer`：`const val DEFAULT_SHORT_BYTES = 600L`；`fun parseChapterNumber(title: String): Int?`；`fun analyze(chapters: List<BookChapter>, cachedByteSizes: Map<Int, Long>, shortByteThreshold: Long = DEFAULT_SHORT_BYTES): List<TocIssue>`。只对可解析的正式章号做缺章断点判断；卷标题、序章、番外、无编号不报缺章；连续同名按连续重复标记；`SHORT_CACHED` 仅查 `cachedByteSizes` 中已有且小于阈值的项。
- `BookHelp.getCachedContentLength(book: Book, chapter: BookChapter): Long?`：复用其私有缓存文件候选定位逻辑，仅 `exists()`/`length()`，不 `readText`、不解码、不下载；不改 `getContent` 现有语义。
- `TocViewModel` 新增 `scanTocHealth()` 与 `tocIssues` 状态（按索引分组）；在 IO 上采集长度并计算，协程结果应用前核对 `bookUrl` 与当前章节列表未变。`TocComposeScreen` 增加“目录体检”操作和扫完后的“异常 (N)”`AppChoiceChip`、问题 `AppStatusBadge`、单章“换源”按钮。
- `TocActivity` 实现 `ChangeChapterSourceDialog.CallBack`：`override val oldBook: Book? get() = viewModel.bookData.value`、`changeTo(source: BookSource, book: Book, toc: List<BookChapter>)`，以及 `replaceContent(content: String)` 的不可用防线（仅换源模式下不提供入口、不伪装保存成功）。`ChangeChapterSourceDialog` 增加仅换源模式（目录页打开时隐藏/关闭 `replaceContent` 入口），阅读页不传该参数时行为不变。

- [ ] **Step 1: 写 `TocHealthAnalyzerTest` 先失败**
  - 覆盖阿拉伯数字、中文大数（`第一百零二章`、`第两千零五章`）、卷/序章/番外/无编号不误报、跳号、连续重名、只有已缓存且 `< 600L` 才标极短。运行定向测试并确认失败。
- [ ] **Step 2: 实现纯分析器与缓存长度只读入口**
  - 解析只处理受控字词，不使用全局正则回溯；不读取章节正文。`BookHelp.getCachedContentLength` 返回 `null` 表示未缓存，和长度为 0 的文件区分。
- [ ] **Step 3: 接入目录页**
  - 不在首帧/`initBook` 自动扫盘；用户点“目录体检”后才 `withContext(Dispatchers.IO)` 取 `BookHelp.getCachedContentLength`。扫描期间显示进行中，切书/离开取消并丢弃旧结果。
  - 筛选只展示有问题的章；行内展示问题类型资源文案与换源入口。不要修改原目录排序，也不触发 `ReadBook` 内容预拉。
- [ ] **Step 4: 接通单章换源事务**
  - 目录页仅对文本类书展示入口；调用既有 `ChangeChapterSourceDialog` 的换源模式。`TocActivity.changeTo` 以 `oldBook` getter 返回的 `viewModel.bookData.value` 作为旧书，沿用现有 `ReadBookActivity.changeTo` 的事务语义（`migrateTo` → 保留非书架状态/清理更新错误 → `appDb.runInTransaction { appDb.bookDao.replace(oldBook, book) }`）落库后打开新书；不修改冻结的 `ReadBookActivity`。
  - 目录页没有活动阅读正文，`replaceContent` 路径关闭（不给用户“已替换正文”的假承诺）。配置变化后回调对象仍能访问当前 ViewModel。
- [ ] **Step 5: 验证、人工验收、提交**
  - 编译 + 单测；人工验证：打开目录无额外 IO/首帧无卡顿；点击体检、切书后旧结果不出现；缺章/重名/极短章标记正确；单章换源后数据库、目录、书架状态一致且新书可打开。提交建议：`feat(toc): add on-demand TOC health checks and chapter-source switch`。

---

## Task 4: 跨源搜书筛选 + 慢源逐源跳过 / 禁用

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/search/SearchResultFilterEngine.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/search/SearchResultFilterEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/webBook/SearchModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchResultScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- `data class SearchFilterState(val exactTitleOnly: Boolean = false, val multiSourceOnly: Boolean = false, val sourceGroup: String? = null)`；`data class PendingSlowSource(val sourceUrl: String, val sourceName: String, val elapsedMs: Long)`。
- `object SearchResultFilterEngine { fun apply(items: List<SearchBook>, query: String, state: SearchFilterState): List<SearchBook> }`：精确书名比较去掉首尾空格并忽略大小写；多源是 `origins.size >= 3`；分组匹配任一 `origins` 所在书源分组；条件按 AND 组合。
- `SearchModel.CallBack` 新增带默认实现的 `onSearchSourceStart(sourceUrl, sourceName)`、`onSearchSourceSlow(sourceUrl, sourceName, elapsedMs)`、`onSearchSourceFinish(sourceUrl, elapsedMs, failed)`、`onSearchSourceSkipped(sourceUrl)`。`SearchModel.skipSource(sourceUrl: String)` 只取消对应源 Job 并触发 skipped，不取消根搜索。
- `SearchViewModel` 暴露 `pendingSlowSources: StateFlow<List<PendingSlowSource>>`、`searchFilter: StateFlow<SearchFilterState>`、`skipSlowSource(sourceUrl)`、`skipAllSlowSources()`、`disableSlowSource(sourceUrl)`。`disableSlowSource` 在 IO 写入现有 `BookSource` 的 `enabled = false` 后再跳过；不禁用/删除其他源。

- [ ] **Step 1: 写 `SearchResultFilterEngineTest`**
  - 覆盖首尾空格/大小写、精确匹配、多源阈值 3、分组映射、组合条件。运行定向测试先失败。
- [ ] **Step 2: 实现纯筛选器并接入结果页**
  - 搜索页/结果页顶部用 `AppChoiceChip` 展示精确书名、多源、分组筛选；分组候选项从当前 `SearchScope` 源构建，保留现有排序/滚动行为。过滤是展示态，不改 `searchBooks` 原始列表与 DB。
- [ ] **Step 3: 重构 `SearchModel.startSearch` 为按源 Job 管理**
  - 保留 `search(searchId, key)` 的 `searchId`/分页语义和 `workingState` 暂停闸门。用每个书源一个子 Job 取代当前整批 `mapParallelSafe`，记录 `sourceUrl → (job, startedAt, 慢计时器)`；新 `searchId` 清理旧任务与跳过状态，同 `searchId` 下一页保留“本次跳过”的源。
  - 结果通过单一消费者依次 `mergeItems`、写 `searchBookDao`、调用 `onSearchSuccess`；不要把 `mergeItems` 放到多个并发协程里。每源异常/超时只结束该源（记录日志，不发全局 cancel）；全部已启动源结束或跳过后才发一次 `onSearchFinish`。根取消保持原 `onSearchCancel`，旧 `searchId` 的事件不回调界面。
  - 每源启动后 3000ms 的慢计时器只在源仍 running 时发 `onSearchSourceSlow`；结束/跳过取消计时器。`skipSource` 对已结束/未知 URL 是 no-op。
- [ ] **Step 4: 接 `SearchViewModel` 与慢源 UI**
  - 回调将开始/变慢/结束/跳过转成 `pendingSlowSources` 与 `isSearchLiveData`/`hasMore`；结束的源从慢列表移除，新搜索/停止时清空并取消计时器。
  - `SearchScreen`/`SearchResultScreen` 在搜索中显示“慢源 (N)”状态；点击 `AppBottomSheetFrame` 展示每项来源、耗时、“本次跳过”“禁用此源”，顶部“一键跳过全部慢源”。禁用需持久化成功提示；失败不假报成功。文案走资源。
- [ ] **Step 5: 验证、人工验收、提交**
  - 编译 + 定向单测；人工用两个源（一个 ≥3s、一个快速返回）验证：仅慢源进入列表、跳过一个后另一个结果仍出现、搜索正常结束、下一页仍跳过该源、新搜索重置、禁用后重启仍关闭、只看筛选不改变原始结果。提交建议：`feat(search): add result filters and per-source skip/disable`。

---

## Task 5: 书源四阶段诊断 + 校验病因标签/筛选

**Files:**
- Create: `app/src/main/java/io/legado/app/help/source/SourceDiagnosisEngine.kt`
- Create: `app/src/test/java/io/legado/app/help/source/SourceDiagnosisEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/Debug.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditActivity.kt`
- Modify: `app/src/main/java/io/legado/app/service/CheckSourceService.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/BookSourceDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- `enum class DebugStage { SEARCH, BOOK_INFO, TOC, CONTENT }`；`enum class DebugStageState { RUNNING, SUCCEEDED, FAILED, SKIPPED }`；`data class DebugStageEvent(val stage: DebugStage, val state: DebugStageState, val atMs: Long, val error: Throwable? = null)`；`data class StageDiagnostic(val stage: DebugStage, val state: DebugStageState, val elapsedMs: Long? = null, val reason: SourceFailureReason? = null)`。
- `enum class SourceFailureReason(val groupTag: String) { TIMEOUT("校验:超时"), JS_ERROR("校验:JS异常"), NETWORK_ERROR("校验:网络不通"), RULE_INVALID("校验:规则失效") }`（不添加无结构化依据的 403 枚举）。
- `object SourceDiagnosisEngine`：`fun reduce(current: List<StageDiagnostic>, event: DebugStageEvent): List<StageDiagnostic>`（同一阶段用开始/结束配对算耗时；仅终态保留）；`fun classifyFailure(error: Throwable): SourceFailureReason`（先按 `TimeoutCancellationException`、`ScriptException/WrappedException`、`IOException` 类型，再落到规则失效，不匹配本地化文本）；`fun applyDiagnosisGroup(existingGroup: String?, reason: SourceFailureReason?): String?`（替换/摘除所有旧诊断标签，含旧版本中文标签：`校验超时`、`js失效`、`网站失效`、`域名失效`、`搜索失效`；保留用户分组）；`fun isDiagnosisTag(tag: String): Boolean`。
- `Debug.Callback` 增加带默认实现的 `fun onStage(event: DebugStageEvent) {}`；不加无默认实现的方法，避免未改造实现者编译失败。`Debug.startDebug` 在 `searchDebug`、`infoDebug`、`tocDebug`、`contentDebug` 发出 RUNNING/终态事件（开始、成功、异常、跳过）。特别是 `tocUrl` 跳过详情、文件类书跳过目录也必须发 SKIPPED；延迟用 `atMs = SystemClock.elapsedRealtime()`。
- `BookSourceDebugModel` 实现 `onStage`，在开始时重置四阶段并通过 `StateFlow.update` 暴露 `stageDiagnostics: StateFlow<List<StageDiagnostic>>`；`BookSourceDebugScreen` 展示四阶段卡片，未开始显示“未执行”，失败可点击。
- `BookSourceEditActivity` 支持字符串 extra `initialRuleTab`（`DebugStage.name` 或受控映射），按现有规则页签定位；未知值回退到编辑首页，不按越界索引崩溃。
- `BookSourceDao` 新增局部更新查询（方法名 `updateCheckResult`）：只更新 `bookSourceGroup`、`respondTime`、`bookSourceComment`；`CheckSourceService` 用该查询替代 `appDb.bookSourceDao.update(BookSource)`。无 schema 变更。
- `BookSourceActivity` 的筛选使用 `SourceDiagnosisEngine.isDiagnosisTag`，兼容旧中文标签；筛选 UI 展示 4 个病因的资源名称。

- [ ] **Step 1: 写 `SourceDiagnosisEngineTest` 先失败**
  - 覆盖四阶段完整/跳过/失败状态机与耗时、异常类型归类、替换旧 `校验:*`、清理旧中文标签且保留用户分组、通过时摘除全部诊断标签；运行定向测试确认失败。
- [ ] **Step 2: 实现纯诊断引擎**
  - 不在 `reduce` 中读日志字符串、资源或系统时钟；时间由事件传入。未知异常按 `RULE_INVALID`，不猜 HTTP 状态。
- [ ] **Step 3: 给 `Debug` 加阶段事件并接入调试页**
  - 在 `Debug.searchDebug → infoDebug → tocDebug → contentDebug` 的现有流程中围绕开始/成功/失败/跳过发事件；保留原 `printLog` 内容与行为，以便其他调试页继续工作。`Debug.cancelDebug`/新开始不能把上次阶段残留到本次。
  - `BookSourceDebugModel` 线程安全更新；`BookSourceDebugScreen` 用 `LegadoMiuixCard`/`AppStatusBadge` 展示阶段状态和耗时，失败阶段点击带 extra 打开 `BookSourceEditActivity`；文案全走资源。
- [ ] **Step 4: 校验标签与局部写回**
  - 在 `CheckSourceService.checkSource` 成功时调用 `applyDiagnosisGroup(existing, null)`；失败时调用 `classifyFailure` 映射原因并加对应标签（保留既有 `Debug.updateFinalMessage` 和错误备注逻辑）。
  - 在 `CheckSourceService` 的持久化处改用 DAO 局部更新，避免覆盖校验期间用户对书源规则的其他编辑；将改后的分组/响应耗时/备注一并提交。`BookSourceActivity` 增加 4 类病因筛选项，旧标签也能识别。
  - 注意标签放在现有分组字段上，不能整体覆盖原数组或分隔符；不误删用户自定义分组。
- [ ] **Step 5: 验证、人工验收、提交**
  - 编译 + 定向单测；人工/设备验证：调试过程中四阶段按顺序出现，跳过详情/目录显示“跳过”，失败阶段有原因且跳转正确；校验成功清旧标签、失败写新标签；编辑书源同时跑校验时规则修改不被全行写回覆盖；管理页按每种病因筛选结果正确。提交建议：`feat(source): add explicit debug stages and diagnosis tags`。

---

## Task 6: 替换规则试跑（复用现有测试页）+ 慢正则体检

**Files:**
- Create: `app/src/main/java/io/legado/app/help/replace/ReplaceRuleBenchmark.kt`
- Create: `app/src/test/java/io/legado/app/help/replace/ReplaceRuleBenchmarkTest.kt`
- 依赖 Task 2 已创建的 `app/src/main/java/io/legado/app/help/regex/RegexSandbox.kt`（不在本任务重写一套）
- Modify: `app/src/main/java/io/legado/app/ui/debug/RegexTestActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/debug/RegexTestScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/edit/ReplaceEditActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleViewModel.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- `data class ReplacePreviewResult(val output: String, val hitCount: Int, val elapsedMs: Long, val failure: RegexFailure?)`。
- `data class ReplaceRuleHealthItem(val ruleId: Long, val ruleName: String, val elapsedMs: Long, val hitCount: Int, val isSlow: Boolean, val timedOut: Boolean, val hasInvalidPattern: Boolean, val skippedJs: Boolean)`；耗时/错误来自 `RegexSandboxResult`，不使用本地化 `error: String`。
- `object ReplaceRuleBenchmark`：
  - `const val MAX_SAMPLE_CHARS = 3000; const val SLOW_THRESHOLD_MS = 30L; const val RULE_TIMEOUT_MS = 500L`。
  - `fun preview(sample: String, pattern: String, replacement: String, timeoutMs: Long = RULE_TIMEOUT_MS): ReplacePreviewResult`：截断样本、检测 `@js:` → 不执行并返回 `skippedJs`/不可试跑标记（可在返回类型增加 `skippedJs: Boolean`），否则调用 `RegexSandbox.replace`。
  - `fun auditAll(sample: String, rules: List<ReplaceRule>, slowThresholdMs: Long = SLOW_THRESHOLD_MS, timeoutMs: Long = RULE_TIMEOUT_MS): List<ReplaceRuleHealthItem>`：仅 `isEnabled` 规则；`effectiveTimeout = min(rule.timeoutMillisecond, timeoutMs).coerceAtLeast(1L)`；标出超时、非法正则、`@js:` 跳过；`elapsedMs > slowThresholdMs` 且成功时 `isSlow = true`；按耗时降序返回（错误行可按耗时近似排序）。
- `RegexTestActivity.startIntent(context, pattern, replacement, isRegex, sample: String? = null)`：保留已有参数和入口，新增可选样本；`ReplaceEditActivity` 现有测试入口照旧可用并传当前 pattern/replacement（不存在的 `ReplaceEditDialog` 不再引用）。
- `RegexTestViewModel` 不需要新增；在 `RegexTestScreen` 或 Activity 的 `lifecycleScope`/`Dispatchers.Default` 中计算并带 generation 丢弃旧结果；界面只用 `State` 驱动。添加“从最近阅读缓存取样本”按钮（只读 `BookHelp.getContent`，最多 3000 字；没有缓存就保持手输）。
- `ReplaceRuleViewModel` 增加 UI 触发的一次性体检方法/状态（样本取最近阅读缓存或内置样例）；`ReplaceRuleActivity`/`ReplaceRuleScreen` 增加“慢规则体检”入口与 `AppDialogFrame` 结果列表，按钮调用现有 VM 更新方法显式禁用某条规则（用户点击才写 `isEnabled=false`，不自动禁用）。`ReplaceRuleActivity` 的编辑入口仍用 `ReplaceEditActivity`。

- [ ] **Step 1: 写 `ReplaceRuleBenchmarkTest` 先失败**
  - 覆盖 3,000 字截断、正常替换/命中、非法正则、灾难性回溯在短 timeout 内标记超时、`>30ms` 慢标记（注入或使用可控耗时，测试不依赖机器偶然负载）、按耗时排序、禁用规则不参与、`@js:` 不执行且被标记。运行定向测试确认失败。
- [ ] **Step 2: 实现 `ReplaceRuleBenchmark`**
  - 只组合 `RegexSandbox` 与纯排序，不调用 Android UI/Toast/CrashHandler，不修改任何规则；`@js:` 检测同时覆盖 pattern 与 replacement 的脚本入口。
- [ ] **Step 3: 增强现有 `RegexTestScreen`，不造第二个测试页**
  - 复用现有高亮/替换展示和 200ms 防抖；把主线程计算的 `Regex` 调用替换为后台 `RegexSandbox`，显示耗时、慢标记、语法错误/超时。取消上一轮任务/校验 generation，避免输入变化后旧结果覆盖新结果；无样本文本时仍可手输。
  - `RegexTestActivity.startIntent` 接受可选 `sample`；`ReplaceEditActivity` 原有启动测试的代码保留，仅按新签名传参。按钮从最近阅读缓存取样本，读取失败不清空用户已粘贴内容。
- [ ] **Step 4: 接入规则管理页体检**
  - `ReplaceRuleViewModel` 触发一次审计任务（后台、协程取消、结果状态）；`ReplaceRuleActivity`/`ReplaceRuleScreen` 显示结果 `AppDialogFrame`，含规则名、耗时、错误/跳过原因和“禁用此规则”按钮。禁用操作按现有保存路径写库，失败要提示；不自动改规则集合。
- [ ] **Step 5: 验证、人工验收、提交**
  - 编译 + 定向单测；人工/设备验证：在替换编辑页进入测试页、手输/取最近缓存样本、非法正则与灾难性正则下界面不冻结、输入很快变化时只显示最新结果、`@js:` 显示跳过不执行、管理页体检列出慢规则且禁用只在点击后生效。提交建议：`feat(replace): harden regex preview and add slow-rule audit`。

---

## 暂缓：书源导入语义 Diff（原 Task 6）

**不实施、不创建文件、不写测试、不进入完成判定。** 原因与前置条件见设计文档 §6：

- `ImportBookSourceViewModel` 的冲突身份是 `bookSourceUrl`，且本地对象通常只有 `BookSourcePart`，不能直接做完整字段级 Diff。
- 把域名作为可更新基础信息会改变书源主键，必须另设计书架、替换规则、分组引用等关联迁移；“保留本地规则，仅更新域名”不是局部 UI 功能。
- 在身份模型未定之前，继续使用现有导入的替换/保留行为；不在计划中写占位 Task 或伪接口。

---

## Final Verification（按批次累加；不把未运行的测试写成已通过）

### 每个批次完成门

```bash
./gradlew :app:compileAppDebugKotlin --offline
```

- **批 A（Task 1–3）**：逐 Task 跑 `ChangeSourceScorerTest`、`RegexSandboxTest` + `ContentSearchFilterTest` + `BookmarkFilterTest`、`TocHealthAnalyzerTest`，并完成三组人工验收。
- **批 B（Task 4）**：编译 + `SearchResultFilterEngineTest` + 双源慢源人工验收。
- **批 C（Task 5–6）**：编译 + `SourceDiagnosisEngineTest`、`ReplaceRuleBenchmarkTest` + 对应设备验收（`RegexSandboxTest` 已在批 A 建立并复用）。
- **全部完成后**才运行下面 8 个测试类的联合命令、全量 `:app:testAppDebugUnitTest --offline`、打包/设备冒烟和独立评审；当前文档修订本身不运行这些命令。

```bash
./gradlew :app:testAppDebugUnitTest --offline \
  --tests "*ChangeSourceScorerTest*" \
  --tests "*RegexSandboxTest*" \
  --tests "*ContentSearchFilterTest*" \
  --tests "*BookmarkFilterTest*" \
  --tests "*TocHealthAnalyzerTest*" \
  --tests "*SearchResultFilterEngineTest*" \
  --tests "*SourceDiagnosisEngineTest*" \
  --tests "*ReplaceRuleBenchmarkTest*"
```

### 静态门禁（按改动面执行，交付前全跑）

```bash
python3 tools/check_visual_tokens.py --strict
python3 tools/check_ui_layout_tokens.py --baseline
python3 tools/check_ui_perf_hotspots.py --strict
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_file_size.py
python3 tools/check_glass_governance.py
python3 tools/check_night_key_pairs.py
python3 tools/check_r58_resources.py
python3 tools/check_settings_mapping.py
python3 tools/check_text_reader_apk_linkage.py
python3 tools/check_text_reader_icu.py
python3 tools/check_work_ledger.py
```

### 红线检查

- 确认 `git diff --name-only c17bd2940..HEAD` 不含 6 个冻结文件；`.dsh/dsh-memory/` 保持未暂存、未还原。
- 确认新增单测类为 8 个且都实跑通过；不得把原未实现的 `BookSourceDiffEngineTest` 计入“新增测试”。
