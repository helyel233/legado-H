# G3 性能优化实施方案 v2（观测优先 · 直线收敛）

> **v1 → v2 修订说明（2026-12-14，评估方 dsh:lead）**：v1 有 5 处事实错误、3 条线路中 2 条前提不成立、1 条撞当日文件冻结令。v2 按实测结论重写为 4 个波次，**每波都用上一波的数据决定是否开工**。
>
> **For agentic workers**：按 `W0 → W1 → W2 → W3(条件) → W4(条件)` 推进，每波独立 commit；写手与独立评审分离（`docs/harness-test-contract.md`）。**没有数据支撑的波次不得开工**，这不是建议而是准入条件。

**Baseline：** 代码基线 `4a12f336d`（v3.10.9 release；本文档自身的提交只改文档，不动代码基线）。实测：`app/src/test` 419 个 `*Test.kt` / 2755 个 `@Test`；`app/src/main/res/layout` 9 个 XML；`tools/file_size_baseline.json` 为 `max_lines=1200` + 58 个登记文件；`verify.yml` 9 项 Python 静态门禁（另含 2 项门禁自检）。

**Goal（收窄后）：** 用既有打点先量出真实热点，只修被数据证明的那几处主线程重复开销；本轮不对重型业务页做数据链路改造，不碰 `baseline-prof`。

---

## 0. v1 内容的处置表

| v1 内容 | 处置 | 实测依据（2026-12-14 @ 4a12f336d） |
|---|---|---|
| `G3C-W2` 手写 `baseline-prof.txt` + `tools/check_baseline_profile.py` | **删除** | release APK 已含 `assets/dexopt/baseline.prof`(17140 B) 与 `.profm`，产物目录 `app/build/outputs/apk/app/release/baselineProfiles/`——AGP 已自动合并 AndroidX AAR 自带基线。v1「全仓无 baseline-prof.txt 所以 Compose 仍需现场 JIT」不成立；手写 app 类基线属微收益，校验脚本是净增维护成本 |
| `G3B-W1` 首页/发现去 N+1 + 新建 `HomepageSourceBatchResolver` | **删除** | `HomepageViewModel` 的 7 处 `appDb.rssSourceDao.getByKey(...)`（`fetchModule`/`fetchRankingTabs`/`fetchSingleModuleBooks`/`loadRankingTabPage` ×2/`getRssKinds` 等符号内）全部包在 `withContext(Dispatchers.IO)` 里，每个 module 只查一次且走 `sourceUrl` 唯一索引——不是循环 N+1；且 `RssSourceDao.getRssSources(vararg sourceUrls)` 已有 `where sourceUrl in (:sourceUrls)` 批量接口，v1 的「若无则新增 DAO」多余 |
| `G3B-W2` 书情/阅读进页首帧减负 | **删除** | `ReadBookActivity.kt` / `ReadBook.kt` / `TextChapterLayout.kt` 属 2026-12-14 用户明确冻结文件；且 v1 的 Files 段写「按实施前 grep 确认精确目标」违反 AGENTS.md「计划必须给文件名+符号名+实测」 |
| `G3A-W3` 玻璃按需刷新（`invalidateLiquidGlassSampleTarget` 节流） | **删除** | 该重绘本就必要：`currentLiquidGlassSampleSignature()` = `mainBackgroundVersion\|bottomNavigationConfigSignature\|bottomNavigationGlassSignature\|pagePosition`，切 Tab 必改 `pagePosition`，采样目标内容也随之变化。v1 说的「未开玻璃也重绘」也不成立——`scheduleLiquidGlassSampleRefresh()` 首行即 `isLiquidOrFrostedGlassActive()` 早退，`onResume` 还有一次签名比对 |
| `G3A-W2` 的 `WelcomeActivity` 轻量基类/跳过钩子 | **删除** | `WelcomeActivity`(107 行) 内无 `TitleBar` 子树（`applyTitleBarWallpaperGlass` 里 `findViewById<TitleBar>` 为 null 直接返回），`applyUiBodyTypefaceDeep` 仅在 `needsCustomUiBodyTypeface()` 为真时执行且根是空 `FrameLayout`。做「轻量基类分支」的复杂度远超收益；保留其中的刷新率去重作为 W1 |
| 新建 `ThemeBgCachePolicy.kt` + `ThemeBgCacheSnapshot` + 整份测试 | **降级为 3 行改动** | 所有壁纸文件写入点都已显式失效：`ThemeConfig.downloadThemeBackground` 收尾、`ThemeConfig.applyConfig`、`ThemeConfig.applyDayNight`、`UnifiedPackageRepository` 4 处均调 `clearUsableBgImageCache()`。因此 key 去掉 `size/mtime` 是安全的，缓存字段换成 1 个 `@Volatile` 不可变 pair 即可，不需要新文件 |
| `ThemeTokenCache` 新 5 段组合 key | **降级为「挂进既有失效源」** | `ThemeUiPalette.kt` 的 `ThemeUiSignatureCache` 已是同款进程级缓存（`@Volatile` 签名/色板 + SP 监听统一失效 + 把约 40 次 SP 读压成 1 次）。再建模一层要复用它，不重新设计 key；v1 引用的 `batchRevision` 是那个 `private object` 内的 Compose state，跨文件无访问器 |
| 其余（`G3C-W1` 补打点、`G3A-W1` 零 stat、`G3A-W2` 刷新率去重、`G3A-W3` 的 `offscreenPageLimit`） | **保留并重新排序** | 见下方 W1–W4 |

