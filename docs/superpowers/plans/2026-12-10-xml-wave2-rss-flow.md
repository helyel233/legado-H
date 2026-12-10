# XML → Compose 第 2 波（订阅 RSS 全链路收口）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A 第 2 波「订阅（RSS）全链路」的 Compose 收口（保留 `activity_rss_read.xml` 原生 WebView 正文容器），净减 **12 个布局 XML**（5 主布局 + 7 item XML，含横屏 `layout-land/item_rss_article_3.xml`）、**6 个专属菜单 XML**、9 个旧 RecyclerView Adapter 以及已无其他调用方的 `RssArticlesFragment` / `RssArticlesViewModel`。

**Architecture:** 按风险从低到高拆成 4 个迁移任务 + 1 个总验收任务（已通过 `@grill-me` 5 项架构决策收口）：
1. 先清已 100% Compose 化的 `RssSourceActivity` 死壳；
2. 迁 `RssSourceDebugActivity` 至 Compose；
3. 迁 `RssSourceEditActivity` 至 Compose，将原常驻顶部的 4 开关 + 2 下拉收纳进「基本」Tab 顶部卡片，并新建可复用的 **`ComposeKeyboardToolBar`**（读取 `keyboardAssistsDao` + 帮助菜单 + 约 30 步轻量级按字段撤销/重做栈，供 3C-1 书源编辑直接复用；不动旧 `KeyboardToolPop`）；
4. 合并文章流与订阅主 Tab：从 `RssSortScreen.kt` 抽出共享 `RssArticleFeedPane.kt`（直接复用既有 5 套 `articleStyle` + 横屏 3 列卡片，保持与独立分类页/搜索页单一真相源），在 `RssFragment` 中直接挂载它——删除 `fragment_rss.xml` 后，经典模式与全部列表/卡片 100% Compose，现代模式顶栏以程序化 `MainTopBarView` 作为兄弟节点覆盖在 Compose 内容层之上（保留实时 RenderNode 列表采样液态玻璃与 `MainActivity.refreshMainTopBars()` 外观套件同步，待 3C-2 与发现/书架统一迁 Compose），一步删除 `RssArticlesFragment`、`RssArticlesViewModel`、6 个文章 Adapter、7 个文章 XML、`RssAdapter` 与 2 个主菜单 XML；
5. 总验收、资源计数核对与台账收口。

