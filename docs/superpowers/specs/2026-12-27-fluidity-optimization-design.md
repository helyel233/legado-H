# legado-H 使用流畅度无损优化设计方案（方案 A：四波全链路收口）

> **日期**：2026-12-27  
> **基线**：`main` @ `eeae78f8a`（3.15.0，已完成 `G3-PERF`、`TXT-TOC`、`PERF-OPT-A` 与 `UI-AESTHETIC` Wave 1–4）  
> **状态**：已完成 `/grill-me` 全分支对齐（Q1–Q7 已全部拍板），待用户最终确认设计定稿后进入实施计划

---

## 0. 已拍板决策清单（Q1–Q7）

| 编号 | 决策主题 | 拍板结论 |
|---|---|---|
| **Q1** | 毛玻璃异步软模糊完成后的视觉衔接（API < 33 / GPU 回退） | **立即回填，不做额外淡入动画**（最快呈现完整毛玻璃、零额外动画帧耗、与现有 `GlassLiquidBackdropDrawable` 一致，E-Ink 天然零动效） |
| **Q2** | EPUB 模式下 `ReaderSelectionShareCoordinator.captureWindowBackdrop` 的 `PixelCopy` 处理 | **保留 `PixelCopy` 窗口截屏，仅剥离其主线程 CPU 软模糊改为后台异步模糊**（视觉完全无损，且不触碰冻结 `ReadBookActivity.kt`） |
| **Q3** | 主界面背景层与 `ComposeThemeImageLayer` 冷启首帧未命中缓存时的表现 | **在 `App.onCreate` 后台预热壁纸元信息缓存**；极端快启首帧未命中时先显纯底色，几毫秒内 IO 探测完（带好 `fileLength`/`fileLastModified`/`animated`）一次性加载，保证主线程严格 0 磁盘读且不触发重复 Glide 绑定 |
| **Q4** | 旧 View 封面组件 `CoverImageView.load` 缩略图内存索引未命中时的策略 | **挂轻量异步 IO 查一次本地缩略图（带请求版本号防列表复用串图）**，命中走缩略图、未命中走原路径 Glide 加载（最大化复用 `cover_thumbs_v2` 缩略图） |
| **Q5** | Wave 3 非冻结 UI 主线程同步查库清理范围 | **全仓非冻结 UI 拉网排查**：覆盖书架、首页、发现、搜索、听书、阅读记录、书情、阅读菜单、书源/订阅管理及各类交互弹窗里的 UI 回调与生命周期主线程 `appDb.*` |
| **Q6** | Wave 3 波次拆分与贴线大文件/高风险同步返回点处理 | **保持 Wave 3 为单波一次改完**；遇贴线大文件（如 `ExploreFragment.kt`）或高风险同步返回值方法，以 `// perf-token-ignore: <reason>` 显式标注豁免，不强行破坏接口或突破行数基线 |
| **Q7** | Wave 4 `BaselineProfileGenerator` 是否纳入“进阅读页 + 翻页”轨迹 | **纳入**：在独立 `:baselineprofile` 测试模块内增加“进书情 → 点阅读 → 翻页数次 → 返回”轨迹（空书架自动跳过，0 改动 6 个冻结生产文件） |

---

## 1. 背景与目标（Intent & Why）

legado-H 在 3.15.0 之前已经完成了多轮性能与视觉基建（刷新率 IPC 去重、`ThemeTokenCompiler` 缓存、`MainActivity` Tab 保活、TXT 分章零分配、`GlassPrefState` 单点监听、`AppConfig` 热缓存、Room v120 二级索引、`DateFormatPool`、以及 3.15.0 光学玻璃与弹簧动效升级）。

但逐符号排查 3.15.0 源码后，仍存在 **4 类明确影响日常使用体感流畅度（滑动跟手、点击响应、首帧无顿挫、长时使用稳态）的结构性瓶颈**：

1. **封面滑屏管线存在主线程磁盘探针与并发全目录扫盘风暴**：
   - `BookCoverImage`（`app/src/main/java/io/legado/app/ui/widget/compose/BookCoverImage.kt::BookCoverImage`）与 `CoverImageView`（`app/src/main/java/io/legado/app/ui/widget/image/CoverImageView.kt::load`）在主线程同步调用 `CoverThumbnailCache.existing(...)`（每次执行 MD5 + 最多 2 次 `File.exists()` / `File.length()` 系统调用）。
   - `CoverThumbnailCache.saveBitmap`（`app/src/main/java/io/legado/app/help/CoverThumbnailCache.kt::saveBitmap`）每写入 1 张缩略图就立刻调用 `trimIfNeeded(...)`，对整个 `cover_thumbs_v2` 目录执行 `listFiles()` + 逐文件 `lastModified()` / `length()` 扫描；快速滑动大书架、首页、发现或搜索列表时会并发触发几十次全目录扫盘。
   - `BookCoverImage` 每张封面卡内部调用 `rememberThemeUiPalette()`，且每次重组重复创建 `RoundedCornerShape` 与 `.asImageBitmap()` 包装；同时 `CoverMemoryCache`（`app/src/main/java/io/legado/app/help/CoverMemoryCache.kt::CoverMemoryCache`，上限 16 MiB）未接入 `App.onTrimMemory`（`app/src/main/java/io/legado/app/App.kt::onTrimMemory`）分级回收。
