# XML → Compose 第 1 波（空壳与孤儿 XML 清理）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清理路线 A 第 1 波全部 **18 个** 零业务改动的冗余布局 XML（3 个 0 引用孤儿 XML + 8 个纯 `<ComposeView>` 单标签空壳 + 7 个 `LinearLayout + TitleBar + ComposeView` 壳），统一收口到仓库既有无 XML Compose Activity 范式与 `AppComposeTopBar` / `AppSearchField`。

**Architecture:** 全部 16 个目标 Activity 改为复用仓库既有无 XML 绑定模式（`BaseActivity<ViewBinding>` / `VMBaseActivity<ViewBinding, VM>` + `ViewBinding { composeView }`，参考 `CacheActivity.kt:92-99`），不新增基类。7 个含 XML `TitleBar` 的页面改为在 Compose 根 `Column` 中放置 `AppComposeTopBar`；其中唯一带 `SearchView` 与动态菜单的 `CacheManageActivity` 改用 `AppComposeTopBar` 内置 `AppSearchField` 与 `AppManagementAction` 顶栏动作。

**Tech Stack:** Kotlin, Android Jetpack Compose, ViewBinding, Gradle (`:app:compileAppDebugKotlin`, `:app:testAppDebugUnitTest`), JDK 17 (`--offline`).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`。
- 无 XML Compose Activity 统一采用仓库既有模式：`BaseActivity<ViewBinding>` / `VMBaseActivity<ViewBinding, VM>` + `ViewBinding { composeView }`（参考 `app/src/main/java/io/legado/app/ui/book/cache/CacheActivity.kt:92-99`），不新增基类。
- 严格等价迁移（Q4）：直接复用仓库既有 `AppComposeTopBar`、`AppSearchField`、`AppManagementAction`、`AppManagementMenuAction`、`LegadoComposeTheme`，不借机改版 UI 或改动业务逻辑。
- `CacheManageActivity`（Q5）：将原 `appcompat.widget.SearchView` 替换为 `AppComposeTopBar` 内置 `AppSearchField`（不包 `AndroidView(SearchView)`）。
- 任何 XML 删除前，必须全仓 `grep` 确认零引用；共享 XML（`activity_ai_provider_manage.xml`）必须在其全部宿主迁移完成后再删除。
- 保留原 Activity 的 `BaseActivity` 构造参数（如 `AiChatActivity`、`AiWorldBookManageActivity` 的 `fullScreen = false, imageBg = false`），不得丢失。
- 全面屏设备不可出现状态栏或导航栏遮挡：`AppComposeTopBar` 已内置 `statusBars` 让位；原 Screen 未调用 `navigationBarsPadding()` 的页面需在内容容器补 `.navigationBarsPadding()`，已调用的（如 `RegexTestScreen`）不重复叠加。
- 所有 Gradle 命令必须携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **绝对禁止**回滚或改动工作区中已有的未提交变更（发现页聚合缓存修复、`SourceLoginDialog.kt` 登录态持久化修复、APK 瘦身文档）。

## Review Focus

1. **共享空壳提前删除**：`activity_ai_provider_manage.xml` 同时被 `AiProviderManageActivity` 和 `AiImageProviderManageActivity` 引用；若先删 XML 或漏改其一会立刻导致编译失败（Task 2 强制两处全部改完并 `grep` 零引用后再删）。
2. **`BaseActivity` 构造参数丢失**：`AiChatActivity` 与 `AiWorldBookManageActivity` 显式传入 `fullScreen = false, imageBg = false`；若直接套 `BaseActivity<ViewBinding>()` 默认构造，会破坏壁纸/全屏背景行为（Task 2 显式锁定保留构造参数）。
3. **`CacheManageActivity` 初始搜索词与 S3 容器菜单动态刷新**：通过 `EXTRA_INITIAL_SEARCH_KEY` 进入时必须自动带入搜索框并过滤列表；从 S3 配置页返回 `onResume()` 时必须实时刷新 S3 容器按钮可见性与标题（Task 4 单测 + 状态刷新校验）。
4. **全面屏底部导航栏遮挡或重复留白**：去除 XML `LinearLayout` 壳后，`BookCacheExportScreen`、`CoverHtmlTemplateScreen`、`LibrarySearchScreen`、`SourceRecycleBinScreen`、`YearlyReportScreen` 需补 `navigationBarsPadding()`，而 `RegexTestScreen` 已自带 `navigationBarsPadding()` 不可重复加（Task 3 逐页明确指定）。
5. **壁纸玻璃背景透出**：`CacheManageScreen`、`CoverHtmlTemplateScreen`、`LibrarySearchScreen`、`BookCacheExportScreen` 依赖 `BaseActivity` 透明根视图透出壁纸；外层 `Column` 不得额外铺不透明背景色，否则会阻断 `GlassPanel` 壁纸采样（Task 3 & Task 4 显式要求根 `Column` 保持透明）。

---

### Task 1: 删除 3 个 0 引用孤儿布局 XML

**Files:**
- Delete: `app/src/main/res/layout/activity_config.xml`
- Delete: `app/src/main/res/layout/activity_cover_collection_manage.xml`
- Delete: `app/src/main/res/layout/activity_smart_group_rule.xml`

**Interfaces:**
- Consumes: 无
- Produces: 净减 3 个孤儿布局 XML

- [ ] **Step 1: 全仓核验 3 个孤儿 XML 及其 Binding 类零引用**

Run:
```bash
rg -n "activity_config|ActivityConfigBinding|activity_cover_collection_manage|ActivityCoverCollectionManageBinding|activity_smart_group_rule|ActivitySmartGroupRuleBinding" app/src/
```
Expected: 无任何匹配输出（exit code 1）。

- [ ] **Step 2: 删除 3 个孤儿布局 XML**

删除：
- `app/src/main/res/layout/activity_config.xml`
- `app/src/main/res/layout/activity_cover_collection_manage.xml`
- `app/src/main/res/layout/activity_smart_group_rule.xml`

- [ ] **Step 3: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: 提交**

```bash
git add app/src/main/res/layout/activity_config.xml \
        app/src/main/res/layout/activity_cover_collection_manage.xml \
        app/src/main/res/layout/activity_smart_group_rule.xml
