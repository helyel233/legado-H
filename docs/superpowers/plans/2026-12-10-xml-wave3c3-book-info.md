# XML → Compose 第 3 波 Batch 3C-3（书籍详情迁移与路线 A 收官）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A 最后一个重型业务页 `XML-W3C3`（`BookInfoActivity` 竖屏与横屏全量 Compose 收口），净减 **2 个布局 XML**（`res/layout/activity_book_info.xml`、`res/layout-land/activity_book_info.xml`）与 **1 个菜单 XML**（`menu/book_info.xml`），并完成路线 A 全量总验收。

**Architecture:** `BookInfoActivity.kt`（3862 行）是全仓体量最大的业务页，按 `@grill-me` Q5 锁定分两步稳妥落地（已核实 `BookInfoManageActivity` 仅存路由 key 字符串 `"activity_book_info_manage"`，并未引用 `activity_book_info.xml`，无需额外改动）：
1. **先抽离纯 Kotlin `BookInfoUiState` + 单元测试**：抽离元数据拼装、`BookInfoComponentConfig` 动态组件列表（用户可自定义顺序、显隐与经典/现代样式）、竖/横屏双栏排版判定、书架态与各书型（本地/网页/有声/漫画）操作矩阵并写单测锁定；
2. **再迁 `BookInfoScreen`（竖屏 + 横屏双布局）**：严格按 `BookInfoComponentConfig` 动态顺序与样式渲染各区块，横屏采用左右双栏布局，完整承接封面/模糊头图/书名作者/来源换源/分组合集/简介折叠展开/目录预览/AI 入口/底部操作条与 `menu/book_info.xml` 全部菜单项，脱离 `ActivityBookInfoBinding` 并删除竖横 2 个布局 XML 与 1 个菜单 XML；
3. **路线 A 全量收官验收与台账闭环**。

**Tech Stack:** Kotlin, Jetpack Compose, Glide (`ImageLoader`), `BookInfoComponentConfig`, `AppComposeTopBar`, `GlassSurfaceCard`, `LegadoComposeTheme`, Gradle (`--offline`, JDK 17).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`，所有 Gradle 命令携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **明确保留（本批不可删除）**：
  - `res/layout/view_book_intro.xml` 与 `res/layout-land/view_book_intro.xml`（经代码核实被豁免项 `VideoPlayerActivity.kt` 共用，**绝对不可删除**）。
- 任何 XML / `menu/*.xml` / Adapter 删除前全仓核验零引用；禁止 `git add -A` / `git add .`。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W3C3` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **`BookInfoComponentConfig` 动态驱动**：`BookInfoScreen` 必须严格读取 `BookInfoComponentConfig.loadStyle()`（经典/现代样式）与 `BookInfoComponentConfig.load()`（组件顺序与显隐），严禁把区块顺序写死。
2. **竖屏 + 横屏双排版**：横屏（`LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE`）采用左侧固定封面与核心操作、右侧独立滚动元数据/简介/目录的双栏布局，避免大屏/平板内容拉宽失真。
3. **3862 行全量业务逻辑零丢弃**：书架增删、换源弹窗、目录跳转、缓存/听书/编辑书籍信息/修改封面/分组/合集/书签/分享/刷新/AI 入口/长按复制书名作者/来源跳转、以及 `ActivityResult` 与 `EventBus` 监听必须全部无损保留。

---

### Task 1: 抽离 `BookInfoUiState` 与 `BookInfoComponentConfig` 布局策略（含单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/info/BookInfoUiState.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/info/BookInfoUiStateTest.kt`

- [ ] **Step 1: 编写失败单测 `BookInfoUiStateTest.kt` 并实现 `BookInfoUiState.kt`**

抽离并单测锁定：
1. 书籍元数据拼装（作者、分组名、最新章节、字数/状态标签、来源展示名）；
2. `BookInfoComponentConfig` 自定义顺序与显隐过滤（隐藏项不渲染、重排顺序严格保留）；
3. 书架态（在架 / 未在架）与本地书 / 网页书 / 有声书 / 漫画书的菜单与操作可见性矩阵；
4. 竖屏单栏 vs 横屏双栏布局模式判定。

- [ ] **Step 2: 跑单测、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.info.BookInfoUiStateTest" --offline
```
显式 `git add` 并提交：`refactor(bookinfo): extract BookInfoUiState and dynamic component layout policy`。

---

### Task 2: 实现 `BookInfoScreen.kt` 并迁移 `BookInfoActivity.kt`（竖屏 + 横屏）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/info/BookInfoScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`
- Delete: `app/src/main/res/layout/activity_book_info.xml`
- Delete: `app/src/main/res/layout-land/activity_book_info.xml`
- Delete: `app/src/main/res/menu/book_info.xml`
- Conditional Delete（全仓核验零引用后）: `BookInfoPageAdapter` / `CatalogAdapter`（若不再被其他类引用）

> **注意**：`res/layout/view_book_intro.xml` 与 `res/layout-land/view_book_intro.xml` 被 `VideoPlayerActivity` 引用，**绝对不可删除**。

- [ ] **Step 1: 实现 `BookInfoScreen.kt`（竖屏 + 横屏双模式 + 动态组件顺序）**

按 `BookInfoComponentConfig` 与书籍详情既有交互完整实现：
- 透明沉浸顶栏 `AppComposeTopBar`（返回、刷新、分享、溢出菜单完整承接 `menu/book_info.xml` 全部动作）
- 头部区：背景高斯模糊封面层 + 清晰封面（点击换封面）+ 书名/作者（点击搜索/长按复制）+ 来源行（点击换源）+ 分组/合集行 + 标签流
- 动态区块列表：严格按 `BookInfoComponentConfig` 顺序与显隐渲染简介（折叠/展开、长按复制）、目录预览与最新章节行（点击进 `TocActivity`）、扩展信息/AI 入口等组件
- 横屏适配：左侧固定封面与核心操作、右侧独立滚动动态区块
- 底部固定操作栏（含 `navigationBarsPadding()`）：加入/移出书架 + 开始阅读

- [ ] **Step 2: 切换 `BookInfoActivity.kt` 为无 XML Compose 并删旧文件**

改为 `VMBaseActivity<ViewBinding, BookInfoViewModel>()` + `ViewBinding { composeView }`，保留全部 `ViewModel` 订阅、对话框、换源、缓存、听书、`ActivityResult` 与 `EventBus` 逻辑。全仓核验 `activity_book_info`、`ActivityBookInfoBinding`、`menu/book_info` 零引用后删除 3 个 XML（并核验清理不再引用的内部 Adapter）。

- [ ] **Step 3: 离线编译、跑全量单测并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
```
显式 `git add` 并提交：`refactor(bookinfo): migrate BookInfoActivity portrait and landscape layouts to Compose`。

---

### Task 3: `XML-W3C3` 验收、路线 A 全量收官盘点与台账更新

- [ ] **Step 1: 核对最终布局 XML 与菜单 XML 数量**

```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: 相比 3C-2 基线精确净减 **2 个布局 XML** + **1 个菜单 XML**；`view_book_intro.xml` 与 `layout-land/view_book_intro.xml` 完好保留（供 `VideoPlayerActivity` 使用）。

- [ ] **Step 2: 全量编译、单测与台账校验**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
```
更新 `docs/agent-work-ledger.md` 中 `XML-W3C3` 状态、commit 列表、路线 A 累计净减统计与 §5 变更日志。
