# 订阅模块 11 项功能与体验优化 Implementation Plan（Q1–Q9 已拍板，2026-12-23 复审修订）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不触碰 6 个冻结文件、不升级 Room 数据库版本的前提下，**一次做完并统一验收** 11 项覆盖「底层解析 → 阅读体验 → 收藏/历史/主 Tab 双模式 → 治理/迁移」的订阅（RSS / RuleSub）功能与体验优化。

**Architecture:** 延续 3.12.0 `READSRC-SUITE` 验证过的分层模式——每项能力拆为「纯 Kotlin 领域算法/编解码器（100% JVM 单测覆盖）」+「DAO 只读/轻量写扩展 + Compose/ViewModel 薄接线层」，最大化复用仓库既有基础设施（`rssReadRecords` 已读真源与既有 `durPos` 列、`RuleUpdate` 下载与落库链路、`StageStatus` / `SourceFailureReason`、`SourceFieldChange` / `SourceMergePolicy`、`RssArticleItemCard`、`DateFormatPool`、3.11.6 共享 UI 原语与 3.11.7 性能规范）。

**Tech Stack:** Kotlin 2.3.10、Jetpack Compose (BOM 2025.10.00)、Coroutines/Flow、Room 2.7.1（保持 `v120`）、XmlPullParser / Gson、JUnit4。

**Spec:** Q1–Q9 已拍板；2026-12-23 按 Ponytail 复审意见修订，见下方「已锁定决策」与「评审修订摘要」。

## 已锁定决策（Q1–Q9 + Ponytail R1–R7）

- **Q1 交付节奏**：全部 11 项**一次做完、统一验收**，不拆波次分批交付。
- **Q2 主 Tab 双模式对齐（Task 8 / R6）**：经典模式加未读角标 +「订阅源 / 最新文章」切换 + 一键刷新；现代模式在源切换栏增加「全部最新」聚合入口 + 一键刷新；聚合流抽成独立 `RssAggregateFeedPane.kt`，复用 Task 2 从 `RssSortScreen.kt` 抽出的 internal `RssArticleItemCard`；保持 `RssFragment.kt` 改动 < 40 行。
- **Q3 阅读器排版边界（Task 5 / R5）**：严格遵守 `articleStyle >= 2` 边界，默认不强行覆盖，排版面板提示「当前源使用自定义样式」；`articleStyle < 2 && singleUrl != true` 时，初始 HTML 与 `WebViewClient.onPageFinished` 均使用唯一 `style#legado-rss-typo`（`loadUrl` 无此元素时由 JS 创建），保证切篇/重进不丢排版也不叠加重复 `<style>`。
- **Q4 规则订阅一键同步（Task 10 / R2）**：仅同步开启 `autoUpdate` 的规则订阅；直接复用 `RuleUpdate.kt`，抽出 `syncRuleSub(ruleSub, force = true, silent = true): RuleSubSyncResult`（跳过冷却间隔、静默合并并保留本地分组、返回 `UPDATED / UNCHANGED / FAILED`），跑完展示摘要，无开启项则提示。
- **Q5 一键全部已读与 `durPos` 保护（Task 2 / R3）**：仅作用于当前分类 Tab 的本地已缓存文章，配轻量确认弹窗；批量标已读采用 `@Transaction` 两步（`insertRecordsIgnore` + `markReadByLinks` 仅更新 `read = 1, readTime`），单篇标未读仅 `UPDATE read = 0`，**绝不覆盖或清空 `durPos`**；仅 Task 7 历史弹窗点删除才真删行。
- **Q6 OPML 导入全入口与本地规则保护（Task 10 / R4）**：`ImportRssSourceViewModel.importSourceAwait` 在纯文本、本地 URI（`.opml` 文件）、远程 URL 三个入口统一识别 `OpmlCodec.looksLikeOpml`；命中本地已有同 `sourceUrl` 源时默认不勾选，且 `importSelect` 对 `isOpmlImport && checkSources[index] != null` 强制保留本地全部规则，只补空白 `sourceGroup`。
- **Q7 聚合流排序与切篇（Task 8 / 4）**：跨源聚合流按 `order DESC` 排序；点进文章后「上一篇 / 下一篇」沿用所属源当前分类（`origin + sort`）。
- **Q8 断点续读范围（Task 3）**：所有从文章进入的阅读页（含 `loadContent`、以及无图/失败回退的 `loadUrl`）统一记录并恢复万分比 `durPos`，仅跳过 `singleUrl == true` 的单页网页源。文章身份由 `ReadRssViewModel.progressArticle` 单独保存，不能在回退 `loadUrl` 时被清空的 `rssArticle` 替代。
- **Q9 校验失败筛选（Task 9）**：保持纯内存态筛选（`CheckRssSource.failedUrls`），不污染用户 `sourceGroup` 分组；每次 `start()` 清空，失败加入、重试成功移除，取消校验不记为失败。
- **R1 默认解析真实入口（Task 1）**：`RssParserDefault.parseXML` 的真实调用点在 `RssParserByRule.parseXML` 的默认解析分支（实测 L41，而非 `Rss.kt`），改接 `RssParserDefault.parseAuto`。
- **R7 Diff 字段行复用（Task 11）**：从 `BookSourceDiffDialog.kt` 抽出同包 `internal` 字段变更行 `SourceFieldChangeRow`，供 `RssSourceDiffDialog.kt` 复用。

## Global Constraints