2. **毛玻璃弹窗/抽屉打开瞬间在主线程同步跑 CPU 软模糊，主界面背景层与探索玻璃在主线程读盘**：
   - `AppSurfaceShell`（`app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt::rememberAppSurfaceState`）、`ReaderComposeComponents`（`app/src/main/java/io/legado/app/ui/book/read/config/ReaderComposeComponents.kt::rememberReaderSheetFrost`）与 `MoreConfigDialog`（`app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt`）在打开弹窗/抽屉首帧同步调用 `buildContentGlassBackdrop` → `captureViewBackdrop` / `ReaderSelectionShareCoordinator.captureContentBackdrop`，直接在主线程执行 `source.draw(canvas)` 与 CPU `stackBlurSoftware(blurRadius)`，导致弹出动画首帧卡顿。
   - `MainThemeBackgroundLayer`（`app/src/main/java/io/legado/app/ui/main/MainThemeBackgroundLayer.kt::MainThemeBackgroundState.signature` 与 `MainThemeBackgroundState.from`）、`ComposeThemeImageLayer`（`app/src/main/java/io/legado/app/ui/widget/compose/ComposeThemeImageLayer.kt::ComposeThemeImage`）以及 `ExploreGlassBackdrop`（`app/src/main/java/io/legado/app/ui/main/explore/ExploreGlassBackdrop.kt::backdrop`）在主线程执行 `File.isFile` / `canRead()` / `length()` / `lastModified()`，并在主线程同步调用 `ImageTypeUtils.isAnimatedImage(file)` 打开文件流读取图片头。
3. **高频非冻结交互路径残留主线程同步查库，且缺乏同类防回退门禁**：
   - 已实测定位的真实主线程查库点：`ReadMenu.kt`（`updateButtonLayout`、`handleCustomButtonClick`、`handleCustomButtonLongClick`）、`BookInfoComposeActivity.kt`（`editSourceResult`、`onEditSource`）、`BookInfoActivity.kt`（编辑书源回调与校验）、`AddToBookshelfDialog.kt`（`onFragmentCreated` 首行 `appDb.bookDao.getBook`）。
   - `tools/check_ui_perf_hotspots.py` 目前只拦截 `remember { appDb.* }` 与裸 `SimpleDateFormat(`，尚未覆盖本轮清理的组合期主线程同步模糊/读盘与 UI 层同步缩略图探测。
4. **预编译基线（Baseline Profile）覆盖面不足**：
   - `baselineprofile/src/main/kotlin/io/legado/app/baselineprofile/BaselineProfileGenerator.kt` 仅采集了 `startup()` 与 `shelfScroll()`，未覆盖主界面 Tab 切换、首页/发现滑动、搜索与书情打开，且 `app/src/main/baseline-prof.txt` 当前未入仓供 `appDebug` 变体共享。

---

## 2. 目标、非目标与反目标

### 目标（Goals）
- **无损流畅度提升**：在不降低 3.15.0 视觉质感（光学玻璃、阴影、弹簧动效、书脊微工艺等）的前提下，消除上述 4 类主线程卡顿与 I/O 竞争源。
- **全仓红线零突破**：100% 保持 6 个冻结核心文件零改动，所有既有 15 项静态门禁与文件行数基线全绿。
- **可独立分波交付与回退**：4 个波次职责清晰、互不耦合，每波都有明确的边界、纯 JVM 可测策略与验收标准。

### 非目标（Non-Goals）
- **不修改任何阅读核心引擎逻辑**：不改动翻页排版、章节加载、EPUB 直出、WebDAV 恢复主流程。
- **不做有损视觉降级**：不在快速滑动时关闭卡片阴影/玻璃/动效，也不在中低端机上主动削减 3.15.0 新增视觉层（仅保持已有低内存与 E-Ink 兜底语义）。
- **不关闭 `AppDatabase` 的全局 `.allowMainThreadQueries()`**：历史调用面极大，本轮只定向清扫实测高频 UI 路径，不做全仓强制禁主线程查库引发线上崩溃风险。
- **不重构 Room Entity 为全仓 Immutable UIModel**：沿用 `PERF-OPT-A` Q3 克制原则。

### 反目标（Anti-Goals）
- **绝不引入画面闪烁或实底跳变**：弹窗毛玻璃异步化时，首帧必须保持既有的玻璃壳层观感（不可先闪纯色不透明实底再突变透明玻璃）。
- **绝不造成位图内存泄漏或已回收位图二次绘制崩溃**：所有异步生成的 `Bitmap` 必须有明确的生命周期所有权与取消/释放守卫，禁止把 Glide `BitmapPool` 托管位图直接放入 `CoverMemoryCache`。
- **绝不因缓存导致旧封面/旧壁纸永不刷新**：缩略图索引与壁纸元信息缓存必须与写入、主题切换、清理缓存及配置恢复路径联动失效。

