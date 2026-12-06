# 性能 / 内存 / 启动耗时 & WebDAV/备份可靠性加固实施计划

> **执行说明**：按任务顺序使用 `subagent-driven-development`（推荐）或 `executing-plans` 逐项实施，以复选框（`- [ ]`）跟踪进度。

**Goal:** 一次性解决 4 个已实测定位的高体感与数据安全隐患：① 发现页快速滑动与展开时的玻璃背景/监听器重复创建卡顿；② WebDAV 云进度重复拉取、`syncTime` 未落库与恢复锁外竞态；③ `App.onCreate` 冷启动首屏 7 路全表 DB/磁盘清理抢锁；④ `App` 缺少全局 `onTrimMemory` 内存分级回收。

**Architecture:** 坚持 Ponytail 最小完整改动——只修根因、复用现有组件、零新依赖。每个任务先抽纯 Kotlin 策略函数/状态机并补 JVM 单测（`GlassSignatureGate`、`CloudProgressSyncPolicy`、`StartupMaintenanceGate`、`AppMemoryTrimPolicy`），再接入对应 Android 入口，4 个任务完全独立、逐项提交。

**Tech Stack:** Kotlin 2.3.10, Android SDK (`minSdk 21`), OkHttp 5.3.2, Room 2.7.1, Glide 5.0.5, JUnit 4 (`./gradlew testAppDebugUnitTest`).

**Spec:** 本轮用户目标（WebDAV + 本地备份可靠性 + 发现页展开/快滑卡顿 + 全仓启动/内存治理），已对照 3.8.1 代码核实并排除已安全项（`WebDav.check()` 已区分 401 与网络异常，不重复改）。

## Global Constraints

- `minSdk 21`（`app/build.gradle:67`）；零新增第三方依赖。
- **Task 1 视觉与治理约束**：100% 保留现有四档玻璃质感，严禁为了提速将发现页展开子按钮降级成纯色实底；仅通过 `wallpaperGlassSignature(context)` 签名缓存消除重复创建与重复挂 `TrackerBinding` 监听，确保 `tools/check_glass_governance.py` 通过且切主题/玻璃档/壁纸开关后立刻重铺。
- **Task 2 WebDAV 同步约束**：不改动 Room Schema；云端进度 `<=` 本地时**只推进本地 `syncTime`、不反向批量回传覆盖云端**；`AppWebDav.upConfig()` 仅校验根目录，其余 7 个子目录改为首次上传该类数据时按需 `makeAsDir()`（列取不存在目录由 404 → `ObjectNotFoundException` 静默返回空列表）。
- **Task 3 冷启动错峰约束**：`Cronet.preDownload`/词典/云进度延迟 2 秒；7 路全表 DB/磁盘清理与 `SourceHelp.adjustSortNumber()` 延迟 4 秒 + 24 小时 `StartupMaintenanceGate` 节流（用户手动触发的清理缓存不受节流影响）。
- **Task 4 内存分级约束**：`TRIM_MEMORY_UI_HIDDEN` / `TRIM_MEMORY_RUNNING_LOW` 仅做温和回收（Glide `trimMemory` + 清理非脏 `exploreInfoMapList`），仅 `RUNNING_CRITICAL` / `BACKGROUND` / `COMPLETE` 才调用 `Glide.clearMemory()`；绝不清空活跃阅读章节或 `needSave == true` 的未落盘 `InfoMap`。
- 每个任务完成后须全部通过：`./gradlew compileAppDebugKotlin`、`./gradlew testAppDebugUnitTest` 及 4 个仓库治理脚本（`tools/check_settings_mapping.py`、`tools/check_r58_resources.py`、`tools/check_ui_component_governance.py`、`tools/check_glass_governance.py`）。

## Review Focus

