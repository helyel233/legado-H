# 书源使用体验优化实施计划

> **执行说明**：按任务顺序使用 `subagent-driven-development`（推荐）或 `executing-plans` 逐项实施，以复选框（`- [ ]`）跟踪进度。

**Goal:** 按定稿方案落地 3 项书源使用体验优化：导入新书源可选现有分组并可见/可点选自带分组、书源管理新增「重复书源」筛选与一键选中冗余副本、修复发现页展开加载卡顿。

**Architecture:** 核心无状态逻辑全部抽成纯 Kotlin 函数/对象（`summarizeIncomingGroups`、`BookSourceDuplicateFilter`、`ExploreBindBatcher` 令牌逻辑），用快速 JVM 单测锁死边界行为，再接入现有 Compose 弹窗（`ImportBookSourceDialog`、`BookSourceActivity`）和 `ExploreAdapter`。3 个任务完全独立，每完成一项单独提交。

**Tech Stack:** Kotlin 2.3.10, Jetpack Compose + Material3/Miuix, Android XML (`ExploreAdapter` + `FlexboxLayout`), Room 2.7.1, JUnit 4 (`./gradlew testAppDebugUnitTest`).

**Spec:** `docs/book-source-ux-plan.md`

## Global Constraints

- `minSdk 21`（`app/build.gradle:67`）；零新增第三方依赖。
- 复用现有组件与机制：`appDb.bookSourceDao.allGroups()`、`BookSourceScreen` 的 `BookSourceHostHeader`、`delWithUndo()`、现有 `KeepOptionChip` / `AppDialogFrame` / `AppDialogTextField`。
- 不修改 `ExploreModernListScreen.kt`（本次卡顿优化聚焦 `ExploreAdapter` + `BookSourceExtensions`）。
- 重复书源绝不自动删除，仅提供「一键选中冗余副本」交由用户走现有删除 + 撤销流程。
- 每个任务完成后须全部通过：`./gradlew compileAppDebugKotlin`、`./gradlew testAppDebugUnitTest` 及 4 个仓库治理脚本（`tools/check_settings_mapping.py`、`tools/check_r58_resources.py`、`tools/check_ui_component_governance.py`、`tools/check_glass_governance.py`）。

## Review Focus

1. **多分组逗号拆分与去重（Task 1）**：书源 `bookSourceGroup` 含中英文逗号、空格或重复分组（如 `"小说, 热门，小说 "`）时，顶部统计计数不得重复计入同一条书源；点击自带分组标签切换勾选时，多分组书源按「组内全选则全取消、否则全勾选」稳定工作。
2. **自定义分组拼接幂等（Task 1）**：在 `showGroupDialog()` 中点击已有分组标签时，如果输入框已包含该分组，不得重复追加同名分组；清空输入框应能清除自定义分组覆盖。
3. **重复书源边界与无效域名（Task 2）**：`bookSourceUrl` 为非标准 URL（`getSubDomainOrNull` 返回 `null` 或 `"#"`）不得被错误聚到同一个 `"#"` 重复簇里；已进入同域名簇的书源不再重复出现在同名簇；`respondTime <= 0` 在簇内排序时排在有效正响应时间之后。
4. **重复筛选下切换搜索/退出状态恢复（Task 2）**：从「重复书源」切回全部书源或普通关键词搜索时，若用户原本未开启 `groupSourcesByDomain`，必须恢复隐藏 `showSourceHostState`，不得残留重复簇吸顶头。
5. **发现分帧填充竞态与生命周期（Task 3）**：在 100+ 分类源分帧填充到一半时快速折叠、切到另一个源、或 RecyclerView 复用 ViewHolder，`bindToken` 必须立即中止旧 `postOnAnimation` 批次，绝不能把源 A 的按钮追加到源 B 的 `flexbox` 里，也不能泄露 View 引用。

## File Structure

- **Task 1（导入分组可选与可见）**
  - Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceViewModel.kt` — 新增 `existingGroups` 加载与纯函数 `summarizeIncomingGroups`、`indicesForIncomingGroup`、`mergeGroupInput`。
  - Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceDialog.kt` — 升级 `showGroupDialog()` 支持过滤+点选已有分组；顶部展示可点击的自带分组一览；向 `ImportSourceItemRow` 传入 `groupText`。
  - Modify: `app/src/main/java/io/legado/app/ui/association/ImportDialogComponents.kt:46` — `ImportSourceItemRow` 新增可选 `groupText: String? = null` 展示。
  - Modify: `app/src/main/res/values/strings.xml` — 新增自带分组、已有分组提示文案。
  - Test: `app/src/test/java/io/legado/app/ui/association/ImportBookSourceGroupHelperTest.kt`