---

## 3. 硬性约束（Constraints）

1. **6 个冻结文件严禁修改**（`git diff` 必须为 0 行）：
   - `app/src/main/java/io/legado/app/help/storage/Restore.kt`
   - `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewDialog.kt`
   - `app/src/main/java/io/legado/app/model/ReadBook.kt`
   - `app/src/main/java/io/legado/app/ui/book/read/ReadBookActivity.kt`
   - `app/src/main/java/io/legado/app/ui/book/read/epub/EpubDirectWebLayer.kt`
   - `app/src/main/java/io/legado/app/ui/book/read/page/provider/TextChapterLayout.kt`
2. **文件行数基线红线**（`tools/file_size_baseline.json`，只减不增）：
   - `app/src/main/java/io/legado/app/ui/main/MainActivity.kt` ≤ 1848 行
   - `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt` ≤ 1566 行
   - `app/src/main/java/io/legado/app/ui/main/explore/ExploreFragment.kt` ≤ 3624 行
3. **E-Ink 红线**：保持墨水屏 `0ms` 动画、实底高对比边框、禁止玻璃/模糊采样。
4. **严禁触碰 `.dsh/dsh-memory/`**。
5. **门禁兼容**：所有新增/修改的 UI 与性能代码必须通过 `check_ui_perf_hotspots.py --strict`、`check_glass_governance.py`、`check_ui_component_governance.py`、`check_visual_tokens.py --strict`、`check_ui_layout_tokens.py --baseline`、`check_file_size.py`、`check_work_ledger.py`。

---

## 4. 方案比选（Approaches）

| 方案 | 范围与做法 | 优势 | 权衡 / 不选原因 |
|---|---|---|---|
| **方案 A：四波全链路无损收口（已选）** | Wave 1 封面滑屏管线 → Wave 2 毛玻璃无损加速与主背景零主线程读盘 → Wave 3 高频页残留主线程查库清理与防回退门禁 → Wave 4 Baseline Profile 旅程扩展；并在 Wave 1/2 顺手补轻量 `UiPerfMetrics` 耗时探针 | 一次性拉齐 4 条实锤流畅度短板，兼具“消除现有卡顿 + 守住防回归护栏 + 预热新装首启”；完全无损 3.15.0 视觉，严守 6 冻结文件，每波可独立回退 | 总改动约 15–25 个非冻结文件；Wave 4 的 profile 产物采集需后续真机/root 模拟器执行，但不阻塞 Wave 1–3 上线 |
| **方案 B：高体感两波快刀** | 仅做 Wave 1（封面与滑屏）+ Wave 2（毛玻璃与主背景） | 改动面最小、见效最快 | 遗留高频页面主线程查库隐患，且缺乏静态门禁防回退与预编译旅程扩展 |
| **方案 C：观测先行，再按数据精修** | 先单独发一轮纯打点采集包，真机跑完拿到指标后再决定改哪些项 | 每项改动都有精确前后量化对照 | 多一轮装包实测往返周期；本轮已定位的问题均为明确的主线程阻塞结构性缺陷（主线程 CPU 模糊、主线程读文件头、每写 1 图全目录扫盘），无需先发空包确认 |

**选定理由**：采纳 **方案 A**，并吸收方案 C 的轻量观测价值（在 Wave 1/2 复用 `UiPerfMetrics` 记录毛玻璃构建与缩略图命中耗时，不单独拆空包）。

---

## 5. 四波详细设计

### Wave 1：封面与列表滑屏管线无损加速

**受益面**：书架（网格/列表/Hero）、首页、发现页、搜索结果页、阅读记录等全仓使用 `BookCoverImage` / `CoverImageView` 的滚动列表。

#### 1.1 `CoverThumbnailCache` 去扫盘风暴与轻量索引
- **涉及文件与符号**：
  - `app/src/main/java/io/legado/app/help/CoverThumbnailCache.kt`（`existing`、`saveBitmap`、`trimIfNeeded`、`saveAsync`、`saveBlocking`）
  - 新增纯 JVM 策略文件 `app/src/main/java/io/legado/app/help/CoverThumbnailTrimGate.kt`（或扩展已有 `CoverThumbnailPolicy.kt`）
- **核心设计**：
  1. **目录清理节流与单飞守卫**：抽取纯 JVM 节流策略（例如：两次 `trimIfNeeded` 之间至少间隔 `MIN_TRIM_INTERVAL_MS = 60_000L` 或累计新写入达到 `MIN_WRITES_BEFORE_TRIM = 24` 张，且用 `AtomicBoolean` 单飞防重入；达到门槛时仅允许一个 IO 任务扫描 `cover_thumbs_v2` 目录）。彻底消除滑屏保存封面时的并发全目录 `listFiles()` 风暴。
  2. **内存轻量存在性索引**：在 `CoverThumbnailCache` 内维护有界线程安全映射（如 `ConcurrentHashMap<String, File>` / 负缓存标记 `MISSING_SENTINEL`，容量上限如 1,024 条，满额或收到 `clearMemoryIndex()` 时安全裁剪/清空）：
     - 新增 `peekExisting(key)`（纯内存查表，零磁盘 I/O）与 `suspend fun existingOnIo(context, key): File?`（先查内存索引，miss 时在 `Dispatchers.IO` 查盘并回填索引）。
     - `saveBitmap` 成功落盘后立即更新该 key 的内存索引指向新文件；若检测到文件已被外部删除（解码前 `exists()` 失败或 `trimIfNeeded` 删除文件），及时移除对应索引项，防止脏命中。
     - 保留原 `existing(context, key)` 供既有后台 IO 调用方（`CoverWarmup.kt::warmup`、`ExploreFragment.kt` 后台分支）兼容，但内部同样受益于内存索引。

