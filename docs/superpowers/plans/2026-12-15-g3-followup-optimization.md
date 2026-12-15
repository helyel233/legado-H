# G3-FOLLOWUP 性能收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 用 3 个低风险代码任务消除 2026-12-15 真机日志里最确定的浪费（自动预缓存重复提交、重建触发的备份查询/日志、冷启动壁纸双解码、书情页打点缺失与主题编译日志刷屏），再用一轮受控真机采样裁决 G3-W3。

**Architecture:** 能抽成纯策略的判断一律放新文件（`BackupSyncGate`、`UiPerfMetrics` 的映射/阈值函数），Android 层只做一行接线；缓存记账收口到 `CacheBookModel.onSuccess` 这一处成功回调，不改冻结文件。W3 不当场拍板，先按固定采样口径复测，再由判定规则决定保留还是回滚。

**Tech Stack:** Kotlin / Android；JUnit4 纯 JVM 单测（无 Robolectric、无 `Context`）。

**Spec:** [2026-12-14-g3-performance-optimization.md](2026-12-14-g3-performance-optimization.md)（G3 的验收口径与 W2/W3 准入判据）＋ 2026-12-15 真机日志 `appLog-26-12-15_16-41-05.382.txt` 的实测证据（原文件在 `/Users/zego/个人/待处理/logs/logs/`，不入库；摘要见下节）。

**Baseline:** `5423b49f7`（H.3.10.10 / 29862575）。工作区当前另有 18 行 `git status` 的未提交改动（与本方案无关）；**禁止 `git add -A`，每条提交只暂存本条任务的 `Files:` 路径**。

## 0. 证据摘要（2026-12-15 16:41:05–16:44:59 真机日志）

设备 vivo V2417A / Android 16；日志 2092 行，无异常 / OOM / `MAIN THREAD STALLED`。

| 观察 | 实测 | 结论 |
|---|---|---|
| `theme_token_compile_ms` | 1045 条，avg 0.12ms，p95 0.35ms，max 1.35ms；应用内 64 样本环 p95≈0.23ms | W2 后低于 0.5ms 准入线；但占全日志 50%，打点噪声过大 |
| `main_tab_switch` | 53 条：整体 p95 25.60ms、max 46.24ms；7 条是重建期（avg 5.36ms）。除去后相邻 41 次 avg 14.20ms（12 次 >16.7ms，max 25.60），跨 Tab 5 次 avg 22.99ms（3→0 两次 avg 38.4ms，max 46.24ms @16:42:13.151） | 这次样本里 W3 的“跨 Tab 与相邻差值收敛”不成立；但跨 Tab 只有 5 次、没有玻璃开/关分层 → 见 Task 4 受控复采 |
| 重建 | 16:41:56.871→16:42:05.511 发生 7 次 `RECREATE` 完整重建（post→onResume 95–197ms）；窗口内 983 行日志里 562 行是 token 编译 | 每次重建都会带上 `backupSync()` 与 `Backup.autoBack()` |
| WebDAV 根列表 | 7 次重建后各列一次（544/533/612/548/489/489/692ms），连同首次 523ms 与 `bookProgress/` 一次，共 9 次 / 4.97s | `backupSync()` 无节流，随 Activity 重建重复发请求 |
| 自动备份跳过 | `Backup.autoBack` 的跳过分支写 3 行（中文 + 英文 + `LogUtils.d`），本次 8 轮 = 24 行 | 7 轮来自重建期的 `MainActivity.onDestroy`，1 轮来自 `ReadBookActivity.onCreate` |
| 自动预缓存 | 16:42:16.801 / 19.447 / 19.682 三个 `SESSION_CREATED`，同一本书，`units=2`；`CacheBookService onStartCommand` 每 session 两次，`i.start=93` 与 `97`；三个任务都在 ~50ms 内 `SUCCEEDED` | 同一批章节在 3 秒内被重复提交 3 次；见 Task 1 |
| `book_info_open_ms` | 0 条；同期 `BookInfoComposeActivity` 创建 11 次 | `BaseActivity.resolvePerfOpenMetricName()` 只认 `"BookInfoActivity"`，实际页面是 `BookInfoComposeActivity` |
| 冷启动壁纸 | `theme_bg_decode_io` 两次：130.12ms 与 169.71ms（均 `blur=6`，同一毫秒级完成） | 已实锤：`App.onCreate` 的 `ThemeConfig.prewarmBgImage` 用 `resources.displayMetrics`，而 `BaseActivity.upBackgroundImage` 用 `windowManager.windowSize`（Android 11+ 扣除了 systemBars/cutout），导致 `decodeKey` 100% miss；见 Task 3 统一口径 |

