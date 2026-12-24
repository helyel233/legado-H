# 首页模块 11 项功能与体验优化 Implementation Plan（已拍板 Q1–Q6 + Ponytail 审查定稿）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不触碰 6 个冻结文件、不升级 Room 数据库版本的前提下，**一次做完并统一验收** 11 项覆盖「找书过滤 → 原地管理与重试 → 继续阅读与搜书 → 配置迁移与缓存/孤儿源治理」的首页（`ui/main/homepage/`）功能与体验优化。

**Architecture:** 延续 3.12.0 / 3.13.0 验证过的 Ponytail 精简分层——纯 Kotlin 策略函数收口到既有的 `HomepageModulePriority.kt`（不造碎工具文件），仅在真正独立的 JSON 配置编解码边界新增 1 个文件 `HomepageConfigCodec.kt`；DAO 仅增轻量只读/批量写查询，UI 全量复用 3.11.6 共享原语与 3.11.7 性能规范。

**Tech Stack:** Kotlin 2.3.10、Jetpack Compose (BOM 2025.10.00)、Coroutines/Flow、Room 2.7.1（保持 `v120`）、Gson、JUnit4。

**Spec:** 已通过 `@grill-me`（Q1–Q6）与 `@ponytail-review`（R1–R6）联合定稿，见下方「已锁定决策与审查修订」。

## 已锁定决策（Q1–Q6 + Ponytail R1–R6）

- **Q1 继续阅读默认状态与位置（Task 4）**：默认**开启**（有最近阅读记录才显示、无记录零占位），混合列表与分源 Tab 双模式统一显示在顶部，顶栏菜单可随时关闭。
- **Q2 隐藏已在书架语义（Task 1）**：开启后将 `IN_SHELF` 与 `SAME_NAME_AUTHOR` **一并隐藏**，确保只刷到未看过的新书。
- **Q3 顶栏搜索交互（Task 9）**：点顶栏搜索图标展开轻量页内过滤条（实时筛当前首页已加载书籍），右侧配「搜全网」按钮带关键词直达 `SearchActivity`。
- **Q4 一键清理失效模块对象（Task 7）**：默认**仅清理 `MISSING`（源已删除）**；`DISABLED`（源已禁用）仅展示「源已禁用」徽标提醒，不自动删除。
- **Q5 配置导入默认模式（Task 5）**：默认选中**「追加合并」**（同 ID 覆盖、新项追加）；「替换现有配置」为需手动勾选且带风险提示的次选。
- **Q6 顶部失败汇总条阈值（Task 3）**：仅在当前视图失败模块数 **`>= 2`** 时浮出，避免只失败 1 个时出现重复重试按钮。
- **R1 继续阅读统一路由（Task 4）**：点击顶部「继续阅读」统一调用 `requireContext().startActivityForBook(book)`（自动分发文本/有声/漫画，绝不硬跳 `ReadBookActivity`，零触碰冻结文件）。
- **R2 无限网格过滤与触底翻页（Task 1 / Task 9）**：`HomepageScreen` 无限网格触底计算使用**过滤后的列表长度**算 `totalRows`；页内搜索（`searchQuery.isNotBlank()`）时暂停自动触底翻页；开启「隐藏已在书架」导致当前页过滤后剩 0 本且 `hasMore == true` 时，空态提示附带手动「加载下一页」按钮。
- **R3 配置导入覆盖防清零（Task 5）**：覆盖模式先完成解码与本地源匹配，若有效模块和有效自定义集均为 `0` 则直接中止并提示、绝不动现有首页；确认有有效数据后在单个 `appDb.runInTransaction` 中原子替换。
- **R4 分源 Tab 失败汇总隔离（Task 3）**：分源 Tab 模式（`layoutMode == 1`）下，顶部失败汇总条统计与 `retryAllFailedModules(targetSetId: String?)` 仅针对**当前激活 Tab 所属集**，避免统计到隐藏 Tab 的预加载失败。
- **R5 批量 SQL 分块与缓存联动清理（Task 7 / Task 11）**：`deleteByIds` / `setEnabledByIds` 在 ViewModel 层统一按 `ids.chunked(500)` 分块调用（防 SQLite 999 参数上限），删除模块时顺带 `cacheStore.invalidate` 释放 LRU 名额。
- **R6 模块标题栏两行紧凑布局（Task 2 / Task 8 / Task 10）**：第一行放「模块标题 + 右侧操作（更多 / `...`）」，仅当有来源名（混合模式）或缓存相对时间时在下方渲染一行极淡副标题（如 `起点中文 · 12 分钟前`），避免窄屏截断标题。

## Global Constraints