#### 1.2 `BookCoverImage` 与 `CoverImageView` 主线程零磁盘探针 + 组合减负
- **涉及文件与符号**：
  - `app/src/main/java/io/legado/app/ui/widget/compose/BookCoverImage.kt`（`BookCoverImage`、`loadCoverBitmapOnce`、`decodeCoverThumbFile`）
  - `app/src/main/java/io/legado/app/ui/widget/image/CoverImageView.kt`（`CoverImageView.load`）
  - `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookListCardComponents.kt`（`BookListCardSurface`）
- **核心设计**：
  1. **`BookCoverImage` 搬离主线程磁盘探针**：`LaunchedEffect` 中不再于主线程直接调用 `CoverThumbnailCache.existing(...)`，改为 `CoverThumbnailCache.existingOnIo(context, thumbKey)`（并在命中磁盘缩略图后同一次 `withContext(Dispatchers.IO)` 块内完成 `decodeCoverThumbFile(thumbFile)`，避免一次多余的协程线程切回）。
  2. **`BookCoverImage` 减少每卡重复计算与对象分配**：
     - 封面阴影开关读取：优先从 `LocalLegadoTokens.current?.paletteSignature` 获取主题变更版本（仅在未提供 `LocalLegadoTokens` 时回退 `rememberThemeUiPalette().signature`），避免每张封面卡在滚动时各自挂一份主题 State 订阅。
     - `ImageBitmap` 包装缓存：将 `(bitmap.takeIf { !it.isRecycled } ?: defaultBitmap).asImageBitmap()` 用 `remember(bitmap, defaultBitmap)` 缓存，避免同张图重组时重复构造 `AndroidImageBitmap`。
     - `RoundedCornerShape` 预分配：`CoverImageView.CoverStyle` 仅有固定几种样式，按样式缓存 `RoundedCornerShape` 实例（在 `BookCoverImage` 与 `BookListCardSurface` 减少每卡重组分配）。
  3. **`CoverImageView.load` 主线程去 `stat()`（Q4 已拍板）**：旧 View 路径在 `useThumb` 分支先查 `CoverThumbnailCache.peekExisting(thumbKey)`，内存命中则直接 `ImageLoader.load(context, thumbFile)`；内存 miss 时挂轻量异步 IO 查询一次本地缩略图（`CoverThumbnailCache.existingOnIo`），在 View 上维护递增请求版本号（`loadGeneration`）防列表复用/重复 `load()` 串图，结果回主线程后校验版本号再决定走缩略图或原路径 Glide 加载。

#### 1.3 `CoverMemoryCache` 接入内存分级回收
- **涉及文件与符号**：
  - `app/src/main/java/io/legado/app/help/CoverMemoryCache.kt`（新增 `trimToHalf()` 或 `trimMemory(aggressive: Boolean)`）
  - `app/src/main/java/io/legado/app/App.kt`（`onTrimMemory`）
- **核心设计**：
  - 在 `App.onTrimMemory` 中按已有 `MemoryTrimTier` 联动回收：`MODERATE` 档将 `CoverMemoryCache` 收缩至一半（`LruCache.trimToSize(MAX_CACHE_BYTES / 2)`），`AGGRESSIVE` 档执行 `CoverMemoryCache.clear()` 并调用 `CoverThumbnailCache.clearMemoryIndex()`。
  - 注意：`CoverMemoryCache` 收缩/清空时不主动 `recycle()` 正在被 Compose `Image` 引用的 Bitmap，由 GC 在脱离绘制后安全回收，杜绝 `Canvas: trying to use a recycled bitmap` 崩溃。

---

### Wave 2：毛玻璃弹窗无损异步/GPU 加速 + 主界面背景层零主线程读盘

**受益面**：书情页、听书页、阅读设置/排版/背景/边距/朗读弹窗等全部内容域毛玻璃弹出层，以及主界面冷启动/主题切换首帧。

