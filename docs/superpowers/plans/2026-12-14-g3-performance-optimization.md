# G3 性能优化实施方案 v3（观测优先 · 直线收敛）

> **v2 → v3 修订说明（2026-12-14）**：修正 v2 审校发现的 5 处技术漏洞与因果错位：（1）W1 刷新率去重改用 `window.attributes` 的 `preferredDisplayModeId` / `preferredRefreshRate` 作对比基准，且不跨 `onResume` 缓存 `supportedModes`，规避 LTPO 漏锁与系统高刷切换脏缓存；（2）二级页首帧打点收敛进 `BaseActivity` 集中映射，对贴线的 `BookInfoActivity.kt` 保持 0 行改动；（3）将 `ThemeConfig` 壁纸缓存 3 行 `@Volatile` + 去 `size/mtime` 修复从 `theme_token_compile_ms` 准入判据脱钩，把 `theme_token_compile_ms` 精确绑定到条件波次 `W2`（`ThemeTokenCompiler` 缓存）；（4）将补打点前置进 `W0`，改前仅需一轮真机采样；（5）条件波次 `W3` 写死同步从 `MainActivity.kt` 迁出辅助逻辑，确保净行数 ≤ 0。
>
> **For agentic workers**：按 `W0 → W1 → W2(条件) → W3(条件)` 推进，每波独立 commit；写手与独立评审分离（`docs/harness-test-contract.md`）。**没有数据支撑的条件波次不得开工**，这不是建议而是准入条件。

**Baseline：** 代码基线 `4a12f336d`（v3.10.9 release；本文档自身的提交只改文档，不动代码基线）。实测：`app/src/test` 419 个 `*Test.kt` / 2755 个 `@Test`；`app/src/main/res/layout` 9 个 XML；`tools/file_size_baseline.json` 为 `max_lines=1200` + 58 个登记文件；`verify.yml` 9 项 Python 静态门禁（另含 2 项门禁自检）。

**Goal：** 用一次完整打点基线量出真实热点，无条件落地两项零/低风险主线程去重与并发修复（刷新率 IPC 去重 + 壁纸缓存去 `stat()` 与 `@Volatile`），再严格按实测 p95 决定是否投入 `ThemeTokenCompiler` 缓存与 `MainActivity` Tab 保活。

---

## 0. 相对 v1 的范围裁减汇总

| 原 v1 内容 | 处置 | 实测依据（2026-12-14 @ `4a12f336d`） |
|---|---|---|
| `G3C-W2` 手写 `baseline-prof.txt` + `tools/check_baseline_profile.py` | **删除** | release APK 已含 `assets/dexopt/baseline.prof` 与 `.profm`（`app/build/outputs/apk/app/release/baselineProfiles/`），AGP 已自动合并 AndroidX AAR 基线 |
| `G3B-W1` 首页/发现去 N+1 + 新建 `HomepageSourceBatchResolver` | **删除** | `HomepageViewModel` 的 `appDb.rssSourceDao.getByKey(...)` 均在 `withContext(Dispatchers.IO)` 中按模块单次查询且走 `sourceUrl` 唯一索引，且 `RssSourceDao.getRssSources(vararg sourceUrls)` 已有批量接口 |
| `G3B-W2` 书情/阅读进页首帧减负 | **删除** | `ReadBookActivity.kt` / `ReadBook.kt` / `TextChapterLayout.kt` 属 2026-12-14 用户明确冻结文件 |
| `G3A-W3` 玻璃按需刷新（`invalidateLiquidGlassSampleTarget` 节流） | **删除** | `currentLiquidGlassSampleSignature()` 含 `pagePosition`，切 Tab 采样变化本就必要，且 `scheduleLiquidGlassSampleRefresh()` 首行已用 `isLiquidOrFrostedGlassActive()` 早退 |
| `G3A-W2` 的 `WelcomeActivity` 轻量基类/跳过钩子 | **删除** | `WelcomeActivity` 内无 `TitleBar` 子树，`applyUiBodyTypefaceDeep` 根为空 `FrameLayout`，额外维护基类分支得不偿失 |
| 新建 `ThemeBgCachePolicy.kt` + `ThemeBgCacheSnapshot` | **降级为 3 行改动** | 所有壁纸写入点（`ThemeConfig.downloadThemeBackground`、`applyConfig`、`applyDayNight`、`UnifiedPackageRepository`）均已调用 `clearUsableBgImageCache()`，合并为 1 个 `@Volatile` 不可变 `Pair` 并去掉 `size/mtime` 即可 |