git commit -m "refactor(ui): remove 3 unused orphan activity layout XMLs"
```

---

### Task 2: 清理 8 个纯 `<ComposeView>` 单标签空壳 XML（9 个 Activity）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/ai/AiChatActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AiProviderManageActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AiImageProviderManageActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AiWorldBookManageActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/autoTask/AutoTaskActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/autoTask/AutoTaskDebugActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/autoTask/AutoTaskEditActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfTagManageActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/toc/TocActivity.kt`
- Delete: `app/src/main/res/layout/activity_ai_chat.xml`
- Delete: `app/src/main/res/layout/activity_ai_provider_manage.xml`
- Delete: `app/src/main/res/layout/activity_ai_world_book_manage.xml`
- Delete: `app/src/main/res/layout/activity_auto_task.xml`
- Delete: `app/src/main/res/layout/activity_auto_task_debug.xml`
- Delete: `app/src/main/res/layout/activity_auto_task_edit.xml`
- Delete: `app/src/main/res/layout/activity_bookshelf_tag_manage.xml`
- Delete: `app/src/main/res/layout/activity_chapter_list.xml`

**Interfaces:**
- Consumes: `androidx.viewbinding.ViewBinding`, `androidx.compose.ui.platform.ComposeView`（与 `CacheActivity.kt:92-99` 一致）
- Produces: 9 个无 XML Compose Activity；净减 8 个布局 XML