#### 2.1 内容域毛玻璃无损加速（零主线程 CPU 软模糊，严守 `ReadBookActivity.kt` 冻结）
- **涉及文件与符号**：
  - `app/src/main/java/io/legado/app/ui/glass/ContentBackdropHost.kt`（`ContentBackdropHost`、`captureViewBackdrop`、`buildContentGlassBackdrop`、新增 `captureRawViewBackdrop` 与异步构造入口）
  - `app/src/main/java/io/legado/app/ui/glass/GlassLiquidBackdropDrawable.kt`（`GlassLiquidBackdropDrawable`、`draw`、`updateBackdrop`）
  - `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`（`captureContentBackdrop`；注意行数基线 ≤ 1566，辅助函数放 `ContentBackdropHost.kt` 保证净增 ≤ 0 或极小）
  - `app/src/main/java/io/legado/app/ui/book/audio/AudioPlayActivity.kt`（`captureContentBackdrop`）
  - `app/src/main/java/io/legado/app/ui/book/read/ReaderSelectionShareCoordinator.kt`（`captureContentBackdrop`、`captureWindowBackdrop`）
  - `app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt`（`rememberAppSurfaceState`）
  - `app/src/main/java/io/legado/app/ui/book/read/config/ReaderComposeComponents.kt`（`rememberReaderSheetFrost`）
  - `app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt`（内容玻璃加载块）
  - `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`（新增轻量耗时常量 `METRIC_CONTENT_GLASS_BUILD`）

- **核心设计**：
  1. **不触碰冻结 `ReadBookActivity.kt` 的 Raw 捕获协议**：
     - `ReadBookActivity.captureContentBackdrop` 当前实现为：`if (blurRadius <= 0) return null`，然后把 `blurRadius` 原样透传给 `selectionShareCoordinator.captureContentBackdrop` / `captureWindowBackdrop`。
     - 因此在 `ContentBackdropHost` 侧定义明确契约：
       - 接口增加带默认实现的 `fun captureRawContentBackdrop(gravity: BackdropCropGravity = BackdropCropGravity.BOTTOM, targetWidth: Int, targetHeight: Int): Bitmap? = null`（不破坏冻结类编译）；`BookInfoActivity` 与 `AudioPlayActivity` 覆写它（委托 `captureRawViewBackdrop`，保持 `BookInfoActivity.kt` ≤ 1566 行）。
       - 同时定义 `internal const val CONTENT_BACKDROP_RAW_BLUR_SENTINEL = Int.MAX_VALUE`：当 `host.captureRawContentBackdrop(...)` 返回 `null` 时（即 `ReadBookActivity` 路径），调用方以 `blurRadius = CONTENT_BACKDROP_RAW_BLUR_SENTINEL` 调用 `host.captureContentBackdrop(...)`；非冻结的 `ReaderSelectionShareCoordinator.captureContentBackdrop` 与 `captureWindowBackdrop` 识别该哨兵后**跳过 `stackBlurSoftware` 直接返回 1/3 降采样后的 `raw` 位图**（Q2 已拍板：EPUB 场景保留 `captureWindowBackdrop` 的 `PixelCopy` 窗口截屏以保证视觉 100% 无损，仅剥离其主线程 CPU 软模糊改为后台异步模糊）。
  2. **双管线无损渲染（API 33+ GPU 模糊优先，API < 33 后台软模糊立即回填；Q1 已拍板）**：
     - 保持既有早退语义：当 `params.blurDp <= 0f` 或 `ExploreGlassBackdrop.exploreSoftwareBlurRadius(...) <= 0` 时直接返回 `null`（不截屏、不强行模糊）。
     - 拆出非阻塞新入口 **`prepareContentGlassBackdrop(...)`**（内部绝不调用 `stackBlurSoftware`，返回含 `drawable`、可选待模糊 `raw` 与取消/释放句柄的 `ContentGlassBackdropHandle`），由 `AppSurfaceShell.rememberAppSurfaceState`、`ReaderComposeComponents.rememberReaderSheetFrost` 与 `MoreConfigDialog` 调用，再在 `LaunchedEffect` / `viewLifecycleOwner.lifecycleScope` 驱动异步软模糊。
     - 抽取纯 JVM 决策策略（例如 `ContentGlassPipelinePolicy.kt`）：
       - **管线 1（API 33+）**：主线程仅捕获 1/3 降采样 `raw` 位图，以 `backdrop = raw`、`backdropIsPreBlurred = false`、`blurSigmaPx = params.blurDp * metrics.density` 创建 `GlassLiquidBackdropDrawable`（首帧即完整 GPU 模糊 + 折射，零 CPU `stackBlurSoftware`）。
       - **惰性 AGSL 失败防锐利直画守卫**：因 `RowGlassLiquidRenderer` 在首次 `draw(canvas)` 才编译 `RuntimeShader` 并检查 `canvas.isHardwareAccelerated`，`GlassLiquidBackdropDrawable.draw(canvas)` 在 `!drewLiquid && !backdropIsPreBlurred` 时**严禁执行 `canvas.drawBitmap(usableBackdrop, ...)`**（防止未模糊的清晰正文直接漏出在弹窗背后），而是直接跳过底图绘制走下方半透磨砂壳层，并触发一次性 `onLiquidFallback` 回调将 `raw` 转交管线 2 在 `Dispatchers.Default` 软模糊，完成后通过 `updateBackdrop(blurred, preBlurred = true)` 立即回填（不做额外淡入动画）。
       - **管线 2（API < 33 或触发 `onLiquidFallback`）**：主线程捕获 1/3 降采样 `raw` 位图后，**立即**返回 `GlassLiquidBackdropDrawable(backdrop = null, backdropIsPreBlurred = true, ...)`（无底图时依然按材质绘制半透磨砂壳层，绝不闪纯色实底），并在调用方协程中把 `raw.stackBlurSoftware(blurRadius)` 切到 `Dispatchers.Default` 计算；完成后在主线程调用 `drawable.updateBackdrop(blurred, preBlurred = true)` **立即回填**（Q1：无额外淡入动画、零额外动画帧耗、E-Ink 天然 0ms）并安全回收 `raw`。
  3. **严格的位图生命周期与取消安全**：
     - `ContentGlassBackdropHandle` 持有明确的资源释放入口（`release()` + `AtomicBoolean disposed` 标记）：弹窗在后台模糊完成前关闭时，`DisposableEffect.onDispose` / `onDestroyView` 置位 `disposed = true` 并取消协程；后台任务结束发现已 `disposed` 则立刻回收 `blurred` / `raw`，绝不传给已销毁的 drawable；只有当 `updateBackdrop(blurred, preBlurred = true)` 成功交接后才由句柄的 `release()` 统一管理最终回收（且在 `drawable.updateBackdrop(null)` 断开引用后再回收，确保绘制期间不触碰已回收位图）。
  4. **轻量观测**：在 `prepareContentGlassBackdrop` / 异步模糊完成节点复用 `UiPerfMetrics.record(METRIC_CONTENT_GLASS_BUILD, ...)`，仅在耗时超过阈值时记日志（沿用 `UiPerfMetrics.shouldLogPerfMetric` 策略，不刷屏）。