1. **发现页玻璃签名失效感知（Task 1）**：缓存 `llTitle` 与 `flexbox` 子控件的玻璃背景时，必须使用 `wallpaperGlassSignature(context)`（含壁纸开关与玻璃档位），确保用户切换日/夜间模式、切 solid/clear/glass 档或开关壁纸后返回发现页能立刻重铺，绝不残留旧材质。
2. **发现页回收池不泄露滚动监听（Task 1）**：当 `flexbox` 子控件进入回收池但不再重新挂载、或 `ExploreAdapter` 销毁时，不得留存悬空的 `TrackerBinding` 监听滚动；同时复用池命中同签名控件时零重新 attach。
3. **云进度拉取区分 404 与网络错误 + 推进 `syncTime`（Task 2）**：远端返回 404（不存在）不记错误日志；网络/5xx 失败不推进 `syncTime` 以便下次重试；远端文件存在且进度 `<=` 本地时必须推进 `syncTime` 到 `file.lastModify`（或当前时间）防止每次冷启动重复下载。
4. **冷启动清理节流不阻断紧急修复（Task 3）**：24 小时节流仅作用于周期性全表清理（`BookHelp.clearInvalidCache`、`searchBookDao.clearExpired`、`RuleBigDataHelp.clearInvalid`、`SourceRecycleBinHelp.cleanupExpired`、`SourceHelp.adjustSortNumber` 等），绝不延迟 `SecurePrefs.migrateIfNeeded`、`RestoreSnapshot.cleanupOrphans` 或 `BookshelfMatcher.start()`。
5. **`onTrimMemory` 不误伤未落盘数据（Task 4）**：`TRIM_MEMORY_UI_HIDDEN` / `TRIM_MEMORY_RUNNING_LOW` 触发释放 `ExploreAdapter.exploreInfoMapList` 前，必须跳过或先跳过 `needSave == true` 条目（或仅裁剪非脏缓存），避免丢失用户刚在发现页勾选的筛选条件。

## File Structure

- **Task 1（发现页快滑与展开卡顿根治）**
  - Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreAdapter.kt:120-145,525-580` — 在 `llTitle` 与池化子控件上记录上次套用的 `wallpaperGlassSignature`（存 View tag），签名未变直接跳过 `GlassSurface.rowBackground` / `filletControlBackground` 重建与重复 `TrackerBinding` 绑定；`onDetachedFromRecyclerView` 清理回收池中残留 View 的玻璃跟踪。
  - Test: `app/src/test/java/io/legado/app/ui/main/explore/ExploreGlassBindCacheTest.kt`（验证签名命中跳过、签名变更重绑的纯判定逻辑）。
- **Task 2（WebDAV 与云同步进度可靠性加固）**
  - Create: `app/src/main/java/io/legado/app/help/CloudProgressSyncPolicy.kt` — 纯 Kotlin 进度同步结果分类（`Found` / `NotFound` / `Error`）与 `syncTime` 推进决策。
  - Modify: `app/src/main/java/io/legado/app/help/AppCloudStorage.kt:830-900`、`app/src/main/java/io/legado/app/help/AppWebDav.kt:80-145,470-565` — 上传成功持久化 `syncTime`；`getBookProgress` 区分 404 与异常；`downloadAllBookProgress` 限 4 并发并正确推进 `syncTime`；`AppWebDav.restoreWebDav` 统一走 `Restore.restoreLocked` 锁内下载解压；`AppWebDav.upConfig` 按需懒建子目录而非每次串行 8 次 `makeAsDir`。
  - Modify: `app/src/main/java/io/legado/app/lib/webdav/WebDav.kt:380-415` — `checkResult` 对 HTTP 404 统一抛出 `ObjectNotFoundException`（兼容非坚果云 WebDAV）。
  - Test: `app/src/test/java/io/legado/app/help/CloudProgressSyncPolicyTest.kt`
- **Task 3（冷启动后台雪崩错峰与每日维护节流）**
  - Create: `app/src/main/java/io/legado/app/help/StartupMaintenanceGate.kt` — 纯 Kotlin 24 小时维护节流判定。
  - Modify: `app/src/main/java/io/legado/app/App.kt:120-215` — 将 7 路全表 DB/磁盘清理与 `adjustSortNumber` 延迟 4 秒（避开首屏渲染与 Room WAL 锁竞争）并受 24h 节流门禁保护；`downloadAllBookProgress` 延迟 2 秒后执行。
  - Test: `app/src/test/java/io/legado/app/help/StartupMaintenanceGateTest.kt`
- **Task 4（应用级 `onTrimMemory` 内存分级回收）**
  - Create: `app/src/main/java/io/legado/app/help/AppMemoryTrimPolicy.kt` — 纯 Kotlin 内存裁剪级别判定（`NONE` / `MODERATE` / `AGGRESSIVE`）。
  - Modify: `app/src/main/java/io/legado/app/App.kt` — 覆写 `onTrimMemory(level)`，按级别释放 Glide 内存缓存与非脏进程内缓存（如 `ExploreAdapter.trimMemory()`），保护活跃阅读页与未落盘状态。
  - Test: `app/src/test/java/io/legado/app/help/AppMemoryTrimPolicyTest.kt`

---

### Task 1: 根治发现页快速滑动与展开卡顿（玻璃背景签名缓存）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreAdapter.kt:120-145,525-605`
- Test: `app/src/test/java/io/legado/app/ui/main/explore/ExploreGlassBindCacheTest.kt`

