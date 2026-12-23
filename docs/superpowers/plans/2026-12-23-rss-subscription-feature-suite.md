# 订阅模块 11 项功能与体验优化 Implementation Plan（已拍板 Q1–Q9 + Ponytail 瘦身定稿）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不触碰 6 个冻结文件、不升级 Room 数据库版本的前提下，**一次做完并统一验收** 11 项覆盖「底层解析 → 阅读体验 → 收藏/历史/主 Tab 双模式 → 治理/迁移」的订阅（RSS / RuleSub）功能与体验优化。

**Architecture:** 延续 3.12.0 `READSRC-SUITE` 验证过的分层模式并按 Ponytail 原则最小化新增文件（仅新增 7 个聚焦生产文件，零冗余包装类）：核心解析/排版/导出/诊断/编解码/扁平 Diff 均提供纯 Kotlin 可测函数，薄接线复用仓库既有设施（`rssReadRecords` 已读真源与既有 `durPos` 列、`RuleUpdate`、`StageStatus` / `SourceFailureReason`、`SourceFieldChange` / `SourceFieldChangeRow`、`RssArticleItemCard`、`DateFormatPool`、3.11.6 共享 UI 原语与 3.11.7 性能规范）。

**Tech Stack:** Kotlin 2.3.10、Jetpack Compose (BOM 2025.10.00)、Coroutines/Flow、Room 2.7.1（保持 `v120`）、XmlPullParser / Gson、JUnit4。

**Spec:** 已通过 `@grill-me`（Q1–Q9）与 `@ponytail-review`（R1–R7）及 `@ponytail` 瘦身（P1–P3）联合定稿。

## 已锁定决策（Q1–Q9 + R1–R7 + Ponytail P1–P3）

- **Q1 交付节奏**：全部 11 项**一次做完、统一验收**，不拆波次分批交付。
- **Q2 主 Tab 双模式对齐（Task 8 / R6 / P1）**：经典模式加未读角标 +「订阅源 / 最新文章」切换 + 一键刷新；现代模式在源切换栏增加「全部最新」聚合入口 + 一键刷新；聚合流及辅助函数统一收口在 `RssAggregateFeedPane.kt`（复用 `RssArticleItemCard`），`RssFragment.kt` 改动 < 40 行。
- **Q3 阅读器排版边界（Task 5 / R5）**：严格遵守 `articleStyle >= 2` 边界，默认不强行覆盖，排版面板提示「当前源使用自定义样式」；`articleStyle < 2 && singleUrl != true` 时除 `buildArticleHtmlStyle` 外，在 `WebViewClient.onPageFinished` 统一补注热更新 JS，保证 `loadUrl` 原网页切篇/重进不丢排版。
- **Q4 规则订阅一键同步（Task 10 / R2）**：仅同步开启 `autoUpdate` 的规则订阅；直接复用 `RuleUpdate.kt`，抽出 `syncRuleSub(ruleSub, force = true, silent = true): RuleSubSyncResult`（跳过冷却间隔、静默合并并保留本地分组、返回 `UPDATED / UNCHANGED / FAILED`），跑完展示摘要，无开启项则提示。
- **Q5 一键全部已读与 `durPos` 保护（Task 2 / R3 / P1）**：仅作用于当前分类 Tab 的本地已缓存文章，配轻量确认弹窗；批量标已读采用 `@Transaction` 两步（`insertRecordsIgnore` + `markReadByLinks` 仅更新 `read = 1, readTime`），单篇标未读仅 `UPDATE read = 0`，**绝不覆盖或清空 `durPos`**；仅 Task 7 历史弹窗点删除才真删行。筛选逻辑直接用 `unreadOnly: Boolean` 收口进 `RssSortViewModel.kt`。
- **Q6 OPML 导入全入口与本地规则保护（Task 10 / R4）**：`ImportRssSourceViewModel.importSourceAwait` 在纯文本、本地 URI（`.opml` 文件）、远程 URL 三个入口统一识别 `OpmlCodec.looksLikeOpml`；命中本地已有同 `sourceUrl` 源时默认不勾选，且 `importSelect` 对 `isOpmlImport && checkSources[index] != null` 强制保留本地全部规则，只补空白 `sourceGroup`。
- **Q7 聚合流排序与切篇（Task 8 / 4）**：跨源聚合流按 `order DESC` 排序；点进文章后「上一篇 / 下一篇」沿用所属源当前分类（`origin + sort`）。
- **Q8 断点续读范围（Task 3 / P1）**：所有关联 `rssArticle != null` 的文章阅读页（含 `loadContent` 与 `loadUrl`）统一记录并恢复万分比 `durPos`，仅跳过 `singleUrl == true` 的单页网页源；比例换算直接收口进 `ReadRssViewModel.Companion`。
- **Q9 校验失败筛选（Task 9）**：保持纯内存态筛选（`CheckRssSource.failedUrls`），不污染用户 `sourceGroup` 分组。
- **R1 默认解析真实入口（Task 1）**：`RssParserDefault.parseXML` 的真实调用点在 `RssParserByRule.kt:L41`（而非 `Rss.kt`），改接 `RssParserDefault.parseAuto`。
- **P2 订阅源 Diff 扁平瘦身（Task 11 / R7）**：不做 6 段勾选与 3 策略枚举；改为**扁平变更字段对照列表**（复用从 `BookSourceDiffDialog.kt` 抽出的同包 `internal` `SourceFieldChangeRow`）+ 双按钮：**「更新规则（保留本地分组与开关）」** / **「全部覆盖」**。
- **P3 测试文件精简（Task 7）**：阅读历史过滤单测并入 `RssArticleFilterTest.kt`，不单独建平凡测试文件。

