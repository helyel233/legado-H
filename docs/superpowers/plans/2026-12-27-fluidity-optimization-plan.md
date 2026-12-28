# legado-H 使用流畅度无损优化实施计划（方案 A：Wave 1–4）

> **For agentic workers:** 按波次（Wave 1 → Wave 4）逐任务实施；每步用 `- [ ]` 追踪。遵循本仓库 `AGENTS.md` 角色分工（运动员 ≠ 裁判）：实施方交付生产代码、`:app:compileAppDebugKotlin` 与全部 Python 静态门禁；JVM 单测运行、APK 打包与 Git 提交由独立测试/评审方或用户二次确认后执行。

**Goal:** 在 100% 保持 3.15.0 视觉观感与 6 个核心冻结文件零改动的前提下，分 4 波系统消除封面滑屏磁盘扫盘风暴、弹窗毛玻璃主线程 CPU 软模糊、主背景与探索玻璃主线程读盘、全仓非冻结 UI 主线程同步查库，并补齐 Baseline Profile 预编译旅程与性能防回退门禁。

**Architecture:** Wave 1 抽取纯 JVM 节流与内存索引策略治理 `CoverThumbnailCache`、`BookCoverImage`、`CoverImageView` 与 `CoverMemoryCache`；Wave 2 拆分非阻塞 `prepareContentGlassBackdrop`（API 33+ 走 GPU 模糊并带防未模糊直画守卫，API < 33 后台 `Dispatchers.Default` 软模糊立即回填）与 `MainThemeBackgroundMetaCache`（冷启后台预热 + 组合期零 `stat()` + `onResume` 异步覆写校验）；Wave 3 对全仓非冻结 UI 实施单波主线程 `appDb.*` 异步迁移并扩展 `tools/check_ui_perf_hotspots.py`；Wave 4 在独立 `:baselineprofile` 模块补齐 Tab/发现/搜索/书情/阅读翻页 AOT 轨迹。

**Tech Stack:** Kotlin `2.3.10`、Jetpack Compose BOM `2025.10.00`、AndroidX ProfileInstaller / Macrobenchmark、Glide、Room `2.7.1`、Python 3 静态门禁脚本。

**Spec:** `docs/superpowers/specs/2026-12-27-fluidity-optimization-design.md`（含 Q1–Q7 拍板结论与盲审修订）

---

## Global Constraints

- **6 个冻结文件严禁修改**（`git diff` 必须为 0 行）：`app/src/main/java/io/legado/app/help/storage/Restore.kt`、`app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewDialog.kt`、`app/src/main/java/io/legado/app/model/ReadBook.kt`、`app/src/main/java/io/legado/app/ui/book/read/ReadBookActivity.kt`、`app/src/main/java/io/legado/app/ui/book/read/epub/EpubDirectWebLayer.kt`、`app/src/main/java/io/legado/app/ui/book/read/page/provider/TextChapterLayout.kt`。
- **严禁触碰 `.dsh/dsh-memory/`**。
- **文件行数基线红线**（`tools/file_size_baseline.json`，只减不增）：`MainActivity.kt ≤ 1848`、`BookInfoActivity.kt ≤ 1566`、`ExploreFragment.kt ≤ 3624`、`ReadAloudPlayerPanel.kt ≤ 1629`、`ReadMenu.kt ≤ 1302`、`ReadAloudConfigDialog.kt ≤ 1478`。
- **视觉与 E-Ink 红线**：3.15.0 视觉观感 100% 无损（不做滑屏降画质）；保持 E-Ink `0ms` 动画、实底高对比边框、禁止玻璃/模糊采样；毛玻璃弹窗异步模糊完成前与完成后均不可闪纯色实底。
- **Q1–Q7 锁死边界**：Q1 异步软模糊立即回填无淡入；Q2 EPUB 保留 `PixelCopy` 仅剥离 CPU 软模糊；Q3 `App.onCreate` 后台预热壁纸元信息、未命中先显纯底色等 IO 一次性渲染；Q4 `CoverImageView` 未命中索引走带版本号的异步 IO 查缩略图；Q5 Wave 3 全仓非冻结 UI 拉网清主线程查库；Q6 Wave 3 单波交付，贴线大文件/高风险同步返回点用 `// perf-token-ignore: <原因>` 豁免；Q7 Baseline Profile 纳入进书情 → 阅读 → 翻页。
- **台账与静态门禁**：开工前登记 `docs/agent-work-ledger.md`，交付前通过 `:app:compileAppDebugKotlin` 及全部相关静态门禁（`check_ui_perf_hotspots.py --strict`、`check_glass_governance.py`、`check_ui_component_governance.py`、`check_visual_tokens.py --strict`、`check_ui_layout_tokens.py --baseline`、`check_file_size.py`、`check_work_ledger.py`）。

---

## Review Focus

1. **API 33+ 惰性 AGSL 首帧失败防锐利原图直画**：当 `RowGlassLiquidRenderer` 在首次 `draw(canvas)` 编译着色器失败或落入软件 Canvas 时，传入的未模糊 `raw` 位图绝不可被 `canvas.drawBitmap` 直接画到弹窗背后；必须跳过底图走半透壳层并只触发一次后台软模糊接管（由 **Task 3** 断言覆盖）。
2. **弹窗秒开秒关时的异步位图竞态与二次回收崩溃**：在 `Dispatchers.Default` 软模糊尚未完成前关闭弹窗并触发 `onDispose`/`onDestroyView`，后台任务结束后必须立即丢弃并回收产物，绝不可向已销毁 drawable 调用 `updateBackdrop` 或在绘制期间 `recycle()` 正在引用的位图（由 **Task 3 & Task 4** 断言覆盖）。
3. **`CoverImageView` 列表快速复用防异步缩略图串图**：同一 `CoverImageView` 在 10ms 内连续被绑定到书 A → 书 B 时，书 A 的异步缩略图查询较晚返回必须因 `loadGeneration` 不匹配被丢弃，不可覆盖书 B 的封面（由 **Task 2** 断言覆盖）。
4. **缩略图文件外部删除或 `trimIfNeeded` 清理后的内存索引脏命中**：`CoverThumbnailCache` 内存索引记录了某 key 对应的文件，但文件随后被系统清缓存或 `trimIfNeeded` 删除时，必须失效对应索引并安全回退原图加载，不可永久卡死在默认封面（由 **Task 1 & Task 2** 断言覆盖）。
5. **同路径覆盖/裁剪自定义壁纸后的刷新与动图切换**：用户替换同名壁纸文件或将静态图换成 GIF/WebP 后返回主界面，`MainActivity.onResume` 的后台元信息校验必须检出 `(fileLength, fileLastModified, animated)` 变化并递增 `mainBackgroundVersion`，同时 `ComposeThemeImageLayer` 不再在组合期做主线程 `stat()`（由 **Task 5** 断言覆盖）。

