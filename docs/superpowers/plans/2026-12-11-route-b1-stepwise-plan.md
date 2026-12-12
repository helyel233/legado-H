# 路线 B1 实施方案：主界面与四大 Tab 渐进式 Compose 收口（主壳豁免）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
> **实施方**：Antigravity（认领 `docs/agent-work-ledger.md` 的 `UI-B1`）；**真机验收人**：`human:zego`。
> **设计依据**：`docs/superpowers/specs/2026-12-11-route-b1-main-shell-convergence-design.md`（本计划的每一处「为什么」都在那里）。

**Goal:** 按「零代码预清 → My → Homepage → Bookshelf1 → Explore」五批，把主界面与四大 Tab 的剩余死壳/旧 Adapter 收口到 Compose，预计净减 20–22 个布局 XML 与 4 个菜单 XML；每批独立编译、独立门禁、独立真机验收、独立可回滚。

**Architecture:** 沿路线 A 已验证的两条形态走：①「去死壳」——Fragment 改为程序化根视图 + `ComposeView` 内容（参照 `RssFragment`）；②「玻璃不动」——`MainTopBarView`/`StableLiquidGlassView` 始终是原生 View，采样源传**平级原生兄弟子树**，绝不进入 Compose 树内采样。`MainActivity` 主壳（`ViewPager2` + 三模式底栏 + `activity_main.xml`）**本轮豁免，一行不动**。

**Tech Stack:** Kotlin, Jetpack Compose（BOM 2025.10.00）, ViewBinding（逐批移除）, Fragment 1.8.9, ViewPager2 1.0.0, AGSL Liquid Glass, Gradle `--offline`。

**Spec:** `docs/superpowers/specs/2026-12-11-route-b1-main-shell-convergence-design.md`

## Global Constraints

- 每批必须全绿（缺一不可）：
  ```bash
  JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home \
    ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
  ```
  ```bash
  python3 tools/check_work_ledger.py && python3 tools/check_compose_theme_coverage.py \
    && python3 tools/check_ui_component_governance.py && python3 tools/check_ui_layout_tokens.py
  ```
  涉及 `ui/glass/`、`BitmapUtils`、`ColorUtils`、`shl 24` 时加跑 `check_glass_governance.py`；
  涉及 `strings.xml` 加跑 `check_r58_resources.py`；涉及 `PreferKey` 加跑 `check_settings_mapping.py`。
- **禁止新增依赖**（含 `androidx.fragment:fragment-compose`）：主壳与各 Tab 一律保留 `FragmentStateAdapter` / `ViewPager2`。
- **禁止改主壳**：`MainActivity.kt`、`activity_main.xml`、`view_navigation_badge.xml`、`menu/main_bnv.xml` 本轮不动。
- 玻璃采样源必须是宿主视图的**平级原生兄弟子树**；严禁自身、祖先，或承载玻璃的同一棵 `ComposeView`。
- 每批交付：一个功能 commit（最多跟一个台账/文档 commit）+ 外观对等清单 + 行为契约表勾选（spec §5.2 / §9）。验收不过 → `git revert` 该批，不留半成品。
- **不构建 APK**：本仓明文禁止派遣 Antigravity 出 debug 包。需要验收包时向 `human:zego` 提出，由用户指派其它 harness 构建并交付（含 `versionName` `H.dev.<yy.MMddHH>`）。
- 删除任何 XML/Adapter 前必须全仓 `grep` 确认零引用；台账与所做工作同一提交。

---

## 波次总览

| 批次 | 范围 | 删减（布局 / 菜单） | 风险 | 真机验收 |
|---|---|---|---|---|
| **B1-0** | 零代码预清：3 个死 Adapter + 4 个 0 引用布局 | −4 / 0 | 无 | 不需要 |
| **B1-1** | `MyFragment` 去壳（程序化原生顶栏 + `SearchView`） | −1 / −1 | 低 | 需要 |
| **B1-2** | `HomepageFragment` 全量 Compose（6 类模块 + 分源 Tab） | −11 / −1 | 中 | 需要 |
| **B1-3** | `BookshelfFragment1` 程序化根视图（兄弟玻璃采样） | −1~2 / −1 | 中高 | 需要，重点看顶栏 |
| **B1-4** | `ExploreFragment` 收口（经典发现 + 瀑布流） | −3~4 / −1 | 高 | 需要，重点看双模式 |

> B1-3 / B1-4 属「在范围内、开工前单独确认」：无真机验收窗口时允许标「搁置」，但不得跳过外观对等清单。

---