## Global Constraints

- 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
- 严禁暂存、修改或还原 `.dsh/dsh-memory/`。
- 不升级 Room `AppDatabase` 版本（保持 `v120`，仅复用既有表结构与字段 `rssArticles` / `rssReadRecords` / `rssStars` / `rssSources`，仅新增 DAO 查询）。
- 所有新增 Compose UI 必须复用既有共享原语（`AppDialogFrame`、`AppBottomSheetFrame`、`AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppSegmentedTabBar`、`LegadoMiuixCard`、`LegadoMiuixActionButton`、`AppStrokeTokens`、`DateFormatPool`），严禁引入 M3 裸控件、`remember { appDb.* }`、硬编码色值/字号/圆角/描边。
- 严格遵守 E-Ink 红线：`0ms` 动画（`AppMotionTokens.currentTween()`）、实底与高对比边框（`AppStrokeTokens.current(...)`）。
- 未获显式授权不执行 `git push`。

## Review Focus

- **Atom / JSON Feed 解析容错与正确接线（Task 1 / R1）**：必须接在 `RssParserByRule.kt:L41`；RSS 2.0 既有解析行为 100% 兼容；Atom 多 `<link>` 优先 `rel="alternate"` 或无 `rel`；JSON Feed 畸形或无 `items` 安全回退空列表；`getImageUrl` 正则预编译。
- **已读真源与 `durPos` 互不破坏（Task 2 / Task 3 / R3 / Q8）**：批量标已读与单篇标未读严禁使用 `REPLACE` 或 `DELETE` 抹掉 `durPos`；`durPos` 按万分比（`0..10000`）存储，短文归零，`singleUrl == true` 跳过；`loadUrl` 异步排版未就绪时（`contentHeight == 0`）延迟 200ms 兜底重试一次，每篇仅恢复一次。
- **阅读器排版 CSS 注入边界与切篇保持（Task 5 / Q3 / R5）**：`articleStyle >= 2` 严禁注入覆盖；`articleStyle < 2 && singleUrl != true` 在 `onPageFinished` 补注热更新 JS，保证 `loadUrl` 切篇不失效且不重拉网络。
- **主 Tab 双模式聚合流性能与全源刷新防雪崩（Task 8 / Q2 / Q7 / R6）**：`flowRecentArticles` 带 `LIMIT 200` 按 `order DESC`；一键刷新限流 `Semaphore(4)`、跳过 `singleUrl == true`、单源超时独立隔离；聚合流独立为 `RssAggregateFeedPane.kt`。
- **OPML 全入口安全、RuleUpdate 复用与扁平 Diff 优先级（Task 10 / Task 11 / Q4 / Q6 / R2 / R4 / P2）**：OPML 覆盖文本/URI/URL 三入口、禁 XXE、命中本地源绝不清空规则；规则订阅同步复用 `RuleUpdate.syncRuleSub(force = true, silent = true)`；单条 Diff 合并结果优先于全局导入开关。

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
- [ ] **Step 3: 升级 `RssParserDefault.kt` 并接入 `RssParserByRule.kt:L41`**
  - 预编译 `getImageUrl` 正则（兼容单双引号）；`parseXML` 增加 Atom `<entry>` 分支；新增 `parseJsonFeed` 与 `parseAuto`；将 `RssParserByRule.kt:L41` 改为 `RssParserDefault.parseAuto(sortName, body, sourceUrl)`。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssParserDefaultTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(rss): support Atom and JSON Feed in default parser"`