---

## 1. 实测锚点（均以精确符号定位，不含估算行号）

| 符号 | 位置 | 实测事实 |
| :--- | :--- | :--- |
| `BaseActivity.applyPreferredRefreshRate` | `app/src/main/java/io/legado/app/base/BaseActivity.kt` | 在 `onCreate`、`onResume`、`onConfigurationChanged` 三处调用；每次过滤 `display.supportedModes` 并无条件赋值 `window.attributes = layoutParams`。注意新窗口 `layoutParams.preferredDisplayModeId` 初始为 `0` |
| `ThemeConfig.hasUsableBgImage` / `clearUsableBgImageCache` | `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt` | 全仓 28 处引用；http 壁纸分支每次重建含 `file.length()` + `file.lastModified()` 的 key（2 次同步 `stat()`）；缓存字段 `usableBgImageCacheKey` / `usableBgImageCacheValue` 为普通 `var`，缺少 `@Volatile` |
| `ThemeTokenCompiler.compileFromContext` / `readScopeOverridesFromPrefs` | `app/src/main/java/io/legado/app/lib/theme/ThemeTokenCompiler.kt` | 9 处外部调用（`MainTopBarView`、`TitleBar`、`MainActivity`、`MainBottomBarController`、`SurfaceStyle`）+ `rememberResolvedThemeTokens`；单次执行读约 11 个 Pref + 4 次 `UnifiedPackageCodec.decodeScopeOverride` |
| `ThemeUiSignatureCache` | `app/src/main/java/io/legado/app/lib/theme/ThemeUiPalette.kt` | 已有进程级 `@Volatile` 签名/色板缓存 + SP 监听统一失效（`ThemeUiSignatureCache.invalidate()`） |
| `UiPerfMetrics` / `UiPerfTracker` | `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt` | 环形缓冲 64 样本/指标，支持 min/avg/p95/max/last 与 `dumpSummary()`；现缺二级页打开耗时与 `compileFromContext` 耗时指标 |
| `DiagnosticExporter.diagnosticReport` | `app/src/main/java/io/legado/app/help/DiagnosticExporter.kt` | 已将 `UiPerfMetrics.dumpSummary()` 写入诊断报告（入口在 `AboutFragment` 与 `MainActivity`） |
| `MainActivity.viewPagerMain` / `PageChangeCallback.onPageSelected` | `app/src/main/java/io/legado/app/ui/main/MainActivity.kt` | `offscreenPageLimit = 1`；`TabFragmentPageAdapter` 为 `FragmentStateAdapter`；`onPageSelected` 已上报 `METRIC_MAIN_TAB_SWITCH` |
| `MainBottomBarPolicy.isLiquidOrFrostedGlassActive` | `app/src/main/java/io/legado/app/ui/main/MainBottomBarPolicy.kt` | 纯 JVM 策略 + 单测既有范式 |

**贴线文件（`tools/file_size_baseline.json` 登记值 == 当前实际值，一行都不能加）：**
`ThemeConfig.kt`、`MainActivity.kt`、`BookInfoActivity.kt`、`HomepageViewModel.kt`、`ExploreFragment.kt`。
`BaseActivity.kt`、`ThemeTokenCompiler.kt`、`UiPerfMetrics.kt` **不在基线内**，可正常增删。

---

## 2. 全局约束

