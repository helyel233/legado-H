# XML → Compose 第 3 波 Batch 3C-2（搜索 + 发现展示迁移）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A `XML-W3C2`（`ExploreShowActivity` 与 `SearchActivity` 彻底脱离 XML），净减 **2 个布局 XML**（`activity_explore_show.xml`、`activity_book_search.xml`）与 **1 个菜单 XML**（`menu/book_search.xml`），并清理不再被引用的旧搜索 Adapter。

**Architecture:**
1. `ExploreShowActivity`（299 行）正文列表已在 `ComposeView` 中，直接用 `AppComposeTopBar` + Compose `PullToRefreshBox` 替换外层 `TitleBar` 与 `SwipeRefreshLayout`，删 `activity_explore_show.xml`；
2. `SearchActivity`（751 行）搜索结果与输入区已大部迁移到 `SearchResultScreen.kt` 及 2 个 `ComposeView` 中，将外层 `activity_book_search.xml`（`SearchView` + 筛选芯片栏 + `RefreshProgressBar` + `FloatingActionButton` + 双 `ComposeView`）与 `menu/book_search.xml` 收口为统一 `SearchScreen`，清理未再引用的旧 Adapter（如 `BookAdapter` / `HistoryKeyAdapter` / `SearchAdapter` 中确认 0 引用的类）；
3. 整体验收与台账更新。

**Tech Stack:** Kotlin, Jetpack Compose, `SearchResultScreen`, `AppComposeTopBar`, `AppSearchField`, `PullToRefreshBox`, Gradle (`--offline`, JDK 17).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`，所有 Gradle 命令携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **明确保留（本批不可删除）**：
  - `res/layout/item_search_waterfall.xml` 与 `BookAdapter`（仍被主 Tab `ExploreFragment.kt` 共用，不得删除）；
  - 本批不动主 Tab `ExploreFragment.kt` / `fragment_explore.xml`。
- 任何 XML / `menu/*.xml` / Adapter 删除前全仓核验零引用；禁止 `git add -A` / `git add .`。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W3C2` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **`ExploreShowActivity`**：保留动态布局背景（`DynamicFrameLayout` 对应的主题壁纸/透明层）、分页加载、下拉刷新、失败重试与点击进 `BookInfoActivity`；删除 `activity_explore_show.xml` 后状态栏/导航栏内边距无回归。
2. **`SearchActivity`**：
   - 搜索框自动聚焦/收起键盘、实时历史联想、书架内匹配书快捷行、精准搜索开关、搜索范围（全源/分组/单源）选择与筛选芯片条完整保留；
   - 搜索进行中顶部线性进度条（`LinearProgressIndicator`）与停止/继续搜索 FAB 行为与原 `RefreshProgressBar` + `FloatingActionButton` 完全等价；
   - `menu/book_search.xml` 全部菜单项（搜索范围、精准搜索、换源/结果过滤、书源管理等）全部迁入 Compose 顶栏溢出菜单；
   - 删除已零引用的 `HistoryKeyAdapter` / `SearchAdapter`，保留 `ExploreFragment` 共用的 `item_search_waterfall.xml` 与 `BookAdapter`（`@grill-me` Q4 锁定）。

---

### Task 1: 迁移 `ExploreShowActivity` 至无 XML Compose

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/explore/ExploreShowActivity.kt`
- Delete: `app/src/main/res/layout/activity_explore_show.xml`

- [ ] **Step 1: 替换外层 `TitleBar` + `SwipeRefreshLayout` 为 Compose 顶栏与下拉刷新**

将 `ExploreShowActivity` 改为 `VMBaseActivity<ViewBinding, ExploreShowViewModel>()` + `ViewBinding { composeView }`，使用 `AppComposeTopBar`（标题为发现分类名、返回按钮）+ Compose `PullToRefreshBox` 包裹既有 Compose 书籍列表。

- [ ] **Step 2: 核验零引用、删除 `activity_explore_show.xml`、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(explore): drop XML shell from ExploreShowActivity`。

---

### Task 2: 迁移 `SearchActivity` 外层壳至纯 Compose

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchActivity.kt`
- Modify（按需）: `app/src/main/java/io/legado/app/ui/book/search/SearchResultScreen.kt`
- Delete: `app/src/main/res/layout/activity_book_search.xml`
- Delete: `app/src/main/res/menu/book_search.xml`
- Delete（全仓核验零引用后）: `app/src/main/java/io/legado/app/ui/book/search/HistoryKeyAdapter.kt`、`app/src/main/java/io/legado/app/ui/book/search/SearchAdapter.kt`（保留 `BookAdapter` 与 `item_search_waterfall.xml`）

- [ ] **Step 1: 创建统一 `SearchScreen.kt` 并整合 `SearchResultScreen`**

完整承接：
- 顶部搜索栏（返回、`AppSearchField`、更多菜单承接 `menu/book_search.xml` 全部动作）
- 顶部细进度条（搜索中显示）
- 横向可滚动筛选芯片条（搜索范围 / 精准搜索 / 结果排序或过滤）
- 输入态面板（书架匹配书 + 搜索历史）与结果态面板（复用 `SearchResultScreen`）互斥切换
- 底部右侧 `FloatingActionButton`（搜索中点击停止、停止后点击继续/回到顶部，带 `navigationBarsPadding()` + `imePadding()`）

- [ ] **Step 2: 切换 `SearchActivity.kt` 为无 XML Compose 并核验删除旧文件**

改为 `VMBaseActivity<ViewBinding, SearchViewModel>()` + `ViewBinding { composeView }`，清理 `onCompatCreateOptionsMenu` / `onCompatOptionsItemSelected` 及旧 XML View 引用。全仓核验 `activity_book_search`、`ActivityBookSearchBinding`、`menu/book_search` 零引用后删除（严禁触碰 `item_search_waterfall.xml`）。

- [ ] **Step 3: 离线编译、跑搜索相关单测并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
```
显式 `git add` 并提交：`refactor(search): migrate SearchActivity container and menu to Compose`。

---

### Task 3: `XML-W3C2` 整体验收与台账更新

- [ ] **Step 1: 核对布局 XML 与菜单 XML 净减数量**

Expected: 相比 3C-1 基线精确净减 **2 个布局 XML** + **1 个菜单 XML**，且 `item_search_waterfall.xml` 完好保留。

- [ ] **Step 2: 全量编译、单测与台账校验**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
```
更新 `docs/agent-work-ledger.md` 中 `XML-W3C2` 状态、commit 列表与 §5 变更日志。