#### 2.2 `MainThemeBackgroundLayer`、`ComposeThemeImageLayer` 与 `ExploreGlassBackdrop` 主线程零磁盘元信息与动图头读取
- **涉及文件与符号**：
  - `app/src/main/java/io/legado/app/App.kt`（`onCreate` 后台预热协程中同步预热 `MainThemeBackgroundMetaCache`）
  - `app/src/main/java/io/legado/app/ui/main/MainThemeBackgroundLayer.kt`（`MainThemeBackgroundLayer`、`MainThemeBackgroundState`、`MainThemeBackgroundSignature`、`MainThemeBackgroundMetaCache`）
  - `app/src/main/java/io/legado/app/ui/widget/compose/ComposeThemeImageLayer.kt`（`ComposeThemeImageState` 新增可选 `fileLength`/`fileLastModified` 字段，`ComposeThemeImage` 优先复用预探测文件戳，彻底消除组合期主线程 `file.length()` / `file.lastModified()`）
  - `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`（`refreshMainThemeBackground` 接入外部异步校验辅助函数，保持净增行数 ≤ 0，守住 1848 行基线）
  - `app/src/main/java/io/legado/app/ui/main/explore/ExploreGlassBackdrop.kt`（`backdrop` 改走缓存 + 异步 IO 探测，不再在主线程调用 `MainThemeBackgroundState.from(context)`）
- **核心设计**：
  1. **拆离“纯偏好签名”与“磁盘元信息”**：
     - `MainThemeBackgroundState.signature(context)` 不再在主线程调用 `File.isFile` / `canRead()` / `length()` / `lastModified()` 或 `FileUtils.exist(it)`，改为仅根据偏好键值与 `ThemeConfig` 缓存状态生成轻量 `MainThemeBackgroundPrefSignature`（纯内存/SharedPreferences 读取）。
  2. **冷启后台预热 + 进程缓存 + 同路径覆盖实时刷新（Q3 已拍板）**：
     - 在 `App.onCreate` 现有后台预热阶段（与 `ThemeConfig.prewarmBgImage` 同处）提前在 IO 线程预热 `MainThemeBackgroundMetaCache`（探测 `resolveBackgroundPath`、`fileLength`、`fileLastModified`、`animated`）。
     - `MainThemeBackgroundLayer` 组合期先用 `MainThemeBackgroundMetaCache.peek(prefSignature)` 同步取缓存状态并把 `fileLength`/`fileLastModified` 透传进 `ComposeThemeImageState`（消除 `ComposeThemeImage` 组合期主线程 `stat()`）；极端快启首帧未命中缓存时先显纯底色占位，通过 `LaunchedEffect(prefSignature, version)` 在 `Dispatchers.IO` 探测完成后一次性渲染，保证主线程严格 0 磁盘读且不触发重复 Glide 绑定。
     - **同路径壁纸覆盖/裁剪检测**：`MainActivity.refreshMainThemeBackground()`（含 `onResume` 路径）同步只比对无磁盘 `stat()` 的 `MainThemeBackgroundPrefSignature`；同时委托 `MainThemeBackgroundLayer.kt` 的外部协程辅助函数在 `Dispatchers.IO` 异步校验当前壁纸文件的 `(length, lastModified, animated)`，仅当磁盘元信息相对内存缓存确实变化时，才回主线程触发 `invalidateMainThemeBackground()` 递增 `mainBackgroundVersion` 并刷新液态玻璃——既保证主线程零 `stat()`，又保留同路径覆盖壁纸的实时刷新，同时守住 `MainActivity.kt` ≤ 1848 行基线。
     - **`ExploreGlassBackdrop.backdrop()` 同步治理**：改为先查 `MainThemeBackgroundMetaCache.peek(context)`（零磁盘读）；缓存命中且非 `animated && config.animatedSolid` 时按既有逻辑继续；缓存未命中时立即返回 `null` 壳层并转入已有 `onReady` 异步回调，在 `Dispatchers.IO` 完成 `MainThemeBackgroundMetaCache.resolveOnIo(context)` 后再决定构建底图或保持实底。

