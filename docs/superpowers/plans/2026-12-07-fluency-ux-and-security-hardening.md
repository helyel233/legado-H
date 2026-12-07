# legado-H 流畅度、界面修复与低版本/安全加固方案（方案 B，定稿）

> 日期：2026-12-07
> 仓库：`/Users/zego/个人/github/legado-H`
> 约束：`minSdk 21`（不可妥协）、`targetSdk 36`、JDK 17（`/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home`）
> 原则：最小完整改动，复用项目已有工具/扩展，不引入无必要抽象，4 个 Batch 彼此独立、可分批提交验证。

## 1. 已拍板的设计决策

1. **主 `ViewPager2` 离屏缓存**：保持 `MainActivity.kt` `viewPagerMain.offscreenPageLimit = 1`，不以牺牲冷启动与常驻内存换全 Tab 常驻；优先清掉 `onResume` 无条件重绘与主线程 IO/JSON/DB 阻塞。
2. **`RelaySecurity` 低版本边界**：维持公网中继（Public Web Relay）仅支持 Android 6.0+（API 23+），仅补 `@RequiresApi(Build.VERSION_CODES.M)` 与版本守卫清零 Lint，不新增 Android 5.x 软件密钥降级。
3. **`RelayService` `WakeLock` 保活策略**：采用「有限超时（30 分钟）+ 连接活跃/心跳续期」，并在断开与 `onDestroy` 幂等释放；`AiTaskKeepAliveService.kt` 现网已修复，仅清理 `app/lint-baseline.xml` 过期条目。
4. **`MainActivity` 导出收敛**：`AndroidManifest.xml` 中 `MainActivity` 收紧为 `android:exported="false"`，外部统一走 `WelcomeActivity` 与明确声明的导入/分享入口。
5. **外部 Intent 入口防护**：拦截 `file://` 指向应用私有目录（`canonicalPath` 校验），外部文本/URL 上限定为 **1 MB**，超限或命中私有目录时简短 `toast` 提示并直接 `finish()`，补齐边界单测。

## 2. Batch 1：UI 修复

### 2.1 「订阅」页 TopBar 与状态栏重叠

- **根因**：
  - `app/src/main/java/io/legado/app/utils/ViewExtensions.kt:447`：`View.applyStatusBarPadding(withInitialPadding: Boolean = false)` 仅注册了 `setOnApplyWindowInsetsListenerCompat`，从未调用 `ViewCompat.requestApplyInsets(this)`（未 attach 时也未挂 `OnAttachStateChangeListener` 补触发）；且重复调用会二次记录已叠加的 `paddingTop`。
  - `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt:123, 331`：现代模式 `binding.topBar.applyStatusBarPadding` 在 `initModernRssView()`（由 `applyRssMode()` 触发）调用，懒加载或模式切换时易错过首次 WindowInsets 分发导致 `topPadding == 0` 与状态栏重叠。
- **改动**：
  1. 在 `ViewExtensions.kt` 的 `applyStatusBarPadding` 中用 View tag 缓存原始 `paddingTop` 保证幂等；注册 listener 后若 `isAttachedToWindow` 立即调用 `ViewCompat.requestApplyInsets(this)`，否则挂一次性 `OnAttachStateChangeListener` 在 attach 时补触发并移除监听。
  2. 在 `RssFragment.kt` 确认现代/传统模式切换均无状态栏重叠或双倍留白，并顺手抽查同层主 Tab（如 `ExploreFragment`、`BookshelfFragment`）的 TopBar 状态栏适配。

### 2.2 「我的」页「评论抓取」归类调整

- **位置**：
  - `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt:392, 527`：`ConfigTag.COMMENT_CONFIG`（`R.string.review_config_title`）当前位于 `config_category_advanced`。
  - `app/src/main/java/io/legado/app/ui/config/ConfigActivity.kt:195-215`：`breadcrumbOf(configTag)` 第 212 行映射为 `listOf(R.string.config_category_advanced)`。