## 范围裁决（请评审时确认）

1. **本轮只做 3 个代码任务 + Task 4 复采**。不碰 2026-12-14 冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
2. **Task 1 只解决“同一次阅读会话内成功一次仍反复提交”**。`ReadBook.downloadedChapters` 在换书时会 `clear()`（`ReadBook` 里），跨会话的第一次仍会重复提交一次；彻底去重需要改冻结的 `ReadBook.preDownload`（或给它一个 `BookHelp.hasContent` 查询），**需用户另行授权**，本轮不做。
3. **W3 不在代码任务里直接回滚**。先按 Task 4 固定口径复采，按判定规则决定是否进入 A/B 对比。判定规则：受控样本中 `main_tab_switch` p95 > 16.6ms **且** 跨 Tab 平均 − 相邻 Tab 平均 ≥ 5ms → 触发 **A/B 对比**（本地临时 `git revert e538e2d8e` 后按同口径复测；仅在跨 Tab 未明显变慢或 `main_activity_first_frame` 明显变快时才保留回滚提交，否则撤销 revert 保留 W3）；否则直接保留并在 G3 计划里写明收敛。
4. **冷启动壁纸双解码本轮直接修复并补 0 行尺寸探针**：`BaseActivity.upBackgroundImage()` 两处 `ThemeConfig.resolveBgImageSpec(...)` 统一改用 `resources.displayMetrics`（与 `ThemeConfig.prewarmBgImage(this@App)` 对齐，既避免对 `Application` 调 `WindowManager` 触发 Android 12+ StrictMode `IncorrectContextUseViolation`，也与 `decorView` / `CenterCropBitmapDrawable` 全屏口径一致）；同时保留 `ThemeConfig.decodeAndCacheBgEntry` 的 `${spec.widthPixels}x${spec.heightPixels}` tag 探针（`ThemeConfig.kt` 0 行增量），借 Task 4 确认冷启动只解码 1 次。
5. **堆 29%→49%（80.06MB→132.17MB / 2.96s）不作泄漏结论**：是未 GC 的 `Runtime` 采样，仅记录为待观察；`AppFreezeMonitor` 的 1665ms 也没有主线程堆栈，不当 ANR。
6. **`theme_token_compile_ms` 快样本只从“逐条日志”里去掉，仍进 `UiPerfTracker` 的统计**：回归判断仍看诊断导出的 `dumpSummary`（p95 由 64 样本环计算）。慢样本阈值定为 **2.0ms**（本次 max 1.35ms 的 >5 倍）。
7. **`backupSync()` 的节流间隔定为 5 分钟 / 进程**；进程重启后第一次放行，且 `tryAcquire()` 在发 `AppCloudStorage.lastBackup()` 之前即锁定 5 分钟（首次断网/超时失败同样锁 5 分钟，防止离线高频重建风暴）。`MainActivity.onDestroy` 中的 `BookHelp.clearInvalidCache()` 与 `Backup.autoBack(this)` 一并改为只在 `isFinishing` 时触发；`Backup.autoBack` 开头 `!shouldBackup()` 直接快速返回（不启协程、不抢锁）且跳过分支只记 1 行中文日志。

## Global Constraints

- 编译：`./gradlew :app:compileAppDebugKotlin --offline`（flavor `app`）。
- 每波收尾必跑（来自 G3 计划 §4）：`tools/check_settings_mapping.py`、`check_r58_resources.py`、`check_work_ledger.py`、`check_glass_governance.py`、`check_night_key_pairs.py`、`check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`、`check_file_size.py`，再跑全量 `:app:testAppDebugUnitTest --offline`。末轮必须报 `tests / failures / errors / skipped` 原始数字。
- **贴线**：`MainActivity.kt` 当前 1847 行（距基线 1849 有 2 行余量，Task 2 净增须 ≤ 0）；`ThemeConfig.kt` 当前 1404 行（基线 1411，Task 3 仅改 tag 字符串，0 行增量）。`BookInfoActivity.kt`、`HomepageViewModel.kt`、`ExploreFragment.kt` 不动。
- **冻结**：见 §范围裁决 1。改 `CacheBook.kt` 不改 `ReadBook.kt`，改 `MainActivity.kt` 不改 `ReadBookActivity.kt`。
- **行号纪律**：文档/评审引用代码位置写「文件名 + 符号名」（本文已用 `grep -n` 实测）；不得只写 `file:123-456`。
- **测试角色**：实现者不得自审 / 自验收；独立评审是收尾前提（`docs/harness-test-contract.md`）。若用户明确要求合并角色，按契约 §6 在台账写 `[角色合并]`。
- **提交**：一任务一提交；只 `git add` 任务列出的文件；不得把工作区其他未提交改动带入。功能提交与 `CHANGELOG.md` / `updateLog.md` 分开。
- **台账**：每波开工前在 `docs/agent-work-ledger.md` 登记/认领 `G3-FOLLOWUP-W<n>`（认领者 `dsh:lead` 或实际执行者），收尾填 commit；最后跑 `python3 tools/check_work_ledger.py`。
- **纯 JVM 单测**：新策略不引 `Context` / Android Framework / `AppConfig` 非常量；时钟用构造参数注入。