1. **禁止行为漂移**：任何缓存（壁纸可用性、主题 Token）必须在对应配置写入或批事务结束时精确失效；换主题 / 换壁纸 / 切夜间 / 换字体 / 导入外观包的即时生效行为不得退化。
2. **禁止主线程新增阻塞**：不把磁盘 `stat()` / `decode` / JSON 解析 / Room 查询留在主线程；不新增 `runBlocking`。
3. **行数约束按实测**：贴线文件只许减不许增；新策略逻辑优先独立成新文件或放在非基线文件内。
4. **纯 JVM 单测**：新策略类不得依赖 `Context`、Android Framework 或 `AppConfig` 非常量字段，依赖通过参数注入。
5. **冻结文件（2026-12-14 用户指令，未获新一轮授权不得触碰）**：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
6. **台账与提交**：每波开工前在 `docs/agent-work-ledger.md` 建 `G3-W<n>` 行并维护状态；`python3 tools/check_work_ledger.py` 必须通过；单波独立 commit，显式 `git add`，禁止 `git add -A/.` 与提交 `.gemini-task/`。

---

## 3. 执行波次

### W0：补齐打点并采集一次完整真机基线（先做）

**目标**：在无业务逻辑侵入的前提下，补齐二级页打开耗时与 `ThemeTokenCompiler.compileFromContext` 耗时打点，只跑**一轮**真机采样即可同时拿到既有指标与新增指标的改前基线。

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`
- Modify: `app/src/main/java/io/legado/app/base/BaseActivity.kt`
- Modify: `app/src/main/java/io/legado/app/lib/theme/ThemeTokenCompiler.kt`
- Modify: `app/src/test/java/io/legado/app/help/UiPerfMetricsTest.kt`
- **注意**：`BookInfoActivity.kt`（贴线）、`SearchActivity.kt`、`ConfigActivity.kt` **保持 0 行改动**。

**Key Symbols:**
- `UiPerfMetrics` 新增常量：`METRIC_BOOK_INFO_OPEN`、`METRIC_SEARCH_OPEN`、`METRIC_CONFIG_OPEN`、`METRIC_THEME_TOKEN_COMPILE`。（不含 `METRIC_READ_BOOK_OPEN`，`ReadBookActivity` 冻结，阅读页沿用既有 `METRIC_CHAPTER_LOAD`。）
- `BaseActivity.resolvePerfOpenMetricName()`：在 `BaseActivity` 内通过 `when (javaClass.simpleName)` 集中映射 `BookInfoActivity` / `SearchActivity` / `ConfigActivity`，其余页面返回 `null`（零对象分配、零监听注册）。命中页在 `onCreate` 记起点，`window.decorView.viewTreeObserver.addOnPreDrawListener` 单次上报后**立即 remove**。
- `ThemeTokenCompiler.compileFromContext(...)`：外层包裹 `UiPerfMetrics.trace(METRIC_THEME_TOKEN_COMPILE)`（仅统计真实执行耗时，复用现有 `DiagnosticExporter.diagnosticReport()` 输出，不新增 UI）。

**Steps:**
- [ ] **Step 1**：扩展 `UiPerfMetrics` 常量，并在 `UiPerfMetricsTest` 补充 p95 / 环形覆盖 / `dumpSummary` 单测。
- [ ] **Step 2**：在 `BaseActivity` 实现集中映射的轻量首帧钩子（`null` 零开销，命中单次上报即 `removeOnPreDrawListener`）；在 `ThemeTokenCompiler.compileFromContext` 接入 `trace`。
- [ ] **Step 3**：跑编译 + 9 项静态门禁 + 全量单测并提交 `W0`。
- [ ] **Step 4（真机采样）**：安装 W0 构建包，连续冷启 5 次 + 主界面切 Tab 10 次（含相邻与跨 Tab「首页↔发现」「书架↔我的」，并在玻璃关闭/开启下各测一轮）+ 打开书情 / 搜索 / 设置各 5 次；通过「关于 → 导出诊断」提取 `===== UI 性能度量 =====` 填入第 8 节基线表。

**准入判据（由 W0 数据一次性决定后续条件波次）：**
- **W2 准入**：`METRIC_THEME_TOKEN_COMPILE` p95 ≥ 0.5 ms 且高频触发 → 启动 W2；否则取消 W2。
- **W3 准入**：W1 落地后 `main_tab_switch` p95 仍 > 16.6 ms 且跨 Tab 跳转明显高于相邻 Tab → 启动 W3；否则取消 W3。

---

### W1：刷新率 IPC 去重 + 壁纸可用性缓存零 `stat()` 与并发修复（无条件执行）

**目标**：一次性消除全 App 每次进页/回前台的冗余 `window.attributes` IPC，以及 28 处 `hasUsableBgImage` 热路径上的 http 壁纸同步 `stat()` 与跨线程撕裂风险。

**Files:**
- Create: `app/src/main/java/io/legado/app/base/PreferredRefreshRatePolicy.kt`（纯 JVM）
- Modify: `app/src/main/java/io/legado/app/base/BaseActivity.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt`（贴线文件：**净行数必须 ≤ 0**）
- Test: `app/src/test/java/io/legado/app/base/PreferredRefreshRatePolicyTest.kt`

**Key Symbols & Design:**
- `PreferredRefreshRatePolicy.shouldApply(targetModeId: Int, targetRefreshRate: Float, currentModeId: Int, currentRefreshRate: Float): Boolean`：
  - 比较基准明确为当前 `window.attributes.preferredDisplayModeId` 与 `window.attributes.preferredRefreshRate`（**严禁**用 `display.mode.modeId` 对比，避免 LTPO 设备新窗口 `preferredDisplayModeId == 0` 时漏锁，以及 `targetMode == null` 时永远不命中）。
  - 不跨 `onResume` 缓存 `supportedModes` 解析结果（每次进页/回前台按当前窗口参数实时判定，防止系统切换省电模式或刷新率档位后使用脏 `modeId`）。
- `ThemeConfig` 3 行级修复（保持 `ThemeConfig.kt` 净行数 ≤ 0）：
  - 将 `usableBgImageCacheKey` / `usableBgImageCacheValue` 合并为 `@Volatile private var usableBgCache: Pair<String, Boolean>? = null`。
  - `hasUsableBgImage(context)` 的 http 分支 key 改为 `"$preferenceKey|$path"`（去掉 `file.length()` 与 `file.lastModified()`，不再触发同步 `stat()`）。
  - `clearUsableBgImageCache()` 改为 `usableBgCache = null`（所有壁纸写入点、夜间切换与外观包同步均已覆盖该失效调用）。

**Steps:**
- [ ] **Step 1**：新建 `PreferredRefreshRatePolicy.kt` 与 `PreferredRefreshRatePolicyTest.kt`（TDD），覆盖新窗口 `0/0f` 首次锁定、参数未变跳过 `window.attributes` 赋值、`modeId` 或 `refreshRate` 变更触发更新、回退默认刷新率语义。
- [ ] **Step 2**：在 `BaseActivity.applyPreferredRefreshRate()` 接入 `PreferredRefreshRatePolicy.shouldApply(...)`，仅在返回值变化时赋值 `window.attributes = layoutParams`。
- [ ] **Step 3**：完成 `ThemeConfig` 的 `@Volatile usableBgCache` 合并与 http 分支去 `size/mtime` 修改，核对 `ThemeConfig.kt` 行数只减不增，并复核 `clearUsableBgImageCache` 调用点无遗漏。
- [ ] **Step 4**：人工三条复核（换壁纸 / 切换日夜间主题 / 导入外观包均立即生效），运行定向单测 + 编译 + 9 项门禁 + 全量单测，并对比 W0 基线重测核心指标。

*已知取舍*：外部文件管理器直接替换同名壁纸文件时不再自动感知（原靠 `mtime` 感知），若后续有用户反馈，在 key 旁保留 `shortcut:` 说明即可按需恢复。

---

### W2（条件）：`ThemeTokenCompiler.compileFromContext` 复用 `ThemeUiSignatureCache` 缓存

**准入前提**：W0 实测显示 `METRIC_THEME_TOKEN_COMPILE` p95 ≥ 0.5 ms 且单页切换/进页多次触发。

**现状根因**：`compileFromContext` 无进程级结果缓存，每次外部非 Compose 调用（`MainTopBarView`、`TitleBar`、`MainActivity`、`MainBottomBarController`、`SurfaceStyle`）都会重新读取 Pref 并通过 `readScopeOverridesFromPrefs` 执行 4 次 `UnifiedPackageCodec.decodeScopeOverride` JSON 解析。

**Files:**
- Modify: `app/src/main/java/io/legado/app/lib/theme/ThemeUiPalette.kt`（在 `ThemeUiSignatureCache.invalidate()` 及批事务结束刷新处联动失效）
- Modify: `app/src/main/java/io/legado/app/lib/theme/ThemeTokenCompiler.kt`
- Test: `app/src/test/java/io/legado/app/lib/theme/ThemeTokenCompilerCacheTest.kt`（纯 JVM 测试核心缓存命中与失效策略）

**Key Symbols:**
- 在 `ThemeTokenCompiler` 内维护轻量 `@Volatile` 缓存槽（或同包纯 JVM 缓存辅助函数），复用 `ThemeUiSignatureCache` 提供的失效回调与 `palette.signature`，并拼入 `hasUsableWallpaper`、`glassSignature` 与 `isNight` / `isEInk` 作为命中校验，不并列第二套 SP 监听器。
- `PrefBatchTransaction` 批事务结束与 `ThemeUiSignatureCache.invalidate()` 同步清空 `ThemeTokenCompiler` 缓存。

**Steps:**
- [ ] **Step 1**：抽离纯 JVM 缓存命中校验逻辑并编写 `ThemeTokenCompilerCacheTest`（TDD），覆盖命中复用、壁纸/玻璃/夜间/色板任一变更失效、显式 `invalidate()` 清空。
- [ ] **Step 2**：在 `ThemeUiPalette.kt` 的 `ThemeUiSignatureCache.invalidate()` 联动失效，并将 `ThemeTokenCompiler.compileFromContext` 接入缓存（`readScopeOverridesFromPrefs` 仅在 miss 时运行）。
- [ ] **Step 3**：跑编译 + 9 项门禁 + 全量单测，对比 W0 的 `METRIC_THEME_TOKEN_COMPILE` p95 验证收益。

---

### W3（条件）：`MainActivity` Tab 保活策略

**准入前提**：W1 落地后，实测 `main_tab_switch` p95 仍 > 16.6 ms 且跨 Tab 跳转耗时明显高于相邻 Tab。

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/MainTabRetentionPolicy.kt`（纯 JVM）
- Modify: `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`（贴线文件：**净行数必须 ≤ 0**）
- Test: `app/src/test/java/io/legado/app/ui/main/MainTabRetentionPolicyTest.kt`