- **改动**：
  1. 将 `ConfigTag.COMMENT_CONFIG` 移至 `config_category_reading_experience`，**保持 key 为 `ConfigTag.COMMENT_CONFIG` 不变**以兼容 `SettingsSearchIndex`（`verifySubSearchOwners`）。
  2. 同步修改 `ConfigActivity.kt` 的 `breadcrumbOf(ConfigTag.COMMENT_CONFIG)` 为 `listOf(R.string.config_category_reading_experience)`。

## 3. Batch 2：冷启动 / 切回前台 / 切 Tab 毫秒级卡顿优化

- 背景：`app/src/main/java/io/legado/app/data/AppDatabase.kt:123` 开启了 `.allowMainThreadQueries()`。
- **保持 `MainActivity.kt:685` `viewPagerMain.offscreenPageLimit = 1` 不变**。
- 改动项：
  1. `app/src/main/java/io/legado/app/ui/main/MainActivity.kt:531-553`：`refreshMainThemeBackground()` 与 `refreshBottomNavigationConfig()` 已带签名去重，但每次 `onResume()` 仍无条件执行 `scheduleLiquidGlassSampleRefresh()`（invalidate 包含 `viewPagerMain`、`contentContainer` 在内的 6 个视图），且 `bottomBarGlassSignature()` 每次都触发 `ThemeTokenCompiler.compileFromContext(this)`。为 liquid glass 采样刷新加脏标记/签名比对，并避免无变化时的重复 token 编译与整树 invalidate。
  2. `app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt:134-150`：`onResume()` 记录上次应用的布局配置指纹，仅在配置变化时调用 `applyRssSourceLayout()`。
  3. `app/src/main/java/io/legado/app/ui/main/explore/ExploreFragment.kt:3963-4000`：`onResume()` 中 Suite 模式避免主线程无条件同步 `DiscoverySuiteStore.load()` JSON 解析（改脏标记/版本号判断，需重载时切 `Dispatchers.IO` 执行后再更新 UI）；Modern 模式按需调用 `applyDiscoverBookLayout()`。
  4. `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/BookshelfFragment1.kt:236-242`：`onResume()` 仅在相关状态变化时 post `updateTopBarOverlay()`。
  5. `app/src/main/java/io/legado/app/ui/main/homepage/HomepageFragment.kt:308`：`navigateToExplore()` 将主线程同步 `appDb.rssSourceDao.has(sourceUrl)` 移至 `Dispatchers.IO` 查询后再跳转。

## 4. Batch 3：`minSdk 21` `NewApi` 清零（35 处 `NewApi` + 7 处 `InlinedApi`）

逐个修复以下 9 个文件（禁止用 `@SuppressLint("NewApi")` 掩盖真实崩溃风险），随后从 `app/lint-baseline.xml` 精准移除对应的 35 条 `NewApi` 与 7 条 `InlinedApi`（保留其他无关基线条目）：

| # | 文件与行号 | 问题 API / 常量（要求版本） | 兼容策略 |
| --- | --- | --- | --- |
| 1 | `app/src/main/java/io/legado/app/help/config/AdvancedTitleConfig.kt:203-204` | `MatchNamedGroupCollection.get` (API 26) | 已有索引降级 `groups.getOrNull(1/2)`，仅在 `namedGroups?.get(...)` 外补 `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` 守卫 |
| 2 | `app/src/main/java/io/legado/app/ui/config/AppearanceKitActivity.kt:227` | `Context.getColor` (API 23) | 替换为 `ContextCompat.getColor(context, resId)` |
| 3 | `app/src/main/java/io/legado/app/service/AutoTaskService.kt:119, 142, 488` | `getSystemService(AlarmManager::class.java)` (API 23) | 替换为 `ContextCompat.getSystemService(context, AlarmManager::class.java)` |
| 4 | `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt:2398` | `View.setOnScrollChangeListener` (API 23) | 若为 `NestedScrollView` 用 AndroidX 监听；若为普通 `View`，API 23+ 用原生监听，低版本用 `ViewTreeObserver.OnScrollChangedListener`（注意解绑） |
| 5 | `app/src/main/java/io/legado/app/ui/book/read/epub/EpubLoadingOverlay.kt:178-181` | `StaticLayout.Builder` (API 23) | API 23+ 用 `StaticLayout.Builder`，API 21-22 走经典 `StaticLayout(...)` 构造器 |
| 6 | `app/src/main/java/io/legado/app/ui/image/ImageCropActivity.kt:203-215` | `ImageDecoder` + 2 处 `InlinedApi` (`ALLOCATOR_SOFTWARE`) (API 28) | 调用处已判 `SDK_INT >= P` 且有 `BitmapFactory` 降级，给 `decodeBitmapWithImageDecoder` 补 `@RequiresApi(Build.VERSION_CODES.P)` |
| 7 | `app/src/main/java/io/legado/app/service/relay/RelaySecurity.kt:114-123` | `KeyGenParameterSpec.Builder` + 5 处 `InlinedApi` (`KeyProperties.*`) (API 23) | 维持 Android 6.0+ 边界，给 `getOrCreateKey()`（及内部调用链按需）补 `@RequiresApi(Build.VERSION_CODES.M)` 与 `SDK_INT >= M` 守卫 |
| 8 | `app/src/main/java/io/legado/app/service/relay/RelayService.kt:221` | `ConnectivityManager.activeNetwork` (API 23) | API 23+ 用 `activeNetwork` + `getNetworkCapabilities`，API 21-22 降级使用 `activeNetworkInfo?.isConnected == true` |
| 9 | `app/src/main/java/io/legado/app/ui/book/read/SelectionWebSearchDialog.kt:156-157` | `WebResourceError.errorCode` / `description` (API 23) | 仅在 API 23+ 回调中读取（补 `@RequiresApi(Build.VERSION_CODES.M)` 或版本守卫），确保低版本回调可用 |