---

## 文件架构总览

| Wave | Task | 新增文件 | 修改文件 | 建议独立测试方补充/运行的测试 |
|---|---|---|---|---|
| **Wave 1** | Task 1 | `help/CoverThumbnailTrimGate.kt` | `help/CoverThumbnailCache.kt`、`help/CoverMemoryCache.kt`、`App.kt` | `CoverThumbnailTrimGateTest.kt`、`CoverThumbnailCacheIndexTest.kt` |
| **Wave 1** | Task 2 | — | `ui/widget/compose/BookCoverImage.kt`、`ui/widget/image/CoverImageView.kt`、`ui/main/bookshelf/compose/BookListCardComponents.kt` | `BookCoverImageHelperTest.kt`、`CoverImageViewLoadGenTest.kt` |
| **Wave 2** | Task 3 | `ui/glass/ContentGlassPipelinePolicy.kt` | `ui/glass/GlassLiquidBackdropDrawable.kt`、`ui/glass/ContentBackdropHost.kt`、`help/UiPerfMetrics.kt` | `ContentGlassPipelinePolicyTest.kt` |
| **Wave 2** | Task 4 | — | `ui/book/read/ReaderSelectionShareCoordinator.kt`、`ui/book/info/BookInfoActivity.kt`、`ui/book/audio/AudioPlayActivity.kt`、`ui/widget/compose/AppSurfaceShell.kt`、`ui/book/read/config/ReaderComposeComponents.kt`、`ui/book/read/config/MoreConfigDialog.kt` | `ContentGlassLifecycleTest.kt` |
| **Wave 2** | Task 5 | — | `ui/main/MainThemeBackgroundLayer.kt`、`ui/widget/compose/ComposeThemeImageLayer.kt`、`ui/main/MainActivity.kt`、`ui/main/explore/ExploreGlassBackdrop.kt`、`App.kt` | `MainThemeBackgroundMetaCacheTest.kt` |
| **Wave 3** | Task 6 | `ui/book/read/ReadAloudPanelSnapshotLoader.kt`（抽离辅助防破 `ReadAloudPlayerPanel` 1629L 基线） | 全仓非冻结 UI 实测主线程 `appDb.*` 文件（详见 Task 6 逐符号清单） | 既有单测回归 + 定向异步加载单测 |
| **Wave 3** | Task 7 | — | `tools/check_ui_perf_hotspots.py` | `tools/test_check_ui_perf_hotspots.py` |
| **Wave 4** | Task 8 | — | `baselineprofile/src/main/kotlin/io/legado/app/baselineprofile/BaselineProfileGenerator.kt` | 真机/API 33 root 模拟器采集（命令附后） |

---

## Wave 1：封面与列表滑屏管线无损加速

### Task 1: `CoverThumbnailCache` 清理节流、内存存在性索引与 `CoverMemoryCache` 内存分级回收

**Files:**
- Create: `app/src/main/java/io/legado/app/help/CoverThumbnailTrimGate.kt`
- Modify: `app/src/main/java/io/legado/app/help/CoverThumbnailCache.kt`
- Modify: `app/src/main/java/io/legado/app/help/CoverMemoryCache.kt`
- Modify: `app/src/main/java/io/legado/app/App.kt`
- Test (测试方): `app/src/test/java/io/legado/app/help/CoverThumbnailTrimGateTest.kt`

**Interfaces:**
- Consumes: `CoverThumbnailPolicy.selectForRemoval`（`CoverThumbnailPolicy.kt`）、`MemoryTrimTier`（`App.kt`）
- Produces:
  - `internal class CoverThumbnailTrimGate(minIntervalMs: Long = 60_000L, minWritesBetweenTrims: Int = 24, clockMs: () -> Long = System::currentTimeMillis)`：提供 `fun tryAcquireAfterWrite(): Boolean`、`fun release(didRun: Boolean)`、`fun reset()`
  - `CoverThumbnailCache.peekExisting(key: String?): File?`（纯内存查表，命中返回已缓存 `File`，未探明或已知不存在返回 `null`）
  - `CoverThumbnailCache.isKnownMissing(key: String?): Boolean`（纯内存判负缓存）
  - `CoverThumbnailCache.existingOnIo(context: Context, key: String?): File?`（`suspend fun`，先查内存索引；miss 时在 `Dispatchers.IO` 查盘并回填正/负索引）
  - `CoverThumbnailCache.invalidateKey(key: String?)` 与 `CoverThumbnailCache.clearMemoryIndex()`
  - `CoverMemoryCache.trimMemory(aggressive: Boolean)`

- [ ] **Step 1: 创建纯 JVM 策略 `CoverThumbnailTrimGate.kt`（零 Android import）**
  - 文件：`app/src/main/java/io/legado/app/help/CoverThumbnailTrimGate.kt`
  - 使用 `AtomicBoolean` 单飞守卫 + `AtomicInteger` 写计数 + `AtomicLong` 上次完成时间：每次写入递增计数，仅当 `!running` 且 `(writes >= minWritesBetweenTrims && now - lastTrimAtMs >= minIntervalMs)` 或 `(lastTrimAtMs == 0L && writes >= minWritesBetweenTrims)` 时原子抢占返回 `true`；`release(didRun)` 在 `didRun == true` 时重置写计数并更新 `lastTrimAtMs`，始终清 `running`。

- [ ] **Step 2: 改造 `CoverThumbnailCache.kt` 接入索引与节流门控**
  - 在 `CoverThumbnailCache`（`app/src/main/java/io/legado/app/help/CoverThumbnailCache.kt`）中：
    1. 新增有界内存索引（`ConcurrentHashMap<String, CacheEntry>`，`MAX_INDEX_ENTRIES = 1024`，超限时清理一半或清空重建，用 `sealed interface CacheEntry { data class Present(val file: File); data object Missing }` 区分正/负缓存）。
    2. 新增 `peekExisting(key: String?): File?`、`isKnownMissing(key: String?): Boolean`、`suspend fun existingOnIo(context: Context, key: String?): File?`、`invalidateKey(key: String?)`、`clearMemoryIndex()`。
    3. 既有 `existing(context, key)` 复用同一索引逻辑（先查索引，若 `Present` 直接返回；miss 时执行原 `listOf("png", "jpg")` 查盘并写回 `Present`/`Missing`）。
    4. `saveBitmap` 成功写盘后立即向索引写入 `CacheEntry.Present(target)`；将原无条件 `trimIfNeeded(target.parentFile)` 改为 `if (trimGate.tryAcquireAfterWrite()) { try { trimIfNeeded(target.parentFile); trimGate.release(true) } catch (t: Throwable) { trimGate.release(false); throw t } }`。
    5. `trimIfNeeded` 删除文件后同步剔除索引中 `Present` 指向已删文件名的条目（覆盖 Review Focus #4）。