### Task 0 (B1-0): 零代码预清（死 Adapter + 0 引用布局）

**Files:**
- Delete: `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/books/BooksAdapterGrid.kt`
- Delete: `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/books/BaseBooksAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/book/BookMediaBadge.kt`
- Delete: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookCollectionCover.kt`
- Delete: `app/src/main/res/layout/item_bookshelf_grid.xml`
- Delete: `app/src/main/res/layout/item_bookshelf_grid2.xml`
- Delete: `app/src/main/res/layout/item_bookshelf_collection_grid.xml`
- Delete: `app/src/main/res/layout/view_book_collection_mosaic.xml`

**Interfaces:**
- Consumes: 无（本批不改任何行为，`BooksFragment.useComposeBookshelf` 恒真、`BookshelfFragment2.useComposeBookshelf = true`）。
- Produces: 书架列表/宫格两条死渲染路径的残留物；`fragment_books` / `fragment_bookshelf2` 的**去壳留到 B1-3**。

- [ ] **Step 1: 复核零引用（防误删）**
  ```bash
  for x in BooksAdapterGrid BaseBooksAdapter BookCollectionCover BookMediaBadge \
           item_bookshelf_grid item_bookshelf_grid2 item_bookshelf_collection_grid; do
    echo "--- $x"; grep -rn "$x" app/src/main/java app/src/main/res | grep -v "books/$x.kt"; done
  ```
  预期：除自身定义外为 0 命中；`view_book_collection_mosaic` 仅被 `item_bookshelf_collection_grid.xml` 引用。
- [ ] **Step 2: 删除上述 3 个 Kotlin 文件与 4 个布局 XML**
- [ ] **Step 3: 跑编译 + 单测 + 台账/门禁**
  预期：`BUILD SUCCESSFUL`、2730+ 例 0 失败、`[PASS]`。
- [ ] **Step 4: 提交**
  `refactor(bookshelf): drop dead XML adapters and orphan grid layouts`（本批无真机验收，台账 `产物 / 证据` 记 commit + 布局 87→83）

---

### Task 1 (B1-1): `MyFragment` 纯 Compose 去壳（顶栏走程序化原生）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MySettingsScreen.kt`（仅在需要承接标题栏内边距时）
- Delete: `app/src/main/res/layout/fragment_my_config.xml`
- Delete: `app/src/main/res/menu/main_my.xml`

**Interfaces:**
- Consumes: `MySettingsScreen(...)`、`searchQueryState`、`sections`、`subSearchItems`。
- Produces: `onCreateView` 直接返回程序化 `LinearLayout`：`TitleBar` + `SearchView`（取自 `view_search.xml` 的等价构造）+ `ComposeView`，移除 `FragmentMyConfigBinding` 与 `R.menu.main_my`。

- [ ] **Step 1: 程序化构造顶栏与搜索框（保留三个样式钩子）**
  必须原样保留：`TopBarSearchStyle.apply(settingsSearchView)`、`settingsSearchView.applyGlassDomain(GlassSamplingDomain.WALLPAPER)`、`applyUiBodyTypefaceDeep(uiTypeface())`，以及搜索防抖/过滤与 `setOnCloseListener` 清空逻辑。
  **不要**换成 `AppComposeTopBar` / `AppSearchField`（spec D8）。
- [ ] **Step 2: 承接 `R.menu.main_my` 的唯一动作 `showHelp("appHelp")`**
  改为 `TitleBar` 的菜单动作或 `ModernActionPopup`；删菜单 XML 后不得留下无入口的帮助页。
- [ ] **Step 3: 删除 `fragment_my_config.xml` 与 `menu/main_my.xml`，`onCreateView` 返回程序化根**
  `ComposeView` 仍用 `DisposeOnViewTreeLifecycleDestroyed`；主题包裹保持在 `setContent { LegadoComposeTheme { ... } }` 层（`check_compose_theme_coverage.py` 要求）。
- [ ] **Step 4: 编译 + 单测 + 门禁；向用户申请验收包（不自建 APK）后交真机验收**
  验收清单：搜索框输入过滤、清空恢复、帮助页入口、壁纸模式下搜索框玻璃域与迁移前一致、eInk 下无异常底色。
- [ ] **Step 5: 提交**
  `refactor(my): wipe MyFragment XML shell with programmatic top bar`

---