- 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
- 严禁暂存、修改或还原 `.dsh/dsh-memory/`。
- 不升级 Room `AppDatabase` 版本（保持 `v120`，仅复用 `homepage_modules` / `homepage_custom_sets` / `books` / `caches` 现有表结构）。
- 所有新增 Compose UI 必须复用既有共享原语（`AppDialogFrame`、`AppBottomSheetFrame`、`AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppSegmentedTabBar`、`LegadoMiuixCard`、`LegadoMiuixActionButton`、`AppStrokeTokens`、`DateFormatPool`），严禁引入 M3 裸控件、`remember { appDb.* }`、硬编码色值/字号/圆角/描边。
- 严格遵守 E-Ink 红线：`0ms` 动画（`AppMotionTokens.currentTween()`）、实底与高对比边框（`AppStrokeTokens.current(...)`）。
- 未获显式授权不执行 `git push`。

## Review Focus

- **「隐藏已在书架」与「页内搜索」无损过滤及无限网格翻页（Task 1 / Task 9 / R2）**：过滤仅作用于展示层映射，绝不篡改原始书籍列表；无限网格用过滤后数量算 `totalRows`，页内搜索态暂停自动翻页，0 本且 `hasMore` 时提供手动「加载下一页」。
- **单模块刷新与分源 Tab 失败重试隔离（Task 2 / Task 3 / R4）**：单模块刷新只 `invalidate` 该模块缓存键并以 `PRIORITY_VISIBLE` 入队；分源 Tab 模式下重试全部失败严格限定在当前激活 Tab 所属集。
- **「继续阅读」全类型分发与冻结文件零耦合（Task 4 / R1）**：仅新增 `BookDao.flowRecentRead(limit = 3)`，点击调用 `startActivityForBook(book)`，绝不修改冻结文件。
- **首页配置 JSON 导入防清零与原子替换（Task 5 / R3）**：先校验并按本地源过滤，有效数据为 0 时直接中止不改动现有首页；覆盖写入包裹在 `appDb.runInTransaction` 中。
- **缓存清空边界与批量清理防超限（Task 7 / Task 8 / Task 11 / R5）**：`HomepageCacheStore.clearAll()` 仅删 `hp_lru_index` 追踪的首页缓存键；批量删改按 `chunked(500)` 分批并顺带 `invalidate` 对应缓存键。

---

### Task 1: 「隐藏已在书架的书」一键过滤（方向 1，已锁 R2）

**Files:**
- Modify: `app/src/main/java/io/legado/app/constant/PreferKey.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/AppConfig.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageContract.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModulePriority.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageFeatureHelperTest.kt`

**Interfaces:**
- Produces:
  - `AppConfig.homepageHideInShelf: Boolean`（默认 `false`）
  - `HomepageUiState.hideInShelf: Boolean`
  - `HomepageModulePriority.filterBooks(books: List<HomepageBookItemUi>, hideInShelf: Boolean, query: String): List<HomepageBookItemUi>`
  - `HomepageViewModel.setHideInShelf(enabled: Boolean)`

- [ ] **Step 1: 编写 `HomepageFeatureHelperTest.kt` 失败单测**
  - 覆盖 `hideInShelf = true` 过滤 `IN_SHELF` 与 `SAME_NAME_AUTHOR`、保留 `NOT_IN_SHELF`；`hideInShelf = false` 全保留；`query` 按书名/作者/分类大小写不敏感匹配。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 3: 实现 `filterBooks`、`AppConfig.homepageHideInShelf` 与 ViewModel / UI 接线（R2）**
  - 顶栏更多菜单新增可勾选的「隐藏已在书架」；模块渲染层统一经 `filterBooks` 展示；
  - `HomepageScreen` 无限网格触底计算改用过滤后书籍数算 `totalRows`（并在 `searchQuery.isNotBlank()` 时暂停自动翻页）；当原列表非空但过滤后为 0 本时，显示「本模块书籍均已在书架」，若 `hasMore == true` 附带手动「加载下一页」按钮。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(homepage): add hide-in-shelf filter toggle"`

---

### Task 2: 模块标题栏「原地快捷菜单」（单模块刷新 / 编辑 / 隐藏）（方向 2，已锁 R6）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`

**Interfaces:**
- Produces:
  - `HomepageViewModel.refreshSingleModule(globalId: String)`（清除该模块及当前选中排行榜 Tab 缓存键，高优重拉）
  - `HomepageScreenCallbacks.onModuleMoreClick(module: HomepageModuleUi)`