统一替换模式（适用于本任务全部 9 个 Activity）：
- 将类签名泛型中的 `Activity*Binding` 替换为 `ViewBinding`（导入 `android.view.View`、`androidx.compose.ui.platform.ComposeView`、`androidx.viewbinding.ViewBinding`）。
- 删除 `import io.legado.app.databinding.Activity*Binding` 与 `import io.legado.app.utils.viewbindingdelegate.viewBinding`。
- 将 `override val binding by viewBinding(Activity*Binding::inflate)` 替换为：
  ```kotlin
  private lateinit var composeView: ComposeView
  override val binding: ViewBinding by lazy {
      composeView = ComposeView(this)
      object : ViewBinding {
          override fun getRoot(): View = composeView
      }
  }
  ```
- 将 `onActivityCreated` 中的 `binding.composeRoot` / `binding.composeView` 改为 `composeView`（保留原有 `setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)` 与 `setContent { ... }` 内容逐行不变）。

- [ ] **Step 1: 迁移 9 个 Activity 脱离各自单标签 XML**

逐个修改以下 9 个文件，注意保留所有非 Binding 细节：
1. `AiChatActivity.kt`：必须保留 `BaseActivity<ViewBinding>(fullScreen = false, imageBg = false)`。
2. `AiProviderManageActivity.kt`：`BaseActivity<ViewBinding>()`。
3. `AiImageProviderManageActivity.kt`：`BaseActivity<ViewBinding>()`（与 `AiProviderManageActivity` 共同解除对 `activity_ai_provider_manage.xml` 的引用）。
4. `AiWorldBookManageActivity.kt`：必须保留 `BaseActivity<ViewBinding>(fullScreen = false, imageBg = false)`。
5. `AutoTaskActivity.kt`：`VMBaseActivity<ViewBinding, AutoTaskViewModel>()`。
6. `AutoTaskDebugActivity.kt`：`VMBaseActivity<ViewBinding, AutoTaskDebugViewModel>()`。
7. `AutoTaskEditActivity.kt`：`VMBaseActivity<ViewBinding, AutoTaskEditViewModel>()`。
8. `BookshelfTagManageActivity.kt`：`BaseActivity<ViewBinding>()`。
9. `TocActivity.kt`：`VMBaseActivity<ViewBinding, TocViewModel>(), TxtTocRuleDialog.CallBack`。

- [ ] **Step 2: 全仓核验 8 个空壳 XML 及 Binding 零引用**

Run:
```bash
rg -n "activity_ai_chat|ActivityAiChatBinding|activity_ai_provider_manage|ActivityAiProviderManageBinding|activity_ai_world_book_manage|ActivityAiWorldBookManageBinding|activity_auto_task|ActivityAutoTaskBinding|ActivityAutoTaskDebugBinding|ActivityAutoTaskEditBinding|activity_bookshelf_tag_manage|ActivityBookshelfTagManageBinding|activity_chapter_list|ActivityChapterListBinding" app/src/
```
Expected: 无任何匹配输出（exit code 1）。

- [ ] **Step 3: 删除 8 个空壳布局 XML**

删除上述 8 个 `app/src/main/res/layout/activity_*.xml` 文件。

- [ ] **Step 4: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/main/ai/AiChatActivity.kt \
        app/src/main/java/io/legado/app/ui/config/AiProviderManageActivity.kt \
        app/src/main/java/io/legado/app/ui/config/AiImageProviderManageActivity.kt \
        app/src/main/java/io/legado/app/ui/config/AiWorldBookManageActivity.kt \
        app/src/main/java/io/legado/app/ui/autoTask/AutoTaskActivity.kt \
        app/src/main/java/io/legado/app/ui/autoTask/AutoTaskDebugActivity.kt \
        app/src/main/java/io/legado/app/ui/autoTask/AutoTaskEditActivity.kt \
        app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfTagManageActivity.kt \
        app/src/main/java/io/legado/app/ui/book/toc/TocActivity.kt \
        app/src/main/res/layout/activity_ai_chat.xml \
        app/src/main/res/layout/activity_ai_provider_manage.xml \
        app/src/main/res/layout/activity_ai_world_book_manage.xml \
        app/src/main/res/layout/activity_auto_task.xml \
        app/src/main/res/layout/activity_auto_task_debug.xml \
        app/src/main/res/layout/activity_auto_task_edit.xml \
        app/src/main/res/layout/activity_bookshelf_tag_manage.xml \
        app/src/main/res/layout/activity_chapter_list.xml