### Task 2 (B1-2): `HomepageFragment` 全量 Compose 化

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModulePriority.kt`（可见性→加载优先级的纯函数，可单测）
- Create: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageModulePriorityTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageViewModel.kt`（只暴露状态流，不改数据加载语义）
- Delete: `HomepageAdapter.kt`、`HomepageBooksAdapter.kt`、`HomepageGridRankingPagerAdapter.kt`、`HomepageRankingTabAdapter.kt`
- Delete: `app/src/main/res/layout/fragment_homepage.xml`、`app/src/main/res/menu/menu_homepage.xml`、以及 10 个 `item_homepage_*.xml`

**Interfaces:**
- Consumes: `HomepageViewModel`、`HomepageModuleBuilder`、`HomepageLoadScheduler`、`HomepageModuleManageSheet`（已是 Compose）。
- Produces: `HomepageScreen(uiState, onAction)`：单层 `LazyColumn` 承载模块，模块内横向 `LazyRow`/`HorizontalPager`，分源 Tab 模式用 `HorizontalPager`；`HomepageFragment.onCreateView` 返回程序化根 + `ComposeView`。

- [x] **Step 1: 补齐 6 类模块与旧 Adapter 的 1:1 映射表（写进本 Task，开工前完成）**

  | `HomepageModuleType` | 旧 Adapter / ViewType | 旧布局 XML | 新 Compose 组件 (`HomepageScreen.kt`) | 交互与布局不变量 |
  |---|---|---|---|---|
  | `Banner` | `HomepageBooksAdapter.MODE_BANNER` + 横向 `LinearLayoutManager` | `item_homepage_book_banner.xml` | `HomepageBannerRow` | `LazyRow`，96dp 封面 + `HomepageShelfBadge`，横滑到底自动 `onLoadMore`，无底部按钮 |
  | `Card` | `HomepageBooksAdapter.MODE_CARD` + 横向 `LinearLayoutManager` | `item_homepage_book_card.xml` | `HomepageCardRow` | `LazyRow`，120dp `GlassSurfaceCard(4.dp)`（封面 + 角标 + 书名 + 简介），横滑到底自动 `onLoadMore` |
  | `Grid` | `HomepageBooksAdapter.MODE_GRID` + 3 列 `GridLayoutManager` | `item_homepage_book_grid.xml` | `HomepageGridSection(isInfinite = false)` | 外层 `LazyColumn` 内 3 列无嵌套滚动行，首屏限 6 条，点「加载更多」展开全部并 `onLoadMore` |
  | `InfiniteGrid` | `HomepageBooksAdapter.MODE_GRID` + 3 列 + `InfiniteScrollListener` | `item_homepage_book_grid.xml` | `HomepageGridSection(isInfinite = true)` | 3 列全量展示，外层 `LazyColumn` 滚近末尾自动 `onLoadMore`，无底部按钮 |
  | `Ranking` | `HomepageBooksAdapter.MODE_RANK` + `llRankCard(16dp)` + 展开 footer | `item_homepage_ranking_row.xml` | `HomepageRankingCard` | `GlassSurfaceCard(16.dp)`，前三名 `accentColor` BoldItalic，5→20 展开/收起；单源显底部加载条、多 Tab 不显 |
  | `GridRanking` | `HomepageGridRankingPagerAdapter` + `ViewPager2` | `item_homepage_grid_ranking_page/row.xml` | `HomepageGridRankingPager` | `HorizontalPager(contentPadding = PaddingValues(end = 100.dp), pageSpacing = 12.dp)`，每页 5 行 `GlassSurfaceCard(20.dp)`，翻末页自动 `onLoadMore` |
  | `Waterfall` | `HomepageBooksAdapter.MODE_WATERFALL` + 2 列 `StaggeredGridLayoutManager` | `item_homepage_book_waterfall.xml` | `HomepageWaterfallSection` | 2 列错落双列，每卡 `GlassSurfaceCard(8.dp)`（封面 + 角标 + 书名 + 作者 + 简介）+ 底部加载条 |
  | `ButtonGroup` | `HomepageAdapter.bindButtons` (`FlexboxLayout`, ≤5 列均分) | 动态 `TextView` | `HomepageButtonGroup` | 按 `numRows`/`actualColumns`（≤5）分行等宽卡片，≥2 个按钮时隐藏模块标题行 |
  | `RankingTabs`（多分类态） | `HomepageRankingTabAdapter` + `rvTabs` + `ivTabArrow` | `item_homepage_ranking_tab.xml` | `HomepageRankingTabBar` + 复用上述 6 类组件 | ≥2 个 Tab 隐藏静态标题并显右侧跳转箭头；单 Tab 显静态标题、藏 Tab 行 |
  | 分源 Tab 模式（`layoutMode == 1`） | `TabLayout` + `ViewPager2` + `SourcePagerAdapter` | `fragment_homepage.xml` + `item_homepage_source_page.xml` | `HomepageSourceTabContent` | 顶部 `GlassSurfaceCard(12.dp)` 可滚动 Tab 行 + `HorizontalPager`，切页回传 `updateCurrentTab` |
