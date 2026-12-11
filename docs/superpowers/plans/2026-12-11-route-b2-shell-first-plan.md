# 路线 B2 实施方案：主壳先行统一 Compose 宿主，再逐 Tab 填装（**未选，已搁置**）

> **状态：搁置（未选）— 2026-12-11。** 本方案与 B1 并列评估后未采用，保留供未来复核。
> 选定路线为 B1：`docs/superpowers/plans/2026-12-11-route-b1-stepwise-plan.md`，
> 设计依据见 `docs/superpowers/specs/2026-12-11-route-b1-main-shell-convergence-design.md`。
> **否决理由（核对结论，勿再重复评估）**：
> ① 相对 B1 的净增量仅 2 布局 + 1 菜单（`activity_main.xml`、`view_navigation_badge.xml`、`menu/main_bnv.xml`）；
> ② 过渡托管依赖的 `androidx.fragment:fragment-compose` 未声明、且不在 Gradle 缓存中，`--offline` 下 Task 1 Step 3 编译失败；
> ③ 玻璃采样守卫 `LiquidGlassSourceGuard.selfOrAncestorContains` 只判祖先，Compose 树内 sibling 互录风险无覆盖手段，Step 2 只有「设计隔离层」一句话；
> ④ 3265 行主壳一次重写，而仓库无截图测试、真机验收只能人工；
> ⑤ 半途状态「Compose 主壳 + AndroidFragment」放弃可停表性（本方案 Review Focus 第 5 条自承）。
> 复核触发条件见 B1 spec §7。
>
> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 先把 `MainActivity`（含 3 种底部/侧边导航模式、AI 悬浮球、全屏壁纸与顶/底栏液态玻璃采样锚点）改造成 Compose `HorizontalPager` 统一主壳并删掉 `activity_main.xml` / `menu/main_bnv.xml`，再把四大 Tab 作为 `@Composable` Screen 依次接入。

**Architecture:** 先破后立：把 `MainActivity` 的 `ViewPager2` + XML `bottom_controls` + `side_navigation_panel` 一次性重写为 Compose 主壳（`MainScreen.kt`），通过 `AndroidView` 或共享 `Modifier.graphicsLayer` / `RenderNode` 桥接 `StableLiquidGlassView`；四大 Tab 先用 `AndroidFragment` 临时托管，再逐一替换为纯 `@Composable` Screen 并删除各 Tab 的 XML。

**Tech Stack:** Kotlin, Jetpack Compose, `HorizontalPager`, `AndroidFragment`, AGSL Liquid Glass (`StableLiquidGlassView` / `MainTopBarView`), Gradle `--offline`.

**Spec:** 待定（本方案与 `2026-12-11-route-b1-stepwise-plan.md` 并列供评估；选定后再沉淀正式 Spec 并登记 `docs/agent-work-ledger.md`）。

## Global Constraints

- 每次改完必须通过离线编译与全量单测：`JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew compileAppDebugKotlin testAppDebugUnitTest --offline`。
- `StableLiquidGlassView` 与 `MainTopBarView` 的液态玻璃采样源严禁指向自身祖先 `ComposeView`，必须确保采样图层与玻璃层处于严格兄弟节点隔离。
- 主壳必须完整支持 3 种导航模式（悬浮底栏 / 标准底栏 / 侧边栏 + 书架分组快捷展开 + 阅读目标卡）、5 个可自定义排序/显隐的 Tab（书架 / 发现 / 首页 / 订阅 / 我的）、以及 AI 悬浮球拖拽吸附。
- 台账门禁：`python3 tools/check_work_ledger.py` 必须通过。

## Review Focus