git commit -m "refactor(ui): remove 8 pure ComposeView wrapper activity XMLs"
```

---

### Task 3: 迁移 6 个无菜单 `LinearLayout + TitleBar + ComposeView` 页面

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/cache/BookCacheExportActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/coverhtml/CoverHtmlActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/librarysearch/LibrarySearchActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/debug/RegexTestActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/source/recycle/SourceRecycleBinActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/readrecord/YearlyReportActivity.kt`
- Delete: `app/src/main/res/layout/activity_book_cache_export.xml`
- Delete: `app/src/main/res/layout/activity_cover_html.xml`
- Delete: `app/src/main/res/layout/activity_library_search.xml`
- Delete: `app/src/main/res/layout/activity_regex_test.xml`
- Delete: `app/src/main/res/layout/activity_source_recycle_bin.xml`
- Delete: `app/src/main/res/layout/activity_yearly_report.xml`

**Interfaces:**
- Consumes: `io.legado.app.ui.widget.compose.AppComposeTopBar(title: String, onBack: (() -> Unit)? = null, ...)`
- Produces: 6 个无 XML Compose Activity；净减 6 个布局 XML

统一容器结构（根 `Column` 不铺背景色，保证壁纸玻璃可透出）：
```kotlin
composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
composeView.setContent {
    LegadoComposeTheme {
        Column(modifier = Modifier.fillMaxSize()) {
            AppComposeTopBar(
                title = stringResource(R.string.<exact_title_res>),
                onBack = ::finish
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // 仅对原 Screen 未调用 navigationBarsPadding() 的页面加 .navigationBarsPadding()
            ) {
                <ExistingScreen>(...)
            }
        }
    }
}
```

- [ ] **Step 1: 逐页迁移 6 个 Activity**

按以下清单准确迁移（去除 `binding.titleBar.applyWallpaperGlass()` 与 `binding.titleBar.setNavigationOnClickListener`）：
1. `BookCacheExportActivity.kt`：`BaseActivity<ViewBinding>()`，标题 `R.string.book_cache_export_title`，内容 `Box` 加 `.navigationBarsPadding()`。
2. `CoverHtmlActivity.kt`：`BaseActivity<ViewBinding>()`，标题 `R.string.cover_html_template`，内容 `Box` 加 `.navigationBarsPadding()`。
3. `LibrarySearchActivity.kt`：`VMBaseActivity<ViewBinding, LibrarySearchViewModel>()`，标题 `R.string.library_search`，内容 `Box` 加 `.navigationBarsPadding()`（保留 `LibrarySearchScreen` 内既有 `AppSearchField` 与重建索引按钮）。
4. `RegexTestActivity.kt`：`BaseActivity<ViewBinding>()`，标题 `R.string.regex_test`，内容 `Box` **不加** `.navigationBarsPadding()`（`RegexTestScreen.kt:183` 已自带）。
5. `SourceRecycleBinActivity.kt`：`BaseActivity<ViewBinding>()`，标题 `R.string.source_recycle_bin`，内容 `Box` 加 `.navigationBarsPadding()`。
6. `YearlyReportActivity.kt`：`VMBaseActivity<ViewBinding, YearlyReportViewModel>()`，标题 `R.string.yearly_report`，内容 `Box` 加 `.navigationBarsPadding()`。

- [ ] **Step 2: 全仓核验 6 个 XML 及 Binding 零引用**

Run:
```bash
rg -n "activity_book_cache_export|ActivityBookCacheExportBinding|activity_cover_html|ActivityCoverHtmlBinding|activity_library_search|ActivityLibrarySearchBinding|activity_regex_test|ActivityRegexTestBinding|activity_source_recycle_bin|ActivitySourceRecycleBinBinding|activity_yearly_report|ActivityYearlyReportBinding" app/src/
```
Expected: 无任何匹配输出（exit code 1）。

- [ ] **Step 3: 删除 6 个布局 XML**