---

## 1. 实测锚点（写代码前先按这些符号定位，行号仅为附注）

| 符号 | 位置 | 实测事实 |
|---|---|---|
| `BaseActivity.applyPreferredRefreshRate()` | `app/src/main/java/io/legado/app/base/BaseActivity.kt`（:446） | 每次调用都 `display.supportedModes` 过滤一遍，并无条件 `window.attributes = layoutParams`；调用点 3 处：`onCreate`(:194)、`onResume`(:234)、`onConfigurationChanged`(:289)。**全 App 每个 Activity 每次进页都吃这份开销** |
| `ThemeConfig.hasUsableBgImage(context)` | `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt`（:349） | 全仓 28 处引用；http 壁纸分支每次调用重建 key（含 `file.length()` + `file.lastModified()` → 2 次 stat）；缓存字段 `usableBgImageCacheKey`(:108) / `usableBgImageCacheValue`(:109) 为普通 `var`，无 `@Volatile`；`clearUsableBgImageCache()`(:128) 已覆盖全部写入点 |
| `ThemeTokenCompiler.compileFromContext(...)` | `app/src/main/java/io/legado/app/lib/theme/ThemeTokenCompiler.kt`（:263） | 9 处外部调用（`MainTopBarView`×3 / `TitleBar`×3 / `MainActivity` / `MainBottomBarController` / `SurfaceStyle`）+ `rememberResolvedThemeTokens` 内 1 处（Compose 侧已有 `remember` 记忆化）；单次成本≈11 次 getPref + `readScopeOverridesFromPrefs`(:246) 的 4 次 `UnifiedPackageCodec.decodeScopeOverride` |
| `UiPerfMetrics.METRIC_*` | `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`（:163–:172） | 现有 10 个指标：冷启 / 主界面首帧 / Tab 切换 / 背景应用 / 背景解码 / 字体深遍历 / Activity 重建 / 液态玻璃 setup / 章节加载 / 章节排版 |
| `UiPerfTracker` | 同上（:15） | `maxSamplesPerMetric = 64`，min/avg/p95/max/last + `dumpSummary()`(:247) |
| `DiagnosticExporter.diagnosticReport()` | `app/src/main/java/io/legado/app/help/DiagnosticExporter.kt`（:84） | 已把 `UiPerfMetrics.dumpSummary()` 写进诊断报告；入口 `AboutFragment`（导出诊断 zip，`:325`）与 `MainActivity`（:1508） |
| `MainActivity.viewPagerMain.offscreenPageLimit` | `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`（:646） | 固定 `= 1`；`TabFragmentPageAdapter` 是 `FragmentStateAdapter`，Tab 数由 `visibleFragmentIds` 决定（5–6） |
| `PageChangeCallback.onPageSelected` | 同上（:1766） | 已在打点 `METRIC_MAIN_TAB_SWITCH`（tag `pos=N`）——**改 `offscreenPageLimit` 前先用它取数** |
| `MainBottomBarPolicy.isLiquidOrFrostedGlassActive` | `app/src/main/java/io/legado/app/ui/main/MainBottomBarPolicy.kt`（:32） | 纯 JVM 策略 + 单测模式已在仓库存在，新策略类照此写 |