- [ ] **Step 1: 在 `HomepageViewModel` 实现 `refreshSingleModule(globalId)`**
  - 仅失效该模块对应缓存键并以 `PRIORITY_VISIBLE` 重新入队调度，不触发全局 `isRefreshing`。
- [ ] **Step 2: 在 `HomepageScreen` 模块标题栏第一行右侧接入轻量 `...` 快捷按钮（R6）并在 `HomepageFragment` 弹出选择框**
  - 选项：「刷新此模块」「编辑模块」（直达 `HomepageModuleEditDialog`）「隐藏此模块」（隐藏后弹 Snackbar 支持一键撤销）。
- [ ] **Step 3: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 4: Commit**
  - `git commit -m "feat(homepage): add per-module quick actions for refresh, edit, and hide"`

---

### Task 3: 「一键重试全部失败模块」顶部汇总条（方向 3，已锁 R4）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModulePriority.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`
- Modify: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageFeatureHelperTest.kt`

**Interfaces:**
- Produces:
  - `HomepageModulePriority.findFailedModules(modules: List<HomepageModuleUi>): List<Pair<String, Int?>>`（返回 `(globalId, failedRankingTabIndexOrNull)`）
  - `HomepageViewModel.retryAllFailedModules(targetSetId: String? = null)`（分源 Tab 模式传当前激活集 ID，混合模式传 `null`，R4）
  - `HomepageScreenCallbacks.onRetryAllFailed(targetSetId: String?)`

- [ ] **Step 1: 在 `HomepageFeatureHelperTest.kt` 追加 `findFailedModules` 失败单测**
  - 覆盖普通 `Error` 模块、`RankingTabs` 选中 Tab 失败、非选中 Tab 失败不误计、全部正常返回空。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 3: 实现 `findFailedModules`、`retryAllFailedModules` 与顶部汇总条（R4）**
  - 混合模式统计全量可见模块，分源 Tab 模式仅统计当前激活 Tab 所属集的模块；当失败数 `>= 2` 时顶部渲染紧凑卡片（「N 个模块加载失败」+「全部重试」`LegadoMiuixActionButton`），全部恢复后自动消失。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(homepage): add retry-all banner when multiple modules fail"`

---

### Task 4: 首页顶部「继续阅读」迷你入口条（可开关）（方向 4，已锁 R1）

**Files:**
- Modify: `app/src/main/java/io/legado/app/constant/PreferKey.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/AppConfig.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/BookDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageContract.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`

**Interfaces:**
- Consumes: `io.legado.app.utils.startActivityForBook(book: Book)`（R1）
- Produces:
  - `BookDao.flowRecentRead(limit: Int = 3): Flow<List<Book>>`（`SELECT * FROM books WHERE durChapterTime > 0 ORDER BY durChapterTime DESC LIMIT :limit`）
  - `AppConfig.homepageShowContinueReading: Boolean`（默认 `true`）
  - `HomepageUiState.recentBooks: List<Book>` 与 `showContinueReading: Boolean`
  - `HomepageScreenCallbacks.onContinueReadingClick(book: Book)`

- [ ] **Step 1: 在 `BookDao` 新增 `flowRecentRead` 并在 `AppConfig` / `HomepageViewModel` 接入订阅**
- [ ] **Step 2: 在 `HomepageScreen` 顶部接入紧凑「继续阅读」横向迷你条（R1）**
  - 仅在 `showContinueReading && recentBooks.isNotEmpty()` 时展示（单行紧凑卡片：小封面 + 书名 + 当前章节名）；顶栏菜单提供「显示继续阅读」开关；点击统一调用 `requireContext().startActivityForBook(book)`（自动分发文本/有声/漫画，零触碰冻结文件）。
- [ ] **Step 3: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 4: Commit**
  - `git commit -m "feat(homepage): add toggleable continue-reading strip at top"`

---

