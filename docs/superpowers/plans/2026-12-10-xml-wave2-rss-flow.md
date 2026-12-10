# XML → Compose 第 2 波（订阅 RSS 全链路收口）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A 第 2 波「订阅（RSS）全链路」的 Compose 收口（保留 `activity_rss_read.xml` 原生 WebView 正文容器），净减 **12 个布局 XML**（5 主布局 + 7 item XML，含横屏 `layout-land/item_rss_article_3.xml`）、**6 个专属菜单 XML** 与 9 个旧 RecyclerView Adapter。

**Architecture:** 按风险从低到高拆成 5 个迁移任务 + 1 个总验收任务：先清已 100% Compose 化的 `RssSourceActivity` 死壳；再迁 `RssSourceDebugActivity` 与 `RssSourceEditActivity`；接着复用 `RssSortScreen.kt` 既有的 Compose 5 样式文章卡片提取共享组件 `RssArticleFeedPane.kt`，替换 `RssArticlesFragment` 及 6 个旧文章 Adapter；最后迁移主 Tab `RssFragment`（同时保留经典宫格 1–3 列与现代顶栏+内嵌文章流/WebView 双模式）。

**Tech Stack:** Kotlin, Android Jetpack Compose, ViewBinding, Room Flow, Glide (`ImageLoader` + `OkHttpModelLoader.sourceOriginOption`), Gradle (`:app:compileAppDebugKotlin`, `:app:testAppDebugUnitTest`), JDK 17 (`--offline`).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`。
- 严格等价迁移（Q4）：复用仓库既有 Compose 组件基座（`LegadoComposeTheme`、`AppManagementScaffold`、`AppComposeTopBar`、`AppSearchField`、`AppRuleTabRow`、`AppRuleTextField`、`AppRuleSwitchRow`、`GlassSurfaceCard`、`AppManagementCard`、`showComposeChoiceListDialog`、`showComposeConfirmDialog`、`showComposeActionListDialog`），不借机改版交互或新增基类。
- 严格保留 `RssArticlesFragment` / 文章流全部 5 种 `articleStyle`（0/1/2/3/4）排版样式及样式 3 的横屏 3 列适配（Q1），统一收口在 `RssArticleFeedPane.kt`，不做样式合并。
- 无 XML Compose Activity 采用仓库既有 `VMBaseActivity<ViewBinding, VM>` + `ViewBinding { composeView }` 范式；无 XML Compose Fragment 采用 `VMBaseFragment<VM>(0)` + `onCreateView` 返回 `ComposeView(requireContext())`。
- **明确保留（本波不可动）**：`activity_rss_read.xml`、`menu/rss_read.xml`（WebView 网页正文，路线 A 豁免）；`menu/source_edit.xml`、`item_source_edit.xml`（被 `BookSourceEditActivity` 共用，留待 3C-1）；`item_text.xml`（被 `BookSourceDebugAdapter` 共用）。
- 任何 XML / `menu/*.xml` / Adapter 删除前，必须全仓 `rg` 确认零引用。
- 所有 Gradle 命令必须携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **绝对禁止**改动或提交工作区既有 `RHINO-WIP`（`modules/rhino/*`、`RhinoEnginePortingTest.kt`）；提交时禁止 `git add -A` / `git add .`，只显式 `git add` 当前 Task 涉及的文件。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W2` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **`RssSourceActivity` 的 Snackbar / 撤销删除锚点**：去掉 `activity_rss_source.xml` 后，`Snackbar.make(binding.root, ...)` 与 `binding.root.undoSnackbar(...)` 仍依赖 `binding.root`（即 `composeView`）已挂载到窗口内容视图，且批量校验进度与撤销删除恢复行为必须保持不变（Task 1 核验）。
2. **`RssSourceDebugActivity` 生命周期回调与分类长按选择**：`onDestroy` 仅在 `isFinishing` 时置空 `viewModel.observe(null)`（旋转重建不得清空新实例回调）；点击分类示例直接触发调试，长按弹出 `showComposeChoiceListDialog` 切换分类并立即调试；`ERROR:` 开头时不可触发调试并自动收起帮助面板（Task 2 核验）。
3. **`RssSourceEditActivity` 表单字段完整映射、自动补全与未保存退出拦截**：4 个 Tab 共 36 个字段（15 基础 + 4 启动 + 7 列表 + 10 WEB_VIEW）与顶部 4 开关 + 2 下拉（`type` / `articleStyle`）的双向映射、`ruleComplete` 补全（`ruleNextPage` 模式 2、`ruleImage` 模式 3、其余默认）、全屏 `CodeEditActivity` 回写到当前焦点字段、以及 `finish()` 未保存修改弹窗拦截（Task 3 单测覆盖）。
4. **订阅文章 5 种 `articleStyle` + 样式 3 横屏适配 + `RssFragment` 现代模式顶部让位**：`RssArticleFeedPane` 在 `RssSortScreen`（自带顶栏）和 `RssFragment` 现代模式（覆盖式顶栏需要 `topContentPadding` + 主底栏让位 + 父级下拉刷新联动 + `gotoTop()`）两处均正常工作，不遮挡内容、不丢已读态差异色、不漏分页去重（Task 4 单测 + 复用校验）。
5. **`RssFragment` 经典 / 现代双模式切换与 WebView 生命周期**：切换 `AppConfig.modernRssPage`、切出 `onPause`/`onDestroyView` 时必须正确销毁/清理 `rssWebView` 与 `WebViewPool.Scope.RSS`；经典模式支持 1/2/3 列切换、`UP_PAGE_LAYOUT` 事件监听、壁纸玻璃与长按菜单（按 `loginUrl` 条件显示登录）；现代模式支持 `singleUrl` 源走传统打开、非 `singleUrl` 网页源内嵌 `WebView` 且不触发无效玻璃采样（Task 5 核验）。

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

### Task 3: 迁移 `RssSourceEditActivity` 至 Compose（含表单状态单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditState.kt`
- Create: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditAdapter.kt`
- Delete: `app/src/main/res/layout/activity_rss_source_edit.xml`

> **注意**：`menu/source_edit.xml` 与 `item_source_edit.xml` 仍被 `BookSourceEditActivity` 引用，本任务**不得删除**它们。

**Interfaces:**
- Consumes: `RssSourceEditViewModel`（`initData`, `save`, `importSource`, `pasteSource`, `clearCookie`, `ruleComplete`, `autoComplete`, `rssSource`）, `CodeEditActivity`, `UrlOptionDialog`, `VariableDialog`, `HandleFileContract`, `QrCodeResult`
- Produces:
  - `RssSourceEditState.fromSource(source: RssSource): RssSourceEditState`
  - `RssSourceEditState.toRssSource(base: RssSource, ruleComplete: (String?, String?, Int) -> String?): RssSource`
  - `RssSourceEditState.insertTextAtFocus(fieldKey: String, insert: String): RssSourceEditState`
  - `RssSourceEditScreen`；无 XML `RssSourceEditActivity`；净减 1 个布局 XML + 1 个 Adapter

- [ ] **Step 1: 编写失败单测 `RssSourceEditStateTest.kt`**

在 `app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt` 编写测试，验证：
1. `fromSource` → `toRssSource` 对全部 4 个 Tab（15 基础 + 4 启动 + 7 列表 + 10 WEB_VIEW）及 4 顶部开关（`enabled`/`singleUrl`/`enabledCookieJar`/`preload`）+ `type` + `articleStyle` 无损往返，且空白字符串归为 `null`（`sourceName`/`sourceUrl`/`sourceIcon` 归为 `""`）。
2. `toRssSource` 对 `ruleNextPage` 传入补全类型 `2`、对 `ruleImage` 传入补全类型 `3`、对 `ruleTitle`/`rulePubDate`/`ruleDescription`/`ruleLink`/`ruleContent` 传入默认类型 `1`。
3. `insertTextAtFocus(fieldKey, text)` 在当前选区位置插入文本并把光标移到插入文本末尾。
4. 修改任意字段后 `toRssSource(...).equal(origin)` 返回 `false`（驱动 `finish()` 未保存弹窗）。

- [ ] **Step 2: 运行单测确认当前失败**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.source.edit.RssSourceEditStateTest" --offline
```
Expected: FAIL（`Unresolved reference: RssSourceEditState`）。

- [ ] **Step 3: 实现 `RssSourceEditState.kt` 与 `RssSourceEditScreen.kt`**

1. `RssSourceEditState.kt`：定义不可变表单状态（含 `fields: Map<String, TextFieldValue>`、4 个顶部布尔值、4 个 WEB_VIEW 布尔值、`type: Int`、`articleStyle: Int`、`selectedTab: Int`、`focusedFieldKey: String?`）及 `fromSource`、`toRssSource`、`insertTextAtFocus`。
2. `RssSourceEditScreen.kt`：
   - 顶栏 `AppComposeTopBar`（标题 `R.string.rss_source_edit`、`onBack`、全屏编辑按钮、保存按钮、溢出菜单完整涵盖 `menu/source_edit.xml` 所有动作：调试、条件登录、设置源变量、清除 Cookie、自动补全勾选、复制、扫码导入、粘贴、分享文本、分享二维码、日志、帮助）。
   - 顶部紧凑控制区：水平滚动的 4 开关芯片（启用 / 单 URL / 自动保存 Cookie / 预加载）+ 2 选择器芯片（分类 `@array/rss_type`、排版样式 `@array/layout_type`，点击弹出 `showComposeChoiceListDialog`）。
   - 4 个 Tab（`AppRuleTabRow`）：基本 / 启动 / 列表 / WEB_VIEW。
   - 表单内容区：`LazyColumn`（含 `imePadding()` + `navigationBarsPadding()`），文本字段使用 `AppRuleTextField`（获焦时回调 `onFieldFocused(key)`），WEB_VIEW 的 4 开关使用 `AppRuleSwitchRow`。
   - 快捷插入工具条（替代 `KeyboardToolPop` 依赖 XML `EditText` 焦点）：提供插入 URL 参数（`UrlOptionDialog`）、选择文件（`selectDoc`）、常用规则帮助（`rssRuleHelp`/`jsHelp`/`regexHelp`）与常用符号快捷插入到 `focusedFieldKey`。

- [ ] **Step 4: 迁移 `RssSourceEditActivity.kt` 到无 XML Compose**

1. 改为 `VMBaseActivity<ViewBinding, RssSourceEditViewModel>()` + `ViewBinding { composeView }`（保留 `VariableDialog.Callback`，移除 `KeyboardToolPop.CallBack`、`globalFocusChangeListener`、`onCompatCreateOptionsMenu`、`onMenuOpened`、`onCompatOptionsItemSelected`）。
2. 全屏 `CodeEditActivity` 入口读取当前 `focusedFieldKey` 对应 `TextFieldValue`，返回 `RESULT_OK` 时直接写回该字段与光标位置（未聚焦任何文本字段时保持原提示 `R.string.please_focus_cursor_on_textbox`）。
3. 保留 `onPostCreate` 首次帮助弹窗、`finish()` 未保存确认弹窗、所有菜单动作与 `VariableDialog` 回调。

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
git add app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditState.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditScreen.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditActivity.kt \
        app/src/main/java/io/legado/app/ui/rss/source/edit/RssSourceEditAdapter.kt \
        app/src/test/java/io/legado/app/ui/rss/source/edit/RssSourceEditStateTest.kt \
        app/src/main/res/layout/activity_rss_source_edit.xml
git commit -m "refactor(rss): migrate RssSourceEditActivity to Compose"
```

---

### Task 4: 提取共享 `RssArticleFeedPane.kt`（严格保留 5 样式 + 横屏）并清理 `RssArticlesFragment` 及 7 个文章 XML

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/rss/article/RssArticleFeedPane.kt`
- Create: `app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesFragment.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/BaseRssArticlesAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter1.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter2.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter3.kt`
- Delete: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter4.kt`
- Delete: `app/src/main/res/layout/fragment_rss_articles.xml`
- Delete: `app/src/main/res/layout/item_rss_article.xml`
- Delete: `app/src/main/res/layout/item_rss_article_1.xml`
- Delete: `app/src/main/res/layout/item_rss_article_2.xml`
- Delete: `app/src/main/res/layout/item_rss_article_3.xml`
- Delete: `app/src/main/res/layout/item_rss_article_4.xml`
- Delete: `app/src/main/res/layout-land/item_rss_article_3.xml`

**Interfaces:**
- Consumes: `Rss.getArticles`, `appDb.rssArticleDao`, `ImageLoader`, `OkHttpModelLoader.sourceOriginOption`, `AppManagementCard`, `WebViewPool.Scope.RSS`
- Produces:
  - `internal fun rssArticleGridColumns(articleStyle: Int, isLandscape: Boolean): Int`（0/1 → 1，2 → 2，3 → 竖屏 2 / 横屏 3，4 → 3）
  - `@Composable fun RssArticleFeedPane(source: RssSource, sortName: String, sortUrl: String, searchKey: String?, articleStyle: Int, isActivePage: Boolean, refreshSignal: Int, palette: AppManagementPalette, onOpenArticle: (RssArticle) -> Unit, modifier: Modifier = Modifier, topContentPadding: Dp = 0.dp, bottomContentPadding: Dp = 0.dp, enablePullToRefresh: Boolean = true, scrollToTopSignal: Int = 0, onRefreshFinished: (() -> Unit)? = null)`
  - 无 XML `RssArticlesFragment`；净减 7 个布局 XML + 6 个旧 Adapter

- [ ] **Step 1: 编写失败单测 `RssArticleLayoutPolicyTest.kt`**

在 `app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt` 验证：
1. `rssArticleGridColumns(articleStyle, isLandscape)` 对 5 种样式与横竖屏的精确映射：
   - style 0（默认图文）→ 1 列（横竖屏均为 1）
   - style 1（大图单列）→ 1 列（横竖屏均为 1）
   - style 2（双列网格）→ 2 列
   - style 3（瀑布/卡片流）→ 竖屏 2 列、横屏 3 列
   - style 4（三列紧凑网格）→ 3 列
   - 越界样式值安全回退为 1 列。

- [ ] **Step 2: 运行单测确认当前失败**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.article.RssArticleLayoutPolicyTest" --offline
```
Expected: FAIL（`Unresolved reference: rssArticleGridColumns`）。

- [ ] **Step 3: 从 `RssSortScreen.kt` 抽出 `RssArticleFeedPane.kt` 并补齐嵌入参数**

1. 将 `RssSortScreen.kt` 中的 `RssArticleFeedController`、`RssArticleFeedPane`、`RssArticleItemCard`、`RssArticleThumbImage`、`RssLoadMoreFooter` 迁入独立文件 `RssArticleFeedPane.kt`（保持同包 `io.legado.app.ui.rss.article`，`RssSortScreen.kt` 直接调用，零重复）。
2. 在 `RssArticleFeedPane` 中增加并实现 `topContentPadding: Dp = 0.dp`、`bottomContentPadding: Dp = 0.dp`、`enablePullToRefresh: Boolean = true`、`scrollToTopSignal: Int = 0`、`onRefreshFinished: (() -> Unit)? = null`，供 `RssArticlesFragment` 与后续 Task 5 `RssFragment` 现代模式直接复用。
3. 核对 5 种 `articleStyle` 卡片渲染（Q1）：0（左文右图）、1（顶部大图+标题日期）、2（2 列网格+占位图）、3（竖 2 / 横 3 卡片流+3 行标题）、4（3 列网格+紧凑图高），全部使用 `rssArticleGridColumns(...)`，并保持已读变灰与 Glide `OkHttpModelLoader.sourceOriginOption` 传源。

- [ ] **Step 4: 将 `RssArticlesFragment.kt` 改为无 XML Compose 宿主**

1. 继承改为 `VMBaseFragment<RssArticlesViewModel>(0)`，移除 `BaseRssArticlesAdapter.CallBack` 与 `FragmentRssArticlesBinding`。
2. `onCreateView` 返回 `ComposeView(requireContext())`（设置 `DisposeOnViewTreeLifecycleDestroyed`），渲染 `LegadoComposeTheme { RssArticleFeedPane(...) }`，响应 `topOverlaySpace`（换算 `Dp` 传给 `topContentPadding`）、`refreshFromParent(onFinished)`（递增 `refreshSignal` 并透传 `onRefreshFinished`）、`gotoTop()`（递增 `scrollToTopSignal`）、`ReadRss.readRss(this, article, activityViewModel.rssSource)`。
3. 保留 `onPause` / `onDestroyView` 对 `WebViewPool.Scope.RSS` 的清理。

- [ ] **Step 5: 核验零引用、删除 7 个 XML 与 6 个旧 Adapter，跑单测与编译**

Run:
```bash
rg -n "fragment_rss_articles|FragmentRssArticlesBinding|item_rss_article|ItemRssArticle|RssArticlesAdapter|BaseRssArticlesAdapter" app/src/
```
Expected: 无任何匹配输出（exit code 1）。随后删除 6 个旧 Adapter 与 7 个 XML 文件。

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.rss.article.RssArticleLayoutPolicyTest" --offline
```
Expected: `BUILD SUCCESSFUL` 且单测全部通过。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/rss/article/RssArticleFeedPane.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesFragment.kt \
        app/src/test/java/io/legado/app/ui/rss/article/RssArticleLayoutPolicyTest.kt \
        app/src/main/java/io/legado/app/ui/rss/article/BaseRssArticlesAdapter.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter1.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter2.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter3.kt \
        app/src/main/java/io/legado/app/ui/rss/article/RssArticlesAdapter4.kt \
        app/src/main/res/layout/fragment_rss_articles.xml \
        app/src/main/res/layout/item_rss_article.xml \
        app/src/main/res/layout/item_rss_article_1.xml \
        app/src/main/res/layout/item_rss_article_2.xml \
        app/src/main/res/layout/item_rss_article_3.xml \
        app/src/main/res/layout/item_rss_article_4.xml \
        app/src/main/res/layout-land/item_rss_article_3.xml
git commit -m "refactor(rss): unify RSS article feed onto Compose and remove 7 article XMLs"
```

---

### Task 5: 迁移订阅主 Tab `RssFragment` 至 Compose（清理 `fragment_rss.xml`、`item_rss.xml` 与 2 个菜单 XML）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt`
- Delete: `app/src/main/java/io/legado/app/ui/main/rss/RssAdapter.kt`
- Delete: `app/src/main/res/layout/fragment_rss.xml`
- Delete: `app/src/main/res/layout/item_rss.xml`
- Delete: `app/src/main/res/menu/main_rss.xml`
- Delete: `app/src/main/res/menu/rss_main_item.xml`
- Optional Delete（若全仓确认零引用）: `app/src/main/java/io/legado/app/ui/rss/article/RssArticlesFragment.kt`、`app/src/main/java/io/legado/app/ui/rss/article/RssArticlesViewModel.kt`

**Interfaces:**
- Consumes: `RssViewModel`, `RssArticleFeedPane`（来自 Task 4）, `AppComposeTopBar`, `AppSearchField`, `GlassSurfaceCard`, `SourceSelectDialog`, `ReadRecordDialog`, `RssFavoritesActivity`, `RssSourceActivity`, `RssSearchActivity`, `RssSortActivity`, `ReadRssActivity`, `ReadRss.readRss`
- Produces: `RssMainScreen`；无 XML `RssFragment`；净减 2 个布局 XML + 2 个菜单 XML + `RssAdapter.kt`

- [ ] **Step 1: 创建 `RssMainScreen.kt`（完整承接经典 + 现代双模式）**

在 `app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt` 实现：
1. **经典模式（`!modernMode`）**：
   - 顶栏 `AppComposeTopBar`（标题 `R.string.rss`、内置 `AppSearchField`、顶部动作：分组筛选弹窗、切换列数 1/2/3、我的收藏、订阅源管理、阅读记录）。
   - `PullToRefreshBox` + `LazyVerticalGrid(columns = GridCells.Fixed(columns))`（底部留出主底栏与导航栏间距，根容器透明不挡壁纸玻璃）：
     - 1 列：左图标（44dp，Glide + `OkHttpModelLoader.sourceOriginOption`，占位/错误图 `R.drawable.image_rss`）+ 右标题（15sp 最多 2 行）+ 右侧更多图标。
     - 2 / 3 列：上图标（40dp）+ 下居中标题（2 列 14sp / 3 列 13sp，最多 3 行）。
     - 卡片使用 `GlassSurfaceCard`（复用壁纸域玻璃与主题描边）。
     - 点击调用 `onOpenSource(source)`；长按或点击更多图标弹出 Compose 操作列表（编辑、置顶、条件登录、删除、禁用）。
2. **现代模式（`modernMode`）**：
   - 顶栏区（含 `statusBarsPadding()`）：源选择器（点击打开 `SourceSelectDialog`）+ 横向订阅源快切条 + 右侧动作（条件搜索、条件登录、收藏星标点击收藏/长按进 `RssFavoritesActivity`、分享、网页源刷新、更多菜单含订阅源管理/收藏/历史/条件切换文章样式/切回经典布局）+ 分类标签行（`currentSorts` 多于 1 个或首项非空时展示）。
   - 内容区（三态互斥）：
     - 规则文章源（`ruleArticles` 非空）：直接嵌入 Task 4 的 `RssArticleFeedPane`（保留分页、下拉刷新、5 样式切换即时生效、已读态与 `gotoTop` 信号，不再走 `childFragmentManager` 事务）。
     - 网页源（`ruleArticles` 为空且 `!singleUrl`）：使用 `AndroidView` 托管原生 `WebView`（保持 `enableJs`、`loadWithOverviewMode`、`useWideViewPort`、`launchRssWithHtml`、底部主底栏让位与 `onRelease`/`onDestroyView` 销毁清理）。
     - 空态 / 加载态：居中 `ListLoadingIndicator` 或 `R.string.rss_source_empty`。

- [ ] **Step 2: 迁移 `RssFragment.kt` 至无 XML Compose**

1. 类声明改为 `class RssFragment : VMBaseFragment<RssViewModel>(0)`（移除 `RssAdapter.CallBack` 与 `FragmentRssBinding`）。
2. 覆写 `onCreateView` 返回 `ComposeView(requireContext())`，通过 `mutableStateOf` 驱动 `RssMainScreen`，完整保留：
   - `AppConfig.modernRssPage` 与 `AppConfig.rssSourceLayout`（含 `EventBus.UP_PAGE_LAYOUT` 监听与 `onResume` 兜底）
   - `AppConfig.modernRssSourceUrl` 记忆选中源
   - `singleUrl` 源走 `openRssLegacy`
   - `switchArticleStyle()` 更新数据库后即时切换 `RssArticleFeedPane` 的 `articleStyle`
   - `gotoTop()` 递增 `scrollToTopSignal`（文章流）或调用 `rssWebView?.scrollTo(0, 0)`（网页源）
   - `onPause` / `onDestroyView` 清理 `rssWebView` 与 `WebViewPool.Scope.RSS`。
3. 删除 `onCompatCreateOptionsMenu`、`onCompatOptionsItemSelected`、`groupsMenuPopup`、`modernRssLayoutChangeListener` 及 XML View 绑定代码。

- [ ] **Step 3: 核验零引用并删除旧文件**

Run:
```bash
rg -n "fragment_rss\b|FragmentRssBinding|item_rss\b|ItemRssBinding|RssAdapter\b|menu\.main_rss|menu\.rss_main_item|RssArticlesFragment|RssArticlesViewModel" app/src/
```
Expected: 除可能残留的注释（如 `RecyclerAdapter.kt:52` 注释）外无任何代码引用。删除：
- `app/src/main/java/io/legado/app/ui/main/rss/RssAdapter.kt`
- `app/src/main/res/layout/fragment_rss.xml`
- `app/src/main/res/layout/item_rss.xml`
- `app/src/main/res/menu/main_rss.xml`
- `app/src/main/res/menu/rss_main_item.xml`
- 若确认 `RssArticlesFragment` / `RssArticlesViewModel` 零引用，一并删除二者。

- [ ] **Step 4: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/main/rss/RssMainScreen.kt \
        app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt \
        app/src/main/java/io/legado/app/ui/main/rss/RssAdapter.kt \
        app/src/main/res/layout/fragment_rss.xml \
        app/src/main/res/layout/item_rss.xml \
        app/src/main/res/menu/main_rss.xml \
        app/src/main/res/menu/rss_main_item.xml
# 若同步删除了 RssArticlesFragment.kt / RssArticlesViewModel.kt，一并 git add
git commit -m "refactor(rss): migrate RssFragment to Compose and remove legacy RSS XMLs"
```

---

### Task 6: 第 2 波整体验收、资源清点与台账收口

**Files:**
- Modify: `docs/agent-work-ledger.md`（更新 `XML-W2` 状态、产物与状态变更日志）

- [ ] **Step 1: 核对布局 XML 与菜单 XML 净减数量**

Run:
```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: `layouts=133`（相比第 1 波基线 145 精确净减 12 个），`menus=54`（相比基线 60 精确净减 6 个），且 `activity_rss_read.xml` 与 `menu/rss_read.xml` 完好保留。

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