**贴线文件（`tools/file_size_baseline.json` 登记值 == 当前实际值，一行都不能加）**：
`ThemeConfig.kt` 1411、`MainActivity.kt` 1849、`BookInfoActivity.kt` 1566、`HomepageViewModel.kt` 1784、`ExploreFragment.kt` 3624。
注意基线 `max_lines=1200` 且**只拦增长不拦缩小**；`BaseActivity.kt`(526) / `ThemeTokenCompiler.kt` / `UiPerfMetrics.kt` **不在基线内**，可正常增删。

---

## 2. 全局约束（v2 修正版）

1. **禁止行为漂移**：任何缓存（背景图可用性、主题 token）必须在对应配置写入或批事务结束时精确失效；换主题 / 换壁纸 / 开夜间 / 换字体 / 导入外观包的「立即生效」不得退化。
2. **禁止主线程新增阻塞**：不把磁盘 `stat()`/`decode`/JSON 解析/Room 查询留在主线程；不新增 `runBlocking`。
3. **行数约束按实测**：上表 5 个贴线文件只许减不许增；新逻辑优先落在新文件或不在基线的文件里。`check_file_size.py` 是防劣化棘轮，不是验收指标（G2 已拍板）。
4. **纯 JVM 单测**：新策略类不得依赖 `Context`/Android Framework/`AppConfig` 非常量字段，依赖由参数注入（否则触发 `AppConfig.<clinit>` → `ClassNotFoundException: android.app.ActivityThread`）。
5. **冻结文件（2026-12-14 用户指令，未获新一轮授权不得触碰）**：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
6. **台账与提交**：每波开工前在 `docs/agent-work-ledger.md` 建 `G3-W<n>` 行（填认领者/状态/最后更新），收尾推进状态并写 commit；`python3 tools/check_work_ledger.py` 必须通过。（v1 写的 `docs/WORK_LEDGER.md` 不存在。）单波独立 commit，显式 `git add`，禁止 `git add -A/.`，禁止提交 `.gemini-task/`。

---

## 3. 波次

### W0：取现有性能基线（**0 行代码**，先做）

**为什么先做**：`UiPerfMetrics` + `DiagnosticExporter` 已经在线上包里，冷启/主界面首帧/Tab 切换/背景应用/字体遍历的 p95 今天就能取到。没有这份数，后面每一波都是猜。

**Steps**
- [ ] **Step 1**：用当前 H.3.10.9 包（或本地 `assembleAppDebug`）连续冷启 5 次；主界面切 Tab 10 次（含「首页↔发现」「书架↔我的」跨 Tab 跳转）；打开书情/搜索/设置各 5 次。
- [ ] **Step 2**：从「关于 → 导出诊断」导出 zip（`DiagnosticExporter.exportZip`），打开其中的文本框/报告，取 `===== UI 性能度量 =====` 段。
- [ ] **Step 3**：把 `cold_start_app_onCreate`、`main_activity_first_frame`、`main_tab_switch`（按 `pos=` tag 分行看）、`theme_bg_apply_main`、`typeface_apply_deep` 的 **p95 / avg** 填进本文档末尾「W0 实测基线」小节。
- [ ] **Step 4**：在玻璃关闭、玻璃开启两种主题各取一轮 `main_tab_switch`。

**准入判据（决定后续波次是否开工）**
- `main_tab_switch` p95 ≤ 16.6 ms → **W4 取消**（不必调 `offscreenPageLimit`）。
- 若 W1 落地后 `main_tab_switch` p95 仍 > 16.6 ms 且跨 Tab 跳转明显高于相邻 Tab → 才启动 W4。

---

### W1：`applyPreferredRefreshRate` 去重（无条件执行，本轮唯一确定有收益的优化）

**现状根因**：`BaseActivity.applyPreferredRefreshRate()` 在 `onCreate`/`onResume`/`onConfigurationChanged` 三处调用，每次先遍历 `display.supportedModes` 求目标模式，再**无条件** `window.attributes = layoutParams`（触发 WindowManager 事务 + 重排）。刷新率没变时这两步全是白工，而它作用于**每一个 Activity 的每一次进页**。