---

### Wave 3：全仓非冻结 UI 残留主线程阻塞拉网清扫 + 性能防回退门禁扩展（Q5/Q6 已拍板）

#### 3.1 全仓非冻结 UI 主线程同步查库拉网搬离 IO（单波收口）
保持 Wave 3 为单波一次改完，严守 6 个冻结文件与 `file_size_baseline.json` 基线（已走 `withContext(IO)` / `execute {}` / `flowOn(IO)` 的路径不重复改）：
1. **首批已实测确认点**：
   - **`ReadMenu.kt`**（`app/src/main/java/io/legado/app/ui/book/read/ReadMenu.kt`）：`updateButtonLayout`（`readMenuCustomButtonDao.all()` 迁 IO 并加版本号防乱序覆盖）、`handleCustomButtonClick` / `handleCustomButtonLongClick`（优先取内存当前章，否则 IO 查 `bookChapterDao.getChapter`）。
   - **`BookInfoComposeActivity.kt`** 与 **`BookInfoActivity.kt`**：`editSourceResult` 回调中的 `bookSourceDao.getBookSource(...)` 与 `onEditSource` 校验中的 `bookSourceDao.has(...)` 迁至 `lifecycleScope.launch { withContext(IO) { ... } }`（守住 `BookInfoActivity.kt ≤ 1566` 行）。
   - **`AddToBookshelfDialog.kt`**（`onFragmentCreated`）：首行 `appDb.bookDao.getBook(bookUrl)` 迁入协程 IO（切回主线程前校验 `isAdded`）。
2. **全仓拉网覆盖域（实施计划阶段先以 `rg`/符号实测出精确清单，逐项迁入 IO）**：
   - 覆盖 `app/src/main/java/io/legado/app/ui/` 下全部非冻结模块：书架（`ui/main/bookshelf/`）、首页（`ui/main/homepage/`）、发现（`ui/main/explore/`）、搜索（`ui/book/search/`）、听书（`ui/book/audio/`）、阅读记录（`ui/about/`）、书源/订阅/替换/字典/朗读等管理页及通用弹窗（`ui/book/source/`、`ui/rss/`、`ui/replace/`、`ui/dict/`、`ui/config/`、`ui/association/`）。
   - **贴线文件与高风险同步返回点豁免规则（Q6）**：若某处位于 `file_size_baseline.json` 贴线大文件（如 `ExploreFragment.kt`）或属于强耦合同步返回值方法（强改异步会破坏调用方契约或显著抬高回归风险），不强行拆改，统一使用 `// perf-token-ignore: <具体原因>` 留痕跳过。

#### 3.2 性能静态门禁扩展（`tools/check_ui_perf_hotspots.py`）
- **涉及文件**：
  - `tools/check_ui_perf_hotspots.py`
  - `tools/test_check_ui_perf_hotspots.py`（由测试方或后续单测阶段补测；本方案明确新增规则与用例规格）
- **新增 2 条零误报规则**（沿用 `// perf-token-ignore: <reason>` 豁免机制与 6 冻结文件豁免）：
  1. `REMEMBER_SYNC_HEAVY_IO`：扫描 `app/src/main/java/io/legado/app/ui/**/*.kt` 的 `remember(...) { ... }` 块内是否直接调用 `ImageTypeUtils.isAnimatedImage(`、`stackBlurSoftware(`、同步版 `buildContentGlassBackdrop(` 或 `MainThemeBackgroundState.from(`（非阻塞新入口 `prepareContentGlassBackdrop(` 不触发误报，从而与 Wave 2.1/2.2 完全自洽）。
  2. `UI_SYNC_COVER_THUMB_EXISTING`：扫描 `app/src/main/java/io/legado/app/ui/**/*.kt` 中直接调用 `CoverThumbnailCache.existing(` 的位置（引导 UI 路径统一走 `CoverThumbnailCache.existingOnIo(` 或 `peekExisting(`；对贴线大文件 `ExploreFragment.kt` 中已位于后台协程的调用按 Q6 用 `// perf-token-ignore: <原因>` 显式标注豁免）。

---

### Wave 4：Baseline Profile 旅程扩展（Q7 已拍板）

- **涉及文件与符号**：
  - `baselineprofile/src/main/kotlin/io/legado/app/baselineprofile/BaselineProfileGenerator.kt`