- **高危玻璃重入风险**：`MainActivity` 原 XML 结构中 `content_container`（含 `liquid_glass_sample_background` + `view_pager_main`）是底栏 3 个 `StableLiquidGlassView` 的采样源；改成纯 Compose 后若采样源错绑到父级 `AndroidComposeView`，会直接触发 `hwui RenderNode` 重入崩溃。
- **主壳长周期回归风险**：第 1 步即改 `MainActivity.kt`（3265 行），在 4 个 Tab 全部迁完前，主壳需要同时兼容旧 Fragment（`AndroidFragment`）与新 Composable，生命周期、返回栈（`BookshelfFragment2.back()`）、`refreshMainTopBars()`、`onNewIntent` 跳转会处于过渡双态。
- **侧边栏复杂状态**：`side_navigation_panel` 包含阅读目标卡、动态书架分组树、主题壁纸与滚动联动，全量迁 Compose 工作量大且难以靠单测覆盖视觉细节，必须真机核验 3 种导航模式。
- **键盘与系统栏 Inset**：`MainActivity` 底栏与软键盘（`MyFragment` / `Bookshelf2` 搜索框）及手势导航条的避让逻辑在 `ViewPager2` 与 `HorizontalPager` 间行为不同，需逐一重测。
- **半途停止成本**：如果在第 1 步后暂停，仓库会长期停留在「Compose 主壳包裹 `AndroidFragment`」的混合态，无法像 B1 那样随时在任意 Tab 后干净收口。

---

## 波次总览

| 波次 | 范围 | 预计删 XML（布局 / 菜单） | 风险等级 | 独立验收点 |
|---|---|---|---|---|
| **B2-1** | `MainActivity` 主壳 Compose 化（`MainScreen` + 3 种导航 + `AndroidFragment` 托管 4 Tab） | -2 布局 / -1 菜单 | **极高** | 主壳三模式、底栏玻璃不崩、Tab 切换、AI 球、返回键 |
| **B2-2** | `My` + `Bookshelf`（死码清理 + `Bookshelf1`）转为纯 Composable 接入 `MainScreen` | -9 布局 / -2 菜单 | 中 | 我的页、书架1/2、书架分组/标签、顶部玻璃 |
| **B2-3** | `Homepage` 转为纯 Composable 接入 `MainScreen` | -11 布局 / -1 菜单 | 中 | 首页模块列表、瀑布流、双排榜、书源 Tab |
| **B2-4** | `Explore` 转为纯 Composable 接入 `MainScreen`，清理过渡 `AndroidFragment` | -3 布局 / -1 菜单 | 高 | 发现经典/现代双模式、顶部玻璃、全量回归 |

---

### Task 1 (B2-1): 抽离 `MainActivity` 导航状态与底栏/侧边栏 Compose 主壳

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/MainShellState.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/MainScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`
- Delete: `app/src/main/res/layout/activity_main.xml`, `app/src/main/res/layout/view_navigation_badge.xml`, `app/src/main/res/menu/main_bnv.xml`

**Interfaces:**
- Consumes: `MainViewModel`, `MainBottomNavConfig`, `StableLiquidGlassView`（通过兄弟 `AndroidView` 容器隔离采样）。
- Produces: `MainScreen(...)` 使用 `HorizontalPager` 托管各 Tab（未迁移 Tab 暂用 `AndroidFragment`），替代 `ViewPager2` 与 `activity_main.xml`。

- [ ] **Step 1: 从 `MainActivity.kt` 抽离底栏三模式、红点/徽章数、侧边栏目标卡与书架分组列表为纯 Kotlin `MainShellState`**
  为 `MainShellState` 补写单元测试（Tab 顺序、显隐、默认页定位、侧边栏分组映射）。
  Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew testAppDebugUnitTest --offline`
- [ ] **Step 2: 设计玻璃采样隔离层（兄弟 `FrameLayout` 容纳 `Pager` 内容，另起兄弟 `ComposeView`/`AndroidView` 容纳底栏玻璃）**
  禁止把 `StableLiquidGlassView` 放在同一棵 `ComposeView` 内部去采样父布局。