- [ ] **Step 3: 扩展 `CoverMemoryCache.kt` 并接入 `App.onTrimMemory`**
  - 在 `CoverMemoryCache`（`app/src/main/java/io/legado/app/help/CoverMemoryCache.kt`）新增 `fun trimMemory(aggressive: Boolean)`：`aggressive == true` 调 `cache.evictAll()`，否则调 `cache.trimToSize(MAX_CACHE_BYTES / 2)`（**严禁**对被逐出 Bitmap 调 `recycle()`）。
  - 在 `App.onTrimMemory`（`app/src/main/java/io/legado/app/App.kt::onTrimMemory`）中按已有 `tier` 调用 `CoverMemoryCache.trimMemory(aggressive = tier == MemoryTrimTier.AGGRESSIVE)`；当 `tier == MemoryTrimTier.AGGRESSIVE` 时同时调用 `CoverThumbnailCache.clearMemoryIndex()`。

- [ ] **Step 4: [测试方] 补充纯 JVM 单测规范 `CoverThumbnailTrimGateTest`**
  - 断言用例：`writes < 24` 返回 `false`；达到 `24` 首次放行返回 `true`；并发重入在未 `release` 前返回 `false`；`release(true)` 后在 `60_000ms` 窗口内即便再写 24 次仍返回 `false`；时钟推进 `>= 60_000ms` 且写满阈值后再次放行；`CoverThumbnailCache` 索引在 `invalidateKey` / 文件被 `trimIfNeeded` 删除后不再返回脏命中（Review Focus #4）。

---

### Task 2: `BookCoverImage`、`CoverImageView` 与 `BookListCardComponents` 滑屏热路径减负

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/BookCoverImage.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/image/CoverImageView.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookListCardComponents.kt`
- Test (测试方): `app/src/test/java/io/legado/app/ui/widget/image/CoverImageViewLoadGenTest.kt`

**Interfaces:**
- Consumes: `CoverThumbnailCache.peekExisting` / `isKnownMissing` / `existingOnIo` / `invalidateKey`（Task 1）、`LocalLegadoTokens`（`AppUiTokens.kt`）
- Produces: 无新增跨模块公共 API；`BookCoverImage` 与 `CoverImageView.load` 保持全部现有参数与默认行为兼容。

- [ ] **Step 1: 改造 `BookCoverImage.kt` 去除主线程磁盘探针与冗余组合分配**
  - 在 `BookCoverImage`（`app/src/main/java/io/legado/app/ui/widget/compose/BookCoverImage.kt::BookCoverImage`）中：
    1. 将 `LaunchedEffect` 中主线程调用的 `CoverThumbnailCache.existing(context, thumbKey)` + 紧接着的 `withContext(Dispatchers.IO) { decodeCoverThumbFile(thumbFile) }` 合并为单次 IO 路径：先 `CoverThumbnailCache.peekExisting(thumbKey)`，若非空则一次 `withContext(Dispatchers.IO)` 解码；否则若 `!CoverThumbnailCache.isKnownMissing(thumbKey)` 则在同一 `withContext(Dispatchers.IO)` 块内完成 `existingOnIo` + `decodeCoverThumbFile`；若文件实际不存在或解码失败且 `!thumbFile.exists()`，调用 `CoverThumbnailCache.invalidateKey(thumbKey)` 后回退 Glide（覆盖 Review Focus #4）。
    2. `themeSignature` 改为优先读 `LocalLegadoTokens.current?.paletteSignature ?: rememberThemeUiPalette().signature`，减少每张封面卡各自订阅主题 State。
    3. 预分配按 `CoverImageView.CoverStyle` 映射的只读 `RoundedCornerShape` 表（`private val COVER_STYLE_SHAPES`），替代每次重组 `RoundedCornerShape(style.radiusDp.dp)`。
    4. 将 `val activeBitmap = bitmap.takeIf { !it.isRecycled } ?: defaultBitmap` 的 `.asImageBitmap()` 用 `val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }` 缓存。

- [ ] **Step 2: 改造 `CoverImageView.kt` 按 Q4 实现带版本号守卫的异步缩略图查询**
  - 在 `CoverImageView`（`app/src/main/java/io/legado/app/ui/widget/image/CoverImageView.kt::load`）中：
    1. 维护递增字段 `private var loadGeneration: Long = 0L`（每次进入 `load(...)` 或 `onDetachedFromWindow()` 时递增取消旧请求）。
    2. 在 `useThumb` 分支：先调用 `CoverThumbnailCache.peekExisting(thumbKey)`；命中直接走 `ImageLoader.load(context, thumbFile)`；若 `CoverThumbnailCache.isKnownMissing(thumbKey)` 直接走原 `path` Glide 加载；若两者均未命中（冷启首次），立即绑定占位图 `BookCover.defaultDrawable`，在后台 IO 协程查询 `CoverThumbnailCache.existingOnIo(appCtx, thumbKey)` 后切回主线程校验 `isAttachedToWindow && loadGeneration == requestGen`，校验通过再执行原 Glide 构建链（覆盖 Review Focus #3）。

- [ ] **Step 3: 清理 `BookListCardComponents.kt` 每卡形状重复分配**
  - 在 `BookListCardSurface`（`app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookListCardComponents.kt::BookListCardSurface`）中，将 `RoundedCornerShape(if (rounded) palette.panelRadius else metrics.cornerRadius)` 用 `remember(rounded, palette.panelRadius, metrics.cornerRadius)` 缓存。

- [ ] **Step 4: Wave 1 阶段编译与静态门禁校验**
  - 运行：`./gradlew :app:compileAppDebugKotlin` → Expected: `BUILD SUCCESSFUL`
  - 运行：`python3 tools/check_file_size.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --baseline && python3 tools/check_ui_perf_hotspots.py --strict` → Expected: 全部 0 违规。

- [ ] **Step 5: [测试方] 补充 `CoverImageViewLoadGenTest` 断言**
  - 断言连续两次绑定不同封面路径触发递增 `loadGeneration` 时，早先异步缩略图回调返回后被丢弃、不覆盖最新绑定（Review Focus #3）。

---

## Wave 2：毛玻璃弹窗无损异步/GPU 加速 + 主背景与探索玻璃零主线程读盘

### Task 3: `ContentGlassPipelinePolicy`、`GlassLiquidBackdropDrawable` 防直画守卫与 `ContentBackdropHost` 非阻塞准备入口

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/glass/ContentGlassPipelinePolicy.kt`
- Modify: `app/src/main/java/io/legado/app/ui/glass/GlassLiquidBackdropDrawable.kt`
- Modify: `app/src/main/java/io/legado/app/ui/glass/ContentBackdropHost.kt`
- Modify: `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`
- Test (测试方): `app/src/test/java/io/legado/app/ui/glass/ContentGlassPipelinePolicyTest.kt`