删除上述 6 个 `app/src/main/res/layout/activity_*.xml` 文件。

- [ ] **Step 4: 离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/book/cache/BookCacheExportActivity.kt \
        app/src/main/java/io/legado/app/ui/config/coverhtml/CoverHtmlActivity.kt \
        app/src/main/java/io/legado/app/ui/main/librarysearch/LibrarySearchActivity.kt \
        app/src/main/java/io/legado/app/ui/debug/RegexTestActivity.kt \
        app/src/main/java/io/legado/app/ui/source/recycle/SourceRecycleBinActivity.kt \
        app/src/main/java/io/legado/app/ui/main/readrecord/YearlyReportActivity.kt \
        app/src/main/res/layout/activity_book_cache_export.xml \
        app/src/main/res/layout/activity_cover_html.xml \
        app/src/main/res/layout/activity_library_search.xml \
        app/src/main/res/layout/activity_regex_test.xml \
        app/src/main/res/layout/activity_source_recycle_bin.xml \
        app/src/main/res/layout/activity_yearly_report.xml
git commit -m "refactor(ui): migrate 6 TitleBar+ComposeView activities to AppComposeTopBar"
```

---

### Task 4: 迁移 `CacheManageActivity`（`TitleBar` + `SearchView` + 动态菜单 → `AppComposeTopBar` + `AppSearchField`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/cache/CacheManageActivity.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/cache/CacheManageFilterTest.kt`
- Delete: `app/src/main/res/layout/activity_cache_manage.xml`

**Interfaces:**
- Consumes: `AppComposeTopBar`, `AppManagementAction`, `AppManagementMenuAction`（内置 `AppSearchField`）
- Produces:
  - `internal fun filterAndSortCacheItems(items: List<CacheBookItem>, searchKey: String, sortMode: CacheManageSortMode): List<CacheBookItem>`（位于 `CacheManageActivity.kt` 同包下，供 Activity 与单测共用）
  - 无 XML `CacheManageActivity`；净减最后 1 个布局 XML

- [ ] **Step 1: 编写失败单测 `CacheManageFilterTest.kt`**

在 `app/src/test/java/io/legado/app/ui/book/cache/CacheManageFilterTest.kt` 编写测试，验证：
1. `filterAndSortCacheItems` 对首尾空格的 `searchKey`（模拟 `EXTRA_INITIAL_SEARCH_KEY` 与 `AppSearchField` 输入）做 `trim()` 且大小写不敏感匹配 `book.name`、`book.author`、`sourceName` 及 `sourceVariants`。
2. `searchKey` 清空后恢复全量条目。
3. `CacheManageSortMode.RECENT`、`LAST_READ`、`NAME` 三种排序结果与原行为一致。