**Tech Stack:** Kotlin, Android Jetpack Compose, ViewBinding, Room Flow, Glide (`ImageLoader` + `OkHttpModelLoader.sourceOriginOption`), Gradle (`:app:compileAppDebugKotlin`, `:app:testAppDebugUnitTest`), JDK 17 (`--offline`).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`。
- 严格复用仓库既有 Compose 组件基座（`LegadoComposeTheme`、`AppManagementScaffold`、`AppComposeTopBar`、`AppSearchField`、`AppRuleTabRow`、`AppRuleTextField`、`AppRuleSwitchRow`、`GlassSurfaceCard`、`AppManagementCard`、`showComposeChoiceListDialog`、`showComposeConfirmDialog`、`showComposeActionListDialog`）。
- 严格保留订阅文章全部 5 种 `articleStyle`（0/1/2/3/4）排版样式及样式 3 的横屏 3 列适配，直接复用 `RssSortScreen` 既有 Compose 卡片并统一抽出到 `RssArticleFeedPane.kt`（不做额外像素级返工去拟合旧 XML 细微差异，确保现代订阅页 / 独立分类页 / 订阅搜索页三处完全统一）。
- 无 XML Compose Activity 采用仓库既有 `VMBaseActivity<ViewBinding, VM>` + `ViewBinding { composeView }` 范式；无 XML `RssFragment` 采用 `VMBaseFragment<RssViewModel>(0)` + `onCreateView` 返回程序化根 `FrameLayout`（承载 Compose 内容层 + 现代模式兄弟节点 `MainTopBarView`）。
- **明确保留（本波不可动）**：`activity_rss_read.xml`、`menu/rss_read.xml`（WebView 网页正文，路线 A 豁免）；`menu/source_edit.xml`、`item_source_edit.xml`（被 `BookSourceEditActivity` 共用，留待 3C-1）；`item_text.xml`（被 `BookSourceDebugAdapter` 共用）；`KeyboardToolPop.kt`（被 `BookSourceEditActivity` 与 `CodeEditActivity` 共用）。
- 任何 XML / `menu/*.xml` / Adapter 删除前，必须全仓 `rg` 确认零引用。
- 所有 Gradle 命令必须携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **绝对禁止**改动或提交工作区既有 `RHINO-WIP`（`modules/rhino/*`、`RhinoEnginePortingTest.kt`）；提交时禁止 `git add -A` / `git add .`，只显式 `git add` 当前 Task 涉及的文件。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W2` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **`RssSourceActivity` 的 Snackbar / 撤销删除锚点**：去掉 `activity_rss_source.xml` 后，`Snackbar.make(binding.root, ...)` 与 `binding.root.undoSnackbar(...)` 仍依赖 `binding.root`（即 `composeView`）已挂载到窗口内容视图，且批量校验进度与撤销删除恢复行为必须保持不变（Task 1 核验）。
2. **`RssSourceDebugActivity` 生命周期回调与分类长按选择**：`onDestroy` 仅在 `isFinishing` 时置空 `viewModel.observe(null)`（旋转重建不得清空新实例回调）；点击分类示例直接触发调试，长按弹出 `showComposeChoiceListDialog` 切换分类并立即调试；`ERROR:` 开头时不可触发调试并自动收起帮助面板（Task 2 核验）。
3. **`RssSourceEditActivity` 表单映射、`ComposeKeyboardToolBar` 撤销/重做与未保存拦截**：4 个 Tab 共 36 个字段（15 基础 + 4 启动 + 7 列表 + 10 WEB_VIEW）与收纳进「基本」Tab 顶部的 4 开关 + 2 下拉（`type` / `articleStyle`）双向映射、`ruleComplete` 补全（`ruleNextPage` 模式 2、`ruleImage` 模式 3、其余默认）、`ComposeKeyboardToolBar` 光标插入与按字段撤销/重做栈（上限 30 步）、全屏 `CodeEditActivity` 回写到当前焦点字段、以及 `finish()` 未保存修改弹窗拦截（Task 3 单测覆盖）。
4. **`RssFragment` 现代模式 `MainTopBarView` 兄弟采样与双模式生命周期**：程序化 `MainTopBarView` 必须作为内容容器 `contentHost` 的**兄弟节点**（严禁把祖先容器传给 `setBackdropBlur` 以防 RenderNode 重入崩溃），Web 网页源显示时必须传 `null` 回落实底；`MainActivity.refreshMainTopBars()` 必须仍能遍历到该 `MainTopBarView`；切出 `onPause`/`onDestroyView` 时必须正确销毁 `rssWebView` 与 `WebViewPool.Scope.RSS`；经典模式支持 1/2/3 列切换、`UP_PAGE_LAYOUT` 事件监听、壁纸玻璃与长按菜单（按 `loginUrl` 条件显示登录）；现代模式内嵌 `RssArticleFeedPane` 时正确传递顶部 `topOverlaySpace` 与底部主底栏让位，支持 `switchArticleStyle()` 即时生效与 `gotoTop()`（Task 4 单测 + 复用校验）。

---

### Task 1: 清理 `RssSourceActivity` 死 XML 壳与 3 个废弃菜单 XML

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceActivity.kt`
- Delete: `app/src/main/res/layout/activity_rss_source.xml`
- Delete: `app/src/main/res/menu/rss_source.xml`
- Delete: `app/src/main/res/menu/rss_source_sel.xml`
- Delete: `app/src/main/res/menu/rss_source_item.xml`

**Interfaces:**
- Consumes: 既有 `RssSourceScreen`、`AppManagementScaffold`
- Produces: 无 XML `RssSourceActivity`；净减 1 个布局 XML + 3 个菜单 XML

- [ ] **Step 1: 重构 `RssSourceActivity.kt` 脱离 `ActivityRssSourceBinding` 与旧菜单回调**

在 `RssSourceActivity.kt` 中：
1. 类声明改为 `class RssSourceActivity : VMBaseActivity<ViewBinding, RssSourceViewModel>()`（移除 `MenuItem.OnMenuItemClickListener`、`SelectActionBar.CallBack`）。
2. 将 `override val binding by viewBinding(ActivityRssSourceBinding::inflate)` 替换为仓库标准无 XML 范式：
   ```kotlin
   private lateinit var composeView: ComposeView
   override val binding: ViewBinding by lazy {
       composeView = ComposeView(this)
       object : ViewBinding {
           override fun getRoot(): View = composeView
       }
   }
   ```
3. `initComposeContent()` 直接对 `composeView` 调用 `setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)` 与 `setContent { AppManagementScaffold(...) { RssSourceScreen(...) } }`（删除原先隐藏 `titleBar`/`selectActionBar` 及替换 `recyclerView` 的代码）。
4. 删除死代码：`groupMenu`、`onCompatCreateOptionsMenu`、`onPrepareOptionsMenu`、`onCompatOptionsItemSelected`、`initSelectActionBar`、`onMenuItemClick`、`onClickSelectBarMainAction`、`upGroupMenu`、`upCountView` 及未用导入（保留 `selectAll`、`revertSelection` 供 `AppManagementScaffold` 调用，去掉 `override`）。
5. 确认 `Snackbar.make(binding.root, ...)` 与 `binding.root.undoSnackbar(...)` 保持使用 `binding.root`（即 `composeView`）。

- [ ] **Step 2: 全仓核验 1 个布局 XML 与 3 个菜单 XML 零引用**

Run:
```bash
rg -n "activity_rss_source[^_]|ActivityRssSourceBinding|menu\.rss_source\b|menu\.rss_source_sel|menu\.rss_source_item|rss_source_item" app/src/
```
Expected: 无任何匹配输出（exit code 1）。

- [ ] **Step 3: 删除 4 个 XML 文件**

删除：
- `app/src/main/res/layout/activity_rss_source.xml`
- `app/src/main/res/menu/rss_source.xml`
- `app/src/main/res/menu/rss_source_sel.xml`
- `app/src/main/res/menu/rss_source_item.xml`

- [ ] **Step 4: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/rss/source/manage/RssSourceActivity.kt \
        app/src/main/res/layout/activity_rss_source.xml \
        app/src/main/res/menu/rss_source.xml \
        app/src/main/res/menu/rss_source_sel.xml \
        app/src/main/res/menu/rss_source_item.xml
git commit -m "refactor(rss): drop dead XML shell and legacy menus from RssSourceActivity"
```

---

### Task 2: 迁移 `RssSourceDebugActivity` 至 Compose

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugAdapter.kt`
- Delete: `app/src/main/res/layout/activity_rss_source_debug.xml`
- Delete: `app/src/main/res/menu/rss_source_debug.xml`

**Interfaces:**
- Consumes: `RssSourceDebugModel`（`initData`, `observe`, `startDebug`, `listSrc`, `contentSrc`, `rssSource`）, `AppComposeTopBar`, `AppSearchField`, `TextDialog`, `showComposeChoiceListDialog`
- Produces: `RssSourceDebugScreen`；无 XML `RssSourceDebugActivity`；净减 1 个布局 XML + 1 个菜单 XML + 1 个 Adapter

- [ ] **Step 1: 创建 `RssSourceDebugScreen.kt`**

在 `app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugScreen.kt` 实现 `@Composable internal fun RssSourceDebugScreen(...)`，包含：
- `AppComposeTopBar`：标题 `stringResource(R.string.debug_source)`、`onBack`、右侧更多菜单（`R.string.list_src` → `onShowListSrc`、`R.string.content_src` → `onShowContentSrc`）、内置 `AppSearchField`（支持 `onSearch = onSubmitQuery` 与 `focusRequester`）。
- 辅助面板（当 `helpVisible == true` 时显示在日志列表上方）：保留原 3 组快捷芯片：
  - 调试搜索：`"我的"`、`"系统"`（点击直接提交调试）
  - 调试分类：当前首条分类 `sortChipText`（非 `ERROR:` 开头时点击提交调试，长按触发 `onLongClickSortChip` 弹出分类选择弹窗）
  - 调试内容页：当前输入非空时点击直接以当前输入触发调试
- 调试加载态：顶部居中 `CircularProgressIndicator`（当 `isLoading == true`）。
- 调试日志列表：`LazyColumn`（含 `.navigationBarsPadding()`），每条日志使用可选中文本展示，新增日志时自动滚到底部。

- [ ] **Step 2: 迁移 `RssSourceDebugActivity.kt` 到无 XML Compose**

在 `RssSourceDebugActivity.kt` 中：
1. 改为 `VMBaseActivity<ViewBinding, RssSourceDebugModel>()` + `ViewBinding { composeView }`。
2. 用 `mutableStateListOf<String>()` 保存日志，`mutableStateOf` 管理 `query`、`helpVisible`（初始 `true`，提交后置 `false`）、`isLoading`、`sortChipText`、`sortKinds`。
3. 完整保留 `viewModel.initData(intent.getStringExtra("key"))` 加载分类（首项 `ERROR:` 时追加错误日志并收起帮助面板）、`viewModel.observe { state, msg -> ... }` 生命周期防护、`onDestroy` 仅在 `isFinishing` 时置空 `viewModel.observe(null)`。
4. 删除 `onCompatCreateOptionsMenu`、`onCompatOptionsItemSelected`、`RssSourceDebugAdapter` 及所有 XML View 引用。

- [ ] **Step 3: 核验零引用并删除旧文件**

Run:
```bash
rg -n "activity_rss_source_debug|ActivityRssSourceDebugBinding|RssSourceDebugAdapter|menu\.rss_source_debug" app/src/
```
Expected: 无任何匹配输出（exit code 1）。随后删除 `RssSourceDebugAdapter.kt`、`activity_rss_source_debug.xml`、`menu/rss_source_debug.xml`。

- [ ] **Step 4: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugScreen.kt \
        app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugActivity.kt \
        app/src/main/java/io/legado/app/ui/rss/source/debug/RssSourceDebugAdapter.kt \
        app/src/main/res/layout/activity_rss_source_debug.xml \
        app/src/main/res/menu/rss_source_debug.xml
git commit -m "refactor(rss): migrate RssSourceDebugActivity to Compose"
```

---

### Task 3: 迁移 `RssSourceEditActivity` 至 Compose + 公共 `ComposeKeyboardToolBar`（含状态与撤销栈单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/widget/compose/ComposeKeyboardToolBar.kt`
- Create: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditState.kt`
- Create: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditAdapter.kt`
- Delete: `app/src/main/res/layout/activity_rss_source_edit.xml`

> **注意**：`menu/source_edit.xml`、`item_source_edit.xml` 与 `KeyboardToolPop.kt` 仍被 `BookSourceEditActivity` / `CodeEditActivity` 引用，本任务**不得删除或修改**它们。

**Interfaces:**
- Consumes: `RssSourceEditViewModel`（`initData`, `save`, `importSource`, `pasteSource`, `clearCookie`, `ruleComplete`, `autoComplete`, `rssSource`）, `appDb.keyboardAssistsDao`, `CodeEditActivity`, `UrlOptionDialog`, `VariableDialog`, `HandleFileContract`, `QrCodeResult`
- Produces:
  - `ComposeTextUndoStack`（纯 Kotlin 轻量按字段撤销/重做栈，上限 30 步，`record`/`undo`/`redo`/`canUndo`/`canRedo`）与 `@Composable fun ComposeKeyboardToolBar(...)`（IME 贴合快捷符号条 + 帮助菜单 + 撤销/重做按钮，供本波及 3C-1 `BookSourceEditActivity` 复用）
  - `RssSourceEditState.fromSource(source: RssSource): RssSourceEditState`
  - `RssSourceEditState.toRssSource(base: RssSource, ruleComplete: (String?, String?, Int) -> String?): RssSource`
  - `RssSourceEditState.updateField(fieldKey: String, value: TextFieldValue): RssSourceEditState`
  - `RssSourceEditState.insertTextAtFocus(fieldKey: String, insert: String): RssSourceEditState`
  - `RssSourceEditState.undoFocused(): RssSourceEditState` / `redoFocused(): RssSourceEditState`
  - `RssSourceEditScreen`；无 XML `RssSourceEditActivity`；净减 1 个布局 XML + 1 个 Adapter

- [ ] **Step 1: 编写失败单测 `RssSourceEditStateTest.kt`**

在 `app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt` 编写测试，验证：
1. `fromSource` → `toRssSource` 对全部 4 个 Tab（15 基础 + 4 启动 + 7 列表 + 10 WEB_VIEW）及 4 个基本配置开关（`enabled`/`singleUrl`/`enabledCookieJar`/`preload`）+ `type` + `articleStyle` 无损往返，且空白字符串归为 `null`（`sourceName`/`sourceUrl`/`sourceIcon` 归为 `""`）。
2. `toRssSource` 对 `ruleNextPage` 传入补全类型 `2`、对 `ruleImage` 传入补全类型 `3`、对 `ruleTitle`/`rulePubDate`/`ruleDescription`/`ruleLink`/`ruleContent` 传入默认类型 `1`。
3. `insertTextAtFocus(fieldKey, text)` 在当前选区位置插入文本并把光标移到插入文本末尾。
4. 按字段撤销/重做栈（`updateField` / `insertTextAtFocus` → `undoFocused` → `redoFocused`）：
   - 连续修改后可逐步撤销、再逐步重做；
   - 撤销后写入新内容会清空 redo 栈；
   - 超过 30 步上限时自动淘汰最早记录，不无限增长；
   - 切换不同字段时各自维护独立历史互不串扰。
5. 修改任意字段后 `toRssSource(...).equal(origin)` 返回 `false`（驱动 `finish()` 未保存弹窗）。

- [ ] **Step 2: 运行单测确认当前失败**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.source.edit.RssSourceEditStateTest" --offline
```
Expected: FAIL（`Unresolved reference: RssSourceEditState`）。

- [ ] **Step 3: 实现 `ComposeKeyboardToolBar.kt`、`RssSourceEditState.kt` 与 `RssSourceEditScreen.kt`**

1. `ComposeKeyboardToolBar.kt`：
   - 定义纯 Kotlin 不可变 `ComposeTextUndoStack(maxDepth: Int = 30)`，支持按 `fieldKey` 记录 `TextFieldValue` 历史、撤销与重做。
   - 定义 `@Composable fun ComposeKeyboardToolBar(assists: List<KeyboardAssist>, canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, onInsertText: (String) -> Unit, onShowHelpActions: () -> Unit, modifier: Modifier = Modifier)`：
     - 贴合 `imePadding()` + `navigationBarsPadding()`，仅在输入法弹出或聚焦文本字段时展示；
     - 左侧固定撤销、重做、帮助（触发 `helpActions` 弹窗：URL 参数 / 规则帮助 / JS 帮助 / 正则帮助 / 选文件），右侧 `LazyRow` 渲染从 `appDb.keyboardAssistsDao.flowByType(0)` 读取的用户快捷符号芯片。
2. `RssSourceEditState.kt`：定义不可变表单状态（含 `fields: Map<String, TextFieldValue>`、`undoStack: ComposeTextUndoStack`、4 个基本开关、4 个 WEB_VIEW 开关、`type: Int`、`articleStyle: Int`、`selectedTab: Int`、`focusedFieldKey: String?`）及 `fromSource`、`toRssSource`、`updateField`、`insertTextAtFocus`、`undoFocused`、`redoFocused`。
3. `RssSourceEditScreen.kt`：
   - 顶栏 `AppComposeTopBar`（标题 `R.string.rss_source_edit`、`onBack`、全屏编辑按钮、保存按钮、溢出菜单完整涵盖 `menu/source_edit.xml` 所有动作：调试、条件登录、设置源变量、清除 Cookie、自动补全勾选、复制、扫码导入、粘贴、分享文本、分享二维码、日志、帮助）。
   - 4 个 Tab（`AppRuleTabRow`）：基本 / 启动 / 列表 / WEB_VIEW（直接紧贴顶栏，不再在 Tab 上方常驻 90dp 开关/下拉区）。
   - **「基本」Tab 顶部配置卡片**（`@grill-me` Q5 收口）：在 Tab 0 列表最顶部放入紧凑卡片，包含 4 个开关（启用 / 单 URL / 自动保存 Cookie / 预加载）与 2 个下拉选择行（分类 `@array/rss_type`、排版样式 `@array/layout_type`，点击弹出 `showComposeChoiceListDialog`），下方紧接 15 个基本文本字段；切到其余 3 个 Tab 时全屏留给规则与 JS 编辑。
   - 表单内容区：`LazyColumn`，文本字段使用 `AppRuleTextField`（获焦时回调 `onFieldFocused(key)`），WEB_VIEW 的 4 开关使用 `AppRuleSwitchRow`。
   - 底部贴合 `ComposeKeyboardToolBar`（消费 `appDb.keyboardAssistsDao.flowByType(0)`）。

- [ ] **Step 4: 迁移 `RssSourceEditActivity.kt` 到无 XML Compose**

1. 改为 `VMBaseActivity<ViewBinding, RssSourceEditViewModel>()` + `ViewBinding { composeView }`（保留 `VariableDialog.Callback`，移除 `KeyboardToolPop.CallBack`、`globalFocusChangeListener`、`onCompatCreateOptionsMenu`、`onMenuOpened`、`onCompatOptionsItemSelected`）。
2. 全屏 `CodeEditActivity` 入口读取当前 `focusedFieldKey` 对应 `TextFieldValue`，返回 `RESULT_OK` 时通过 `updateField` 写回该字段与光标位置（可被撤销栈记录；未聚焦任何文本字段时保持原提示 `R.string.please_focus_cursor_on_textbox`）。
3. 保留 `onPostCreate` 首次帮助弹窗、`finish()` 未保存确认弹窗、所有菜单动作、`UrlOptionDialog`、`selectDoc`、`helpActions` 与 `VariableDialog` 回调。

- [ ] **Step 5: 核验零引用、删除旧文件并跑单测与编译**

Run:
```bash
rg -n "activity_rss_source_edit|ActivityRssSourceEditBinding|RssSourceEditAdapter" app/src/
```
Expected: 无任何匹配输出（exit code 1）。删除 `RssSourceEditAdapter.kt` 与 `activity_rss_source_edit.xml`。

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.source.edit.RssSourceEditStateTest" --offline
```
Expected: `BUILD SUCCESSFUL` 且单测全部通过。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/widget/compose/ComposeKeyboardToolBar.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditState.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditScreen.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditActivity.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditAdapter.kt \
        app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt \
        app/src/main/res/layout/activity_rss_source_edit.xml
git commit -m "refactor(rss): migrate RssSourceEditActivity to Compose with reusable keyboard toolbar"
```

---

### Task 4: 提取共享 `RssArticleFeedPane.kt` 并一步迁移 `RssFragment`（直接删除 `RssArticlesFragment` + 9 个 XML + 2 个菜单 + 7 个 Adapter）

> 本任务合并了原 Task 4 与 Task 5（`@grill-me` Q1 / Q2 / Q4 收口）：不再为 `RssArticlesFragment` 写过渡 Compose 壳；`RssFragment` 经典模式与文章流全部 Compose 化，现代模式顶栏保留程序化 `MainTopBarView` 作为内容层的兄弟节点以维持实时 RenderNode 列表采样液态玻璃与 `MainActivity.refreshMainTopBars()` 同步。

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/article/RssArticleFeedPane.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesFragment.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesViewModel.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/BaseRssArticlesAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter1.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter2.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter3.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter4.kt`
- Delete: `app/src/main/java/io/legado/app/ui/main/rss/RssAdapter.kt`
- Delete: `app/src/main/res/layout/fragment_rss_articles.xml`
- Delete: `app/src/main/res/layout/item_rss_article.xml`
- Delete: `app/src/main/res/layout/item_rss_article_1.xml`
- Delete: `app/src/main/res/layout/item_rss_article_2.xml`
- Delete: `app/src/main/res/layout/item_rss_article_3.xml`
- Delete: `app/src/main/res/layout/item_rss_article_4.xml`
- Delete: `app/src/main/res/layout-land/item_rss_article_3.xml`
- Delete: `app/src/main/res/layout/fragment_rss.xml`
- Delete: `app/src/main/res/layout/item_rss.xml`
- Delete: `app/src/main/res/menu/main_rss.xml`
- Delete: `app/src/main/res/menu/rss_main_item.xml`

**Interfaces:**
- Consumes: `RssViewModel`, `Rss.getArticles`, `appDb.rssArticleDao`, `MainTopBarView`, `AppComposeTopBar`, `AppSearchField`, `GlassSurfaceCard`, `SourceSelectDialog`, `ReadRecordDialog`, `RssFavoritesActivity`, `RssSourceActivity`, `RssSearchActivity`, `RssSortActivity`, `ReadRssActivity`, `ReadRss.readRss`, `WebViewPool.Scope.RSS`
- Produces:
  - `internal fun rssArticleGridColumns(articleStyle: Int, isLandscape: Boolean): Int`（0/1 → 1，2 → 2，3 → 竖屏 2 / 横屏 3，4 → 3）
  - `@Composable fun RssArticleFeedPane(...)`（从 `RssSortScreen.kt` 抽出，增加 `topContentPadding`、`bottomContentPadding`、`enablePullToRefresh`、`scrollToTopSignal`、`onRefreshFinished`）
  - `RssMainScreen`（经典模式 1/2/3 列宫格 + 现代模式规则文章流 / 网页源 WebView / 空态）
  - 无 XML `RssFragment`；本步净减 9 个布局 XML + 2 个菜单 XML + 7 个 Adapter + `RssArticlesFragment` / `RssArticlesViewModel`

- [ ] **Step 1: 编写失败单测 `RssArticleLayoutPolicyTest.kt`**

在 `app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt` 验证：
1. `rssArticleGridColumns(articleStyle, isLandscape)` 对 5 种样式与横竖屏的精确映射：
   - style 0 → 1 列（横竖屏均为 1）
   - style 1 → 1 列（横竖屏均为 1）
   - style 2 → 2 列
   - style 3 → 竖屏 2 列、横屏 3 列
   - style 4 → 3 列
   - 越界样式值安全回退为 1 列。

- [ ] **Step 2: 运行单测确认当前失败**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.article.RssArticleLayoutPolicyTest" --offline
```
Expected: FAIL（`Unresolved reference: rssArticleGridColumns`）。

- [ ] **Step 3: 从 `RssSortScreen.kt` 抽出 `RssArticleFeedPane.kt` 并补齐嵌入参数**

1. 将 `RssSortScreen.kt` 中的 `RssArticleFeedController`、`RssArticleFeedPane`、`RssArticleItemCard`、`RssArticleThumbImage`、`RssLoadMoreFooter` 迁入独立文件 `RssArticleFeedPane.kt`（保持同包 `io.legado.app.ui.rss.article`，`RssSortScreen.kt` 与 `RssSearchActivity.kt` 零改动兼容）。
2. 直接复用现有 `RssArticleItemCard` 的 5 套排版实现（`@grill-me` Q4），使用 `rssArticleGridColumns(articleStyle, isLandscape)` 统一列数逻辑；新增 `topContentPadding: Dp = 0.dp`、`bottomContentPadding: Dp = 0.dp`、`enablePullToRefresh: Boolean = true`、`scrollToTopSignal: Int = 0`、`onRefreshFinished: (() -> Unit)? = null` 参数。

- [ ] **Step 4: 创建 `RssMainScreen.kt` 与迁移 `RssFragment.kt`（保留现代模式程序化 `MainTopBarView` 兄弟采样）**

1. **`RssFragment.kt` 视图结构（无 XML，`VMBaseFragment<RssViewModel>(0)`）**：
   - `onCreateView` 创建程序化根 `FrameLayout(requireContext())`，仅包含 2 个直接兄弟子节点：
     - 子节点 0：`contentComposeView = ComposeView(requireContext())`（`MATCH_PARENT x MATCH_PARENT`），承载经典模式全页以及现代模式的文章流 / `WebView` / 空态 / 加载态；
     - 子节点 1：`modernTopBar = MainTopBarView(requireContext())`（`MATCH_PARENT x WRAP_CONTENT`，`Gravity.TOP`，仅 `usingModernRss == true` 时 `isVisible = true`）。
   - **实时液态玻璃与外观套件同步**：
     - 现代模式下当显示规则文章流时调用 `modernTopBar.setBackdropBlur(contentComposeView)`（`contentComposeView` 与 `modernTopBar` 互为兄弟节点，严禁传根 `FrameLayout` 避免 RenderNode 重入）；切到 Web 网页源、空态或经典模式时传 `null` 解绑；
     - `modernTopBar` 留在视图树中，因此 `MainActivity.refreshMainTopBars()` 自动生效；
     - 监听 `modernTopBar` 高度变化（`setOnHeightChangedListener` + `doOnLayout`），把实测 `topOverlaySpacePx` 同步给 Compose 状态，驱动 `RssArticleFeedPane(topContentPadding = ...)` 与内嵌 `WebView` 的顶部 padding，不遮挡内容。
   - 保留全部业务逻辑：`AppConfig.modernRssPage` / `AppConfig.rssSourceLayout` / `EventBus.UP_PAGE_LAYOUT` / `AppConfig.modernRssSourceUrl` / `singleUrl` 走 `openRssLegacy` / `switchArticleStyle()` 更新库后立即刷新 `articleStyle` / `favoriteCurrentSource()` / `gotoTop()` / `onPause` & `onDestroyView` 销毁 `rssWebView` 与 `WebViewPool.Scope.RSS`。
   - 移除 `sortHostViewModel`（`RssSortViewModel` 仅旧 `RssArticlesFragment` 读取，现已直接透传 `selectedRssSource` 与 `sort` 给 `RssArticleFeedPane`）、移除 `onCompatCreateOptionsMenu`、`onCompatOptionsItemSelected`、`groupsMenuPopup`、`FragmentRssBinding`、`RssAdapter.CallBack`。
2. **`RssMainScreen.kt`**：
   - **经典模式（`!modernMode`）**：
     - 顶栏 `AppComposeTopBar`（标题 `R.string.rss`、内置 `AppSearchField`、分组筛选弹窗、切换列数 1/2/3、我的收藏、订阅源管理、阅读记录）。
     - `PullToRefreshBox` + `LazyVerticalGrid(columns = GridCells.Fixed(columns))`（底部留出主底栏与导航栏间距，背景透明不挡壁纸玻璃）：1 列横排（44dp 图标 + 最多 2 行标题 + 更多图标），2/3 列竖排（40dp 图标 + 居中最多 3 行标题），卡片使用 `GlassSurfaceCard`；点击打开源，长按或更多弹出 Compose 操作列表（编辑、置顶、条件登录、删除、禁用）。
   - **现代模式内容层（`modernMode`）**（顶栏由兄弟 `modernTopBar` 覆盖在上方，内容区按 `topOverlayPaddingDp` 让位）：
     - 规则文章源（`ruleArticles` 非空）：直接嵌入 `RssArticleFeedPane`（传 `topContentPadding = topOverlayPaddingDp`、`bottomContentPadding = mainBottomBarPadding`、`enablePullToRefresh = true`、`scrollToTopSignal`、`refreshSignal`）。
     - 网页源（`ruleArticles` 为空且 `!singleUrl`）：使用 `AndroidView` 托管 `rssWebView`（同步顶部 `topOverlaySpacePx` 与底部主底栏让位，保持 `enableJs`、`loadWithOverviewMode`、`useWideViewPort`、`launchRssWithHtml`）。
     - 空态 / 加载态：居中 `ListLoadingIndicator` 或 `R.string.rss_source_empty`。

- [ ] **Step 5: 核验零引用、删除旧文件并跑单测与编译**

Run:
```bash
rg -n "fragment_rss\b|FragmentRssBinding|item_rss\b|ItemRssBinding|RssAdapter\b|menu\.main_rss|menu\.rss_main_item|fragment_rss_articles|FragmentRssArticlesBinding|item_rss_article|ItemRssArticle|RssArticlesAdapter|BaseRssArticlesAdapter|RssArticlesFragment|RssArticlesViewModel" app/src/
```
Expected: 除注释（如 `RecyclerAdapter.kt` 注释）外无任何代码引用。删除本 Task `Delete:` 列表中的全部 20 个文件（2 个 Fragment/VM + 7 个 Adapter + 9 个布局 XML + 2 个菜单 XML）。

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.article.RssArticleLayoutPolicyTest" --offline
```
Expected: `BUILD SUCCESSFUL` 且单测全部通过。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/rss/article/RssArticleFeedPane.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt \
        app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt \
        app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt \
        app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesFragment.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesViewModel.kt \
        app/src/main/java/io/legado/app/ui/rss/article/BaseRssArticlesAdapter.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter1.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter2.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter3.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter4.kt \
        app/src/main/java/io/legado/app/ui/main/rss/RssAdapter.kt \
        app/src/main/res/layout/fragment_rss_articles.xml \
        app/src/main/res/layout/item_rss_article.xml \
        app/src/main/res/layout/item_rss_article_1.xml \
        app/src/main/res/layout/item_rss_article_2.xml \
        app/src/main/res/layout/item_rss_article_3.xml \
        app/src/main/res/layout/item_rss_article_4.xml \
        app/src/main/res/layout-land/item_rss_article_3.xml \
        app/src/main/res/layout/fragment_rss.xml \
        app/src/main/res/layout/item_rss.xml \
        app/src/main/res/menu/main_rss.xml \
        app/src/main/res/menu/rss_main_item.xml
git commit -m "refactor(rss): unify RSS article feed and migrate RssFragment to Compose"
```

---

### Task 5: 第 2 波整体验收、资源清点与台账收口

**Files:**
- Modify: `docs/agent-work-ledger.md`（更新 `XML-W2` 状态、产物与状态变更日志）

- [ ] **Step 1: 核对布局 XML 与菜单 XML 净减数量**

Run:
```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: `layouts=133`（相比第 1 波基线 145 精确净减 12 个），`menus=54`（相比基线 60 精确净减 6 个），且 `activity_rss_read.xml`、`menu/rss_read.xml`、`menu/source_edit.xml`、`item_source_edit.xml`、`KeyboardToolPop.kt` 完好保留。

- [ ] **Step 2: 全量离线编译与单元测试验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
```
Expected: `BUILD SUCCESSFUL`，全部既有单测及新增 `RssSourceEditStateTest`、`RssArticleLayoutPolicyTest` 零失败。

- [ ] **Step 3: 更新工作台账并跑机器校验**

在 `docs/agent-work-ledger.md` 中将 `XML-W2` 推进至 `待评审`（或 `完成`），填写全部 commit hash、净减数量与测试结论，追加 §5 状态变更日志，然后运行：
```bash
python3 tools/check_work_ledger.py
git status -s
```
Expected: `[PASS]`，且未误触 `RHINO-WIP` 三个未提交文件。