- 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
- 严禁暂存、修改或还原 `.dsh/dsh-memory/`。
- 不升级 Room `AppDatabase` 版本（保持 `v120`，仅复用既有表结构与字段 `rssArticles` / `rssReadRecords` / `rssStars` / `rssSources`，仅新增 DAO 查询）。
- 所有新增或调整的用户可见文案必须同时加入 `app/src/main/res/values/strings.xml`（英文）与 `app/src/main/res/values-zh/strings.xml`（中文），不得硬编码；纯 Kotlin 引擎不得返回本地化 `String`。Task 2/4/5/6/7/8/9/10/11 需将这两个资源文件视为必改文件（Files 清单未逐项重复）。
- 涉及 DAO 的新增测试复用现有 `RobolectricTestRunner` 与 `Room.inMemoryDatabaseBuilder`（参照 `BookDaoReplaceTest`），不新增依赖；每个 Task 只跑定向单测，最终门禁再跑全量单测。
- 所有新增 Compose UI 必须复用既有共享原语（`AppDialogFrame`、`AppBottomSheetFrame`、`AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppSegmentedTabBar`、`LegadoMiuixCard`、`LegadoMiuixActionButton`、`AppStrokeTokens`、`DateFormatPool`），严禁引入 M3 裸控件、`remember { appDb.* }`、硬编码色值/字号/圆角/描边。
- 严格遵守 E-Ink 红线：`0ms` 动画（`AppMotionTokens.currentTween()`）、实底与高对比边框（`AppStrokeTokens.current(...)`）。
- 未获显式授权不执行 `git push`。
- 验收遵守 `AGENTS.md` 的 athlete ≠ referee：实施者不得自签验收；如用户明确合并角色，按 `docs/harness-test-contract.md` §6 记录 `[角色合并]`。

## 2026-12-23 评审修订摘要

- **Task 2 数据层**：500 条一批交给 Room 仍会撞 SQLite 绑定参数上限（`RssReadRecord` 10 列，500 批需要 4,500 个绑定参数）。分块移入 DAO 的 `@Transaction` 方法内，按 ≤90 条/批插入并更新，整个操作仍是一笔事务；补 Room 内存库测试。
- **Task 2 共享卡片**：`RssSortScreen.kt` 里的 `RssArticleItemCard` / `RssArticleThumbImage` 目前是文件私有；先抽出 `RssArticleItemCard.kt` 并改 `internal`，按需在长按操作上使用 `AppManagementCard.onLongClick`，Task 8 才能复用。
- **Task 3 / 4 身份**：`ReadRssViewModel.loadContent` 回退 `loadUrl` 时会把 `rssArticle` 置空；断点续读与相邻切篇改用独立 `progressArticle`，异步读写前先捕获文章键，切篇前先保存旧篇进度。
- **Task 5 样式唯一性**：初始 HTML 与实时 JS 共用 `style#legado-rss-typo`；`loadUrl` 初始没有该元素时由 JS 创建，面板实时修改只更新同元素；字段明确为 CSS 像素。
- **Task 8 查询与刷新**：聚合流的已读态以 `rssReadRecords` 为准，SQL 内先过滤启用源再 `LIMIT`；批量刷新与现有 `RssArticleFeedController.refresh()` 同语义，每源只刷新第一个分类的第 1 页，并暴露可观察的批次状态。
- **Task 9 诊断**：不再解析本地化调试日志，也不在纯 Kotlin 引擎中拼本地化结果；改为在 Rss 请求/解析边界和 Debug 跳过点发明确阶段事件；`failedUrls` 的生命周期与取消语义写清。
- **最终门禁**：补 `:app:compileAppDebugKotlin`、全量单测、`check_settings_mapping.py`（Task 5 新增偏好项）与 `check_r58_resources.py`（中英字符串）。

## Review Focus

- **Atom / JSON Feed 解析容错与正确接线（Task 1 / R1）**：必须接在 `RssParserByRule.kt:L41`；RSS 2.0 既有解析行为 100% 兼容；Atom 多 `<link>` 优先 `rel="alternate"` 或无 `rel`；JSON Feed 畸形或无 `items` 安全回退空列表；`getImageUrl` 正则预编译。
- **已读真源与 `durPos` 互不破坏（Task 2 / Task 3 / R3 / Q8）**：批量标已读与单篇标未读严禁使用 `REPLACE` 或 `DELETE` 抹掉 `durPos`；`durPos` 按万分比（`0..10000`）存储，短文归零，`singleUrl == true` 跳过；回退 `loadUrl` 后仍用 `progressArticle` 记录。
- **阅读器排版 CSS 注入边界与切篇保持（Task 5 / Q3 / R5）**：`articleStyle >= 2` 严禁注入覆盖；`articleStyle < 2 && singleUrl != true` 的初始 HTML 与 `onPageFinished` 共用 `style#legado-rss-typo`，HTML 无该样式时由 JS 创建，切篇不失效、不重拉网络、不产生重复样式。
- **主 Tab 双模式聚合流性能与全源刷新防雪崩（Task 8 / Q2 / Q7 / R6）**：`flowRecentArticles` JOIN `rssReadRecords` 取已读态、SQL 内过滤禁用源后再 `LIMIT 200` 按 `order DESC`；一键刷新限流 `Semaphore(4)`、跳过不可刷新源、单源超时独立隔离，并暴露 `batchRefreshState`；聚合流独立为 `RssAggregateFeedPane.kt`。
- **诊断事件而非日志字符串（Task 9 / Q9）**：阶段开始/成功/失败/跳过由明确事件发出；`RssSourceDiagnosisEngine` 只做纯 Kotlin 状态/异常分类，不解析日志、不返回本地化文本。
- **OPML 全入口安全、RuleUpdate 复用与 Diff 优先级（Task 10 / Task 11 / Q4 / Q6 / R2 / R4）**：OPML 覆盖文本/URI/URL 三入口、禁 XXE、命中本地源绝不清空规则；规则订阅同步复用 `RuleUpdate.syncRuleSub(force = true, silent = true)`；单条 Diff 合并优先于全局导入开关。

---

### Task 1: 默认解析器补齐 Atom & JSON Feed 支持（方向 6，已锁 R1）