## Review Focus

1. **批量缓存成功后仍反复建 session / 跨书污染**：同一会话下一次翻页不应再为 93/97 发 `SESSION_CREATED`，且后台缓存 B 书时绝不能把章节号写进正在阅读的 A 书 `ReadBook.downloadedChapters` → Task 1 的 `CacheBookDownloadedMarkContractTest` 断言 `CacheBookModel.onSuccess` 带 `ReadBook.book?.bookUrl == book.bookUrl` 守卫并同时 `add` 与 `remove`。
2. **节流边界与线程安全**：进程内第一次必须放行；5 分钟内第二次必须拦截；恰满 5 分钟必须再放行；`tryAcquire()` 具备 `@Synchronized` 并发保护 → Task 2 `BackupSyncGateTest` 覆盖首查、间隔内、恰满、之后。
3. **重建误触退出清理/备份副作用**：`isFinishing=false` 的 recreate 不能触发 `autoBack` 或 `BookHelp.clearInvalidCache()`，真实退出仍要触发；`Backup.autoBack` 在 `!shouldBackup()` 时应直接快速返回（不启协程、不抢锁）且只记 1 行中文日志 → Task 2 `BackupSideEffectContractTest`。
4. **打点与冷启壁纸双解码修复失效**：`BookInfoComposeActivity` 仍采不到 `book_info_open_ms`；或快 token 样本不再进 tracker（过滤错）；`BaseActivity.upBackgroundImage` 仍用 `windowManager.windowSize` 导致预热缓存 miss；`theme_bg_decode_io` tag 需带尺寸便于 Task 4 验证单次解码 → Task 3 的映射测试、阈值边界测试与接线断言。
5. **W3 被不可比样本误判**：本轮原日志 53 条里有 7 条重建期采样、跨 Tab 只有 5 条且无玻璃分层 → Task 4 固定 10+10 轮次、玻璃开/关分层，样本不足不得改判。

---

### Task 1: 批量缓存成功后统一补记 `downloadedChapters`

**Files:**
- Modify: `app/src/main/java/io/legado/app/model/CacheBook.kt` → `CacheBook.CacheBookModel.onSuccess(chapter: BookChapter)`
- Create: `app/src/test/java/io/legado/app/model/CacheBookDownloadedMarkContractTest.kt`

**Interfaces:**
- Consumes: `ReadBook.downloadedChapters: MutableSet<Int>`、`ReadBook.downloadFailChapters: MutableMap<Int, Int>`（已有）。
- Produces: 无新 API。`CacheBookModel.onSuccess` 成为唯一成功记账点；其调用方（批量 `download(scope, context)` 两个成功分支、单章 `download(scope, chapter, …)`、`downloadAwait`）不改调用。

- [ ] **Step 1: 先写失败测试（源码契约；本仓库已有同类写法）**

```kotlin
package io.legado.app.model

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CacheBookDownloadedMarkContractTest {

    @Test
    fun `success marks the chapter downloaded only for the active ReadBook and clears its failure count`() {
        val source = source("src/main/java/io/legado/app/model/CacheBook.kt")
        val onSuccess = source
            .substringAfter("private fun onSuccess(chapter: BookChapter) {")
            .substringBefore("@Synchronized\n        private fun onPreError")
        assertTrue("if (ReadBook.book?.bookUrl == book.bookUrl)" in onSuccess)
        assertTrue("ReadBook.downloadedChapters.add(chapter.index)" in onSuccess)
        assertTrue("ReadBook.downloadFailChapters.remove(chapter.index)" in onSuccess)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.model.CacheBookDownloadedMarkContractTest"`
Expected: FAIL — `onSuccess` 块内 `assertTrue` 失败（当前 `CacheBookModel.onSuccess` 只清 `onDownloadSet` / `errorDownloadMap` 并加 `successDownloadSet`）。

- [ ] **Step 3: 在 `CacheBookModel.onSuccess` 里补带归属守卫的记账并清理重复行**

1. 在 `errorDownloadMap.remove(chapter.primaryStr())` 之后、`coordinatorLease?.let { … }` 之前加（与同文件 `downloadFinish` 保持一致的 `bookUrl` 守卫，防止后台缓存 B 书时污染正在阅读的 A 书 `ReadBook.downloadedChapters`）：