### Task 5: 首页配置「JSON 导出 / 导入分享」（方向 5，已锁 R3）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageConfigCodec.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageConfigCodecTest.kt`
- Modify: `app/src/main/java/io/legado/app/data/dao/HomepageCustomSetDao.kt`（新增 `deleteAll()`）
- Modify: `app/src/main/java/io/legado/app/data/dao/HomepageModuleDao.kt`（新增 `deleteAll()`）
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageSheet.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageContent.kt`

**Interfaces:**
- Produces:
  - `data class HomepageConfigSnapshot(val version: Int = 1, val layoutMode: Int = 0, val preloadMode: Int = 0, val customSets: List<HomepageCustomSet>, val modules: List<HomepageModule>)`
  - `data class HomepageImportResult(val importedModules: Int, val importedSets: Int, val skippedMissingSource: Int)`
  - `object HomepageConfigCodec { fun encode(snapshot: HomepageConfigSnapshot): String; fun decode(json: String): Result<HomepageConfigSnapshot>; fun filterByAvailableSources(snapshot: HomepageConfigSnapshot, bookSourceUrls: Set<String>, rssSourceUrls: Set<String>): Pair<List<HomepageModule>, Int> }`
  - `HomepageViewModel.exportHomepageConfig(onReady: (String) -> Unit)` 与 `importHomepageConfig(json: String, replaceExisting: Boolean, onDone: (Result<HomepageImportResult>) -> Unit)`

- [ ] **Step 1: 编写 `HomepageConfigCodecTest.kt` 失败单测**
  - 覆盖编码/解码往返保真、版本不合法/畸形 JSON 返回 `Failure`、缺失书源/订阅源的模块被过滤并准确计入 `skippedMissingSource`。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageConfigCodecTest*"`
- [ ] **Step 3: 实现 `HomepageConfigCodec.kt` 并接入 `HomepageViewModel` 与管理 Sheet（R3）**
  - 导入先完成解码与本地源匹配，若 `validModules.isEmpty() && snapshot.customSets.isEmpty()` 直接中止并返回友好提示，绝不改动现有首页；
  - 覆盖模式在单个 `appDb.runInTransaction` 中完成 `deleteAll` + `upsertAll`，确保原子性；管理 Sheet 提供「导出配置（复制 JSON / 存 `.json`）」与「导入配置（粘贴或选文件，可选追加/覆盖）」。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageConfigCodecTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(homepage): add JSON export and import for homepage layout config"`

---

### Task 6: 首页书籍长按菜单增强（全网搜此书 / 搜同作者）（方向 6）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`

**Interfaces:**
- Consumes: `SearchActivity.start(context: Context, key: String?, searchScope: String? = null)`

- [ ] **Step 1: 扩展 `HomepageFragment.onBookLongClick(book)`**
  - 在「加入书架」「查看详情」后新增「全网搜此书」（传 `book.name`）；当 `book.author.isNotBlank()` 时追加「搜同作者」（传 `book.author`）。
- [ ] **Step 2: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 3: Commit**
  - `git commit -m "feat(homepage): add global search book and author actions on long-press"`

---

### Task 7: 失效/已禁用源「孤儿模块标红 + 一键清理」（方向 7，已锁 R5）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/HomepageModuleDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageContract.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModulePriority.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageContent.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageSheet.kt`
- Modify: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageFeatureHelperTest.kt`

**Interfaces:**
- Produces:
  - `enum class HomepageSourceHealth { ACTIVE, DISABLED, MISSING }`
  - `HomepageModuleManageUi.sourceHealth: HomepageSourceHealth = HomepageSourceHealth.ACTIVE`
  - `HomepageModuleDao.deleteByIds(ids: List<String>)`
  - `HomepageModulePriority.resolveSourceHealth(sourceUrl: String, sourceType: String, enabledBookUrls: Set<String>, allBookUrls: Set<String>, enabledRssUrls: Set<String>, allRssUrls: Set<String>): HomepageSourceHealth`
  - `HomepageViewModel.cleanOrphanModules(includeDisabled: Boolean = false, onDone: (Int) -> Unit)`

- [ ] **Step 1: 在 `HomepageFeatureHelperTest.kt` 追加 `resolveSourceHealth` 失败单测**
  - 覆盖书源/订阅源的 `ACTIVE` / `DISABLED` / `MISSING` 6 种组合。
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 3: 实现 `resolveSourceHealth`、`deleteByIds` 与管理页徽标 + 一键清理入口（R5）**
  - `DISABLED` / `MISSING` 行在管理页贴 `AppStatusBadge`（「源已禁用」/「源已删除」）；存在 `MISSING` 模块时顶部出现「清理失效模块 (N)」按钮（带确认弹窗）；删除按 `ids.chunked(500)` 分批并顺带 `cacheStore.invalidate` 释放 LRU 缓存名额。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(homepage): flag orphan modules and add one-tap cleanup"`

---

### Task 8: 首页缓存「一键清空 + 模块缓存时间可见」（方向 8，已锁 R6）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageCacheStore.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageContract.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModulePriority.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Modify: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageFeatureHelperTest.kt`