**Files:**
- Modify: `app/src/main/java/io/legado/app/model/rss/RssParserDefault.kt`
- Modify: `app/src/main/java/io/legado/app/model/rss/RssParserByRule.kt`
- Create: `app/src/test/java/io/legado/app/model/rss/RssParserDefaultTest.kt`

**Interfaces:**
- Produces:
  - `RssParserDefault.parseXML(sortName: String, xml: String, sourceUrl: String): Pair<MutableList<RssArticle>, String?>`（自动识别 RSS 2.0 `<item>` 与 Atom `<entry>`）
  - `RssParserDefault.parseJsonFeed(sortName: String, json: String, sourceUrl: String): Pair<MutableList<RssArticle>, String?>`
  - `RssParserDefault.parseAuto(sortName: String, body: String, sourceUrl: String): Pair<MutableList<RssArticle>, String?>`

- [ ] **Step 1: 编写 `RssParserDefaultTest.kt` 失败单测**
  - 覆盖 RSS 2.0（含 `pubDate` / `content:encoded` / `<enclosure>` / 单引号 `<img src='...'>`）、Atom（`<feed><entry>` 多 `<link>` 选 `rel="alternate"`、`<updated>`/`<published>`、`<summary>`/`<content>`、`<media:content url="..."/>`）、JSON Feed v1.1（`items[]`）、畸形 JSON / 空 XML 安全返回空列表。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssParserDefaultTest*"`
- [ ] **Step 3: 升级 `RssParserDefault.kt` 并接入 `RssParserByRule.parseXML` 的默认解析分支**
  - 预编译 `getImageUrl` 正则（兼容单双引号）；`parseXML` 增加 Atom `<entry>` 分支；新增 `parseJsonFeed` 与 `parseAuto`；将 `RssParserByRule.parseXML` 默认规则分支（实测 L41）的 `RssParserDefault.parseXML(...)` 替换为 `RssParserDefault.parseAuto(sortName, body, sourceUrl)`。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssParserDefaultTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(rss): support Atom and JSON Feed in default parser"`

---

### Task 2: 文章流「仅看未读 + 一键全部已读 + 本地快速筛选」（方向 1，已锁 Q5 / R3）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/article/RssArticleItemCard.kt`
- Create: `app/src/main/java/io/legado/app/ui/rss/article/RssArticleFilter.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/article/RssArticleFilterTest.kt`
- Create: `app/src/test/java/io/legado/app/data/dao/RssReadRecordDaoTest.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/RssReadRecordDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortActivity.kt`

**Interfaces:**
- Produces:
  - `enum class RssReadFilter { ALL, UNREAD }`
  - `object RssArticleFilter { fun filter(articles: List<RssArticle>, readFilter: RssReadFilter, query: String): List<RssArticle> }`
  - `RssReadRecordDao.insertRecordsIgnore(records: List<RssReadRecord>)`（`OnConflictStrategy.IGNORE`）
  - `RssReadRecordDao.markReadByLinks(origin: String, links: List<String>, readTime: Long)`（`UPDATE rssReadRecords SET read = 1, readTime = :readTime WHERE origin = :origin AND record IN (:links)`，不碰 `durPos`，也不影响其他来源同名链接）
  - `RssReadRecordDao.updateReadStatus(record: String, origin: String, read: Boolean)`（保留 `durPos`）
  - `RssReadRecordDao.deleteRecord(record: String, origin: String)`（仅供 Task 7 历史弹窗真删）
  - `@Transaction RssReadRecordDao.markAllReadPreservingProgress(records: List<RssReadRecord>, readTime: Long)`
  - `RssSortViewModel.markAllRead(articles: List<RssArticle>)` 与 `toggleArticleRead(article: RssArticle)`
  - 从 `RssSortScreen.kt` 抽出的 `internal fun RssArticleItemCard(article, articleStyle, palette, onClick, onLongClick = null)`（连同其私有缩略图辅助函数移入 `RssArticleItemCard.kt`，供 Task 8 的 `RssAggregateFeedPane.kt` 复用）

- [ ] **Step 1: 编写 `RssArticleFilterTest.kt` 与 `RssReadRecordDaoTest.kt` 失败单测**
  - `RssArticleFilterTest` 覆盖 `ALL` / `UNREAD` 过滤、标题与摘要大小写不敏感匹配、多空格分词 AND 匹配、空查询原样返回。
  - `RssReadRecordDaoTest` 用现有 `RobolectricTestRunner` + `Room.inMemoryDatabaseBuilder`：已有记录（`read = false`、`durPos = 4321`）批量标已读后 `durPos` 不变、`read/readTime` 更新；单篇标未读保留 `durPos`；不存在的记录批量标已读可插入；**501 条**一批调用成功（覆盖 SQLite 绑定参数上限回归）。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*" --tests "*RssReadRecordDaoTest*"`
- [ ] **Step 3: 实现 `RssArticleFilter.kt` 与 `RssReadRecordDao` 无损已读/未读方法（R3）**
  - 分块必须放在 DAO 的 `@Transaction` 方法内部，而不是调用方循环 500 条事务：`RssReadRecord` 有 10 列，500 条一次 `insert` 需要 4,500 个绑定参数；按 `records.groupBy { it.origin }` 后每组 `chunked(90)`（900 个参数，保留余量）循环调用 `insertRecordsIgnore(chunk)` 与 `markReadByLinks(origin, chunk.map { it.record }, readTime)`。整个方法仍是一笔事务；更新语句只 SET `read = 1, readTime = :readTime`，绝不使用 REPLACE/DELETE，绝不碰 `durPos`。
  - 单篇未读只执行 `UPDATE rssReadRecords SET read = :read WHERE record = :record AND origin = :origin`；`deleteRecord` 只供 Task 7 历史弹窗调用。
