# Legado_Max 近一周更新移植计划（第二波：`MAX-PORT2-W1..W4`）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 `Legado_Max`（2026-12-10 ~ 2026-12-18，HEAD `584ce810d`）中 `legado-H` 尚未覆盖且高价值的 4 项更新按风险递增拆成 4 个独立可回退波次移植落地：WebDAV `.zip` 恢复过滤、书源管理「未加入书架」内置分组、源编辑 Compose 原生规则字段快速定位条、漫画图片缓存合流与队列预取。

**Architecture:** W1–W3 为低风险轻量波次：W1 在 `AppWebDav` 抽纯过滤函数并收紧 `.zip` 后缀；W2 在 `BookSourceDao` 增加 `books.origin` 反查并在 Compose 分组菜单/导出复用同一口径；W3 放弃 Max 的 XML `FieldNavBar`，改为在 `ui/widget/compose/` 新增轻量 Compose 共享组件 `AppFieldQuickJumpBar` 接入 `BookSourceEditScreen` 与 `RssSourceEditScreen`。W4 为独立性能波次：参考 Max `5c2eeba31..da64f6518`（跳过已被 Max `da2d5e3db` 移除的 `MangaPerf` 调试探针），通过 `MangaImagePrefetcher` + `MangaRatios` + `OkHttpStreamFetcher`/`BookHelp` 合流实现去重下载、队列预取与按比例占位，且保留 `F6` 坏图不落盘契约。

**Tech Stack:** Kotlin / AndroidX Room / Jetpack Compose / Glide + OkHttp / JUnit4；参考上游仓 `/Users/zego/个人/github/Legado_Max`（HEAD `584ce810d`）。

**Baseline:** `901e5672a`（`legado-H` `main`，`v3.10.17`）。提交时**严禁 `git add -A` / `git add .`**，每条任务只暂存本条任务 `Files:` 列出的文件。

## Global Constraints

- 编译：`./gradlew :app:compileAppDebugKotlin --offline`（flavor `app`）。
- 收尾全套门禁：`tools/check_settings_mapping.py`、`check_r58_resources.py`、`check_work_ledger.py`、`check_glass_governance.py`、`check_night_key_pairs.py`、`check_ui_layout_tokens.py --strict`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`、`check_file_size.py`，以及全量 `:app:testAppDebugUnitTest --offline`（末轮必报 `tests / failures / errors / skipped` 原始数字）。
- **冻结红线**：严禁修改 `Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`（已核实 W1–W4 均不涉及冻结文件）。
- **文件行数红线**：`ReadMangaActivity.kt` 当前 1,023 行，未在 `tools/file_size_baseline.json` 登记，W4 修改后**必须保持 < 1,200 行**（新增逻辑全部下沉到 `MangaImagePrefetcher.kt` / `MangaRatios.kt`）。
- **UI 契约红线**：W2/W3 新增 Compose 组件必须走现有主题色与 `AppLayoutTokens` / `AppElevationTokens`，不得引入固定 `.height(30..80.dp)` 或硬编码非零阴影，保证 `check_ui_layout_tokens.py --strict` 与 `check_compose_theme_coverage.py` 全绿；W2 新增字符串须同步补齐 `values`、`values-zh`、`values-zh-rHK`、`values-zh-rTW` 四套目录，保证 `check_r58_resources.py` 通过。
- **定位与台账纪律**：引用位置写「文件名 + 符号名」；开工前在 `docs/agent-work-ledger.md` 登记 `MAX-PORT2-W1..W4`，遵循 `docs/harness-test-contract.md` 四角色分离，无独立评审标「待评审」，不得自签「完成」。

## Review Focus

1. **WebDAV 备份文件识别边界**：`backup2026-12-18.zip` 命中，`backup2026-12-18.zip.manifest.json`、`.tmp`、空文件名或非 `backup` 前缀一律排除；大小写不敏感匹配 `.zip` 与否须与 `AppWebDav` 现有命名约定一致（备份生成恒为小写 `.zip`）。
2. **「未加入书架」分组与导出一致性**：书源管理页处于「未加入书架」筛选态时，列表展示与「导出/分享当前列表」必须走同一条 `BookSourceDao` 查询口径；书架新增或删除书籍后，Room 观察 `books` 表自动刷新列表，不出现脏缓存。
3. **源编辑快速定位条的大字号与 Tab 切换同步**：`AppFieldQuickJumpBar` 必须使用 `heightIn(min = AppLayoutTokens.ControlHeightCompact)` 避免大字号裁切；切换 Tab（基础/搜索/发现/详情/目录/正文）时定位条自动刷新为当前 Tab 字段，且点击字段后能准确滚到目标项并避免与 `BookSourceEditScreen` 既有 `JumpFieldRequest` 冲突。
4. **漫画缓存合流不得破坏 F6 坏图不落盘**：`BookHelp.saveImage` 与 `OkHttpStreamFetcher` 合流写盘时，漫画书（`book.isImage`）遇到非合法图片字节（`ImageUtils.isImageBytes` 为假）必须继续拒绝落盘，且单张下载失败或快速滑动切换章节时不得泄漏协程或阻塞队列。
5. **W4 独立回退边界**：W4（漫画缓存合流 + 队列预取 + 按比例占位）必须独立提交；若真机验收发现漫画图加载异常、OOM 或占位抖动，可单独 `git revert` W4，完整保留 W1–W3。

---

### Task 1 (`MAX-PORT2-W1`): WebDAV 恢复列表排除 `.manifest.json`（参考 `ec4cd2ff0`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/AppWebDav.kt`（`getBackupNames` L155、`lastBackUp` L190）
- Create: `app/src/test/java/io/legado/app/help/AppWebDavFilterTest.kt`