---

### Task 2: 文章流「仅看未读 + 一键全部已读 + 本地快速筛选」（方向 1，已锁 Q5 / R3 / P1）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/RssReadRecordDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortActivity.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/article/RssArticleFilterTest.kt`

**Interfaces:**
- Produces:
  - `internal fun filterRssArticles(articles: List<RssArticle>, unreadOnly: Boolean, query: String): List<RssArticle>`（收口在 `RssSortViewModel.kt`）
  - `RssReadRecordDao.insertRecordsIgnore(records: List<RssReadRecord>)`（`OnConflictStrategy.IGNORE`）
  - `RssReadRecordDao.markReadByLinks(links: List<String>, readTime: Long)`（仅更新 `read = 1, readTime = :readTime`，不动 `durPos`）
  - `RssReadRecordDao.updateReadStatus(record: String, origin: String, read: Boolean)`（保留 `durPos`）
  - `RssReadRecordDao.deleteRecord(record: String, origin: String)`（仅供 Task 7 历史弹窗真删）
  - `@Transaction RssReadRecordDao.markAllReadPreservingProgress(records: List<RssReadRecord>, readTime: Long)`
  - `RssSortViewModel.markAllRead(articles: List<RssArticle>)` 与 `toggleArticleRead(article: RssArticle)`

- [ ] **Step 1: 编写 `RssArticleFilterTest.kt` 失败单测**
  - 覆盖 `unreadOnly = false / true`、标题与摘要大小写不敏感匹配、多空格分词 AND 匹配、空查询原样返回。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*"`
- [ ] **Step 3: 实现 `filterRssArticles` 与 `RssReadRecordDao` 无损已读/未读方法（R3）**
  - 批量标已读按 500 条分块调用 `markAllReadPreservingProgress`（规避 SQLite 999 参数上限），绝不覆盖既有 `durPos`。
- [ ] **Step 4: 在 `RssSortViewModel` / `RssSortScreen` / `RssSortActivity` 接入筛选与已读操作**
  - 列表上方轻量筛选栏：`AppChoiceChip`（「全部」/「未读 (N)」）+ 可展开 `AppTextField` 本地关键词过滤。
  - 顶栏菜单新增「当前分类全部已读」（Q5：仅标当前分类 Tab 本地已缓存文章，配轻量确认弹窗）；文章卡片长按支持单篇切换已读/未读。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add unread filter, mark-all-read, and local article search"`

---

### Task 3: 盘活 `durPos` 字段实现长文断点续读（方向 7，已锁 Q8 / P1）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/RssReadRecordDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/read/ReadRssActivity.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/read/RssScrollProgressTest.kt`

**Interfaces:**
- Produces:
  - `ReadRssViewModel.Companion.SCROLL_PROGRESS_SCALE = 10_000`
  - `ReadRssViewModel.Companion.toPermyriad(scrollY: Int, contentHeightPx: Int, viewportHeightPx: Int): Int`
  - `ReadRssViewModel.Companion.toScrollY(durPos: Int, contentHeightPx: Int, viewportHeightPx: Int): Int`
  - `RssReadRecordDao.updateDurPos(record: String, origin: String, durPos: Int)`
  - `ReadRssViewModel.saveReadProgress(durPos: Int)` 与 `ReadRssViewModel.loadSavedDurPos(onLoaded: (Int) -> Unit)`

- [ ] **Step 1: 编写 `RssScrollProgressTest.kt` 失败单测**
  - 覆盖正常中段比例往返、顶部 `0`、底部 `10000`、越界钳位、短文 `contentHeightPx <= viewportHeightPx` 返回 `0`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssScrollProgressTest*"`