- [ ] **Step 2: 抽可见性优先级纯函数 + 单测**
  把「可见模块 id 集合 → `PRIORITY_VISIBLE` / `PRIORITY_PRELOAD`」从 `HomepageViewModel` 里抽成不含 `appCtx` 的纯对象（避开 `AppConfig.<clinit>`），补 JVM 单测（spec §9 第 5 行）。
- [ ] **Step 3: 实现 `HomepageScreen.kt` 并接入 `HomepageFragment`**
  `LazyListState.layoutInfo` 派生可见 id 集合后回调 `viewModel.updateVisibleModuleIds(...)`（保持节流）；
  提供 `refreshVisibleCardSurfaces()` 等价入口供外观/主题变更事件调用（spec §9 第 6 行）。
  保留：模块拖拽排序入口、空态一键配置、榜单 Tab、双排榜、瀑布流、下拉刷新、`HomepageCacheStore` 联动。
- [ ] **Step 4: 删除 4 个 Adapter、11 个布局 XML 与 `menu_homepage.xml`，编译 + 单测 + 门禁**
- [ ] **Step 5: 向用户申请验收包（不自建 APK）后交真机验收**
  验收清单：6 类模块渲染一致、分源 Tab 切换与每页常驻、首屏首模块先加载（对比迁移前感知）、下拉刷新、返回后滚动位置、外观对等清单（3 材质 × 亮暗 × eInk × 字号）。
- [ ] **Step 6: 提交**
  `refactor(homepage): migrate HomepageFragment and all modules to Compose`

---

### Task 3 (B1-3): `BookshelfFragment1` 壳层程序化 + 菜单清理

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/BookshelfFragment1.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BaseBookshelfFragment.kt`
- Delete: `app/src/main/res/layout/fragment_bookshelf1.xml`
- Delete: `app/src/main/res/menu/main_bookshelf.xml`
- Keep: `app/src/main/res/layout/item_bookshelf_group_tag.xml`（`RoundedTagBarView` 仍依赖，默认保留）

- [x] **Step 1: 核对 `R.menu.main_bookshelf` 全部菜单项已有 Compose/`ModernActionPopup` 承载**
  遗漏项先补齐，再删 XML；`BaseBookshelfFragment.onCompatCreateOptionsMenu` 同步去掉 XML 依赖。
- [x] **Step 2: 改 `BookshelfFragment1.onCreateView` 为程序化根视图**
  结构必须是「原生 `ConstraintLayout` 根 → `ViewPager2Container` 与 `MainTopBarView` 为平级兄弟」，并保持 `overlay=true/false` 的 `ConstraintSet` 切换与 `applyStatusBarPadding`；`setBackdropBlur(viewPagerBookshelf)` 继续传**兄弟子树**。
  - **已定项（`item_bookshelf_group_tag.xml`）**：维持**默认保留**，因 `RoundedTagBarView.kt:233` 仍直接 inflate 该布局。
- [ ] **Step 3: 删除 `fragment_bookshelf1.xml` 与 `menu/main_bookshelf.xml`，编译 + 单测 + 门禁**
  额外跑 `python3 tools/check_glass_governance.py`。
- [ ] **Step 4: 向用户申请验收包（不自建 APK）后交真机验收**
  验收清单：API≥33 覆盖式顶栏玻璃正常滚动（**无 RenderNode 重入闪退**）、低版本非覆盖式降级、分组/标签过滤、下拉刷新、双击回顶、eInk/壁纸模式。
- [ ] **Step 5: 提交**
  `refactor(bookshelf): programmatic root shell for BookshelfFragment1`

---

### Task 4 (B1-4): `ExploreFragment` 收口（经典发现 + 瀑布流）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt`（解耦 `ItemFindBookBinding` 预览，约 :1330）
- Delete: `ExploreAdapter.kt`、`ExploreShowWaterfallAdapter.kt`、`fragment_explore.xml`、`item_find_book.xml`、`item_search_waterfall.xml`、`menu/main_explore.xml`