**Interfaces:**
- Consumes: `GlassMaterialPreset`、`ExploreGlassBackdrop.exploreSoftwareBlurRadius`、`UiPerfMetrics.record`
- Produces:
  - `internal enum class ContentGlassPipelineMode { GPU_LIQUID, ASYNC_SOFTWARE_BLUR, SKIP }`
  - `internal object ContentGlassPipelinePolicy`：`fun selectMode(sdkInt: Int, blurDp: Float, softwareBlurRadius: Int): ContentGlassPipelineMode`、`fun computeGpuBlurSigmaPx(blurDp: Float, density: Float): Float`
  - `internal const val CONTENT_BACKDROP_RAW_BLUR_SENTINEL = Int.MAX_VALUE`
  - `ContentBackdropHost.captureRawContentBackdrop(gravity: BackdropCropGravity = BackdropCropGravity.BOTTOM, targetWidth: Int, targetHeight: Int): Bitmap? = null`（带默认实现的接口方法，不破坏冻结 `ReadBookActivity.kt`）
  - `internal fun captureRawViewBackdrop(source: View, gravity: BackdropCropGravity, targetWidth: Int, targetHeight: Int): Bitmap?`
  - `internal class ContentGlassBackdropHandle(val drawable: Drawable, val isFrosted: Boolean, private val pendingRaw: Bitmap?, private val blurRadius: Int, private val glassDrawable: GlassLiquidBackdropDrawable?, private val mode: ContentGlassPipelineMode)`：提供 `suspend fun completeBlurIfNeeded()`、`fun requestFallbackBlur(scope: CoroutineScope)`、`fun release()`
  - `internal fun prepareContentGlassBackdrop(...): ContentGlassBackdropHandle?`（零主线程 `stackBlurSoftware`）
  - `UiPerfMetrics.METRIC_CONTENT_GLASS_BUILD = "content_glass_build_ms"`

- [ ] **Step 1: 创建纯 JVM 策略 `ContentGlassPipelinePolicy.kt`（零 Android import）**
  - 文件：`app/src/main/java/io/legado/app/ui/glass/ContentGlassPipelinePolicy.kt`
  - `selectMode(sdkInt, blurDp, softwareBlurRadius)`：当 `blurDp <= 0f || softwareBlurRadius <= 0` 返回 `SKIP`（严格遵守 `blurDp == 0` 早退）；当 `sdkInt >= 33`（`TIRAMISU`）返回 `GPU_LIQUID`；否则返回 `ASYNC_SOFTWARE_BLUR`。
  - `computeGpuBlurSigmaPx(blurDp, density)`：返回 `(blurDp * density).coerceAtLeast(0f)`（不使用 `.coerceAtLeast(1f)` 避免 `blurDp == 0` 误模糊）。

- [ ] **Step 2: 增强 `GlassLiquidBackdropDrawable.kt` 区分预模糊底图与惰性 AGSL 失败回退**
  - 在 `GlassLiquidBackdropDrawable`（`app/src/main/java/io/legado/app/ui/glass/GlassLiquidBackdropDrawable.kt`）中：
    1. 构造新增可选参数 `private var backdropIsPreBlurred: Boolean = true` 与 `private val onLiquidFallback: (() -> Unit)? = null`（保持已有调用方源码兼容），加 `private val fallbackTriggered = AtomicBoolean(false)`。
    2. `updateBackdrop(next: Bitmap?, preBlurred: Boolean = true)` 同步更新 `backdrop = next` 与 `backdropIsPreBlurred = preBlurred` 后 `invalidateSelf()`。
    3. 在 `draw(canvas)` 中：`if (!drewLiquid)` 分支检查 `if (backdropIsPreBlurred)` 才执行 `canvas.drawBitmap(usableBackdrop, matrix, backdropPaint)` 与弱白叠加；当 `!backdropIsPreBlurred` 时**严禁绘制未模糊原图**（跳过底图直接由下方壳层绘半透磨砂面），若 `fallbackTriggered.compareAndSet(false, true)` 则调用 `onLiquidFallback?.invoke()`（覆盖 Review Focus #1）。

- [ ] **Step 3: 改造 `ContentBackdropHost.kt` 与 `UiPerfMetrics.kt`**
  - 在 `UiPerfMetrics.kt` 新增 `const val METRIC_CONTENT_GLASS_BUILD = "content_glass_build_ms"`，并在 `shouldLogPerfMetric` 中给 `METRIC_CONTENT_GLASS_BUILD` 设置静默阈值（如 `>= 4.0ms` 才打日志）。
  - 在 `ContentBackdropHost.kt` 中：
    1. 新增 `CONTENT_BACKDROP_RAW_BLUR_SENTINEL = Int.MAX_VALUE` 与默认方法 `ContentBackdropHost.captureRawContentBackdrop(...) = null`。
    2. 新增 `captureRawViewBackdrop(source, gravity, targetWidth, targetHeight): Bitmap?`（从原 `captureViewBackdrop` 抽离纯 1/3 降采样绘制，不含 `stackBlurSoftware`）；原 `captureViewBackdrop` 复用它后执行软模糊以保持旧签名兼容。
    3. 新增 `ContentGlassBackdropHandle` 与 `prepareContentGlassBackdrop(...)`：
       - CLEAR 档沿用现有纯壳层返回；非 CLEAR 档先由 `ContentGlassPipelinePolicy.selectMode` 判定，若 `SKIP` 返回 `null`。
       - Raw 捕获顺序：先调 `resolvedHost.captureRawContentBackdrop(...)`，返回 `null` 时回退调 `resolvedHost.captureContentBackdrop(gravity, targetWidth, targetHeight, CONTENT_BACKDROP_RAW_BLUR_SENTINEL)`（穿透冻结 `ReadBookActivity.kt` 至非冻结 `ReaderSelectionShareCoordinator`）。
       - `GPU_LIQUID` 路径：传 `backdrop = raw, backdropIsPreBlurred = false, blurSigmaPx = computeGpuBlurSigmaPx(...)`，并挂 `onLiquidFallback` 允许首帧失败时切到后台软模糊；记录 `UiPerfMetrics.record(METRIC_CONTENT_GLASS_BUILD, ...)`。
       - `ASYNC_SOFTWARE_BLUR` 路径：传 `backdrop = null, backdropIsPreBlurred = true`，把 `raw` 交给 `ContentGlassBackdropHandle`；`completeBlurIfNeeded()` 在 `Dispatchers.Default` 跑 `raw.stackBlurSoftware(blurRadius)`，切回 `Dispatchers.Main.immediate` 后先查 `!disposed.get()`：未释放则 `glassDrawable.updateBackdrop(blurred, preBlurred = true)`（Q1：立即回填，无淡入动画）并记录 `UiPerfMetrics`；若已释放则立刻回收 `blurred`。
       - `release()` 原子置位 `disposed = true`、先 `glassDrawable?.updateBackdrop(null)` 断开绘制引用、再安全回收句柄持有的活跃 `Bitmap`（覆盖 Review Focus #2）。