- [ ] **Step 3: 在 `ReadRssViewModel.Companion` 与 `RssReadRecordDao` 实现换算与落库**
- [ ] **Step 4: 在 `ReadRssActivity` 接入读写与延迟就绪兜底（Q8）**
  - 仅在 `rssArticle != null && rssSource?.singleUrl != true` 时启用；`onPause` / 切篇前写入万分比 `durPos`（记录不存在时先 `insertRecord`）；`onPageFinished` 延迟一帧后恢复，若 `contentHeight == 0` 再延迟 200ms 重试一次（单篇只恢复一次）。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssScrollProgressTest*"`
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
- Consumes: `ReadRssViewModel.saveReadProgress(durPos: Int)`（来自 Task 3）
- Produces:
  - `RssArticleDao.getPrevArticle(origin: String, sort: String, order: Long): RssArticle?`
  - `RssArticleDao.getNextArticle(origin: String, sort: String, order: Long): RssArticle?`
  - `data class AdjacentArticlesState(val prev: RssArticle? = null, val next: RssArticle? = null)`
  - `ReadRssViewModel.adjacentState: StateFlow<AdjacentArticlesState>` 与 `switchToArticle(article: RssArticle)`

- [ ] **Step 1: 编写 `RssAdjacentArticleTest.kt` 失败单测**
  - 验证按 `order DESC` 邻接选择逻辑、首篇无 `prev`、末篇无 `next`、`singleUrl` 场景返回双 `null`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAdjacentArticleTest*"`
- [ ] **Step 3: 在 `RssArticleDao` 新增邻接查询并在 `ReadRssViewModel` 接入切篇（Q7）**
  - 统一按文章所属 `origin + sort + order` 查邻接；切篇前保存当前 `durPos`，切篇后标记新篇已读并重新加载内容。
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
  - `data class RssTypographyConfig(val fontScalePercent: Int = 100, val lineHeightTenths: Int = 16, val paddingHorizontalPx: Int = 16)`
  - `object RssReaderTypography { fun clamp(cfg: RssTypographyConfig): RssTypographyConfig; fun buildCss(cfg: RssTypographyConfig): String; fun buildLiveUpdateJs(cfg: RssTypographyConfig): String }`
  - `AppConfig.rssFontSize: Int`、`AppConfig.rssLineHeight: Int`、`AppConfig.rssPaddingHorizontal: Int`

- [ ] **Step 1: 编写 `RssReaderTypographyTest.kt` 失败单测**
  - 覆盖范围钳位（`fontScalePercent` 75..160、`lineHeightTenths` 12..24、`paddingHorizontalPx` 0..40）、CSS 输出合法性、热更新 JS 仅操作 `style#legado-rss-typo`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssReaderTypographyTest*"`
- [ ] **Step 3: 实现 `RssReaderTypography.kt` 与 `PreferKey` / `AppConfig` 偏好项**
- [ ] **Step 4: 在 `ReadRssActivity` 接入初始样式、切篇补注与实时排版面板（Q3 / R5）**
  - `articleStyle >= 2` 时跳过注入，排版面板显示「当前源使用自定义样式」提示；
  - `articleStyle < 2 && singleUrl != true` 时：在 `buildArticleHtmlStyle()` 拼入 CSS、在 `WebViewClient.onPageFinished` 补注一次 `buildLiveUpdateJs(currentConfig)`、面板调节时实时 `evaluateJavascript` 零重载生效。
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

### Task 7: 阅读历史弹窗「搜索 + 单条删除」（方向 11，已锁 P3）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/ReadRecordDialog.kt`
- Modify: `app/src/test/java/io/legado/app/ui/rss/article/RssArticleFilterTest.kt`

**Interfaces:**
- Consumes: `RssReadRecordDao.deleteRecord(record: String, origin: String)`（来自 Task 2）
- Produces:
  - `RssSortViewModel.deleteRecord(record: RssReadRecord, onDeleted: () -> Unit)`
  - `internal fun filterReadRecords(records: List<RssReadRecord>, query: String): List<RssReadRecord>`