**Interfaces:**
- Produces:
  - `HomepageCacheStore.clearAll()`（仅遍历删除 `hp_lru_index` 中记录的首页缓存键与索引本身，绝不误删其他业务缓存）
  - `ModuleLoadState.Loaded.updatedAt: Long = 0L` 与 `RankingTabData.updatedAt: Long = 0L`
  - `HomepageModulePriority.formatCacheAge(updatedAt: Long, now: Long): String?`（`<1m -> "刚刚"`、`<60m -> "N 分钟前"`、`<24h -> "N 小时前"`、`>=24h -> "N 天前"`、`<=0 -> null`）
  - `HomepageViewModel.clearAllCacheAndRefresh()`

- [ ] **Step 1: 在 `HomepageFeatureHelperTest.kt` 追加 `formatCacheAge` 失败单测**
- [ ] **Step 2: 运行单测确认 FAIL**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 3: 实现 `HomepageCacheStore.clearAll()`、`updatedAt` 透传与两行副标题展示（R6）**
  - 顶栏更多菜单新增「清空首页缓存」；模块标题下方副标题行以次要字色展示「更新中…」或相对缓存时间（与 Task 10 来源名以 ` · ` 拼接，不挤占标题主行）。
- [ ] **Step 4: 运行单测确认 PASS**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*HomepageFeatureHelperTest*"`
- [ ] **Step 5: Commit**
  - `git commit -m "feat(homepage): add clear-all cache action and module freshness label"`

---

### Task 9: 首页顶栏「快捷搜书入口 + 已加载书籍关键词过滤」（方向 9，已锁 R2）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageContract.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`

**Interfaces:**
- Consumes: `HomepageModulePriority.filterBooks(books, hideInShelf, query)`（来自 Task 1）；`SearchActivity.start(context, key)`
- Produces:
  - `HomepageUiState.searchQuery: String = ""`
  - `HomepageViewModel.setSearchQuery(query: String)`
  - `HomepageScreenCallbacks.onGlobalSearchClick(query: String)`

- [ ] **Step 1: 在 `HomepageFragment` 顶栏新增搜索图标开关，展开轻量页内过滤条（R2）**
  - 过滤条使用 `AppTextField` 实时按书名/作者/分类筛选首页已加载书籍（筛选期间暂停无限网格自动翻页），右侧附「搜全网」按钮（点击带着当前关键词直达 `SearchActivity`；关键词为空时直达全网搜索页）。
- [ ] **Step 2: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 3: Commit**
  - `git commit -m "feat(homepage): add top-bar local filter and quick global search entry"`

---

### Task 10: 混合列表模式「模块来源角标」（方向 10，已锁 R6）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`

**Interfaces:**
- Consumes: `HomepageUiState.layoutMode`、`HomepageModuleUi.setName`

- [ ] **Step 1: 在 `HomepageScreen.kt` 混合列表模式（`layoutMode == 0`）的模块标题副标题行渲染轻量来源名（R6）**
  - 仅在 `layoutMode == 0 && module.setName.isNotBlank() && module.setName != module.title` 时展示来源名，与 Task 8 的缓存时间共用标题下方极淡副标题行（分源 Tab 模式下自动隐藏，零视觉冗余）。
- [ ] **Step 2: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 3: Commit**
  - `git commit -m "feat(homepage): show source label on module headers in mixed-list mode"`

---

### Task 11: 模块管理页「按集批量显隐 / 清空本集模块」（方向 11，已锁 R5）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/HomepageModuleDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageContent.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageSheet.kt`

**Interfaces:**
- Produces:
  - `HomepageModuleDao.setEnabledByIds(ids: List<String>, enabled: Boolean)`
  - `HomepageViewModel.setSetModulesEnabled(moduleIds: List<String>, enabled: Boolean)`（内部 `chunked(500)`，R5）
  - `HomepageViewModel.clearSetModules(moduleIds: List<String>)`（内部 `chunked(500)` + `cacheStore.invalidate`，R5）

- [ ] **Step 1: 在 `HomepageModuleDao` 新增 `setEnabledByIds`（复用 Task 7 的 `deleteByIds`）并在 `HomepageViewModel` 接入分块批量操作与缓存清理（R5）**
- [ ] **Step 2: 在 `HomepageModuleManageContent` 集分组标题行右侧新增轻量「全显 / 全隐 / 清空本集」操作**
  - 「清空本集」带二次确认弹窗，不引入重型多选复选框状态机。
- [ ] **Step 3: 编译核验**
  - Run: `./gradlew :app:compileAppDebugKotlin`
- [ ] **Step 4: Commit**
  - `git commit -m "feat(homepage): add per-set batch visibility and clear actions in manage sheet"`

---

## Final Verification Gate（全部完成后统一验收）

- [ ] **Step 1: 跑首页新增及既有全部 JVM 单测**
  - Run: `./gradlew :app:testAppDebugUnitTest --tests "*Homepage*"`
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