## 5. Batch 4：安全加固与 `WakelockTimeout` 修复

### 5.1 `AndroidManifest.xml` 与 3 个外部导入入口

1. `app/src/main/AndroidManifest.xml:158` `MainActivity`：收紧为 `android:exported="false"`（已核查仓内仅 `WelcomeActivity` 和同应用桌面小组件 `ReadGoalWidgetProvider`/`ReadRankWidgetProvider` 的 `PendingIntent` 引用，不受影响）。
2. 3 个外部入口 Activity：
   - `app/src/main/java/io/legado/app/ui/association/FileAssociationActivity.kt`（`AndroidManifest.xml:604`）
   - `app/src/main/java/io/legado/app/ui/association/OnLineImportActivity.kt`（`AndroidManifest.xml:579`）
   - `app/src/main/java/io/legado/app/receiver/SharedReceiverActivity.kt`（`AndroidManifest.xml:557`）
   - 加固要求：
     - 抽取共用轻量校验工具：校验外部 `file://` URI 的 `canonicalPath`，拒绝指向应用私有数据目录（`applicationInfo.dataDir` / `filesDir` / `cacheDir` 等）的路径遍历或软链读取。
     - 限制外部传入的 `EXTRA_TEXT` / URL 体积上限为 **1 MB**（`1024 * 1024` 字节/字符量级，按 UTF-8 字节长度或字符上限明确定义并统一）。
     - 命中私有目录或超限时，简短 `toast` 提示并立即 `finish()` 拦截。
     - 为该校验工具补充边界单元测试（私有目录路径、软链/相对路径 `..` 遍历、正常外部路径、超限文本与合法文本）。

### 5.2 `WakelockTimeout` 修复

- `app/src/main/java/io/legado/app/service/relay/RelayService.kt:234`：将无参 `acquire()` 改为「有限超时（30 分钟 `30 * 60 * 1000L`）+ 连接活跃/心跳续期」，并在连接断开、`ACTION_STOP` 与 `onDestroy()` 中幂等释放。
- `app/src/main/java/io/legado/app/service/AiTaskKeepAliveService.kt:55`：现网已带 `30 * 60 * 1000L` 超时，无需改代码，仅从 `app/lint-baseline.xml` 清理对应过期条目。
- 同步从 `app/lint-baseline.xml` 移除全部 2 条 `WakelockTimeout`。

## 6. 验证清单

所有命令统一使用 JDK 17：

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home

# 1. 全量单元测试（含新增边界单测）
./gradlew :app:testAppDebugUnitTest --offline

# 2. Debug Lint（确认 35 NewApi + 7 InlinedApi + 2 WakelockTimeout 清零）
./gradlew :app:lintAppDebug --offline
```