- **核心设计**：
  1. 保留现有 `startup()`（`includeInStartupProfile = true`）与 `shelfScroll()`（`includeInStartupProfile = false`）。
  2. 新增 `mainNavigationAndDiscovery()`（`includeInStartupProfile = false`）：
     - 在主界面底部导航栏按安全定位（优先 `contentDescription` / 文本匹配，超时不抛异常）依次切换至「首页 / 发现 / 我的」等可见 Tab，执行数屏平滑滑动，覆盖首页、发现与书架之间切换及列表卡片渲染热路径；
     - 触发顶部搜索入口并安全返回（覆盖搜索页首帧组合路径）；
     - **阅读高频链路（Q7 纳入，0 改动 6 个冻结生产文件）**：若书架存在可点书籍卡片，点击进入书籍详情页并滑动，继而点击「阅读 / 开始阅读」进入阅读页并执行数次左右/上下翻页手势，最后安全返回书架（空书架或按钮未命中时平滑跳过不失败），让书情渲染、阅读页打开与翻页热路径全部进入 ART AOT 预编译。
  3. 明确真机/模拟器采集与同步到 `app/src/main/baseline-prof.txt` 的操作命令（供用户在有 root 设备/API 33 模拟器时执行，不阻塞 Wave 1–3 代码合入）。

---

## 6. 留给实施者的裁量边界（Left to the Builder）

以下实现细节无需再次向用户确认，由实施者在编写计划与代码时按仓库约定自行决定：
- `CoverThumbnailCache` 内存索引上限（建议 512–1,024 条）与目录清理节流阈值（建议 60s / 24 次写入）的精确常量与纯 JVM 策略类拆分方式。
- `CoverImageView` 在非 Compose 场景下异步探测磁盘缩略图时的取消令牌实现（View tag / generation counter）。
- `GlassLiquidBackdropDrawable` 触发 `onLiquidFallback` 时的单次触发去重实现（例如 `AtomicBoolean` 或标志位），确保首次 `draw(canvas)` 回退后仅派发一次后台软模糊。
- `BookInfoActivity.kt` / `MainActivity.kt` 若需新增辅助逻辑时的外置抽离位置（硬约束：不得突破 `file_size_baseline.json`）。
- Wave 3 全仓拉网时对每处真实主线程 `appDb.*` 的迁移方式（`lifecycleScope.launch` / `viewScope` / `execute {}`）与 `isAdded` / 版本号防竞态守卫；以及按 Q6 对贴线大文件或高风险同步返回点的 `// perf-token-ignore: <具体原因>` 豁免判断。

---

## 7. 验收与验证标准

> 说明：遵循工作区与角色分工规则（运动员 ≠ 裁判），Antigravity 实施阶段负责代码改动、`:app:compileAppDebugKotlin` 编译检查与全部静态门禁；JVM 单元测试补充/运行、APK 打包与真机验证由独立测试/发版方或用户执行。

1. **编译检查**：`./gradlew :app:compileAppDebugKotlin` → `BUILD SUCCESSFUL`（新增 0 警告）。
2. **全量静态门禁 0 违规**：
   - `python3 tools/check_ui_perf_hotspots.py --strict` → 0 违规（含新增 2 条规则）
   - `python3 tools/check_glass_governance.py` → PASS
   - `python3 tools/check_ui_component_governance.py` → PASS
   - `python3 tools/check_visual_tokens.py --strict` → 0 违规
   - `python3 tools/check_ui_layout_tokens.py --baseline` → 0 回归
   - `python3 tools/check_file_size.py` → 0 违规（`MainActivity.kt ≤ 1848`、`BookInfoActivity.kt ≤ 1566`、`ExploreFragment.kt ≤ 3624`）
   - `python3 tools/check_work_ledger.py` → PASS
3. **冻结红线校验**：`git diff --name-only` 确认 6 个冻结文件与 `.dsh/dsh-memory/` 零改动。
4. **建议独立测试方补充并执行的定向单测**：
   - `CoverThumbnailTrimGateTest`（节流间隔、写入计数触发、单飞防重入）
   - `CoverThumbnailCacheIndexTest`（内存索引命中、落盘更新、外部删除失效、内存回收清空）
   - `ContentGlassPipelinePolicyTest`（API 33+ GPU 路径、API < 33 异步软模糊路径、取消/销毁不泄漏与不二次回收）
   - `MainThemeBackgroundMetaCacheTest`（纯偏好签名不触盘、缓存命中与版本失效）
   - `python3 -m unittest tools/test_check_ui_perf_hotspots.py`（含新增 2 条规则正反例）
5. **建议真机体验抽检点**：
   - 书架/首页/发现快速甩屏 5–10 屏：无连续掉帧、封面不闪烁且不串图；
   - 书情页/听书页/阅读页（非 EPUB 与 EPUB）反复点开/秒关毛玻璃弹窗与阅读设置抽屉：无首帧卡顿、无实底闪变、无 recycled bitmap 崩溃；
   - 日夜切换、更换自定义壁纸/动图壁纸、E-Ink 开关切换：壁纸与玻璃状态实时正确更新。