```kotlin
            if (ReadBook.book?.bookUrl == book.bookUrl) {
                ReadBook.downloadedChapters.add(chapter.index)
                ReadBook.downloadFailChapters.remove(chapter.index)
            }
```

2. 同步删除 `downloadAwait`、`download(scope, chapter, …)`、`downloadFromSource` 中紧跟 `onSuccess(chapter)` 之后重复且未加守卫的 `ReadBook.downloadedChapters.add` / `ReadBook.downloadFailChapters.remove` 成对行，使 `onSuccess` 成为唯一成功记账点。

这样批量路径（`CacheBook.CacheBookModel.download(scope: CoroutineScope, context: CoroutineContext)` 的 `hasContent` 分支与 `fetchChapterContent` 成功分支）自动覆盖。原因：`ReadBook.preDownload()` 的 `PreDownloadPlan.of(isDownloaded = { downloadedChapters.contains(it) })` 只认这个集合；而 `CacheCoordinator.hasActiveDownload` 只挡非终态任务，终态后每次 `curPageChanged → preDownload()` 都会重新提交。

- [ ] **Step 4: 跑测试确认通过**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.model.CacheBookDownloadedMarkContractTest"`
Expected: PASS（`BUILD SUCCESSFUL`，本类 1 个测试 0 失败）。

- [ ] **Step 5: 编译 + 提交**

Run: `./gradlew :app:compileAppDebugKotlin --offline` → `BUILD SUCCESSFUL`

```bash
git add app/src/main/java/io/legado/app/model/CacheBook.kt app/src/test/java/io/legado/app/model/CacheBookDownloadedMarkContractTest.kt
git commit -m "fix(cache): 批量缓存成功统一记账 downloadedChapters"
```

---

### Task 2: 压掉重建带来的备份副作用（WebDAV 节流 / 只在真退出 autoBack / 跳过日志去重）

**Files:**
- Create: `app/src/main/java/io/legado/app/help/storage/BackupSyncGate.kt`
- Create: `app/src/test/java/io/legado/app/help/storage/BackupSyncGateTest.kt`
- Create: `app/src/test/java/io/legado/app/help/storage/BackupSideEffectContractTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/MainActivity.kt` → `backupSync()`、`onDestroy()`，并加一行 import
- Modify: `app/src/main/java/io/legado/app/help/storage/Backup.kt` → `Backup.autoBack`

**Interfaces:**
- Produces:

```kotlin
package io.legado.app.help.storage

internal class BackupSyncGate(
    private val minIntervalMs: Long = DEFAULT_INTERVAL_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    fun tryAcquire(): Boolean

    companion object {
        const val DEFAULT_INTERVAL_MS = 5 * 60_000L
    }
}

internal val mainBackupSyncGate: BackupSyncGate
```

- Consumes: `AppConfig.autoCheckNewBackup`、`MainActivity.backupSync()` 的 `lifecycleScope.launch { … }`、`Backup.autoBack(context)`。

- [ ] **Step 1: 写失败测试**

`BackupSyncGateTest.kt`：

```kotlin
package io.legado.app.help.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSyncGateTest {

    @Test
    fun `first check is allowed then the next one inside the interval is rejected`() {
        var now = 50_000L
        val gate = BackupSyncGate(nowMs = { now })
        assertTrue(gate.tryAcquire())
        assertFalse(gate.tryAcquire())
        now += BackupSyncGate.DEFAULT_INTERVAL_MS - 1L
        assertFalse(gate.tryAcquire())
        now += 1L
        assertTrue(gate.tryAcquire())
        assertFalse(gate.tryAcquire())
    }

    @Test
    fun `interval is injectable for the boundary test`() {
        var now = 0L
        val gate = BackupSyncGate(minIntervalMs = 1_000L, nowMs = { now })
        assertTrue(gate.tryAcquire())
        now = 999L
        assertFalse(gate.tryAcquire())
        now = 1_000L
        assertTrue(gate.tryAcquire())
    }

    @Test
    fun `MainActivity backup sync consults the gate`() {
        val body = source("src/main/java/io/legado/app/ui/main/MainActivity.kt")
            .substringAfter("private fun backupSync()")
            .substringBefore("override fun onSaveInstanceState")
        assertTrue("mainBackupSyncGate.tryAcquire()" in body)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
```

`BackupSideEffectContractTest.kt`：