- **Task 2（重复书源筛选与一键选冗余）**
  - Create: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceDuplicateFilter.kt` — 纯 Kotlin 聚簇、排序、簇标题映射与 `redundantUrls` 计算。
  - Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt` — `showFilterMenu()` / `upBookSource()` 接入「重复书源」、复用 `sourceHostHeaders`、增加「一键选中冗余副本」动作。
  - Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceViewModel.kt` — `getBookSources()` 同步支持「重复书源」导出/分享过滤。
  - Modify: `app/src/main/res/values/strings.xml` — 新增「重复书源」「一键选中冗余副本」等文案。
  - Test: `app/src/test/java/io/legado/app/ui/book/source/manage/BookSourceDuplicateFilterTest.kt`
- **Task 3（发现展开加载卡顿优化）**
  - Modify: `app/src/main/java/io/legado/app/help/source/BookSourceExtensions.kt:50-60` — `BookSourcePart.exploreKinds()` 在 `Dispatchers.IO` 内获取 `BookSource`。
  - Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreAdapter.kt:120-200,760-830` — 移除 `onPause` 清缓存、缓存同步快路径 + 幂等跳过、IO 预取 `BookSource`、超过 24 项按 `postOnAnimation` 分帧填充并带 `bindToken` 防串行。
  - Test: `app/src/test/java/io/legado/app/ui/main/explore/ExploreBindBatchPolicyTest.kt`（测试分帧切片与令牌失效判定纯逻辑）。

---

### Task 1: 导入新书源可选现有分组 + 可见/可点选自带分组

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceDialog.kt`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportDialogComponents.kt:46`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/io/legado/app/ui/association/ImportBookSourceGroupHelperTest.kt`

**Interfaces:**
- Consumes: `appDb.bookSourceDao.allGroups()`（`BookSourceDao.kt:361`）、`AppPattern.splitGroupRegex`。
- Produces:
  - `internal data class IncomingGroupStat(val name: String, val count: Int)`
  - `internal fun summarizeIncomingGroups(sources: List<BookSource>): List<IncomingGroupStat>`
  - `internal fun indicesForIncomingGroup(sources: List<BookSource>, group: String): List<Int>`
  - `internal fun mergeGroupInput(currentInput: String, clickedGroup: String, appendMode: Boolean): String`
  - `ImportBookSourceViewModel.existingGroupsState: State<List<String>>`
  - `ImportSourceItemRow(..., groupText: String? = null, ...)`

- [ ] **Step 1: 编写 `ImportBookSourceGroupHelperTest.kt` 失败单测**

覆盖 3 个断言组：
1. `summarizeIncomingGroups`：传入含 `"小说, 热门，小说 "`、`"漫画"`、`null`、`""` 的 3 个书源，断言返回 `[IncomingGroupStat("小说", 1), IncomingGroupStat("热门", 1), IncomingGroupStat("漫画", 1)]`（单源内重复分组不重复计数，按数量降序再按名称排序）。
2. `indicesForIncomingGroup`：断言能精确命中多分组书源对应下标。
3. `mergeGroupInput`：`appendMode = false` 时直接替换为 `clickedGroup`；`appendMode = true` 时按逗号去重追加，已包含时不重复追加。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.association.ImportBookSourceGroupHelperTest"`
Expected: FAIL（未定义相关纯函数）。

- [ ] **Step 3: 在 `ImportBookSourceViewModel.kt` 实现纯函数并加载 `existingGroups`**

- 实现 `IncomingGroupStat`、`summarizeIncomingGroups`、`indicesForIncomingGroup`、`mergeGroupInput`。
- 在 `ImportBookSourceViewModel` 中暴露 `existingGroupsState`，初始化/导入时在后台协程调 `appDb.bookSourceDao.allGroups()` 更新。

- [ ] **Step 4: 改造 `ImportBookSourceDialog.kt` 与 `ImportDialogComponents.kt`**