**Interfaces:**
- Produces（位于 `app/src/main/java/io/legado/app/help/AppWebDav.kt`）:

```kotlin
internal fun isWebDavBackupArchiveName(name: String): Boolean =
    name.startsWith("backup") && name.endsWith(".zip")
```

- [ ] **Step 1: 先写 `AppWebDavFilterTest.kt`（红测）**

  断言：`isWebDavBackupArchiveName("backup2026-12-18.zip") == true`；`backup2026-12-18.zip.manifest.json`、`backup2026-12-18.json`、`other.zip`、`""` 全部返回 `false`。

- [ ] **Step 2: 跑单测确认失败**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*AppWebDavFilterTest'
  ```

- [ ] **Step 3: 在 `AppWebDav.kt` 实现 `isWebDavBackupArchiveName` 并替换两处过滤条件**

  将 `getBackupNames` 中的 `name.startsWith("backup")` 与 `lastBackUp` 中的 `webDavFile.displayName.startsWith("backup")` 均改为调用 `isWebDavBackupArchiveName(...)`。不触碰 `Restore.kt`。

- [ ] **Step 4: 跑绿单测与编译并提交 `MAX-PORT2-W1`**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*AppWebDavFilterTest'
  ./gradlew :app:compileAppDebugKotlin --offline
  ```

  仅暂存本任务 `Files:` 列表并提交，建议信息：`fix(webdav): exclude manifest files from backup restore list`。

---

### Task 2 (`MAX-PORT2-W2`): 书源管理新增「未加入书架」内置分组（参考 `40aeb2a28`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/data/dao/BookSourceDao.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceViewModel.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt`（若列表查询在 Activity 中分派，动手前 `grep` 核实）
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceScreen.kt`（分组菜单新增「未加入书架」内置项）
- Modify: `app/src/main/res/values/strings.xml`、`values-zh/strings.xml`、`values-zh-rHK/strings.xml`、`values-zh-rTW/strings.xml`（新增 `not_in_bookshelf` 四套文案）
- Create: `app/src/test/java/io/legado/app/ui/book/source/manage/BookSourceNotInBookshelfFilterTest.kt`

**Interfaces:**
- Produces（位于 `BookSourceDao.kt`）:

```kotlin
@Query(
    """select * from book_sources_part
    where bookSourceUrl not in (select origin from books)
    order by customOrder asc"""
)
fun flowNotInBookshelf(): Flow<List<BookSourcePart>>

@get:Query(
    """select * from book_sources
    where bookSourceUrl not in (select origin from books)
    order by customOrder asc"""
)
val allNotInBookshelf: List<BookSource>
```

- [ ] **Step 1: 核对 `BookSourceActivity` / `BookSourceViewModel` / `BookSourceScreen` 现有内置分组分支**

  对照 `enabled_explore` / `disabled_explore` 在列表流、导出/分享 `getBookSources(...)` 与分组下拉菜单的全部引用点，确保「未加入书架」三处口径完全一致。

- [ ] **Step 2: 补齐四语言字符串资源并校验 `check_r58_resources.py`**

  - `values/strings.xml`：`Not in Bookshelf`
  - `values-zh/strings.xml`：`未加入书架`
  - `values-zh-rHK/strings.xml`：`未加入書架`
  - `values-zh-rTW/strings.xml`：`未加入書架`

- [ ] **Step 3: 写红测 + 实现 DAO / ViewModel / Screen 接线**

  在 `BookSourceNotInBookshelfFilterTest.kt` 验证筛选键识别与排除逻辑；实现 `BookSourceDao.flowNotInBookshelf`、`allNotInBookshelf`，在 `BookSourceViewModel.getBookSources` 和列表流分派分支及 `BookSourceScreen` 内置分组列表中接入 `R.string.not_in_bookshelf`。

- [ ] **Step 4: 验证编译、单测与资源门禁并提交 `MAX-PORT2-W2`**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*BookSource*'
  python3 tools/check_r58_resources.py
  python3 tools/check_ui_layout_tokens.py --strict
  ```

  仅暂存本任务 `Files:` 列表并提交，建议信息：`feat(book-source): add not-in-bookshelf built-in filter group`。