- [ ] **Step 4: 在 `RssSortViewModel` / `RssSortScreen` / `RssSortActivity` 接入筛选与已读操作**
  - 列表上方轻量筛选栏：`AppChoiceChip`（「全部」/「未读 (N)」）+ 可展开 `AppTextField` 本地关键词过滤；未读数与 `markAllRead` 使用当前分类的**未过滤**完整缓存列表，筛选/搜索只影响展示，不缩小批量操作范围。
  - 顶栏菜单新增「当前分类全部已读」（Q5：仅标当前分类 Tab 本地已缓存文章，配轻量确认弹窗）；文章卡片长按（给抽出的 `RssArticleItemCard` 传 `onLongClick`，由它转给 `AppManagementCard.onLongClick`）支持单篇切换已读/未读。已读态由既有 `RssArticleDao.flowByOriginSort` 的 `rssReadRecords` JOIN 投影驱动，操作后由 Room 失效自动刷新，不在 UI 里伪造第二份已读状态。
  - 先机械抽取 `RssSortScreen.kt` 的私有 `RssArticleItemCard` / `RssArticleThumbImage` 到 `RssArticleItemCard.kt` 并改 `internal`，避免 Task 8 新建聚合页时无法复用；不改卡片视觉。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*" --tests "*RssReadRecordDaoTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add unread filter, mark-all-read, and local article search"`

---

### Task 3: 盘活 `durPos` 字段实现长文断点续读（方向 7，已锁 Q8）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/read/RssScrollProgressHelper.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/read/RssScrollProgressHelperTest.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/RssReadRecordDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssActivity.kt`

**Interfaces:**
- Produces:
  - `object RssScrollProgressHelper { const val SCALE = 10_000; fun toPermyriad(scrollY: Int, contentHeightPx: Int, viewportHeightPx: Int): Int; fun toScrollY(durPos: Int, contentHeightPx: Int, viewportHeightPx: Int): Int }`
  - `RssReadRecordDao.updateDurPos(record: String, origin: String, durPos: Int): Int`
  - `ReadRssViewModel.progressArticle: StateFlow<RssArticle?>`（`initData(article)` 时单独保存；`loadContent` 回退 `loadUrl` 清空 `rssArticle` 时**不得**清空它）
  - `ReadRssViewModel.saveReadProgress(durPos: Int)` 与 `ReadRssViewModel.loadSavedDurPos(onLoaded: (Int) -> Unit)`

- [ ] **Step 1: 编写 `RssScrollProgressHelperTest.kt` 失败单测**
  - 覆盖正常中段比例往返、顶部 `0`、底部 `10000`、越界钳位、短文 `contentHeightPx <= viewportHeightPx` 返回 `0`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssScrollProgressHelperTest*"`
- [ ] **Step 3: 实现 `RssScrollProgressHelper.kt` 与 `RssReadRecordDao.updateDurPos`**
  - `updateDurPos` 只执行 `UPDATE rssReadRecords SET durPos = :durPos WHERE record = :record AND origin = :origin` 并返回受影响行数；它不得插入、不得改 `read/readTime`。
- [ ] **Step 4: 在 `ReadRssViewModel` 与 `ReadRssActivity` 接入读写（Q8）**
  - `ReadRssViewModel.initData` 用传入文章设置 `progressArticle`；仅当 `progressArticle != null && rssSource?.singleUrl != true` 时启用。异步内容/网页加载前先捕获这篇的 `origin + record`，完成时若 `progressArticle` 已切换则丢弃旧回调的滚动/进度写入，避免串篇。
  - `saveReadProgress(durPos)` 只用当前 `progressArticle`；先 `updateDurPos(..., clamped)`，仅当返回 `0` 时补 `insertRecord(progressArticle.toRecord().copy(durPos = clamped))`，绝不 REPLACE 覆盖已有进度；文章本身不在列表时仍可安全落库。
  - `onPause` 与离开阅读页前写入万分比 `durPos`；重新进入或切到新篇时在 `onPageFinished` 延迟一帧测量 `contentHeightPx/viewportHeightPx` 后**只恢复一次**，无 WebView 内容或短文位置归 0。回退 `loadUrl` 后继续用 `progressArticle`，不只依赖已被置空的 `rssArticle`。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssScrollProgressHelperTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): persist and restore article reading progress via durPos"`

---

### Task 4: 文章阅读页「上一篇 / 下一篇」连续切篇（方向 8，已锁 Q7）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/RssArticleDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssActivity.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/read/RssAdjacentArticleTest.kt`

**Interfaces:**
- Consumes: `ReadRssViewModel.saveReadProgress(durPos: Int)` 与 `progressArticle`（来自 Task 3）
- Produces:
  - `RssArticleDao.getPrevArticle(origin: String, sort: String, order: Long): RssArticle?`
  - `RssArticleDao.getNextArticle(origin: String, sort: String, order: Long): RssArticle?`
  - `data class AdjacentArticlesState(val prev: RssArticle? = null, val next: RssArticle? = null)`
  - `ReadRssViewModel.adjacentState: StateFlow<AdjacentArticlesState>` 与 `switchToArticle(article: RssArticle)`

- [ ] **Step 1: 编写 `RssAdjacentArticleTest.kt` 失败单测**
  - 验证按 `order DESC` 邻接选择逻辑：`prev` 是更靠前（`order > 当前`）的最近一篇（`ORDER BY order ASC LIMIT 1`），`next` 是更靠后（`order < 当前`）的最近一篇（`ORDER BY order DESC LIMIT 1`）；首篇无 `prev`、末篇无 `next`；非文章进度或 `singleUrl` 时 VM 不查询，状态保持双 `null`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAdjacentArticleTest*"`