- `showGroupDialog()`：改为 Compose 弹窗（复用 `AppDialogFrame` + `AppDialogTextField` + 可滚动 `FlowRow`/`LazyColumn` 已有分组芯片 + 「追加到原分组」勾选框），输入框支持手动输入新分组并实时过滤下方已有分组；点选已有分组调 `mergeGroupInput(...)`。
- `ImportBookSourceContent()` 加载成功后：
  - 在保留选项下方渲染「自带分组」紧凑标签流（如 `小说 (12)`），点击后用 `indicesForIncomingGroup` 切换该组选中态（已全选则全取消，否则全选中）并触发 `refreshTrigger++`。
  - 向 `ImportSourceItemRow` 传入 `groupText = item.bookSourceGroup?.takeIf { it.isNotBlank() }`。
- `ImportDialogComponents.kt` 的 `ImportSourceItemRow`：新增可选参数 `groupText: String? = null`，非空时以次级小字展示（不影响现有其他调用方）。

- [ ] **Step 5: 运行单测、编译与 4 个治理脚本**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.association.ImportBookSourceGroupHelperTest"`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。

- [ ] **Step 6: 提交**

提交信息：`feat(source): show incoming groups and pick existing groups when importing book sources`。

---

### Task 2: 书源管理新增「重复书源」筛选与一键选中冗余副本

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceDuplicateFilter.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceViewModel.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/io/legado/app/ui/book/source/manage/BookSourceDuplicateFilterTest.kt`

**Interfaces:**
- Consumes: `BookSourcePart`、`NetworkUtils.getSubDomainOrNull(origin)`、`BookSourceScreen` 现有的 `showSourceHost` / `sourceHostHeaders`。
- Produces:
  - `internal data class DuplicateSourceResult(val orderedSources: List<BookSourcePart>, val headersByUrl: Map<String, String>, val redundantUrls: Set<String>)`
  - `internal object BookSourceDuplicateFilter`：`fun analyze(sources: List<BookSourcePart>, hostOf: (String) -> String?, hostHeaderFormatter: (host: String, count: Int) -> String, nameHeaderFormatter: (name: String, count: Int) -> String): DuplicateSourceResult`

- [ ] **Step 1: 编写 `BookSourceDuplicateFilterTest.kt` 失败单测**

覆盖 4 个场景：
1. 同域名多条书源（如 `http://a.com` 与 `https://a.com/`）归入同一域名簇，簇内按 `enabled` 降序 → `lastUpdateTime` 降序 → 有效 `respondTime`（`> 0`）升序排列；第 1 条保留，其余进入 `redundantUrls`。
2. 无效域名（`hostOf` 返回 `null` 或 `"#"`）不参与同域名聚簇，避免误合并。
3. 未进入同域名簇的同名书源（忽略首尾空格与大小写）归入同名簇，已进同域名簇的不重复出现。
4. 无重复时返回空列表与空 `redundantUrls`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.source.manage.BookSourceDuplicateFilterTest"`
Expected: FAIL（找不到 `BookSourceDuplicateFilter`）。

- [ ] **Step 3: 实现 `BookSourceDuplicateFilter.kt`**

按上述接口实现两阶段聚簇（先同域名、再剩余按同名）与簇内排序，产出 `orderedSources`、每簇首条对应的 `headersByUrl` 以及 `redundantUrls`。

- [ ] **Step 4: 接入 `BookSourceActivity.kt` 与 `BookSourceViewModel.kt`**

- `strings.xml` 新增 `duplicate_book_source`（重复书源）、`select_redundant_sources`（选中冗余副本）、`duplicate_cluster_host`（`%1$s（%2$d 条）`）、`duplicate_cluster_name`（`同名：%1$s（%2$d 条）`）。
- `BookSourceActivity.kt`：
  - 在 `showFilterMenu()` 的 `fixedLabels` 末尾加入 `marked(R.string.duplicate_book_source)`，点击后 `updateSearchQuery(getString(R.string.duplicate_book_source))`。
  - 在 `upBookSource(searchKey)` 中当 `searchKey == getString(R.string.duplicate_book_source)` 时读取 `appDb.bookSourceDao.flowAll()` 并经 `BookSourceDuplicateFilter.analyze(...)` 转换：保存 `redundantDuplicateUrlsState`、`duplicateHeadersState`，临时开启 `showSourceHostState.value = true` 并写入 `sourceHostHeaders`；离开重复筛选时恢复 `showSourceHostState.value = groupSourcesByDomain`。
  - 处于重复筛选且 `redundantDuplicateUrlsState.isNotEmpty()` 时，在 `pageMenuActions()` 或底栏/顶栏操作中提供「选中冗余副本」一键勾选 `redundantDuplicateUrlsState` 并进入多选态（绝不自动删除）。