---

### Task 3 (`MAX-PORT2-W3`): 书源 & 订阅源编辑页新增 Compose 原生「规则字段快速定位条」（参考 `4e79fff5b` + `070dc36fc`）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/widget/compose/AppFieldQuickJumpBar.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/widget/compose/FieldQuickJumpStateTest.kt`

**Interfaces:**
- Produces（位于 `app/src/main/java/io/legado/app/ui/widget/compose/AppFieldQuickJumpBar.kt`）:

```kotlin
internal data class QuickJumpFieldItem(
    val id: String,
    val label: String,
    val hasValue: Boolean = false
)

@Composable
internal fun AppFieldQuickJumpBar(
    items: List<QuickJumpFieldItem>,
    activeId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
)
```

- [ ] **Step 1: 先写 `FieldQuickJumpStateTest.kt`（红测）**

  验证：当前 Tab 字段列表为空时隐藏定位条；按字段 `id` 计算目标列表索引（含 `TAB_BASE` 顶部附加卡片偏移量，避免错位滚偏）；已填值字段标记 `hasValue = true` 便于区分。

- [ ] **Step 2: 实现 `AppFieldQuickJumpBar.kt`（纯 Compose，严守视觉与大字号契约）**

  - 使用 `LazyRow` + 水平间距 `AppLayoutTokens.CardGap`，每个 Chip 使用 `.heightIn(min = AppLayoutTokens.ControlHeightCompact)`（**禁止**固定 `.height(N.dp)`）；
  - 选中态/未选中态文字与背景色全部取自现有 Compose 主题色（直接规避 Max `070dc36fc` 的未选中白字 bug），不写死 `Color(0x...)` 与非零硬编码阴影；
  - `activeId` 变化时自动 `animateScrollToItem` 让当前激活 Chip 保持可见。

- [ ] **Step 3: 接入 `BookSourceEditScreen.kt` 与 `RssSourceEditScreen.kt`**

  - 在 `AppRuleTabRow` 正下方嵌入 `AppFieldQuickJumpBar`，数据源直接映射当前 `visibleSpecs`（含每个字段当前是否非空的 `hasValue` 提示点）；
  - 点击 Chip 后通过协程 `listState.animateScrollToItem(targetIndex)` 平滑滚动到对应输入项并聚焦，不破坏 `BookSourceEditScreen` 既有 `JumpFieldRequest` 跳转逻辑。

- [ ] **Step 4: 验证编译、单测与 UI 门禁并提交 `MAX-PORT2-W3`**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*FieldQuickJump*' --tests '*BookSourceEdit*' --tests '*RssSourceEdit*'
  python3 tools/check_ui_layout_tokens.py --strict
  python3 tools/check_compose_theme_coverage.py
  ```

  仅暂存本任务 `Files:` 列表并提交，建议信息：`feat(source-edit): add Compose field quick-jump bar for book and RSS editors`。

---

### Task 4 (`MAX-PORT2-W4`): 漫画图片缓存合流 + 队列预取 + 按比例占位（参考 `5c2eeba31` / `7c7e9a037` / `da64f6518`）

> **独立回退边界**：本任务改动面最大且强依赖真机漫画阅读流畅度与内存表现；单独提交，若真机验收发现回归可整笔 `git revert`，不影响 W1–W3。**不移植** Max 已被 `da2d5e3db` 删除的 `MangaPerf.kt` 探针与 debug manifest 测试页。

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/manga/MangaRatios.kt`
- Create: `app/src/main/java/io/legado/app/ui/book/manga/MangaImagePrefetcher.kt`
- Modify: `app/src/main/java/io/legado/app/help/book/BookHelp.kt`（合流缓存查询/写入与单飞去重，**严格保留 F6 漫画坏图不落盘**）
- Modify: `app/src/main/java/io/legado/app/help/glide/OkHttpModelLoader.kt`、`OkHttpStreamFetcher.kt`（漫画图片下载与书籍缓存合流，避免预取后 Glide 重复下载）
- Modify: `app/src/main/java/io/legado/app/model/BookCover.kt`（精简已被合流替代的旧漫画预加载逻辑，保留封面加载不受影响）
- Modify: `app/src/main/java/io/legado/app/ui/book/manga/ReadMangaActivity.kt`（**保持 < 1,200 行**）、`recyclerview/MangaAdapter.kt`、`recyclerview/MangaVH.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/manga/MangaRatiosTest.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/manga/MangaImagePrefetcherTest.kt`