- [ ] **Step 4: [测试方] 补充纯 JVM 单测规范 `ContentGlassPipelinePolicyTest`**
  - 断言用例：`blurDp == 0f` 或 `softwareBlurRadius <= 0` 返回 `SKIP`；`sdkInt = 33, blurDp = 12f` 返回 `GPU_LIQUID`；`sdkInt = 32, blurDp = 12f` 返回 `ASYNC_SOFTWARE_BLUR`；`computeGpuBlurSigmaPx(0f, 3f) == 0f`；`GlassLiquidBackdropDrawable`（Robolectric）在 `!drewLiquid && !backdropIsPreBlurred` 时触发 `onLiquidFallback` 仅 1 次且不向 Canvas 绘制未模糊原图（Review Focus #1）。

---

### Task 4: 接入全部内容域宿主与毛玻璃弹窗调用方（0 改动 `ReadBookActivity.kt`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReaderSelectionShareCoordinator.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`（严格守住 `≤ 1566` 行）
- Modify: `app/src/main/java/io/legado/app/ui/book/audio/AudioPlayActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReaderComposeComponents.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt`

**Interfaces:**
- Consumes: `CONTENT_BACKDROP_RAW_BLUR_SENTINEL`、`captureRawViewBackdrop`、`prepareContentGlassBackdrop`、`ContentGlassBackdropHandle`（Task 3）
- Produces: 全仓所有内容域弹窗/抽屉实现零主线程 CPU 软模糊。

- [ ] **Step 1: 改造 `ReaderSelectionShareCoordinator.kt` 支持哨兵直出 Raw 图（含 Q2 EPUB 路径）**
  - 在 `ReaderSelectionShareCoordinator.captureContentBackdrop` 与 `captureWindowBackdrop`（`app/src/main/java/io/legado/app/ui/book/read/ReaderSelectionShareCoordinator.kt`）中：
    - 当 `blurRadius == CONTENT_BACKDROP_RAW_BLUR_SENTINEL` 时，在截取并缩放/裁剪完 `raw`/`cropped` 位图后**跳过 `stackBlurSoftware`**直接返回该未模糊降采样位图（注意 `finally` 中仅在未返回该位图时 `recycle()`）。
    - **严禁触碰 `ReadBookActivity.kt`**。

- [ ] **Step 2: 改造 `BookInfoActivity.kt` 与 `AudioPlayActivity.kt` 覆写 `captureRawContentBackdrop`**
  - 在 `AudioPlayActivity` 覆写 `captureRawContentBackdrop` 直接调用 `captureRawViewBackdrop(...)`。
  - 在 `BookInfoActivity`（基线 1566 行）覆写 `captureRawContentBackdrop` 写成单行表达式委托 `captureRawViewBackdrop(composeView, gravity, targetWidth, targetHeight)`，并通过收紧同文件紧邻 `captureContentBackdrop` 的多行格式或复用帮助确保总行数 `≤ 1566`。

- [ ] **Step 3: 迁移 `AppSurfaceShell.kt`、`ReaderComposeComponents.kt` 与 `MoreConfigDialog.kt` 至 `prepareContentGlassBackdrop`**
  - `AppSurfaceShell.rememberAppSurfaceState`（`app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt`）：
    - `remember(...)` 内改调 `prepareContentGlassBackdrop(...)` 得到 `ContentGlassBackdropHandle?`；
    - 新增 `LaunchedEffect(contentGlassHandle) { contentGlassHandle?.completeBlurIfNeeded() }`（同时把 `coroutineScope` 绑定给句柄以支撑 API 33+ 惰性 AGSL 回退触发异步软模糊）；
    - `DisposableEffect(contentGlassHandle)` 中调 `contentGlassHandle?.release()`。
  - `ReaderComposeComponents.rememberReaderSheetFrost`（`app/src/main/java/io/legado/app/ui/book/read/config/ReaderComposeComponents.kt`）：采用与 `AppSurfaceShell` 完全一致的 `prepareContentGlassBackdrop` + `LaunchedEffect` + `DisposableEffect(release)` 契约。
  - `MoreConfigDialog`（`app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt::readerPanelBackground` & `onDestroyView`）：改为持有 `private var contentGlassHandle: ContentGlassBackdropHandle? = null`，在 `readerPanelBackground()` 调 `prepareContentGlassBackdrop(...)` 并于 `viewLifecycleOwner.lifecycleScope.launch` 驱动 `completeBlurIfNeeded()`，`onDestroyView()` 调 `contentGlassHandle?.release(); contentGlassHandle = null`（覆盖 Review Focus #2）。

---