**Files**
- Create: `app/src/main/java/io/legado/app/base/PreferredRefreshRatePolicy.kt`（纯 JVM）
- Modify: `app/src/main/java/io/legado/app/base/BaseActivity.kt`（不在行数基线，可增）
- Test: `app/src/test/java/io/legado/app/base/PreferredRefreshRatePolicyTest.kt`

**Key Symbols**
- `PreferredRefreshRatePolicy.shouldApply(targetModeId: Int, targetRefreshRate: Float, currentModeId: Int, currentRefreshRate: Float): Boolean` —— 目标与当前一致则返回 false（含 `0`/`0f` 回退默认语义）。
- `BaseActivity` 新增实例字段 `resolvedRefreshTarget: Pair<Int, Float>?` + `resolvedFor: Triple<Int, Int, Boolean>?`（分辨率宽高 + `useHighRefreshRate`）。命中即跳过 `supportedModes` 遍历与 `window.attributes` 赋值；`onConfigurationChanged` 里清空这两个字段。

**Steps**
- [ ] **Step 1**：写 `PreferredRefreshRatePolicy` + TDD（未变跳过 / modeId 变触发 / 刷新率变触发 / 回退 `0f`、`0` 语义 / 低版本 SDK 分支）。
- [ ] **Step 2**：接入 `BaseActivity.applyPreferredRefreshRate()`；条件 = `shouldApply(target, display.mode.modeId, window.attributes.preferredRefreshRate)` 且解析缓存未命中才查 `supportedModes`。
- [ ] **Step 3**：`onConfigurationChanged` 清缓存（防「用户切系统高刷/省电模式后不生效」）。
- [ ] **Step 4**：跑定向单测 + 编译 + 9 项门禁 + 全量单测；重取 W0 的 5 个指标对比。

**注意**：不要用静态/伴生对象缓存跨 Activity 复用——每次新窗口都要重新判定。

---

### W2：补二级页首帧打点 + `theme_token_compile_ms`（为 W3 提供准入数据）

**现状**：10 个指标覆盖冷启与阅读章载，但**没有二级页打开耗时**，也没有主题 token 编译耗时，导致 W3 无法判断是否值得做。

**Files**
- Modify: `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`（不在基线）
- Modify: `app/src/main/java/io/legado/app/base/BaseActivity.kt`
- Modify: `BookInfoActivity` / `SearchActivity` / `ConfigActivity`（各覆写一个属性和一处 `ThemeTokenCompiler` 调用点的 `trace`）
- Test: `app/src/test/java/io/legado/app/help/UiPerfMetricsTest.kt`（已存在，扩 p95/环形覆盖）

**Key Symbols**
- `UiPerfMetrics` 新增常量：`METRIC_BOOK_INFO_OPEN`、`METRIC_SEARCH_OPEN`、`METRIC_CONFIG_OPEN`、`METRIC_THEME_TOKEN_COMPILE`。
  （**不含** `METRIC_READ_BOOK_OPEN`：`ReadBookActivity` 冻结，阅读页用既有 `METRIC_CHAPTER_LOAD` 近似。）
- `BaseActivity.perfOpenMetricName(): String?` —— 默认 `null`；为 `null` 时不注册任何监听、零对象分配。非空时 `onCreate` 记起点，`viewTreeObserver.addOnPreDrawListener` 单次上报后**立即 remove**。
- 三个 Activity 覆写：`BookInfoActivity`（`VMBaseActivity`，`:119`）、`SearchActivity`（`:51`）、`ConfigActivity`（`:34`）。
- `ThemeTokenCompiler.compileFromContext` 的 `MainTopBarView`/`TitleBar` 调用点外包一层 `UiPerfMetrics.trace(METRIC_THEME_TOKEN_COMPILE)`。

**Steps**
- [ ] **Step 1**：扩 `UiPerfMetrics` 常量 + 单测。
- [ ] **Step 2**：`BaseActivity` 加钩子（默认零开销）+ 3 个 Activity 覆写。
- [ ] **Step 3**：`compileFromContext` 调用点打点；确认既有导出入口（`AboutFragment` / `MainActivity:1508`）能直接看到新指标，**不新增 UI**。
- [ ] **Step 4**：跑编译 + 门禁 + 全量单测；取一轮数据填入「W2 实测」小节。