- [ ] **Step 1: 在 `RssArticleFilterTest.kt` 追加 `filterReadRecords` 失败用例**
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*"`
- [ ] **Step 3: 在 `RssSortViewModel` 与 `ReadRecordDialog.kt` 接入顶部搜索与单条删除**
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssArticleFilterTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(rss): add search and single-item delete in ReadRecordDialog"`

---

### Task 8: 订阅主 Tab 双模式「未读角标 + 一键刷新 + 跨源聚合流」（方向 9，已锁 Q2 / Q7 / R6 / P1）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/rss/RssAggregateFeedPane.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/rss/RssAggregateFeedTest.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/RssArticleDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt`

**Interfaces:**
- Produces:
  - `data class RssOriginUnreadCount(val origin: String, val unreadCount: Int)`
  - `RssArticleDao.flowUnreadCountByOrigin(): Flow<List<RssOriginUnreadCount>>`
  - `RssArticleDao.flowRecentArticles(limit: Int = 200): Flow<List<RssArticle>>`（按 `order DESC` 排序，Q7）
  - `internal fun formatUnreadBadge(count: Int): String?` / `internal fun filterRefreshableSources(sources: List<RssSource>): List<RssSource>` / `internal fun filterAggregateFeed(articles: List<RssArticle>, unreadOnly: Boolean, sourceOrigin: String?): List<RssArticle>`（收口在 `RssAggregateFeedPane.kt`）
  - `data class RssBatchRefreshState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val failed: Int = 0)`
  - `RssViewModel.refreshAllEnabled(sources: List<RssSource>)` 与 `cancelRefreshAll()`

- [ ] **Step 1: 编写 `RssAggregateFeedTest.kt` 失败单测**
  - 覆盖角标格式化（`0 -> null`、`1..99 -> "N"`、`>=100 -> "99+"`）、过滤 `singleUrl == true` 与禁用源、聚合流按未读/来源过滤。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAggregateFeedTest*"`
- [ ] **Step 3: 在 `RssArticleDao` 新增查询并实现 `RssAggregateFeedPane.kt` 与 `RssViewModel` 限流刷新（`Semaphore(4)`）**
  - `RssAggregateFeedPane.kt` 直接复用 `RssArticleItemCard`，承载「全部/未读」筛选与点击直达 `ReadRssActivity`。
- [ ] **Step 4: 双模式接入 `RssMainScreen.kt` 与 `RssFragment.kt`（Q2 / Q7 / R6）**
  - 经典模式：`RssSourceCard` 叠加未读角标（`AppStatusBadge`）+ 顶部 `AppSegmentedTabBar` 切换「订阅源 / 最新文章（挂 `RssAggregateFeedPane`）」+ 顶栏一键刷新。
  - 现代模式：源切换栏增加「全部最新」虚拟入口（挂同一 `RssAggregateFeedPane`）+ 顶栏一键刷新；`RssFragment.kt` 改动严格保持薄接线（< 40 行）。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssAggregateFeedTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add unread badges, batch refresh, and dual-mode aggregate feed"`

---

### Task 9: 订阅源「失败分类校验 + 调试 3 段诊断条」（方向 4，已锁 Q9）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/source/RssSourceDiagnosisEngine.kt`
- Create: `app/src/test/java/io/legado/app/help/source/RssSourceDiagnosisEngineTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/CheckRssSource.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugScreen.kt`

**Interfaces:**
- Consumes: `StageStatus`、`SourceFailureReason`（复用 `help/source/SourceDiagnosisEngine.kt`）
- Produces:
  - `enum class RssDebugStage { LIST_REQUEST, ARTICLE_PARSE, CONTENT_PARSE }`
  - `data class RssStageDiagnostic(val stage: RssDebugStage, val status: StageStatus, val reason: SourceFailureReason = SourceFailureReason.NONE, val summary: String = "")`
  - `object RssSourceDiagnosisEngine { fun initialStages(): List<RssStageDiagnostic>; fun classifyThrowable(t: Throwable): SourceFailureReason; fun formatCheckMessage(success: Boolean, elapsedMs: Long, reason: SourceFailureReason): String; fun parseDebugLog(logLine: String, stateCode: Int): RssStageDiagnostic? }`
  - `CheckRssSource.failedUrls: StateFlow<Set<String>>`（纯内存态，Q9）