```kotlin
package io.legado.app.help.storage

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSideEffectContractTest {

    @Test
    fun `main activity only runs exit cleanup and auto backup when really finishing`() {
        val onDestroy = source("src/main/java/io/legado/app/ui/main/MainActivity.kt")
            .substringAfter("override fun onDestroy() {")
            .substringBefore("override fun recreate() {")
        val finishingBlock = onDestroy.substringAfter("if (isFinishing) {")
        assertTrue("BookHelp.clearInvalidCache()" in finishingBlock)
        assertTrue("Backup.autoBack(this)" in finishingBlock)
    }

    @Test
    fun `auto backup fast returns on skip with a single Chinese log line`() {
        val autoBack = source("src/main/java/io/legado/app/help/storage/Backup.kt")
            .substringAfter("fun autoBack(context: Context) {")
            .substringBefore("fun autoBackupOnShelfChangeIfNeeded(")
        val beforeCoroutine = autoBack.substringBefore("Coroutine.async(")
        assertTrue("if (!shouldBackup()) {" in beforeCoroutine)
        assertTrue("AppLog.put(\"自动备份跳过: 今日已备份\")" in beforeCoroutine)
        assertTrue("return" in beforeCoroutine)
        assertTrue("Auto backup skipped" !in autoBack)
        assertTrue("auto backup skipped by interval" !in autoBack)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.help.storage.BackupSyncGateTest" --tests "io.legado.app.help.storage.BackupSideEffectContractTest"`
Expected: FAIL / 编译失败（`BackupSyncGate` 还不存在；契约断言也失败）。

- [ ] **Step 3: 新建 `BackupSyncGate.kt` 并实现**

```kotlin
package io.legado.app.help.storage

internal class BackupSyncGate(
    private val minIntervalMs: Long = DEFAULT_INTERVAL_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private var lastCheckAtMs: Long = NEVER

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMs()
        if (lastCheckAtMs != NEVER && now - lastCheckAtMs < minIntervalMs) return false
        lastCheckAtMs = now
        return true
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 5 * 60_000L
        private const val NEVER = Long.MIN_VALUE
    }
}

internal val mainBackupSyncGate = BackupSyncGate()
```

- [ ] **Step 4: 接 MainActivity（保持净行数 ≤ 0）**

1. `MainActivity.kt` import 区加 `import io.legado.app.help.storage.mainBackupSyncGate`（就放在 `import io.legado.app.help.storage.Backup` 旁）；
2. `backupSync()` 里的
   ```kotlin
   if (!AppConfig.autoCheckNewBackup) {
       return
   }
   ```
   改成一行：
   ```kotlin
   if (!AppConfig.autoCheckNewBackup || !mainBackupSyncGate.tryAcquire()) return
   ```
3. `onDestroy()` 里的 `Coroutine.async(Coroutine.defaultScope) { BookHelp.clearInvalidCache() }` 与 `Backup.autoBack(this)` 合并收进 `if (isFinishing)` 块（3 行写法，不净增行数）：
   ```kotlin
   if (isFinishing) {
       Coroutine.async(Coroutine.defaultScope) { BookHelp.clearInvalidCache() }
       Backup.autoBack(this)
   }
   ```

检查：`wc -l app/src/main/java/io/legado/app/ui/main/MainActivity.kt` 必须 ≤ 1849（预期 ≤ 1847）。

- [ ] **Step 5: `Backup.autoBack` 跳过分支快速返回并精简为 1 行中文日志**

1. 在 `Backup.autoBack(context: Context)` 开头（`Coroutine.async(...)` 之前）增加快速返回，避免「今日已备份」时还起协程、抢 `mutex`：

```kotlin
        if (!shouldBackup()) {
            AppLog.put("自动备份跳过: 今日已备份")
            return
        }
```

2. 同时将 `mutex.withLock` 内 `else` 分支（应对并发竞态）精简为仅保留 `AppLog.put("自动备份跳过: 今日已备份")`，删除重复的英文 `AppLog.put("Auto backup skipped: already backed up today")` 与 `LogUtils.d(TAG, "auto backup skipped by interval")`（已确认 `app/src/test` 无测试依赖这两句文案）。

- [ ] **Step 6: 跑测试确认通过，编译**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.help.storage.BackupSyncGateTest" --tests "io.legado.app.help.storage.BackupSideEffectContractTest"`
Expected: PASS（本批 5 个测试 0 失败）

Run: `./gradlew :app:compileAppDebugKotlin --offline` → `BUILD SUCCESSFUL`

- [ ] **Step 7: 提交**

```bash
git add app/src/main/java/io/legado/app/help/storage/BackupSyncGate.kt \
  app/src/main/java/io/legado/app/ui/main/MainActivity.kt \
  app/src/main/java/io/legado/app/help/storage/Backup.kt \
  app/src/test/java/io/legado/app/help/storage/BackupSyncGateTest.kt \
  app/src/test/java/io/legado/app/help/storage/BackupSideEffectContractTest.kt
git commit -m "perf(backup): 压掉重建触发的重复 WebDAV 查询与 autoBack"
```