**Interfaces:**
- Consumes: `io.legado.app.ui.glass.wallpaperGlassSignature(context)`、`GlassSurface.rowBackground`、`GlassSurface.filletControlBackground`、`GlassSurface.releaseBackgroundTracking`。
- Produces:
  - `internal fun shouldRebindGlassBackground(lastSignature: String?, currentSignature: String, hasBackground: Boolean): Boolean`
  - `ExploreAdapter.onDetachedFromRecyclerView(recyclerView: RecyclerView)`（释放池内 View 的玻璃位置跟踪）

- [ ] **Step 1: 编写 `ExploreGlassBindCacheTest.kt` 失败单测**

断言：① `lastSignature == currentSignature && hasBackground == true` 返回 `false`（快滑复用直接跳过）；② `lastSignature != currentSignature`（切换主题/玻璃档/壁纸开关）返回 `true`；③ `hasBackground == false` 返回 `true`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.main.explore.ExploreGlassBindCacheTest"`
Expected: FAIL（未定义 `shouldRebindGlassBackground`）。

- [ ] **Step 3: 在 `ExploreAdapter.kt` 实现签名缓存与池清理**

- 在 `convert()` 中计算 `val glassSig = wallpaperGlassSignature(context)`，用 View tag 记录 `llTitle` 上次绑定的签名；仅当 `shouldRebindGlassBackground(lastSig, glassSig, llTitle.background != null)` 为 `true` 时才调用 `GlassSurface.rowBackground(...)` 并写回 tag。
- 在 `View.applyGlassControlBackground(glassSig: String)` 中同样先比对 View tag 签名，命中同签名直接返回，避免每次展开 24+ 个池化控件都重新分配 Drawable 与挂载 `TrackerBinding`。
- 覆写 `onDetachedFromRecyclerView`：遍历 `recycler` / `textRecycler` / `selectRecycler` 调 `GlassSurface.releaseBackgroundTracking(view)` 并清空池，防止离屏后残留监听。

- [ ] **Step 4: 运行单测、编译与 4 个治理脚本（重点确认 `check_glass_governance.py` 通过）**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.main.explore.ExploreGlassBindCacheTest"`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。

- [ ] **Step 5: 提交**

提交信息：`perf(explore): cache glass background binding by signature to eliminate scroll and expand jank`。

---

### Task 2: WebDAV 与云同步进度可靠性加固

**Files:**
- Create: `app/src/main/java/io/legado/app/help/CloudProgressSyncPolicy.kt`
- Modify: `app/src/main/java/io/legado/app/lib/webdav/WebDav.kt:380-415`
- Modify: `app/src/main/java/io/legado/app/help/AppCloudStorage.kt:830-900`
- Modify: `app/src/main/java/io/legado/app/help/AppWebDav.kt:80-145,470-565`
- Test: `app/src/test/java/io/legado/app/help/CloudProgressSyncPolicyTest.kt`

**Interfaces:**
- Consumes: `BookProgress`、`ObjectNotFoundException`、`Restore.restoreLocked`、`appDb.bookDao`。
- Produces:
  - `sealed class ProgressFetchResult { data class Found(val progress: BookProgress); object NotFound; data class Error(val throwable: Throwable) }`
  - `enum class SyncMergeAction { APPLY_REMOTE_AND_MARK_SYNCED, MARK_SYNCED_ONLY, RETRY_LATER }`
  - `object CloudProgressSyncPolicy`：`fun decide(localChapter: Int, localPos: Int, fetchResult: ProgressFetchResult): SyncMergeAction`