**Interfaces:**
- Produces:
  - `MangaRatios`：有界内存缓存（按图片 URL 记录/查询合法宽高比，非法 `<= 0` 或极端值过滤，防止占位高度异常）。
  - `MangaImagePrefetcher`：绑定生命周期作用域的有界并发预取队列（支持 `enqueue(book, urls)` 去重、切换书籍/销毁时 `cancelAll()`，避免快速滑动被逐帧取消）。

- [ ] **Step 1: 先写纯 JVM 单测 `MangaRatiosTest.kt` 与 `MangaImagePrefetcherTest.kt`（红测）**

  - `MangaRatiosTest`：验证记录/命中、非法宽高（0/负数）忽略、超出容量淘汰不 OOM；
  - `MangaImagePrefetcherTest`：验证重复 URL 去重、并发上限受控、单张下载抛异常不中断队列、`cancelAll()` 后不再触发新任务。

- [ ] **Step 2: 逐文件对照 `Legado_Max` (`5c2eeba31..da64f6518`) 落地实现**

  - 实现 `MangaRatios.kt` 与 `MangaImagePrefetcher.kt`；
  - 对照 `Legado_Max` 合流 `BookHelp.kt` + `OkHttpStreamFetcher.kt` + `OkHttpModelLoader.kt` + `BookCover.kt`，逐行核实**保留 `legado-H` 已有 F6 坏图校验（`ImageUtils.isImageBytes`）与 data URL 跳过二次解密（F2）**；
  - 接线 `ReadMangaActivity.kt`、`MangaAdapter.kt`、`MangaVH.kt`（加载完成后记录真实比例到 `MangaRatios`，二次绑定/占位按比例设高，滑动时通过 `MangaImagePrefetcher` 队列预取，离开页面 `onDestroy` 释放队列）。

- [ ] **Step 3: 编译、单测与行数门禁校验并提交 `MAX-PORT2-W4`**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*Manga*' --tests '*ImageUtilsTest'
  python3 tools/check_file_size.py
  ```

  确认 `ReadMangaActivity.kt < 1200` 行且所有单测绿。仅暂存本任务 `Files:` 列表并提交，建议信息：`perf(manga): merge image download with book cache and add queued prefetcher`。

---

### Task 5: 整体验收与收尾

**Files:**
- Modify: `docs/agent-work-ledger.md`（登记并更新 `MAX-PORT2-W1..W4`）

- [ ] **Step 1: 全量编译、全量单测与仓库全套静态门禁**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline
  python3 tools/check_settings_mapping.py
  python3 tools/check_r58_resources.py
  python3 tools/check_work_ledger.py
  python3 tools/check_glass_governance.py
  python3 tools/check_night_key_pairs.py
  python3 tools/check_ui_layout_tokens.py --strict
  python3 tools/check_ui_component_governance.py
  python3 tools/check_compose_theme_coverage.py
  python3 tools/check_file_size.py
  ```

  末轮全量单测必报原始 `tests / failures / errors / skipped`；所有门禁须返回 0。

- [ ] **Step 2: 真机验收清单**

  1. WebDAV 恢复列表确认只显示 `.zip` 备份包，`.zip.manifest.json` 不再出现；
  2. 书源管理切换「未加入书架」分组，确认列表与导出结果一致，且将某源的书加入书架后该源自动移出列表；
  3. 书源编辑 & 订阅源编辑页点击快速定位条 Chip，确认平滑滚到目标字段、大字号（`1.5x`）与深色模式无裁切/白字；
  4. 打开漫画书快速向下滑动再回翻，确认图片无重复下载闪烁、占位高度无明显跳动、坏图不固化为永久裂图。如未连真机，在台账如实写「待真机验收」。

- [ ] **Step 3: 更新台账并等待独立评审**

  在 `docs/agent-work-ledger.md` 更新 `MAX-PORT2-W1..W4` 的 commit 哈希、单测原始数据与门禁结果，遵循 `docs/harness-test-contract.md` 标「待评审」，严禁自签「完成」。

---

## 交付清单

- [ ] `AppWebDav` 恢复列表与最新备份只认 `.zip`，`AppWebDavFilterTest` 通过。
- [ ] 书源管理「未加入书架」内置分组（DAO + ViewModel + Compose 菜单 + 四语言文案）上线，列表与导出同口径。
- [ ] `BookSourceEditScreen` 与 `RssSourceEditScreen` 接入 Compose 原生 `AppFieldQuickJumpBar`，过 `--strict` 与主题契约门禁。
- [ ] 漫画图片缓存合流 + 队列预取 + 按比例占位落地（独立提交可单独回退，保留 F2/F6 校验，`ReadMangaActivity` < 1,200 行）。
- [ ] 全量编译、全量单测、全套静态门禁与台账校验全绿；冻结文件未动。