- `BookSourceViewModel.kt`：`getBookSources()` 同步增加 `searchKey == appCtx.getString(R.string.duplicate_book_source)` 分支，确保筛选状态下导出/分享行为一致。

- [ ] **Step 5: 运行单测、编译与 4 个治理脚本**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.source.manage.BookSourceDuplicateFilterTest"`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。

- [ ] **Step 6: 提交**

提交信息：`feat(source): add duplicate book source filter and redundant selection`。

---

### Task 3: 修复发现页展开加载卡顿（`ExploreAdapter.kt` + `BookSourceExtensions.kt`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/source/BookSourceExtensions.kt:50-60`
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreAdapter.kt:120-200,760-830`
- Test: `app/src/test/java/io/legado/app/ui/main/explore/ExploreBindBatchPolicyTest.kt`

**Interfaces:**
- Consumes: `BookSourcePart.exploreKinds()`、`BookSource.exploreKinds()`。
- Produces:
  - `internal object ExploreBindBatchPolicy`：`const val INITIAL_BATCH_SIZE = 24`、`const val NEXT_BATCH_SIZE = 24`、`fun nextRange(total: Int, renderedCount: Int): IntRange?`
  - `ExploreAdapter.loadExploreKinds(source: BookSourcePart): Pair<BookSource?, List<ExploreKind>>`

- [ ] **Step 1: 编写 `ExploreBindBatchPolicyTest.kt` 失败单测**

覆盖：`total = 0` 返回 `null`；`total = 10` 首批 `0..9`、次批 `null`；`total = 60` 依次返回 `0..23`、`24..47`、`48..59`、`null`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.main.explore.ExploreBindBatchPolicyTest"`
Expected: FAIL（找不到 `ExploreBindBatchPolicy`）。

- [ ] **Step 3: 消除 `BookSourceExtensions.kt` 主线程查库**

在 `BookSourcePart.exploreKinds()` 中将 `getBookSource()` 包裹在 `withContext(Dispatchers.IO)` 内（若返回 `null` 返回 `emptyList()`，避免空指针崩溃）。

- [ ] **Step 4: 优化 `ExploreAdapter.kt` 展开热路径**

- 移除 `onPause()` 中的 `sourceKinds.clear()`（保留 `sourceKinds` 内存缓存；仅 `refreshExplore` 或源删除时清对应 URL）。
- 新增 `sourceCache = ConcurrentHashMap<String, BookSource>()`（或 `Pair<BookSource?, List<ExploreKind>>` 缓存），`loadExploreKinds` 在 `Dispatchers.IO` 一次取出 `BookSource` 与 `List<ExploreKind>`，`upKindList` 直接使用传入的 `BookSource`，彻底删除主线程 `val source by lazy { appDb.bookSourceDao.getBookSource(sourceUrl) }`。
- `convert()` 展开分支：
  - 若 `flexbox` 的 tag 已等于当前 `item.bookSourceUrl` 且已渲染完成，直接 `flexbox.visible()`、`rotateLoading.gone()`，跳过重建。
  - 若 `sourceKinds[item.bookSourceUrl]` 已命中且非空，直接同步调 `upKindList(...)`，不启动 `Coroutine.async`、不闪 `rotateLoading`。
- `upKindList()` 分帧填充：
  - 为每个 `flexbox` 维护递增 `bindToken`（存 View tag，折叠/回收/重绑时自增使旧任务立即失效）。
  - 首帧同步渲染 `ExploreBindBatchPolicy.nextRange(kinds.size, 0)`（前 24 项），若还有剩余，通过 `flexbox.postOnAnimation` 逐帧追加后续批次，每帧执行前校验 `token` 与 `isAttachedToWindow`。

- [ ] **Step 5: 运行全量单测、编译与 4 个治理脚本**

Run: `./gradlew testAppDebugUnitTest`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。

- [ ] **Step 6: 提交**

提交信息：`perf(explore): eliminate main-thread DB query and chunk Flexbox inflation on expand`。