**准入判据（决定 W3）**
- `theme_token_compile_ms` p95 ≥ 0.5 ms **且** 单页出现 ≥ 2 次 → W3 开工；否则 W3 取消（省 1ms 级收益不值得再引入一层缓存失效链）。

---

### W3（条件）：背景图可用性缓存的零 stat 化（3 行级改动）

**前提**：W2 数据显示主题 token 编译确实是可测成本。

**现状根因**：`ThemeConfig.hasUsableBgImage` 对 `http` 壁纸每次调用重建 `"$preferenceKey|$path|${file.length()}|${file.lastModified()}"`，即 2 次同步 `stat()` 永不可能命中；缓存字段又是两个普通 `var`，跨线程可读到「新 key + 旧值」的撕裂组合。

**Files**
- Modify: `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt`（1411 行 == 基线，**净行数必须 ≤ 0**）

**Key Symbols**
- 私有字段 `usableBgImageCacheKey` / `usableBgImageCacheValue` → 合并为 `@Volatile private var usableBgCache: Pair<String, Boolean>? = null`。
- `hasUsableBgImage(context)` 的 http 分支 key 改为 `"$preferenceKey|$path"`（与本地分支一致）。
- `clearUsableBgImageCache()` → `usableBgCache = null`。

**Steps**
- [ ] **Step 1**：改三处（字段 / 两个分支的 key / clear），确认 `ThemeConfig.kt` 行数不增。
- [ ] **Step 2**：`grep -c clearUsableBgImageCache` 复核调用点**不减少**（当前 7 处：`ThemeConfig` 内 3 处 + `UnifiedPackageRepository` 4 处）。
- [ ] **Step 3**：人工三条复核——换壁纸 / 换主题（日↔夜）/ 导入外观包后立即生效。
- [ ] **Step 4**：编译 + 9 项门禁 + 全量单测 + 重取 `theme_token_compile_ms`。

**已知取舍**：外部工具直接替换同名壁纸文件后不再自动感知（原先靠 mtime 感知）。若用户报告这类场景，恢复 `lastModified` 版 key 即可（`shortcut:` 注释写在 key 旁）。

---

### W4（条件，`main_tab_switch` 数据超标才做）：主界面 Tab 保活

**现状**：`viewPagerMain.offscreenPageLimit = 1` + `FragmentStateAdapter`，5–6 个 Tab 时跨 Tab 跳转会销毁中间 Fragment 视图与 Compose 树。

**Files**
- Create: `app/src/main/java/io/legado/app/ui/main/MainTabRetentionPolicy.kt`（纯 JVM，照 `MainBottomBarPolicy` 的写法）
- Modify: `app/src/main/java/io/legado/app/ui/main/MainActivity.kt`（1849 == 基线，只许减）
- Test: `app/src/test/java/io/legado/app/ui/main/MainTabRetentionPolicyTest.kt`

**Key Symbols**
- `MainTabRetentionPolicy.resolveOffscreenLimit(tabCount: Int, lowMemory: Boolean): Int` —— 上限 **2**（不是全部 Tab），`lowMemory` 回落 1；配套 `MainActivity.onTrimMemory` 调用。

**Steps**
- [ ] **Step 1**：先确认各 Tab（`BookshelfFragment`/`HomepageFragment`/`ExploreFragment`/`RssFragment`/`MyFragment`）在 `onCreateView` 阶段不做重型网络/全表查询——**若做了，先停，改成本波前置任务**。
- [ ] **Step 2**：`MainTabRetentionPolicy` + 单测（tabCount 1/2/6、lowMemory 回落）。
- [ ] **Step 3**：接入 `MainActivity`，`onTrimMemory` 回落；同时对比冷启 `main_activity_first_frame` 不许退化。
- [ ] **Step 4**：复测 `main_tab_switch` p95；若跨 Tab 与相邻 Tab 的差值未收敛，**回滚本波**（说明瓶颈不是重建）。

---

## 4. 统一验收（每波都必须全过）