---

### Task 3: 修 `book_info_open_ms` 打点缺失、消除冷启壁纸双解码并收敛 UiPerfMetrics 日志

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`
- Modify: `app/src/main/java/io/legado/app/base/BaseActivity.kt` → `resolvePerfOpenMetricName()`、`upBackgroundImage()`（顺手清理未使用的 `windowSize` import）
- Modify: `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt` → `decodeAndCacheBgEntry`（仅改 `METRIC_BG_DECODE_IO` tag 字符串，0 行增量）
- Modify: `app/src/test/java/io/legado/app/help/UiPerfMetricsTest.kt`

**Interfaces:**
- Produces:
  - `internal fun perfOpenMetricNameFor(activitySimpleName: String): String?`（`UiPerfMetrics` 内）：`BookInfoActivity`/`BookInfoComposeActivity` → `METRIC_BOOK_INFO_OPEN`，`SearchActivity`/`ConfigActivity` → 原常量，其它 → `null`。
  - `internal fun shouldLogPerfMetric(metric: String, durationMs: Double): Boolean`（`UiPerfMetrics` 内）：仅 `METRIC_THEME_TOKEN_COMPILE` 且 `durationMs < THEME_TOKEN_COMPILE_LOG_THRESHOLD_MS`（2.0）返回 false，其余 true。
  - `const val THEME_TOKEN_COMPILE_LOG_THRESHOLD_MS = 2.0`
- Consumes: `UiPerfMetrics.logMetric`、`UiPerfMetrics.markRecreateFirstFrameIfPending`、`BaseActivity.resolvePerfOpenMetricName()`、`ThemeConfig.decodeAndCacheBgEntry`。

- [ ] **Step 1: 在 `UiPerfMetricsTest` 里写失败测试**

追加 `import org.junit.Assert.assertFalse` 与 `import java.io.File`，并加：

```kotlin
    @Test
    fun `BookInfoComposeActivity maps to the book info open metric`() {
        assertEquals(UiPerfMetrics.METRIC_BOOK_INFO_OPEN, UiPerfMetrics.perfOpenMetricNameFor("BookInfoComposeActivity"))
        assertEquals(UiPerfMetrics.METRIC_BOOK_INFO_OPEN, UiPerfMetrics.perfOpenMetricNameFor("BookInfoActivity"))
        assertEquals(UiPerfMetrics.METRIC_SEARCH_OPEN, UiPerfMetrics.perfOpenMetricNameFor("SearchActivity"))
        assertEquals(UiPerfMetrics.METRIC_CONFIG_OPEN, UiPerfMetrics.perfOpenMetricNameFor("ConfigActivity"))
        assertNull(UiPerfMetrics.perfOpenMetricNameFor("MainActivity"))
    }

    @Test
    fun `fast theme token compile skips per event logging only`() {
        assertFalse(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE, 0.35))
        assertTrue(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE, 2.0))
        assertTrue(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_MAIN_TAB_SWITCH, 0.01))
    }

    @Test
    fun `wiring uses the pure decisions`() {
        val metrics = source("UiPerfMetrics.kt")
        assertTrue("if (!shouldLogPerfMetric(metric, durationMs)) return" in metrics)
        assertTrue("logMetric(METRIC_ACTIVITY_RECREATE, elapsedRecorded, tag)" in metrics)
        val base = source("BaseActivity.kt")
        assertTrue("perfOpenMetricNameFor(javaClass.simpleName)" in base)
        val upBg = base
            .substringAfter("open fun upBackgroundImage() {")
            .substringBefore("open fun setupSystemBar() {")
        assertTrue("ThemeConfig.resolveBgImageSpec(this, resources.displayMetrics)" in upBg)
        assertTrue("ThemeConfig.resolveBgImageSpec(this@BaseActivity, resources.displayMetrics)" in upBg)
        assertFalse("windowManager.windowSize" in upBg)
        val theme = source("ThemeConfig.kt")
        assertTrue("\"blur=\${spec.blurRadius}|\${spec.widthPixels}x\${spec.heightPixels}\"" in theme)
    }

    private fun source(name: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/legado/app/help/$name"),
            File("app/src/main/java/io/legado/app/help/config/$name"),
            File("app/src/main/java/io/legado/app/base/$name"),
            File("src/main/java/io/legado/app/help/$name"),
            File("src/main/java/io/legado/app/help/config/$name"),
            File("src/main/java/io/legado/app/base/$name"),
        )
        return candidates.firstOrNull(File::isFile)?.readText()?.replace("\r\n", "\n")
            ?: error("Missing source: $name")
    }