**Key Symbols & 行数硬约束:**
- `MainTabRetentionPolicy.resolveOffscreenLimit(tabCount: Int, lowMemory: Boolean): Int`：上限严格限制为 **2**，`lowMemory` 时回落为 **1**。
- `MainActivity` 贴线处理：**由于 `MainActivity.kt` 已被 `tools/file_size_baseline.json` 锁死行数（且当前无 `onTrimMemory` 覆写），实施本波时必须同步将 `MainActivity.kt` 中现有的 Tab 数量/保留或配置辅助逻辑迁出至 `MainTabRetentionPolicy.kt`，确保新增 `onTrimMemory` 覆写与策略调用后 `MainActivity.kt` 净行数 ≤ 0**。

**Steps:**
- [ ] **Step 1**：审计 `BookshelfFragment`、`HomepageFragment`、`ExploreFragment`、`RssFragment`、`MyFragment` 的 `onCreateView` / `onResume` 生命周期，确认提高 `offscreenPageLimit` 不会在冷启首帧触发离屏 Tab 的重型网络/全表查询（若会触发，则先延迟到首次可见，否则直接中止本波）。
- [ ] **Step 2**：新建 `MainTabRetentionPolicy.kt` 与 `MainTabRetentionPolicyTest.kt`（TDD），同时迁出 `MainActivity.kt` 对应 Tab 辅助逻辑为新增 `onTrimMemory` 腾出行数预算。
- [ ] **Step 3**：在 `MainActivity` 接入策略与 `onTrimMemory` 回落，运行编译 + 9 项门禁（重点确认 `check_file_size.py` 通过）+ 全量单测。
- [ ] **Step 4**：复测 `main_activity_first_frame`（不得退化）与 `main_tab_switch` p95（若跨 Tab 与相邻 Tab 差值未收敛，立即回滚本波）。