```bash
# 1) 编译
./gradlew :app:compileAppDebugKotlin --offline

# 2) 9 项静态门禁（与 .github/workflows/verify.yml 对齐，另含 2 项自检）
python3 tools/check_settings_mapping.py
python3 tools/check_r58_resources.py
python3 tools/check_work_ledger.py
python3 tools/check_glass_governance.py
python3 tools/check_night_key_pairs.py
python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_file_size.py

# 3) 定向单测（快反馈）
./gradlew :app:testAppDebugUnitTest --offline \
  --tests "io.legado.app.base.PreferredRefreshRatePolicyTest" \
  --tests "io.legado.app.help.UiPerfMetricsTest" \
  --tests "io.legado.app.ui.main.MainTabRetentionPolicyTest"

# 4) 全量单测（删旧 XML 再跑，避免读到上一轮）
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:testAppDebugUnitTest --offline
```

**每波交付物必含原始数字**：`tests / failures / errors / skipped`（解析 `app/build/test-results/testAppDebugUnitTest/TEST-*.xml`），不接受「我跑过了」。

---

## 5. Review Focus（v2 的四条真风险）

1. **W1 去重后系统级刷新率切换不生效**（`BaseActivity` 新增实例缓存）：缓存必须在 `onConfigurationChanged` 清空，且不得跨 Activity 实例共享（新窗口要重新判定）。
2. **W2 打点钩子泄漏或重复上报**：`addOnPreDrawListener` 上报后必须立即 `remove`；`perfOpenMetricName() == null` 时必须**零注册**，否则每个页面都多挂一个监听。
3. **W3 壁纸失效链断裂**：前提是 `clearUsableBgImageCache()` 调用点不减少；换壁纸/换主题/导入外观包三条人工复核必须做，否则表现为「换了壁纸还显示旧顶栏/旧卡片」。
4. **W4 把切换卡顿前移成冷启卡顿**：`offscreenPageLimit` 上限 2 + `onTrimMemory` 回落 + 冷启首帧指标不得退化；Tab 在 `onCreateView` 里做重活时本波直接不做。

---

## 6. 本轮明确不做（下一轮再评估，附理由）

- **首页/发现数据链路改造**：`getByKey` 不是 N+1，且 `RssSourceDao` 已有 `IN` 批量接口；真正能做的是「开批前一次性预取 Map」，收益 <5 ms 量级，却引入缓存一致性风险。
- **`baseline-prof.txt`**：APK 已带 AAR 合并基线；要再挖只能建 Macrobenchmark 模块，成本远超收益。
- **`WelcomeActivity` 轻量基类**：无 `TitleBar` 子树、无非耗时遍历，收益不可测。
- **液态玻璃 `invalidate` 节流**：切 Tab 的采样重取本就必要（`pagePosition` 进入签名）。
- **阅读页（`ReadBook*`）任何首帧改动**：文件冻结。
- **新 `ThemeTokenCache` / `ThemeBgCachePolicy` 类**：`ThemeUiSignatureCache` 已是同款，复用其失效源即可。

---

## 7. 已拍板的决策（v1 文末 4 问）

| v1 问题 | v2 决定 |
|---|---|
| 三条线路全做还是先做 A+C？ | 都不按 v1 做。按 W0→W1→W2→W3(条件)→W4(条件)，每条都以数据为准入 |
| `offscreenPageLimit` 提高还是限上限？ | 先用 `main_tab_switch` p95 判定是否需要；要做则**上限 2** + `onTrimMemory` 回落 |
| Baseline Profile 静态手写还是 Macrobenchmark 录？ | 都不做（APK 已有基线） |
| handoff 给 Antigravity 还是本会话推进？ | 等用户指定执行方；本会话只出方案 |

---

## 8. 实测基线（待 W0 / W2 填写）

| 指标 | p95 | avg | 采样条件 | 填表人/日期 |
|---|---|---|---|---|
| `cold_start_app_onCreate` | | | 冷启 ×5 | |
| `main_activity_first_frame` | | | 冷启 ×5 | |
| `main_tab_switch`（相邻 Tab） | | | 切 Tab ×10 | |
| `main_tab_switch`（跨 Tab 跳转） | | | 首页↔发现 | |
| `main_tab_switch`（玻璃开启） | | | 切 Tab ×10 | |
| `theme_bg_apply_main` | | | 冷启 ×5 | |
| `typeface_apply_deep` | | | 冷启 ×5 | |
| `theme_token_compile_ms`（W2 后） | | | 进页 ×5 | |