- [ ] **Step 1: 编写 `RssSourceDiagnosisEngineTest.kt` 失败单测**
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiagnosisEngineTest*"`
- [ ] **Step 3: 实现 `RssSourceDiagnosisEngine.kt` 并升级 `CheckRssSource.kt`**
- [ ] **Step 4: 接入 `RssSourceActivity`「校验失败」纯内存筛选（Q9）与 `RssSourceDebugScreen` 3 段诊断条**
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
  - `object OpmlCodec { fun looksLikeOpml(text: String): Boolean; fun parse(xml: String): List<RssSource>; fun encode(sources: List<RssSource>, title: String = "Legado RSS Subscriptions"): String }`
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
  - 仅同步 `autoUpdate == true` 的规则订阅，并发限流（`Semaphore(3)`），直接调用 `RuleUpdate.syncRuleSub(ruleSub, force = true, silent = true)`，跑完展示 `更新 X · 无变化 Y · 失败 Z` 摘要；若无开启项则提示开启或单条导入。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*OpmlCodecTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add OPML import/export and RuleSub batch sync summary"`

---

### Task 11: 订阅源导入「扁平 Diff 对比 + 双按钮合并」（方向 10，已锁 R7 / P2）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/association/RssSourceDiffDialog.kt`
- Create: `app/src/test/java/io/legado/app/ui/association/RssSourceDiffTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/BookSourceDiffDialog.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportRssSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportRssSourceDialog.kt`

**Interfaces:**
- Consumes: `SourceFieldChange`（复用 `ui/association/BookSourceDiffEngine.kt`）；`SourceFieldChangeRow`（从 `BookSourceDiffDialog.kt` 抽出同包 `internal` 共享行组件，R7）
- Produces:
  - `internal fun diffRssSource(local: RssSource, incoming: RssSource): List<SourceFieldChange>`（收口在 `RssSourceDiffDialog.kt`，扁平列出名称、分组、启用状态、请求头、登录、分类/列表/正文规则、样式/脚本等所有变动字段）
  - `internal fun mergeRssSourceKeepingLocalMeta(local: RssSource, incoming: RssSource): RssSource`（更新全部抓取与样式规则，保留本地 `sourceName` / `sourceGroup` / `enabled` / `customOrder`）
  - `ImportRssSourceViewModel.applyMergedSource(index: Int, merged: RssSource)`（单条手工合并优先于全局导入开关）

- [ ] **Step 1: 编写 `RssSourceDiffTest.kt` 失败单测**
  - 覆盖字段变更检测、无差异返回空列表、`mergeRssSourceKeepingLocalMeta` 保留本地分组/名称/开关/排序并更新规则。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiffTest*"`
- [ ] **Step 3: 抽出共享 `SourceFieldChangeRow` 并实现 `RssSourceDiffDialog.kt`**
  - 弹窗复用 `AppDialogFrame` 展示扁平变更列表 + 两个直接按钮：**「更新规则（保留本地分组与开关）」**、**「全部覆盖」**。
- [ ] **Step 4: 接入 `ImportRssSourceViewModel` 与 `ImportRssSourceDialog`**
  - 冲突源行增加「对比」入口；确认合并后调用 `applyMergedSource(index, merged)` 刷新列表状态并在入库时跳过对该条的全局开关二次覆写。
- [ ] **Step 5: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*RssSourceDiffTest*"`
- [ ] **Step 6: Commit**
  - `git commit -m "feat(rss): add flat field diff and merge dialog for RSS source import"`

---

## Final Verification Gate（11 项全部完成后统一验收，已锁 Q1）

- [ ] **Step 1: 跑订阅新增全部 JVM 单测**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*Rss*" --tests "*Opml*"`
  - Expected: 全部 PASS
- [ ] **Step 2: 跑 Debug APK 编译验证**
  - Run: `./gradlew :app:assembleAppDebug`
  - Expected: `BUILD SUCCESSFUL`
- [ ] **Step 3: 跑仓库静态门禁检查**
  - Run: `python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_ui_component_governance.py && python3 tools/check_compose_theme_coverage.py`
  - Expected: 全部退出码 0，零新增违例
- [ ] **Step 4: 核对冻结文件与 `.dsh/dsh-memory/` 零改动**
  - Run: `git status --short`
  - Expected: 6 个冻结文件零变更，`.dsh/dsh-memory/` 未被暂存或修改