- [ ] **Step 1: 编写 `CloudProgressSyncPolicyTest.kt` 失败单测**

覆盖：① `Found` 且远端章节/位置领先本地 → `APPLY_REMOTE_AND_MARK_SYNCED`；② `Found` 且远端落后或等于本地 → `MARK_SYNCED_ONLY`（推进 `syncTime`，避免下次启动反复拉取）；③ `NotFound` → `MARK_SYNCED_ONLY`；④ `Error` → `RETRY_LATER`（绝不推进 `syncTime`）。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.CloudProgressSyncPolicyTest"`
Expected: FAIL。

- [ ] **Step 3: 实现 `CloudProgressSyncPolicy.kt` 并补齐 `WebDav` 404 识别**

- 在 `WebDav.kt` 的 `checkResult()` 中，当 `response.code == 404` 时统一抛出 `ObjectNotFoundException(...)`（兼容坚果云与标准 WebDAV 服务端）。
- 实现 `CloudProgressSyncPolicy`。

- [ ] **Step 4: 加固 `AppCloudStorage.kt` 与 `AppWebDav.kt`**

- `uploadBookProgress(book)` 上传成功后，除更新内存 `book.syncTime` 外，同步持久化 `syncTime` 到 `appDb.bookDao`（复用现有更新方法或 `updateSyncedProgress`/轻量更新，防止重启丢失）。
- `getBookProgressResult(book)` 返回 `ProgressFetchResult`（保留旧 `getBookProgress(book): BookProgress?` 签名转发调用以保持零破坏）：捕获 `ObjectNotFoundException` 返回 `NotFound` 且不刷错误日志；其他异常返回 `Error`。
- `downloadAllBookProgress()`：使用 `Semaphore(4)` 限 4 并发拉取（防坚果云限流又提速 4 倍）；按 `CloudProgressSyncPolicy.decide(...)` 决策，遇到 `MARK_SYNCED_ONLY` 也推进 `syncTime = maxOf(file.lastModify, System.currentTimeMillis())`，杜绝下次冷启动重复拉取。
- `AppWebDav.restoreWebDav(name)`：改用 `Restore.restoreLocked(path = Backup.backupPath, sourceFileName = name) { ... }` 将下载与解压纳入 `Backup.mutex` 互斥锁，与 `AppCloudStorage.restore()` 对齐。
- `AppWebDav.upConfig()`：去掉启动时串行 8 次 `makeAsDir()`（保留 `rootWebDavUrl` 校验，其余子目录仅在真正上传/列取前按需创建，大幅减少冷启动/切网时的 WebDAV 往返与坚果云 429 限流）。

- [ ] **Step 5: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.CloudProgressSyncPolicyTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 6: 提交**

提交信息：`fix(sync): harden WebDAV restore locking, persist syncTime, and bound progress sync concurrency`。

---

### Task 3: 冷启动后台雪崩错峰与每日维护节流

**Files:**
- Create: `app/src/main/java/io/legado/app/help/StartupMaintenanceGate.kt`
- Modify: `app/src/main/java/io/legado/app/App.kt:120-215`
- Test: `app/src/test/java/io/legado/app/help/StartupMaintenanceGateTest.kt`

**Interfaces:**
- Consumes: `AppConfig` / `defaultSharedPreferences`。
- Produces:
  - `object StartupMaintenanceGate`：`const val DEFAULT_INTERVAL_MS = 24L * 60 * 60 * 1000`、`fun shouldRun(lastRunAtMs: Long, nowMs: Long, intervalMs: Long = DEFAULT_INTERVAL_MS): Boolean`

- [ ] **Step 1: 编写 `StartupMaintenanceGateTest.kt` 失败单测**

覆盖：`lastRunAtMs == 0L` 返回 `true`；间隔 1 小时返回 `false`；间隔 >= 24 小时返回 `true`；系统时间回调（`nowMs < lastRunAtMs`）返回 `true`（防时钟回拨永久饿死）。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.StartupMaintenanceGateTest"`
Expected: FAIL。