### Task 5: `MainThemeBackgroundLayer`、`ComposeThemeImageLayer` 与 `ExploreGlassBackdrop` 主线程零读盘（Q3 已拍板）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/MainThemeBackgroundLayer.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/ComposeThemeImageLayer.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`（严格守住 `≤ 1848` 行）
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreGlassBackdrop.kt`
- Modify: `app/src/main/java/io/legado/app/App.kt`
- Test (测试方): `app/src/test/java/io/legado/app/ui/main/MainThemeBackgroundMetaCacheTest.kt`

**Interfaces:**
- Consumes: `ThemeConfig.getFallbackBackgroundColor`、`ThemeConfig.getTheme`、`ImageTypeUtils.isAnimatedImage`
- Produces:
  - `data class MainThemeBackgroundFileMeta(val file: File?, val fileLength: Long, val fileLastModified: Long, val animated: Boolean)`
  - `object MainThemeBackgroundMetaCache`：`fun peek(context: Context): MainThemeBackgroundState?`、`fun peek(signature: MainThemeBackgroundSignature): MainThemeBackgroundState?`、`suspend fun resolveOnIo(context: Context, signature: MainThemeBackgroundSignature): MainThemeBackgroundState`、`suspend fun checkChangedOnIo(context: Context, signature: MainThemeBackgroundSignature): Boolean`、`fun prewarm(context: Context)`、`fun clear()`
  - `ComposeThemeImageState` 新增默认参数 `val fileLength: Long? = null`、`val fileLastModified: Long? = null`（向后兼容全部既有调用方）

- [ ] **Step 1: 改造 `MainThemeBackgroundLayer.kt` 实现纯偏好签名与 `MainThemeBackgroundMetaCache`**
  - 修改 `MainThemeBackgroundState.signature(context)`：移除 `File.isFile` / `canRead()` / `length()` / `lastModified()` 与 `FileUtils.exist(it)`，仅基于偏好键与 `ThemeConfig` 计算纯内存 `MainThemeBackgroundSignature`（保留 `fileLength = 0L, fileLastModified = 0L` 或改用元信息缓存驱动刷新，不破坏外部字段读取）。
  - 新增 `MainThemeBackgroundMetaCache`（`ConcurrentHashMap<String, MainThemeBackgroundFileMeta>`，键为 `"${themeMode.name}|${rawPath}"`）：
    - `prewarm(context)` 在 IO 线程计算当前 `signature(context)` 并执行 `resolveMetaBlocking`，填充缓存；
    - `peek(signature)` 纯内存构造 `MainThemeBackgroundState`（含 `fileLength`、`fileLastModified`、`animated`），未命中返回 `null`；
    - `resolveOnIo(context, signature)` 在 `Dispatchers.IO` 完成 `resolveBackgroundPath`、`file.isFile && file.canRead()`、`length()`、`lastModified()`、`ImageTypeUtils.isAnimatedImage(file)`，写回缓存并返回 `MainThemeBackgroundState`；
    - `checkChangedOnIo(context, signature)` 在 `Dispatchers.IO` 重新探测并与当前缓存比较 `(file?.absolutePath, fileLength, fileLastModified, animated)`，若有变化则更新缓存并返回 `true`（覆盖 Review Focus #5）。
  - `MainThemeBackgroundLayer(version, modifier)`：
    - 组合期同步 `val prefSignature = remember(version, context) { MainThemeBackgroundState.signature(context) }`；
    - 状态初值：`var state by remember(prefSignature) { mutableStateOf(MainThemeBackgroundMetaCache.peek(prefSignature)) }`；
    - 若 `state == null` 先用 `fallbackColor` 渲染纯底色（Q3），通过 `LaunchedEffect(prefSignature, version)` 在 IO 执行 `resolveOnIo` 并赋值 `state`；
    - 渲染 `ComposeThemeImageLayer` 时将 `state.fileLength` 与 `state.fileLastModified` 传入 `ComposeThemeImageState`。

- [ ] **Step 2: 改造 `ComposeThemeImageLayer.kt` 消除组合期主线程 `file.length()` / `file.lastModified()`**
  - `ComposeThemeImageState`（`app/src/main/java/io/legado/app/ui/widget/compose/ComposeThemeImageLayer.kt`）新增 `val fileLength: Long? = null`、`val fileLastModified: Long? = null`。
  - `ComposeThemeImage` 优先使用传入的 `fileLength` / `fileLastModified`；仅当未传入（兼容旧非主界面预览页调用方）时改为在 `LaunchedEffect(file)` 中通过 `Dispatchers.IO` 读取文件戳（未读出前用 `0L`），彻底消除组合期主线程 `stat()`。

- [ ] **Step 3: 接入 `App.onCreate` 预热、`MainActivity.refreshMainThemeBackground` 异步校验与 `ExploreGlassBackdrop.backdrop`**
  - `App.onCreate`（`app/src/main/java/io/legado/app/App.kt`）：在现有 `launch { ThemeConfig.prewarmBgImage(this@App) }` 旁并列预热 `MainThemeBackgroundMetaCache.prewarm(this@App)`（Q3）；`App.onTrimMemory(AGGRESSIVE)` 无需清掉极小的壁纸元信息缓存（<1 KB）。
  - `MainActivity.refreshMainThemeBackground`（`app/src/main/java/io/legado/app/ui/main/MainActivity.kt`，严格保持 `≤ 1848` 行）：当 `!force && signature == mainBackgroundSignature` 时，调用 `MainThemeBackgroundLayer.kt` 提供的外部单行扩展函数 `scheduleMainThemeBackgroundFileCheck(lifecycleScope, signature) { refreshMainThemeBackground(force = true, scheduleWarmup = scheduleWarmup) }` 在 IO 校验同路径文件变更（净行数增量 ≤ 0，覆盖 Review Focus #5）。
  - `ExploreGlassBackdrop.backdrop`（`app/src/main/java/io/legado/app/ui/main/explore/ExploreGlassBackdrop.kt::backdrop`）：不再在主线程调用 `MainThemeBackgroundState.from(context)`；改先调 `MainThemeBackgroundMetaCache.peek(context)`，若返回 `null`（首次未预热），直接启动 IO 协程调用 `MainThemeBackgroundMetaCache.resolveOnIo(context, MainThemeBackgroundState.signature(context))` 并在完成后走既有 `onReady` 回调构建底图或回退 `null`。

- [ ] **Step 4: Wave 2 阶段编译与静态门禁校验**
  - 运行：`./gradlew :app:compileAppDebugKotlin` → Expected: `BUILD SUCCESSFUL`
  - 运行：`python3 tools/check_file_size.py && python3 tools/check_glass_governance.py && python3 tools/check_ui_component_governance.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --baseline` → Expected: 全部 0 违规（重点核验 `MainActivity.kt ≤ 1848`、`BookInfoActivity.kt ≤ 1566` 且 `ReadBookActivity.kt` 0 改动）。

- [ ] **Step 5: [测试方] 补充 `MainThemeBackgroundMetaCacheTest` 与 `ContentGlassLifecycleTest` 断言**
  - `MainThemeBackgroundMetaCacheTest`：断言纯偏好签名不触发磁盘读；同路径文件内容覆写后 `checkChangedOnIo` 检出 `(fileLength, fileLastModified, animated)` 变更并返回 `true`（Review Focus #5）。
  - `ContentGlassLifecycleTest`：断言句柄 `release()` 先于 `completeBlurIfNeeded()` 完成时，后台模糊结果被直接回收且不调用 `drawable.updateBackdrop`（Review Focus #2）。

---

## Wave 3：全仓非冻结 UI 残留主线程阻塞清扫 + 性能防回退门禁扩展

### Task 6: 全仓非冻结 UI 主线程同步 `appDb.*` 单波清扫（Q5 / Q6 已拍板）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPanelSnapshotLoader.kt`（抽离 `ReadAloudPlayerPanel` 的多 DAO 后台快照聚合逻辑，守住 `ReadAloudPlayerPanel.kt ≤ 1629` 行）
- Modify（已逐符号实测确认的主线程 `appDb.*` 文件清单，全部非冻结）:
  1. `app/src/main/java/io/legado/app/ui/book/read/ReadMenu.kt`（`updateButtonLayout`、`handleCustomButtonClick`、`handleCustomButtonLongClick`，守住 `≤ 1302` 行）
  2. `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerPanel.kt`（`prepareChapterNavigation`、`selectTtsEngine`、`buildChapterModel`、`buildChapterPreview`、`buildTtsEngineOptions`、`buildTtsEngineOptionsCacheKey`、`buildCharacterPreview`、`buildAudioInfo`，守住 `≤ 1629` 行）
  3. `app/src/main/java/io/legado/app/ui/book/info/BookInfoComposeActivity.kt`（`editSourceResult`、`composeActions`）
  4. `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`（`editSourceResult`、`buildScreenActions`，守住 `≤ 1566` 行）
  5. `app/src/main/java/io/legado/app/ui/association/AddToBookshelfDialog.kt`（`onViewCreated` 首行 `bookDao.getBook`）
  6. `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceDialog.kt`（`changeSource` 的 `isWebFile` 分支 `bookSourceDao.getBookSource`）
  7. `app/src/main/java/io/legado/app/ui/book/character/BookCharacterManageActivity.kt`（`onActivityCreated` 的 `bookDao.getBook`）
  8. `app/src/main/java/io/legado/app/ui/book/character/BookCharacterEditActivity.kt`（`save` 的 `bookCharacterDao` 查/写，若实测仍在主线程则迁 IO）
  9. `app/src/main/java/io/legado/app/ui/book/character/BookCharacterRelationActivity.kt`（`saveRelation` 的 `insertRelation`，若实测仍在主线程则迁 IO）
  10. `app/src/main/java/io/legado/app/ui/book/import/BaseImportBookActivity.kt`（`onArchiveFileClick`、`showSelectBookReadAlert`）、`ImportBookActivity.kt`（`startRead`）、`RemoteBookActivity.kt`（`startRead`）
  11. `app/src/main/java/io/legado/app/ui/book/read/EffectiveReplacesDialog.kt`（关闭替换规则点击回调里的 `replaceRuleDao.insert`）
  12. `app/src/main/java/io/legado/app/ui/book/read/ReaderSelectionShareCoordinator.kt`（`currentShareNoteReadTime`）
  13. `app/src/main/java/io/legado/app/ui/book/read/config/SpeakEngineDialog.kt`（`selectRoute`、`exportSelected`）
  14. `app/src/main/java/io/legado/app/ui/book/read/config/ReadAloudConfigDialog.kt`（`newInstance` / `aiRoleItems` 内实测主线程点，守住 `≤ 1478` 行）
  15. `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/BookshelfFragment1.kt`（`upGroup` 中 `bookGroupDao.enableGroup(BookGroup.IdAll)`）
  16. `app/src/main/java/io/legado/app/ui/rss/read/ReadRss.kt`（`readRss` 中 `rssReadRecordDao.insertRecord` 与 `readNoHtml` 中 `rssSourceDao.getByKey`）
  17. **实施时按 Q5 复核其余非冻结 `ui/` 模块（`ui/book/source/`、`ui/rss/`、`ui/replace/`、`ui/dict/`、`ui/config/`、`ui/main/explore/`）**：凡在主线程点击/生命周期中实测存在的 `appDb.*` 同步读写一并迁入 IO；遇贴线大文件（如 `ExploreFragment.kt`）或强耦合同步返回值方法（如 `ContentTextView.hitPdfIllustration` / `SearchScope.getBookSourceParts` 等）按 **Q6** 保留接口并以 `// perf-token-ignore: <原因>` 留痕。