- [ ] **Step 2: 运行单测确认当前失败（未提取 `filterAndSortCacheItems`）**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.cache.CacheManageFilterTest" --offline
```
Expected: FAIL（`Unresolved reference: filterAndSortCacheItems`）。

- [ ] **Step 3: 迁移 `CacheManageActivity.kt` 并实现 `filterAndSortCacheItems`**

在 `app/src/main/java/io/legado/app/ui/book/cache/CacheManageActivity.kt` 中：
1. 改为 `VMBaseActivity<ViewBinding, CacheManageViewModel>()` + `ViewBinding { composeView }`，添加 `composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)`。
2. 新增 Compose 状态驱动顶栏：
   - `private var searchQueryState by mutableStateOf("")`（用于 `AppComposeTopBar.searchQuery` 与 `applyFilters()`；`EXTRA_INITIAL_SEARCH_KEY` 直接写入 `searchQueryState`）。
   - `private var sortModeState by mutableStateOf(CacheManageSortMode.RECENT)`（替代原 `sortMode`）。
   - `private var s3ContainerVisible by mutableStateOf(false)`、`private var s3ContainerLabel by mutableStateOf("")`（由 `refreshCloudContainerState()` 在 `onActivityCreated`、`onResume` 与切换容器后刷新，替代原 `updateContainerMenu()` 与 `invalidateOptionsMenu()`）。
3. 在 `composeView.setContent { LegadoComposeTheme { Column(Modifier.fillMaxSize()) { AppComposeTopBar(...); Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) { CacheManageScreen(...) } } } }` 中配置 `AppComposeTopBar`：
   - `title = getString(R.string.cache_manage_title)`
   - `onBack = ::finish`
   - `searchQuery = searchQueryState`
   - `searchHint = getString(R.string.cache_manage_search_book)`
   - `onSearchChange = ::updateSearchKey`（更新 `searchQueryState = key` 并调用 `applyFilters()`，过滤时使用 `searchQueryState.trim()`，避免输入尾部空格时被强行吃掉）
   - `actions = buildList { ... }`：
     - 排序：`AppManagementAction(text = getString(R.string.cache_manage_sort_current, getString(sortModeState.titleRes)), iconRes = R.drawable.ic_baseline_sort_24, onClick = ::showSortSelector)`
     - S3 容器（仅 `if (s3ContainerVisible)`）：`AppManagementAction(text = s3ContainerLabel.ifBlank { getString(R.string.s3_bucket) }, iconRes = R.drawable.ic_outline_cloud_24, onClick = ::showContainerSelector)`
     - 更多菜单：`AppManagementAction(text = getString(R.string.more_menu), iconRes = R.drawable.ic_more_vert, menuActions = { listOf(AppManagementMenuAction(text = getString(R.string.book_cache_export_title), onClick = { startActivity<BookCacheExportActivity>() })) })`
4. 删除原 `onCompatCreateOptionsMenu`、`onCompatOptionsItemSelected`、`setupSearchView`、`hideSearchActionButtons`、`updateSortButton`、`containerMenuItem`、`sortMenuItem`、`searchMenuItem`、`MENU_*` 常量以及 `SearchView` / `AppCompatR` / `Menu` / `MenuItem` / `applyTint` / `gone` / `primaryTextColor` 等不再使用的导入。
5. 提取 `internal fun filterAndSortCacheItems(items: List<CacheBookItem>, searchKey: String, sortMode: CacheManageSortMode): List<CacheBookItem>`，并在 `applyFilters()` 中调用。

- [ ] **Step 4: 全仓核验 `activity_cache_manage` 零引用并删除 XML**

Run:
```bash
rg -n "activity_cache_manage|ActivityCacheManageBinding" app/src/
```
Expected: 无任何匹配输出（exit code 1）。随后删除 `app/src/main/res/layout/activity_cache_manage.xml`。

- [ ] **Step 5: 运行单测与离线编译验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.cache.CacheManageFilterTest" --offline
```
Expected: `BUILD SUCCESSFUL` 且 `CacheManageFilterTest` 全部通过。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/io/legado/app/ui/book/cache/CacheManageActivity.kt \
        app/src/test/java/io/legado/app/ui/book/cache/CacheManageFilterTest.kt \
        app/src/main/res/layout/activity_cache_manage.xml
git commit -m "refactor(ui): migrate CacheManageActivity to AppComposeTopBar and AppSearchField"
```

---

### Task 5: 第 1 波整体验收与资源清点

**Files:**
- Verify only（无代码改动）

- [ ] **Step 1: 核对布局 XML 净减数量（163 → 145，精确净减 18 个）**

Run:
```bash
find app/src/main/res/layout* -name "*.xml" | wc -l
```
Expected: `145`（相比基线 163 净减 18 个）。

- [ ] **Step 2: 全量编译与单元测试验证**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
```
Expected: `BUILD SUCCESSFUL`，全部既有单测与新增 `CacheManageFilterTest` 通过。

- [ ] **Step 3: 核对工作树干净且未误触其他未提交功能修复**

Run:
```bash
git status -s
```
Expected: 仅保留先前已存在的发现页缓存修复、`SourceLoginDialog.kt` 修复与 APK 瘦身文档（如尚未提交）；第 1 波全部 4 个提交干净落库，无残留未跟踪临时文件。