- [ ] **Step 3: 在 `RssArticleDao` 新增邻接查询并在 `ReadRssViewModel` 接入切篇（Q7）**
  - 统一按文章所属 `origin + sort + order` 查邻接，查询限定 `origin + sort`；无有效 `progressArticle` 或 `singleUrl` 时 `adjacentState = AdjacentArticlesState()`。切篇由 Activity 先调用 `saveReadProgress(currentScrollPermyriad())` 保存当前篇，再调 `switchToArticle(target)`；后者用新文章重置 `progressArticle`、`rssArticle` 和相邻状态，标已读后重新加载内容。切篇时短暂禁用导航按钮，防止旧回调覆盖新篇。
- [ ] **Step 4: 在 `ReadRssActivity` 接入轻量底栏切换条**
  - 仅当 `prev != null || next != null` 且非 `singleUrl` 时展示紧凑「上一篇 / 下一篇」操作条。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAdjacentArticleTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add prev/next article navigation in ReadRssActivity"`

---

### Task 5: 订阅阅读器「排版调节（字号 / 行距 / 边距）」（方向 2，已锁 Q3 / R5）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/read/RssReaderTypography.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/read/RssReaderTypographyTest.kt`
- Modify: `app/src/main/java/io/legado/app/constant/PreferKey.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/AppConfig.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssActivity.kt`

**Interfaces:**
- Produces:
  - `data class RssTypographyConfig(val fontScalePercent: Int = 100, val lineHeightTenths: Int = 16, val paddingHorizontalCssPx: Int = 16)`
  - `object RssReaderTypography { const val STYLE_ID = "legado-rss-typo"; fun clamp(cfg: RssTypographyConfig): RssTypographyConfig; fun buildCss(cfg: RssTypographyConfig): String; fun buildStyleTag(cfg: RssTypographyConfig): String; fun buildLiveUpdateJs(cfg: RssTypographyConfig): String }`
  - `AppConfig.rssFontSize: Int`、`AppConfig.rssLineHeight: Int`、`AppConfig.rssPaddingHorizontal: Int`

- [ ] **Step 1: 编写 `RssReaderTypographyTest.kt` 失败单测**
  - 覆盖范围钳位（`fontScalePercent` 75..160、`lineHeightTenths` 12..24、`paddingHorizontalCssPx` 0..40）、CSS 单位为 `%` / `em` / 无单位行高与 CSS `px`、初始 `buildStyleTag` 含唯一 `id="legado-rss-typo"`、热更新 JS 按 id 查找且找不到时创建，绝不追加第二个同 id 样式。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssReaderTypographyTest*"`
- [ ] **Step 3: 实现 `RssReaderTypography.kt` 与 `PreferKey` / `AppConfig` 偏好项**
- [ ] **Step 4: 在 `ReadRssActivity` 接入初始样式、切篇补注与实时排版面板（Q3 / R5）**
  - `articleStyle >= 2` 时跳过初始与后续注入，排版面板用字符串资源显示“当前源使用自定义样式”；`singleUrl == true` 同样跳过。
  - `articleStyle < 2 && singleUrl != true` 时：在 `buildArticleHtmlStyle()` 的 `<head>` 拼入 `buildStyleTag(currentConfig)`；在 `WebViewClient.onPageFinished` 每次都调用幂等的 `buildLiveUpdateJs(currentConfig)`（已有 `#legado-rss-typo` 则更新 `textContent`，`loadUrl` 原网页/切篇后不存在则创建并追加 `<head>`）；面板调节时同样 `evaluateJavascript` 更新该元素，零重载。
  - 配置字段明确是 CSS 像素，拼到 `padding-left/right: ${value}px`，不要当 Android dp 换算；面板数值/提示全部来自 both locale 字符串资源，并按现有 `PreferKey` / `AppConfig` 方式持久化。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssReaderTypographyTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add live typography controls for RSS article reader"`

---

### Task 6: 订阅收藏「关键词搜索 + Markdown 导出」（方向 3）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/favorites/RssFavoritesHelper.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/favorites/RssFavoritesHelperTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/favorites/RssFavoritesActivity.kt`

**Interfaces:**
- Produces:
  - `object RssFavoritesHelper { fun filterStars(stars: List<RssStar>, query: String): List<RssStar>; fun exportToMarkdown(stars: List<RssStar>, heading: String): String }`

- [ ] **Step 1: 编写 `RssFavoritesHelperTest.kt` 失败单测**
  - 覆盖按标题/来源/链接/分组过滤、Markdown 输出格式（`[` `]` 转义、来源、时间、空列表处理）。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssFavoritesHelperTest*"`
- [ ] **Step 3: 实现 `RssFavoritesHelper.kt`**（时间格式化复用 `DateFormatPool`）
- [ ] **Step 4: 在 `RssFavoritesActivity.kt` 接入搜索框与 Markdown 导出（复制剪贴板 / SAF 导出 `.md`）**
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssFavoritesHelperTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add search and Markdown export to RSS favorites"`

---

### Task 7: 阅读历史弹窗「搜索 + 单条删除」（方向 11）

**Files:**
- Create: `app/src/test/java/io/legado/app/ui/rss/article/ReadRecordFilterTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/ReadRecordDialog.kt`

**Interfaces:**
- Consumes: `RssReadRecordDao.deleteRecord(record: String, origin: String)`（来自 Task 2）
- Produces:
  - `RssSortViewModel.deleteRecord(record: RssReadRecord, onDeleted: () -> Unit)`
  - `filterReadRecords(records: List<RssReadRecord>, query: String): List<RssReadRecord>`

- [ ] **Step 1: 编写 `ReadRecordFilterTest.kt` 失败单测**
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ReadRecordFilterTest*"`
- [ ] **Step 3: 在 `RssSortViewModel` 与 `ReadRecordDialog.kt` 接入顶部搜索与单条删除**
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*ReadRecordFilterTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(rss): add search and single-item delete in ReadRecordDialog"`

---