- [x] **Step 1: 定范围切法（开工前写进本 Task）**
  - **B1-4A（本批落地）**：
    1. 现代发现瀑布流（`AppConfig.discoveryPageLayout == 2`）迁入 `ExploreModernListScreen.kt`（`LazyVerticalStaggeredGrid` 2 列 + `GlassSurfaceCard`），使现代发现 4 种布局（`0/1/2/3`）统一在 Compose 中渲染，移除 `ExploreFragment` 内 `rvDiscoverBooks` 与 `discoverBookAdapter`；`DiscoverySuiteHomeScreen` 零改动。
    2. `ExploreFragment` 改为 `VMBaseFragment(0)` 程序化 `ConstraintLayout` 根（原生 `TitleBar` + 复用 `R.layout.view_search`（对齐 `MyFragment` `befae9ee9` 单一真相）+ `SwipeRefreshLayout` + 原生兄弟 `flDiscoverBooks` / `MainTopBarView`，保留 `topBar.setBackdropBlur(flDiscoverBooks)` 与 `compressExplore()`），用 `menu.add` 替代 `menu/main_explore.xml`，删除 `fragment_explore.xml` 与 `menu/main_explore.xml`（−1 布局 / −1 菜单；`view_search.xml` 因 `MyFragment`/`ExploreFragment` 共用继续保留）。
  - **B1-4B（本批已落地）**：
    1. 经典发现 `ExploreAdapter` 迁至 `ExploreClassicStore.kt`（`ExploreInfoMapStore` / `ExploreKindsCache` / `packExploreKindRows` + 保留 `ExploreBindBatchPolicy` / `shouldRebindGlassBackground` / `exploreKindsInFlightKey` / `normalizeExploreActionScript`）与 `ExploreClassicScreen.kt`（纯 Compose 经典书源展开列表 + 复用 `ExploreClassicKindsGrid` 承接 `url/button/text/toggle/select` 5 类动态 JS 表单与 `ExploreKind.Style` 行布局）；同步替换 `ExploreFragment.showDiscoverKindsDialog()` 与 `DiscoverySuiteManageActivity` 经典预览为纯 Compose（`ClassicDiscoverPreviewGrid`），并更新 `App` / `BookSourceExtensions` / `WebBook` 指向 `ExploreInfoMapStore`；删除 `ExploreAdapter.kt`、`item_find_book.xml`、`item_fillet_selector_single.xml`、`item_fillet_complete_text.xml`（−3 布局，`item_fillet_text.xml` 仍被 `KeyboardToolPop` 复用继续保留；`ExploreSourceCacheTest.kt` 待评审方同步迁移至 `ExploreKindsCache` / `ExploreInfoMapStore`）。
    2. `ExploreShowWaterfallAdapter.kt` + `item_search_waterfall.xml`：生产代码已 0 引用，仅因 `RecyclerAdapterDiffBatchTest.kt` 直接单测依赖未强删，交由评审方随单测清理一并移除（删后布局再 −1）。
- [ ] **Step 2: 迁移经典列表与瀑布流到 Compose，接入 `AndroidView`/`ComposeView` 内容层**
  保留 `topBar.setBackdropBlur(flDiscoverBooks)` 的兄弟采样、`layoutMode`（`AppConfig.discoveryPageLayout`）切换、`compressExplore()` 契约（spec §9 第 3 行）。
- [ ] **Step 3: 解耦 `DiscoverySuiteManageActivity` 对 `ItemFindBookBinding` 的独立预览引用**
- [ ] **Step 4: 删 4 个布局/1 个菜单 + 2 个 Adapter，编译 + 单测 + 门禁**
- [ ] **Step 5: 向用户申请验收包（不自建 APK）后交真机验收**
  验收清单：经典/现代切换、三种列表样式、重复点压缩、`DiscoverySuiteManage` 预览不炸、顶栏玻璃、下拉刷新。
- [ ] **Step 6: 收尾（两批都完成后才做）**
  `view_search.xml` 已同时失去 `fragment_my_config.xml` 与 `fragment_explore.xml` 两个消费者 → 删除，布局再 −1。
- [ ] **Step 7: 更新台账 `UI-B1` 并提交**
  `产物 / 证据` 追加本批 commit、最终布局/菜单计数、单测总数；`状态` 推进 `待评审`；`python3 tools/check_work_ledger.py` 必须 `[PASS]`。

---

## 验收人给 Antigravity 的回执口径

每批交付必须包含四项，缺一项即退回：
1. 该批 commit hash；
2. 验收包由用户指派的 harness 构建交付；Antigravity 只报 `versionName` 与「已申请验收包」；
3. 外观对等清单（3 材质 × 亮暗 × eInk × 1.3 字号，逐项「一致 / 有意改进 / 待确认」）；
4. 行为契约表勾选结果（spec §9 中受影响的行）。