- [ ] **Step 3: 实现 `MainScreen.kt`（悬浮底栏 / 标准底栏 / 侧边栏 + 搜索按钮 + AI 悬浮球）并用 `AndroidFragment` 挂载现有 5 个主 Fragment**
- [ ] **Step 4: 改造 `MainActivity.kt` 接入 `MainScreen`，处理 `refreshMainTopBars()`、`BookshelfFragment2.back()` 与 `onNewIntent` Tab 切换**
- [ ] **Step 5: 删除 `activity_main.xml`、`view_navigation_badge.xml`、`menu/main_bnv.xml`，跑离线编译 + 全量单测 + 真机三模式强验**
  Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew compileAppDebugKotlin testAppDebugUnitTest --offline`
  Expected: BUILD SUCCESSFUL, 0 failures.
- [ ] **Step 6: Commit**
  `git add` 改动文件并提交 `refactor(main): replace activity_main XML shell with Compose MainScreen`.

---

### Task 2 (B2-2): `My` 与 `Bookshelf` 卸下 `AndroidFragment`，直接挂载 Composable

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/MainScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt`（或降级为纯 StateHolder，逻辑并入 `MyScreen`）
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/BookshelfFragment1.kt`, `BookshelfFragment2.kt`, `BooksFragment.kt`
- Delete: `BooksAdapterGrid.kt`, `BaseBooksAdapter.kt`, `BookCollectionCover.kt`, 以及 9 个书架/我的布局 XML 与 2 个菜单 XML

**Interfaces:**
- Consumes: `MainScreen` Pager 插槽、`MySettingsScreen`、`BookshelfComposeList`/`Grid`。
- Produces: `My` 与 `Bookshelf`（style1/style2）彻底脱离 Fragment 宿主（或保留薄 ViewModel 宿主），直接作为 `MainScreen` 的 `@Composable` 页面。

- [ ] **Step 1: 将 `MyFragment` 状态与菜单动作迁入 `MySettingsScreen`，在 `MainScreen` 替换 `AndroidFragment`**
- [ ] **Step 2: 清理 `BooksFragment` / `BookshelfFragment2` 死分支与 3 个死 Adapter，把书架内容接入 `MainScreen`**
- [ ] **Step 3: 删除对应 9 布局 XML + 2 菜单 XML，跑编译 + 单测**
  Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew compileAppDebugKotlin testAppDebugUnitTest --offline`
  Expected: BUILD SUCCESSFUL, 0 failures.
- [ ] **Step 4: Commit**

---

### Task 3 (B2-3): `Homepage` 迁入 Compose 并接入 `MainScreen`

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/MainScreen.kt`, `HomepageViewModel.kt`
- Delete: `HomepageAdapter.kt`, `HomepageBooksAdapter.kt`, `HomepageGridRankingPagerAdapter.kt`, `HomepageRankingTabAdapter.kt`, `fragment_homepage.xml`, `menu/menu_homepage.xml`, 10 个 `item_homepage_*.xml`

**Interfaces:**
- Consumes: `HomepageViewModel`、`HomepageModuleManageSheet`、`MainScreen` Pager 插槽。
- Produces: 首页纯 Composable 化，卸载 `AndroidFragment`。

- [ ] **Step 1: 为 `HomepageViewModel` 补状态投影与单测**
- [ ] **Step 2: 实现 `HomepageScreen.kt` 并替换 `MainScreen` 中的首页 `AndroidFragment`**
- [ ] **Step 3: 删除 4 个 Adapter、11 个布局 XML 与 `menu/menu_homepage.xml`，跑编译 + 单测**
  Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew compileAppDebugKotlin testAppDebugUnitTest --offline`
  Expected: BUILD SUCCESSFUL, 0 failures.
- [ ] **Step 4: Commit**

---

### Task 4 (B2-4): `Explore` 迁入 Compose 并移除所有主壳过渡 `AndroidFragment`

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreFragment.kt`（或抽离为 `ExploreScreen.kt`）
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt`, `MainScreen.kt`
- Delete: `ExploreAdapter.kt`, `ExploreShowWaterfallAdapter.kt`, `fragment_explore.xml`, `item_find_book.xml`, `item_search_waterfall.xml`, `menu/main_explore.xml`

**Interfaces:**
- Consumes: `DiscoverySuiteHomeScreen.kt`、`ExploreModernListScreen.kt`、`MainScreen`。
- Produces: 发现页经典/现代统一接入 `MainScreen`，主壳再无 `AndroidFragment`（RSS 若已在路线 A 完成且需直挂，可顺带接入）。

- [ ] **Step 1: 迁移 `ExploreAdapter` / `ExploreShowWaterfallAdapter` 至 Compose，解耦 `DiscoverySuiteManageActivity` 预览**
- [ ] **Step 2: 将发现页接入 `MainScreen`，移除 `fragment_explore.xml` 等 3 布局 XML + `menu/main_explore.xml`**
- [ ] **Step 3: 全量编译 + 单测 + 更新 `docs/agent-work-ledger.md` + 跑 `python3 tools/check_work_ledger.py`**
  Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew compileAppDebugKotlin testAppDebugUnitTest --offline && python3 tools/check_work_ledger.py`
  Expected: BUILD SUCCESSFUL, 0 failures, `[PASS]`.
- [ ] **Step 4: Commit**