- [ ] **Step 3: 实现 `StartupMaintenanceGate.kt` 并错峰 `App.kt` 冷启动后台任务**

- 将 `App.onCreate` 后台初始化分为 3 层：
  1. **即时必须层（t = 0s）**：`prewarmBgImage`、`prewarmUiTypefaces`、`SecurePrefs.migrateIfNeeded`、`appDb.openHelper.writableDatabase`、`RestoreSnapshot.cleanupOrphans`、`LogUtils.init`、`createNotificationChannels`、`LiveEventBus`、`DefaultData.upVersion`、`initRhino`、`BookshelfMatcher.start()`、`AutoTaskService.restoreSchedule`。
  2. **延后非首屏层（`delay(2000)`）**：`Cronet.preDownload()`、简繁词典预加载、`AppCloudStorage.downloadAllBookProgress()`（避开首屏书架 Room 查询与封面解码高峰）。
  3. **每日维护层（`delay(4000)` + `StartupMaintenanceGate` 24h 节流）**：7 路全表/磁盘清理（`cacheDao.clearDeadline`、`searchBookDao.clearExpired`、`clearUnsafeRows`、`RuleBigDataHelp.clearInvalid`、`BookHelp.clearInvalidCache`、`Backup.clearCache`、`SourceRecycleBinHelp.cleanupExpired`、`ReadBookConfig.clearBgAndCache`）与 `SourceHelp.adjustSortNumber()`；全部跑完后记录 `lastMaintenanceRunAt` 到偏好。

- [ ] **Step 4: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.StartupMaintenanceGateTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 5: 提交**

提交信息：`perf(startup): defer non-critical cold-start work and throttle daily DB/disk cleanup`。

---

### Task 4: 应用级 `onTrimMemory` 内存分级回收

**Files:**
- Create: `app/src/main/java/io/legado/app/help/AppMemoryTrimPolicy.kt`
- Modify: `app/src/main/java/io/legado/app/App.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/ExploreAdapter.kt`（提供 `companion object { fun trimMemory(aggressive: Boolean) }` 清理非脏 `exploreInfoMapList`）
- Test: `app/src/test/java/io/legado/app/help/AppMemoryTrimPolicyTest.kt`

**Interfaces:**
- Consumes: `ComponentCallbacks2.TRIM_MEMORY_*` 常量、`Glide.get(this).trimMemory(level)`。
- Produces:
  - `enum class MemoryTrimTier { NONE, MODERATE, AGGRESSIVE }`
  - `object AppMemoryTrimPolicy`：`fun classify(level: Int): MemoryTrimTier`

- [ ] **Step 1: 编写 `AppMemoryTrimPolicyTest.kt` 失败单测**

断言：`TRIM_MEMORY_RUNNING_MODERATE`（5）→ `NONE`；`TRIM_MEMORY_RUNNING_LOW`（10） / `TRIM_MEMORY_UI_HIDDEN`（20）→ `MODERATE`；`TRIM_MEMORY_RUNNING_CRITICAL`（15） / `TRIM_MEMORY_BACKGROUND`（40） / `TRIM_MEMORY_COMPLETE`（80）→ `AGGRESSIVE`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.AppMemoryTrimPolicyTest"`
Expected: FAIL。

- [ ] **Step 3: 实现 `AppMemoryTrimPolicy.kt` 并在 `App.kt` 接入 `onTrimMemory(level)`**

- `App.onTrimMemory(level)`：先转发 `Glide.get(this).trimMemory(level)`；当 `tier >= MODERATE` 时调用 `ExploreAdapter.trimMemory(aggressive = tier == AGGRESSIVE)`（仅驱逐 `needSave == false` 的条目，保护未保存的筛选状态）；`AGGRESSIVE` 时同时执行 `Glide.get(this).clearMemory()`（确保在主线程安全执行或按 Glide API 约定调用）。

- [ ] **Step 4: 运行全量单测、编译与 4 个治理脚本**

Run: `./gradlew testAppDebugUnitTest`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。

- [ ] **Step 5: 提交**

提交信息：`perf(memory): add tiered App.onTrimMemory cleanup for Glide and non-dirty caches`。