**Interfaces:**
- Consumes: 各页既有 `lifecycleScope` / `viewLifecycleOwner.lifecycleScope` / `viewScope()` / `execute {}`
- Produces:
  - `internal object ReadAloudPanelSnapshotLoader`：提供 `suspend fun loadSnapshot(...)` / `suspend fun loadChapterTitle(...)` / `suspend fun loadHttpTtsForLogin(...)` 供 `ReadAloudPlayerPanel` 异步更新 UI 状态，不阻塞主线程且不突破 1629 行基线。

- [ ] **Step 1: 迁移阅读外围高频面板（`ReadMenu.kt`、`ReadAloudPlayerPanel.kt`、`ReadAloudPanelSnapshotLoader.kt`、`ReaderSelectionShareCoordinator.kt`、`EffectiveReplacesDialog.kt`、`SpeakEngineDialog.kt`、`ReadAloudConfigDialog.kt`）**
  - `ReadMenu.kt`（≤ 1302L）：`updateButtonLayout` 用递增 `buttonLayoutGen` 保护异步 IO 加载 `readMenuCustomButtonDao.all()`；`handleCustomButtonClick` / `handleCustomButtonLongClick` 先尝试取内存 `ReadBook.curTextChapter?.chapter`，无则 `viewScope()?.launch` + `withContext(IO)` 查 `bookChapterDao.getChapter` 后主线程调 `SourceCallBack.callBackBtn`。
  - `ReadAloudPlayerPanel.kt`（≤ 1629L）：抽离多 DAO 查询与 MD5 缓存键计算至 `ReadAloudPanelSnapshotLoader.kt`，在 IO 协程异步刷新 `chapterPreview` / `ttsEngineOptions` / `characterPreview` / `audioInfo` / `exactRoleCache`（面板打开先以内存态即时展示，后台快照返回后带代数校验回写 `uiState`）。
  - `EffectiveReplacesDialog.kt`、`SpeakEngineDialog.kt`、`ReadAloudConfigDialog.kt`、`ReaderSelectionShareCoordinator.kt`：点击/打开触发的 `appDb.*` 均包进 `lifecycleScope.launch` + `withContext(IO)`（弹窗回主线程前校验 `isAdded` / `!isFinishing`）。

- [ ] **Step 2: 迁移书情、换源、书架、导入、角色与 RSS 交互路径**
  - `BookInfoComposeActivity.kt` & `BookInfoActivity.kt`（≤ 1566L）：`editSourceResult` 与 `onEditSource` 校验迁 `lifecycleScope.launch { withContext(IO) { ... } }`。
  - `AddToBookshelfDialog.kt`：`onViewCreated` 改为协程 IO 查 `bookDao.getBook(bookUrl)`，已存在时校验 `isAdded` 后主线程跳转并 dismiss，否则继续原有异步搜源逻辑。
  - `ChangeBookSourceDialog.kt`、`BookCharacterManageActivity.kt`、`BookCharacterEditActivity.kt`、`BookCharacterRelationActivity.kt`、`BaseImportBookActivity.kt`、`ImportBookActivity.kt`、`RemoteBookActivity.kt`、`BookshelfFragment1.kt`、`ReadRss.kt`：逐项将实测主线程 `appDb.*` 搬入 `Dispatchers.IO` 协程（保留既有交互提示与主线程跳转/FragmentTransaction）。