```

- [ ] **Step 2: 跑测试确认失败**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.help.UiPerfMetricsTest"`
Expected: FAIL / 编译失败（`perfOpenMetricNameFor`、`shouldLogPerfMetric` 尚不存在）。

- [ ] **Step 3: 实现 `UiPerfMetrics` 两个纯函数 + 统一壁纸解码尺寸 + 0 行尺寸探针**

1. 加常量与两个 `internal fun`；`logMetric` 在 `val recordLog = …` 之后、构造 `msg` 之前加：
   ```kotlin
   if (!shouldLogPerfMetric(metric, durationMs)) return
   ```
2. `BaseActivity.resolvePerfOpenMetricName()` 改为：
   ```kotlin
   internal fun resolvePerfOpenMetricName(): String? =
       UiPerfMetrics.perfOpenMetricNameFor(javaClass.simpleName)
   ```
3. `markRecreateFirstFrameIfPending` 里，把原来的 `tracker.markEnd(...) ?: record(...)` 改成“成功则走 `logMetric`”，确保 7 次重建在逐行日志里也有 `activity_recreate`：
   ```kotlin
   val elapsedRecorded = tracker.markEnd("${METRIC_ACTIVITY_RECREATE}_$tag", METRIC_ACTIVITY_RECREATE, tag)
   if (elapsedRecorded != null) {
       logMetric(METRIC_ACTIVITY_RECREATE, elapsedRecorded, tag)
   } else {
       record(METRIC_ACTIVITY_RECREATE, elapsedMs, tag)
   }
   ```
   原本方法里已有 `val elapsedMs = ...` 与 `recreateStartNanos = 0L`，保持它们。
4. `BaseActivity.upBackgroundImage()` 两处 `resolveBgImageSpec` 统一改用 `resources.displayMetrics`（删除 `val metrics = windowManager.windowSize`，直接写 `val spec = ThemeConfig.resolveBgImageSpec(this, resources.displayMetrics)`；协程内改为 `val currentSpec = ThemeConfig.resolveBgImageSpec(this@BaseActivity, resources.displayMetrics)`），并删除顶部未使用的 `import io.legado.app.utils.windowSize`。
5. `ThemeConfig.decodeAndCacheBgEntry` 中 `UiPerfMetrics.record(UiPerfMetrics.METRIC_BG_DECODE_IO, elapsedMs, ...)` 的 tag 从 `"blur=${spec.blurRadius}"` 改为 `"blur=${spec.blurRadius}|${spec.widthPixels}x${spec.heightPixels}"`（0 行增量）。

- [ ] **Step 4: 跑测试确认通过，编译**

Run: `./gradlew :app:testAppDebugUnitTest --offline --tests "io.legado.app.help.UiPerfMetricsTest"`
Expected: PASS（原 2 个 + 新 3 个）。

Run: `./gradlew :app:compileAppDebugKotlin --offline` → `BUILD SUCCESSFUL`

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/io/legado/app/help/UiPerfMetrics.kt \
  app/src/main/java/io/legado/app/base/BaseActivity.kt \
  app/src/main/java/io/legado/app/help/config/ThemeConfig.kt \
  app/src/test/java/io/legado/app/help/UiPerfMetricsTest.kt