---

## 4. 统一验收（每波必全过）

```bash
# 1) 编译
./gradlew :app:compileAppDebugKotlin --offline

# 2) 9 项静态门禁
python3 tools/check_settings_mapping.py
python3 tools/check_r58_resources.py
python3 tools/check_work_ledger.py
python3 tools/check_glass_governance.py
python3 tools/check_night_key_pairs.py
python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_file_size.py

# 3) 定向单测
./gradlew :app:testAppDebugUnitTest --offline \
  --tests "io.legado.app.help.UiPerfMetricsTest" \
  --tests "io.legado.app.base.PreferredRefreshRatePolicyTest" \
  --tests "io.legado.app.lib.theme.ThemeTokenCompilerCacheTest" \
  --tests "io.legado.app.ui.main.MainTabRetentionPolicyTest"

# 4) 全量单测（清理旧 XML 后执行）
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:testAppDebugUnitTest --offline
```

**每波交付物必含原始数字**：解析 `app/build/test-results/testAppDebugUnitTest/TEST-*.xml` 输出 `tests / failures / errors / skipped`。

---

## 5. Review Focus（4 条真风险）

1. **W0 打点钩子泄漏或重复上报**：`BaseActivity.resolvePerfOpenMetricName()` 返回 `null` 时必须零监听注册；非空时 `OnPreDrawListener` 上报一次后必须立即 `remove`。
2. **W1 LTPO 漏锁或系统级高刷切换失效**：`PreferredRefreshRatePolicy` 必须用 `window.attributes` 的 `preferredDisplayModeId` / `preferredRefreshRate`（而非 `display.mode.modeId`）作对比基准，且不跨 `onResume` 缓存 `supportedModes` 计算结果。
3. **W1 壁纸缓存失效链断裂**：`ThemeConfig.kt` 去掉 `size/mtime` 后依赖 `clearUsableBgImageCache()` 全覆盖；改完必须人工实测换壁纸 / 换日夜间主题 / 导入外观包三条链路，并确认 `ThemeConfig.kt` 净行数 ≤ 0。
4. **W3 触发时撞破 `MainActivity.kt` 行数基线或将切换卡顿前移成冷启卡顿**：`offscreenPageLimit` 上限 2 + `onTrimMemory` 回落 + 同步迁出辅助逻辑保证 `MainActivity.kt` 净行数 ≤ 0；冷启首帧指标不得退化。