### Task 8: 订阅主 Tab 双模式「未读角标 + 一键刷新 + 跨源聚合流」（方向 9，已锁 Q2 / Q7 / R6）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/rss/RssAggregateHelper.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/rss/RssAggregateFeedPane.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/rss/RssAggregateHelperTest.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/RssArticleDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt`

**Interfaces:**
- Produces:
  - `data class RssOriginUnreadCount(val origin: String, val unreadCount: Int)`
  - `RssArticleDao.flowUnreadCountByOrigin(): Flow<List<RssOriginUnreadCount>>`
  - `RssArticleDao.flowRecentArticles(limit: Int = 200): Flow<List<RssArticle>>`（JOIN `rssReadRecords` 投影真实 `read`，仅启用源，按 `order DESC` 排序，Q7）
  - `object RssAggregateHelper { fun formatBadge(count: Int): String?; fun filterRefreshableSources(sources: List<RssSource>): List<RssSource>; fun filterAggregateFeed(articles: List<RssArticle>, unreadOnly: Boolean, sourceOrigin: String?): List<RssArticle> }`
  - `data class RssBatchRefreshState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val failed: Int = 0)`
  - `RssViewModel.batchRefreshState: StateFlow<RssBatchRefreshState>`、`refreshAllEnabled(sources: List<RssSource>)` 与 `cancelRefreshAll()`

- [ ] **Step 1: 编写 `RssAggregateHelperTest.kt` 失败单测**
  - 覆盖角标格式化（`0 -> null`、`1..99 -> "N"`、`>=100 -> "99+"`）、过滤 `singleUrl == true` 与禁用源、聚合流按未读/来源过滤。
  - 用 `Room.inMemoryDatabaseBuilder` 覆盖关键 SQL 语义：已读态以 `rssReadRecords.read` 为准（即使 `rssArticles.read` 过时）；禁用源的文章不进入最近流且不占用 200 条名额；未读计数与已读筛选一致。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAggregateHelperTest*"`
- [ ] **Step 3: 在 `RssArticleDao` 新增查询并实现 `RssAggregateHelper.kt`、`RssAggregateFeedPane.kt` 与 `RssViewModel` 限流刷新（`Semaphore(4)`）**
  - `flowUnreadCountByOrigin` 通过 `rssArticles.origin + link` LEFT JOIN `rssReadRecords(origin, record)`，按 `IFNULL(read, 0) = 0` 统计；`flowRecentArticles` 用相同 JOIN 把 `IFNULL(read, 0)` 投影成 `RssArticle.read`，先 `JOIN rssSources` 过滤 `enabled`，再 `ORDER BY order DESC LIMIT :limit`。查询必须显式列出 `RssArticle` 的列（最后 `IFNULL(rr.read, 0) AS read`），不能 `a.*` 后又加同名 `read` 列，否则 SQLite 返回重复列、Room 可能读到旧的 `rssArticles.read`。
  - `RssAggregateFeedPane.kt` 直接复用 Task 2 抽出的 `internal RssArticleItemCard`，承载「全部/未读」与来源过滤、下拉刷新及点击直达 `ReadRssActivity`；切换后滚动/筛选状态在 pane 内保存，不复制到 ViewModel。
  - 批量刷新在 `viewModelScope` 内用 `Semaphore(4)` 逐源执行，每源只取 `source.sortUrls().firstOrNull()`（无分类则计为该源失败），用 `withTimeout(CheckSource.timeout)` 包裹 `Rss.getArticlesAwait(..., page = 1, webViewPoolScope = WebViewPool.Scope.RSS)` 拉取；随后与 `RssSortScreen.kt` 的 `RssArticleFeedController.refresh()` 同语义：以 `System.currentTimeMillis()` 递减写 `order`、`insert`、仅当 `ruleNextPage` 非空时 `clearOld(origin, sortName, order)`。不要调用会另起无界 scope 的 `Rss.getArticles(...)`。
  - `refreshAllEnabled` 每次从 `running = true, done = 0, failed = 0, total = 可刷新源数` 开始；单源非取消失败/超时只累加 `failed`，若外层 Job 已被取消则 `ensureActive()` 后直接抛出不记失败；`finally` 累加 `done`，全部结束设 `running = false`；`cancelRefreshAll()` 取消当前 Job 并把 `running` 置回 false。并发更新只通过 `MutableStateFlow.update {}`，防快速连点启动两批。
- [ ] **Step 4: 双模式接入 `RssMainScreen.kt` 与 `RssFragment.kt`（Q2 / Q7 / R6）**
  - 经典模式：`RssSourceCard` 叠加未读角标（`AppStatusBadge`，数据来自 `flowUnreadCountByOrigin` 的按源映射，缺失即 0）+ 顶部 `AppSegmentedTabBar` 切换「订阅源 / 最新文章（挂 `RssAggregateFeedPane`）」+ 顶栏一键刷新。
  - 现代模式：源切换栏增加「全部最新」虚拟入口（同样挂 `RssAggregateFeedPane`）+ 顶栏一键刷新；刷新期间用 `batchRefreshState` 显示进度并禁用重复点击，完成后展示成功/失败数，全部文案用中英字符串资源。`RssFragment.kt` 改动严格保持薄接线（< 40 行）。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAggregateHelperTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add unread badges, batch refresh, and dual-mode aggregate feed"`

---

### Task 9: 订阅源「失败分类校验 + 调试 3 段诊断条」（方向 4，已锁 Q9）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/source/RssSourceDiagnosisEngine.kt`
- Create: `app/src/test/java/io/legado/app/help/source/RssSourceDiagnosisEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/rss/Rss.kt`
- Modify: `app/src/main/java/io/legado/app/model/Debug.kt`
- Modify: `app/src/main/java/io/legado/app/model/CheckRssSource.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugScreen.kt`