git commit -m "perf(metrics): 补书情页打点、消除冷启壁纸双解码并压掉快 token 逐条日志"
```

---

### Task 4: 真机复采，回填 G3 基线表并裁决 W3（不改产品代码；可在 Task 1–3 之外独立执行）

**Files:**
- Modify: `docs/superpowers/plans/2026-12-14-g3-performance-optimization.md` → §6「实测基线表」+ 一条 W3 判定备注
- Modify: `docs/agent-work-ledger.md` → `G3-FOLLOWUP` 证据 / `G3-FOLLOWUP-W4`

**Interfaces:**
- Consumes: Task 1–3 的构建；`UiPerfMetrics.dumpSummary()`（诊断导出里的 `===== UI 性能度量 =====`，p95 是 64 样本环）；Task 3 新增的 `book_info_open_ms` 映射；原日志的 `main_tab_switch` / `main_activity_first_frame`。

- [ ] **Step 1: 出包安装并确认版本**

按现有真机验收流程安装 appDebug 包（`./gradlew :app:assembleAppDebug --offline` 或团队相同入口），确认版本号与当前 HEAD 一致；打开「关于 → 导出诊断」一次，确认能取到 `===== UI 性能度量 =====`。

- [ ] **Step 2: 冷启 ×5**

每次 `adb shell am force-stop io.legado.app.LegadoH` 后重新冷启；每次等主界面稳定后导出诊断，记录 `main_activity_first_frame` 的 `last`（同时看 `cold_start_app_onCreate` 是否在 dump 里；它在 raw appLog 里可能因为 `LogUtils.init` 异步而缺失，不算失败）；同时确认每次冷启动日志里 `theme_bg_decode_io` 只出现 **1** 次（含统一后的 `WxH` 尺寸 tag，不再出现 prewarm + Activity 两次解码）。5 个值取 avg 与 p95。

- [ ] **Step 3: 主 Tab 受控采样（固定轮次；相邻 / 跨 Tab / 玻璃开 / 关 四类）**

- 相邻 Tab：从当前可见 4 tab（0 书架 / 1 发现 / 2 订阅 / 3 我的）做 `0→1, 1→2, 2→3, 3→2, 2→1, 1→0` 循环，凑满 10 次；
- 跨 Tab：做 `0→3, 3→0, 1→3, 3→1` 循环，凑满 10 次；
- 以上各在「底栏玻璃关」「底栏玻璃开」各跑一轮；
- 记录 `UiPerfMetrics main_tab_switch=… (pos=…)` 原始行，按相邻 / 跨两组算 n / avg / p95，并单独记 3→0（我的→书架）。

不得把 7 次重建期间的 pos=3 采样混进主 Tab 统计（原日志里曾混入）。

- [ ] **Step 4: 二级页 ×5 + 确认打点**

打开再关闭同一本书的「书籍详情」5 次、搜索页 5 次、设置页 5 次；确认 `book_info_open_ms` 现在有 5 条（原日志 0 条），记下 p95/avg。再读一次诊断导出的 `theme_token_compile_ms`（应仍是 p95 数值，但逐条日志只在 ≥2.0ms 才出现）。

- [ ] **Step 5: 回填 G3 计划的 §6 基线表**

把 `W2/W3 改后 (p95 / avg)` 列填上：`main_activity_first_frame`、`main_tab_switch`（相邻 / 跨 / 玻璃）、`book_info_open_ms`、`search_open_ms`、`config_open_ms`、`theme_token_compile_ms`、`theme_bg_apply_main`、`typeface_apply_deep`；没有数据的格子写 `未采` 并注明原因，不得估数。

- [ ] **Step 6: 按 §范围裁决 3 的规则裁决 W3**

- 若受控样本 `main_tab_switch` p95 > 16.6ms **且** 跨 Tab 平均 − 相邻 Tab 平均 ≥ 5ms → 触发 **A/B 对比**：本地临时 `git revert --no-edit e538e2d8e`，按 Step 2–4 同口径复测冷启首帧与 Tab；仅在跨 Tab 未明显变慢或 `main_activity_first_frame` 明显变快时才保留回滚提交，否则撤销 revert 保留 W3（两组对比数据写回 G3 计划）；
- 否则：在 G3 计划里写“跨 Tab 差值已收敛，W3 保留”，并在台账 `G3-FOLLOWUP-W4` 记录样本量（n）、p95、avg 与判定。
- 若样本量不足（相邻/跨各 <10）或玻璃没有分层 → 不得改判，补采。

- [ ] **Step 7: 提交文档**

```bash
git add docs/superpowers/plans/2026-12-14-g3-performance-optimization.md docs/agent-work-ledger.md
git commit -m "docs(g3): 回填 2026-12-15 真机复采基线并记录 W3 裁决"
```

---

## 收尾统一验收

以上 3 个代码任务全部合并后，在最终 HEAD 上依次跑（对应 G3 计划 §4）：

```bash
./gradlew :app:compileAppDebugKotlin --offline

python3 tools/check_settings_mapping.py
python3 tools/check_r58_resources.py
python3 tools/check_work_ledger.py
python3 tools/check_glass_governance.py
python3 tools/check_night_key_pairs.py
python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_file_size.py

./gradlew :app:testAppDebugUnitTest --offline \
  --tests "io.legado.app.model.CacheBookDownloadedMarkContractTest" \
  --tests "io.legado.app.help.storage.BackupSyncGateTest" \
  --tests "io.legado.app.help.storage.BackupSideEffectContractTest" \
  --tests "io.legado.app.help.UiPerfMetricsTest"

rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:testAppDebugUnitTest --offline
```

交付必须报原始数字：`tests / failures / errors / skipped`、9 项门禁结果、`wc -l MainActivity.kt`（≤1849）；并等独立评审给出结论后才能把 `G3-FOLLOWUP-*` 推进到「完成」。Task 4 的复采数字同时填入 G3 计划的 §6。