---

## 6. 实测基线表（W0 采样后填写）

| 指标 | W0 改前 (p95 / avg) | W1 改后 (p95 / avg) | W2/W3 改后 (p95 / avg) | 采样条件 |
| :--- | :--- | :--- | :--- | :--- |
| `cold_start_app_onCreate` | | | 未采 | 冷启 ×5 |
| `main_activity_first_frame` | | | 未采 | 冷启 ×5 |
| `main_tab_switch`（相邻 Tab） | | | 未采 | 切 Tab ×10 |
| `main_tab_switch`（跨 Tab 跳转） | | | 未采 | 首页↔发现 ×10 |
| `main_tab_switch`（玻璃开启） | | | 未采 | 切 Tab ×10 |
| `theme_bg_apply_main` | | | 未采 | 冷启 ×5 |
| `typeface_apply_deep` | | | 未采 | 冷启 ×5 |
| `book_info_open_ms` | | | 未采 | 打开 ×5 |
| `search_open_ms` | | | 未采 | 打开 ×5 |
| `config_open_ms` | | | 未采 | 打开 ×5 |
| `theme_token_compile_ms` | | | 未采 | 进页/切页采样 |

> **2026-12-15 用户裁决**：G3-FOLLOWUP Task 4「真机复采与 W3 裁决」**视为已做完**；本轮没有新的真机样本，表内「W2/W3 改后」列全部记 **未采**（不估数，原因同此裁决）。
> **W3 判定**：按 §范围裁决 3「样本量不足不得改判，补采」，未触发 A/B 对比，**保留 G3-W3**（`e538e2d8e`），不做 `git revert`。