**Interfaces:**
- Consumes: `StageStatus`、`SourceFailureReason`（复用 `help/source/SourceDiagnosisEngine.kt`）
- Produces:
  - `enum class RssDebugStage { LIST_REQUEST, ARTICLE_PARSE, CONTENT_PARSE }`
  - `data class RssStageDiagnostic(val stage: RssDebugStage, val status: StageStatus = StageStatus.PENDING, val reason: SourceFailureReason = SourceFailureReason.NONE)`
  - `fun interface RssDebugStageListener { fun onRssStage(stage: RssDebugStage, status: StageStatus, reason: SourceFailureReason = SourceFailureReason.NONE) }`
  - `object RssSourceDiagnosisEngine { fun initialStages(): List<RssStageDiagnostic>; fun applyStage(current: List<RssStageDiagnostic>, stage: RssDebugStage, status: StageStatus, reason: SourceFailureReason = SourceFailureReason.NONE): List<RssStageDiagnostic>; fun classifyThrowable(t: Throwable): SourceFailureReason }`
  - `RssSourceDebugModel.stageState: StateFlow<List<RssStageDiagnostic>>`（实现 `RssDebugStageListener`）
  - `CheckRssSource.failedUrls: StateFlow<Set<String>>`（纯内存态，Q9）

- [ ] **Step 1: 编写 `RssSourceDiagnosisEngineTest.kt` 失败单测**
  - 初始三段均为 `PENDING`；每次 `applyStage` 只替换指定阶段并保留其他阶段；成功、失败、跳过、原因码与 `RssDebugStageListener` 逐事件更新吻合；`classifyThrowable` 分类纯函数无 Android/本地化文本依赖。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiagnosisEngineTest*"`
- [ ] **Step 3: 实现 `RssSourceDiagnosisEngine.kt` 并升级 `CheckRssSource.kt`**
  - 在 `Rss.getArticlesAwait` / `getContentAwait` 加可选 `stageListener: RssDebugStageListener? = null` 参数（现有调用默认 null，不需要改动所有调用方）：列表请求开始发 `LIST_REQUEST: RUNNING`，拿到响应发 `SUCCESS`，异常为非取消时发 `FAILED + classifyThrowable`；随后文章解析开始发 `ARTICLE_PARSE: RUNNING`，解析成功/异常再结束；内容抓取/解析用 `CONTENT_PARSE` 同样包裹。取消/超时取消必须继续抛出，让上层决定是否记为失败，不能误报成解析完成。
  - `Debug.startDebug` / `sortDebug` / `rssContentDebug` 把 `(callback as? RssDebugStageListener)` 传给上述参数；在明确跳过内容解析的真实分支（无正文规则、`ruleDescription` 非空仍走列表描述、列表为空、正文规则为空走整页）主动发 `CONTENT_PARSE: SKIPPED`，并补 `ARTICLE_PARSE: SKIPPED`（需要时）。不要读取或解析 `Debug` 的中文日志文本，也不要凭 state=1000 猜阶段。
  - `RssSourceDebugModel` 重置并收集 `stageState`：开始时 `initialStages()`，`onRssStage` 只调 `applyStage`；`RssSourceDebugScreen` 将三段绑定到 `AppStatusBadge`/行内状态图标，标签与错误原因全部由 UI 层映射字符串资源，引擎不再提供 `formatCheckMessage`/`parseDebugLog`。
  - `CheckRssSource.failedUrls` 用 `MutableStateFlow<Set<String>>(emptySet())`；`start()` 开头清空；`check()` 成功后移除该 URL，失败后加入；`catch (Throwable)` 中先 `currentCoroutineContext().ensureActive()`（被 stop/离开页面取消时不得标记失败），再把走 `withTimeout(CheckSource.timeout)` 的异常记为失败。并发回调全部用 `update { }`，`stop()` 不清空已有失败结果（只取消任务）。
- [ ] **Step 4: 接入 `RssSourceActivity`「校验失败」纯内存筛选（Q9）与 `RssSourceDebugScreen` 3 段诊断条**
  - `RssSourceActivity` 的筛选 chip 从 `failedUrls` 派生失败计数；勾选后只显示失败 URL 对应的源，来源仍用原始完整列表，不改 `sourceGroup`、不写库；`start` 触发的旧失败集合在开始时立即清空，避免短暂显示上一轮结果。
  - 诊断条支持无日志时显示初始 `PENDING`，显示每段状态（成功/失败/跳过/运行中/等待）与失败原因；不要依赖调试日志行数才能出现。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiagnosisEngineTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add classified check diagnostics and 3-stage debug bar"`

---

### Task 10: 标准 OPML 导入导出 + 规则订阅「一键同步摘要」（方向 5，已锁 Q4 / Q6 / R2 / R4）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/source/OpmlCodec.kt`
- Create: `app/src/test/java/io/legado/app/help/source/OpmlCodecTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/RuleUpdate.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportRssSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/subscription/RuleSubActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/subscription/RuleSubScreen.kt`

**Interfaces:**
- Produces:
  - `object OpmlCodec { fun looksLikeOpml(text: String): Boolean; fun parse(xml: String): List<RssSource>; fun encode(sources: List<RssSource>, title: String): String }`
  - `enum class RuleSubSyncResult { UPDATED, UNCHANGED, FAILED }`
  - `RuleUpdate.syncRuleSub(ruleSub: RuleSub, force: Boolean = true, silent: Boolean = true): RuleSubSyncResult`
  - `data class RuleSubBatchSyncSummary(val total: Int, val updated: Int, val unchanged: Int, val failed: Int)`

- [ ] **Step 1: 编写 `OpmlCodecTest.kt` 失败单测**
  - 覆盖嵌套目录映射 `sourceGroup`、XML 特殊字符转义、空目录节点跳过、导出再导入往返保真、`<!DOCTYPE` XXE 拒绝。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*OpmlCodecTest*"`