- [ ] **Step 3: 复核剩余非冻结 `ui/` 模块并按 Q6 标注豁免**
  - 快速复扫 `ui/book/source/`、`ui/rss/`、`ui/replace/`、`ui/dict/`、`ui/config/` 中非 `ViewModel`、非 `execute{}`/`withContext(IO)` 的主线程 `appDb.*`，发现实锤即同批迁移；对贴线大文件或高风险同步返回点（如 `ExploreFragment.kt` 后台协程内 `CoverThumbnailCache.existing(`）按 Q6 补清晰 `// perf-token-ignore: <原因>` 注释。

---

### Task 7: 扩展性能静态门禁 `tools/check_ui_perf_hotspots.py`

**Files:**
- Modify: `tools/check_ui_perf_hotspots.py`
- Test (测试方): `tools/test_check_ui_perf_hotspots.py`

**Interfaces:**
- Consumes: `strip_comments_and_strings_preserve_lines`、`is_ignored`、`RAW_SDF_WHITELIST_SUFFIXES`（`tools/check_ui_perf_hotspots.py`）
- Produces: 新增 2 条门禁规则 `REMEMBER_SYNC_HEAVY_IO` 与 `UI_SYNC_COVER_THUMB_EXISTING`（均遵循 `--strict` 与 `// perf-token-ignore: <reason>` 豁免）。

- [ ] **Step 1: 在 `tools/check_ui_perf_hotspots.py` 新增两条扫描函数并接入 `scan_repo`**
  - 规则 1 `REMEMBER_SYNC_HEAVY_IO`：复用现有 `remember(...) { ... }` 括号深度扫描框架，在 `app/src/main/java/io/legado/app/ui/**/*.kt`（排除 6 冻结文件）中拦截 `remember` 块内调用 `ImageTypeUtils.isAnimatedImage(`、`stackBlurSoftware(`、同步版 `buildContentGlassBackdrop(` 或 `MainThemeBackgroundState.from(`（非阻塞 `prepareContentGlassBackdrop(` 不触发）。
  - 规则 2 `UI_SYNC_COVER_THUMB_EXISTING`：在 `app/src/main/java/io/legado/app/ui/**/*.kt`（排除 6 冻结文件）中拦截 `CoverThumbnailCache.existing(`（`CoverThumbnailCache.existingOnIo(` 与 `peekExisting(` 不触发；`ExploreFragment.kt` 后台协程处若按 Q6 保留则用 `// perf-token-ignore: called inside Dispatchers.IO` 豁免）。

- [ ] **Step 2: Wave 3 阶段编译与全量静态门禁校验**
  - 运行：`./gradlew :app:compileAppDebugKotlin` → Expected: `BUILD SUCCESSFUL`
  - 运行：`python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_file_size.py && python3 tools/check_glass_governance.py && python3 tools/check_ui_component_governance.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --baseline` → Expected: 全部 0 违规。

- [ ] **Step 3: [测试方] 补充 `tools/test_check_ui_perf_hotspots.py` 回归用例**
  - 为 `REMEMBER_SYNC_HEAVY_IO` 与 `UI_SYNC_COVER_THUMB_EXISTING` 各补正例（命中报错）、反例（`prepareContentGlassBackdrop` / `existingOnIo` 放行）与 `// perf-token-ignore:` 豁免用例，并运行 `python3 -m unittest tools/test_check_ui_perf_hotspots.py`。

---

## Wave 4：Baseline Profile 旅程扩展

### Task 8: 扩展 `BaselineProfileGenerator.kt` 覆盖主界面 Tab / 首页 / 发现 / 搜索 / 书情 / 阅读翻页（Q7 已拍板）

**Files:**
- Modify: `baselineprofile/src/main/kotlin/io/legado/app/baselineprofile/BaselineProfileGenerator.kt`

**Interfaces:**
- Consumes: `BaselineProfileRule`、AndroidX UIAutomator `By` / `Until`
- Produces: 新增 `@Test fun mainNavigationAndReading()`（`includeInStartupProfile = false`），0 改动 6 个冻结生产文件。

- [ ] **Step 1: 在 `BaselineProfileGenerator.kt` 保留 `startup()` 与 `shelfScroll()` 并新增 `mainNavigationAndReading()`**
  - 流程全部使用防御性查找与超时保护（空书架、无网络、某 Tab 隐藏均平滑跳过不抛异常）：
    1. 启动至书架首屏 `waitForShelf()`。
    2. 依次尝试点击底部常见 Tab（按文本/contentDescription 匹配「首页 / 发现 / 我的 / 书架」等），切换后对当前可滚区域上下各滑 2 屏并 `waitForIdle()`。
    3. 尝试点击顶部搜索入口（按 contentDescription/文本匹配「搜索 / Search」），等待短暂稳定后 `device.pressBack()` 返回。
    4. **阅读高频链路（Q7）**：切回书架后若存在书籍列表项，点击进入书籍详情页并滑动 1 次；再尝试点击「阅读 / 开始阅读 / 继续阅读 / Read」按钮进入阅读页，执行 3 次翻页滑动手势（右向左轻滑），随后安全 `pressBack()` 返回书架。
  - 在类头部 KDoc 中保留并更新完整的采集与同步至 `app/src/main/baseline-prof.txt` 命令说明。

- [ ] **Step 2: 最终全量交付校验（编译 + 门禁 + 冻结红线 + 台账）**
  - 运行：`./gradlew :app:compileAppDebugKotlin` → Expected: `BUILD SUCCESSFUL`（新增 0 警告）
  - 运行：`./gradlew :baselineprofile:compileNonMinifiedReleaseKotlin`（若离线依赖可用则顺带验证测试模块 Kotlin 编译）
  - 运行全部静态门禁：`check_ui_perf_hotspots.py --strict`、`check_glass_governance.py`、`check_ui_component_governance.py`、`check_visual_tokens.py --strict`、`check_ui_layout_tokens.py --baseline`、`check_file_size.py`、`check_work_ledger.py` → Expected: 全部 PASS。
  - 运行 `git diff --name-only` 校验 6 个冻结文件与 `.dsh/dsh-memory/` 0 改动。
  - 更新 `docs/agent-work-ledger.md` 推进状态至 `待评审` 并记录产物证据（不主动 `git commit`）。

---

## 独立测试 / 真机验收命令参考（供测试方与用户后续执行）

```bash
# 1. Python 静态门禁全量自测
python3 -m unittest tools/test_check_ui_perf_hotspots.py

# 2. 定向 JVM 单测（独立测试方补齐后执行）
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.CoverThumbnail*" \
  --tests "io.legado.app.ui.glass.ContentGlass*" \
  --tests "io.legado.app.ui.main.MainThemeBackground*"

# 3. 真机 / API 33 root 模拟器采集 Baseline Profile 并同步给 appDebug
./gradlew :baselineprofile:generateBaselineProfile
cp baselineprofile/src/main/generated/baselineProfiles/baseline-prof.txt \
   app/src/main/baseline-prof.txt
```