- [ ] **Step 3: 实现 `OpmlCodec.kt` 并接入全入口 OPML 导入导出（Q6 / R4）**
  - `ImportRssSourceViewModel.importSourceAwait` 在纯文本、本地 `content://` URI、远程 HTTP URL 三个入口读出内容后均优先检测 `OpmlCodec.looksLikeOpml`；
  - 标记 `isOpmlImport = true`：冲突源默认不勾选，且 `importSelect` 对 `isOpmlImport && checkSources[index] != null` 强制保留本地对象及全部规则、仅当本地 `sourceGroup.isNullOrBlank()` 时补入 OPML 分组。
  - `RssSourceActivity` 导出菜单新增「导出为 OPML（`.opml`）」。
- [ ] **Step 4: 在 `RuleUpdate.kt` 抽出 `syncRuleSub` 并接入 `RuleSubActivity` / `RuleSubScreen`「一键同步全部订阅」（Q4 / R2）**
  - 仅同步 `autoUpdate == true` 的规则订阅，并发限流（`Semaphore(3)`），直接调用 `RuleUpdate.syncRuleSub(ruleSub, force = true, silent = true)`，跑完展示 `更新 X · 无变化 Y · 失败 Z` 摘要；若无开启项则提示开启或单条导入。批量状态由 `RuleSubActivity` 的 `lifecycleScope` 持有并传给现有无状态 `RuleSubScreen`（当前没有 `RuleSubViewModel`，不要为一个按钮新建 VM）；运行中禁用重复触发，取消时保留已完成计数，摘要文案全部走中英资源。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*OpmlCodecTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add OPML import/export and RuleSub batch sync summary"`

---

### Task 11: 订阅源导入「轻量 Diff 对比 + 保留本地分组/开关」（方向 10，已锁 R7）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/association/RssSourceDiffEngine.kt`
- Create: `app/src/main/java/io/legado/app/ui/association/RssSourceDiffDialog.kt`
- Create: `app/src/test/java/io/legado/app/ui/association/RssSourceDiffEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/BookSourceDiffDialog.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportRssSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportRssSourceDialog.kt`

**Interfaces:**
- Consumes: `SourceFieldChange`、`SourceMergePolicy`（复用 `ui/association/BookSourceDiffEngine.kt`）；`SourceFieldChangeRow`（从 `BookSourceDiffDialog.kt` 抽出同包 `internal` 共享行组件，R7）
- Produces:
  - `enum class RssSourceDiffSection { BASIC, GROUP_ENABLE, REQUEST_LOGIN, LIST_RULE, CONTENT_RULE, STYLE_SCRIPT }`（纯枚举，不携带本地化 `displayName`；UI 用 `when` 映射字符串资源）
  - `data class RssSourceSectionDiff(val section: RssSourceDiffSection, val fieldChanges: List<SourceFieldChange>)`
  - `object RssSourceDiffEngine { fun diff(local: RssSource, incoming: RssSource): List<RssSourceSectionDiff>; fun merge(local: RssSource, incoming: RssSource, policy: SourceMergePolicy, selectedSections: Set<RssSourceDiffSection> = emptySet()): RssSource }`
  - `ImportRssSourceViewModel.applyMergedSource(index: Int, merged: RssSource)`（单条手工合并优先于全局开关）

- [ ] **Step 1: 编写 `RssSourceDiffEngineTest.kt` 失败单测**
  - 覆盖六段字段分组、无变化时为空、按 section 选择性应用、保留本地 `sourceGroup` / `enabled` 的 R7 策略，以及枚举 section 无本地化负担（文案由 UI 层测试/检查覆盖）。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiffEngineTest*"`
- [ ] **Step 3: 实现 `RssSourceDiffEngine.kt` 与 `RssSourceDiffDialog.kt`（复用 `SourceFieldChangeRow`）**
- [ ] **Step 4: 接入 `ImportRssSourceViewModel` 与 `ImportRssSourceDialog`**
  - Diff 对话框标题、按钮、变更字段标签与分组名全部用 `values/strings.xml` + `values-zh/strings.xml` 映射；引擎层不返回展示文案。合并结果只经 `applyMergedSource` 回填待导入列表，不直接落库。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiffEngineTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add 6-section diff and selective merge for RSS source import"`

---

## Final Verification Gate（11 项全部完成后统一验收，已锁 Q1）

- [ ] **Step 1: 跑订阅新增全部 JVM 单测**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*Rss*" --tests "*Opml*" --tests "*ReadRecordFilter*"`
  - Expected: 全部 PASS
- [ ] **Step 2: 跑 Kotlin 编译门禁**
  - Run: `./gradlew :app:compileAppDebugKotlin`
  - Expected: `BUILD SUCCESSFUL`
- [ ] **Step 3: 跑全量 JVM 单测回归（不止新增用例）**
  - Run: `./gradlew :app:testAppDebugUnitTest`
  - Expected: 全部 PASS；失败先停，不带病继续打包
- [ ] **Step 4: 跑 Debug APK 编译验证**
  - Run: `./gradlew :app:assembleAppDebug`
  - Expected: `BUILD SUCCESSFUL`
- [ ] **Step 5: 跑仓库静态门禁检查**
  - Run: `python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_ui_component_governance.py && python3 tools/check_compose_theme_coverage.py && python3 tools/check_settings_mapping.py && python3 tools/check_r58_resources.py`
  - Expected: 全部退出码 0，零新增违例
- [ ] **Step 6: 核对冻结文件与 `.dsh/dsh-memory/` 零改动**
  - Run: `git status --short`
  - Expected: 6 个冻结文件零变更，`.dsh/dsh-memory/` 未被暂存或修改
- [ ] **Step 7: 验收角色核对**
  - 由非实施者复核上述证据并签署验收；若用户明确合并角色，按 `docs/harness-test-contract.md` §6 在台账记录 `[角色合并]`，不得由实施者直接自签。
