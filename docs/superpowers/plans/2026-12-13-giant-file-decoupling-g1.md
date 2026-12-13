# 巨型文件与耦合治理（路线 G1）Implementation Plan — 修订版

> **本版为 v2.1（2026-12-13 评审定稿）**：按代码核对结果重写并吸收 5 项前置评审决议（W0 纳入全部 59 个 >1200L 存量文件 + `+0` 棘轮与小修逃生口、W1 `BottomWebViewPolicy` 严格 3 态零行为变更、W3B `MainBottomBarController` 收紧为纯视觉/绘制层、W5A 保持可选）。核对明细见 [附录 A](#附录-a-v1-行数目标实测) / [附录 B](#附录-b代码事实索引)。
>
> **For agentic workers:** REQUIRED SUB-SKILL: use `superpowers:subagent-driven-development` or `superpowers:executing-plans`.
> 逐任务执行、勾选 `- [ ]`；**一波一个提交、一波一次独立评审**，禁止把两波塞进一个提交。

**Goal:** 先给巨型文件上防回涨门禁，再把「纯逻辑 + 低风险切口」从 4 个热点文件里抽成可单测的模块
（`AppComposeDialogs` 由 W1 主角降为可选波次，理由见「相对 v1 的六处改动」第 5 条）；
高风险 UI 壳（Activity 控制器）只做逐字搬移，不借重构之名改行为。

**非目标（明确不做）：**

- 不追求任何行数指标（v1 的三个目标实测不可达，见附录 A）。
- 不新建 `ReadBookDirectPrefetchCoordinator`（已有等价实现并有 3 个测试，见 Task 4）。
- 不做 `ReadBookSelectionAuxHelper`、`ExploreViews`、弹窗分类拆文件、`AppearanceKitActivity`——全部降级为「可选波次」，见文末。
- 不改 `activity_main.xml`、液态玻璃兄弟采样树、`ReadView` 翻页绘制热路径、`EpubDirectWebLayer.kt`(8494L)、`page/` 排版包。
- 不碰 `AppConfig` / `PreferKey`（另两个更热但属配置中枢，与文件膨胀无关）。

**Tech Stack:** Kotlin, Jetpack Compose, AndroidX Fragment / ViewPager2 / WebView, JUnit 4, Gradle `--offline`.

**Spec:** 待 G1-W0 落地后沉淀；台账登记见下文每波 Step 0。

---

## 相对 v1 的六处改动

| # | v1 | v2 | 依据 |
|---|---|---|---|
| 1 | 每波给「→ ~N 行」目标 | 全部删除，改为职责验收 | 附录 A：三个目标至少高估一倍 |
| 2 | W2 测试「乱序/过期 `requestId` 丢弃」 | 锁定 `isLatest(version)` / signature / LRU 上限 | `ExploreFragment` 全文件无 `requestId`/`seq` 字段 |
| 3 | W4 新建 `ReadBookDirectPrefetchCoordinator` | 复用既有 `EpubDirectPrefetchScheduler`，只抽纯判定 | 已有 96L 调度器 + 47L 策略 + 3 个测试 |
| 4 | 无防腐机制 | 新增 W0 行数 ratchet 门禁 | 5 个文件是热点，拆完会重新长回去 |
| 5 | W1 = 弹窗拆文件 + WebView 策略 | W1 = 发现页两处最小切口；弹窗拆文件降为可选 | 9 个弹窗互不依赖，同文件冲突概率低 |
| 6 | 每波只跑门禁就提交 | 每波带台账行 + 独立评审 + 纯搬移审查 | `AGENTS.md` / `docs/harness-test-contract.md` R-1、R-2 |

---

## Global Constraints

- **零行为变更**：不改用户可见交互、文案、配置键名、EventBus 事件名、数据库结构。
- **纯搬移提交纪律**：搬移类提交里不允许出现语义 hunk；审查用 `git show --color-moved=dimmed-zebra <commit>`（或 `git diff -M`）逐段确认只有移动。需要改行为 → 另开一个提交/波次。
- **包名不变**：抽出的类/函数留在原包，保证全仓 `import` 零破坏（`DiscoverKindsDialogFragment` 等已同包）。
- **可见性**：`private → internal` **只准**用于本计划点名的符号（为了单测），且必须在提交信息里写明；其它 `public` 签名一律不动。
- **纯 JVM 单测约束**：新 policy 一律 `internal object` / 顶层 `internal fun`，值从参数进。**禁止在 policy 里读 `AppConfig` 非 `const` 成员**——会触发 `AppConfig.<clinit>` → `ClassNotFoundException: android.app.ActivityThread`，仓库既有坑（`MainActivity.isSidebarMode()` 就是这种写法，必须由 Activity 读好后传参）。单测里需要 `Context`/`Robolectric` 即视为抽离设计不合格。
- **玻璃采样不变量**：`MainActivity`(`content_container`)、`ExploreFragment`(`MainTopBarView(Mode.DISCOVERY)`) 的液态玻璃兄弟采样结构不动；`ExploreGlassBackdrop`、`StableLiquidGlassView` 不改。
- **并行协作**：开工前 `git status` 确认目标文件无他人未提交改动；文件冻结声明写进台账。撞车按 `docs/agent-work-ledger.md` §4 处理，不要抢。
- **分工契约**：编写方 ≠ 评审方。命中 R-1（自审）必须先 STOP 并按 `docs/harness-test-contract.md` §5 取值。

### 验证命令（唯一一份，所有波次共用）

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
python3 tools/check_file_size.py                 # W0 起
python3 tools/check_glass_governance.py          # 每波顺跑：全局扫 `0x… shl 24` 反模式，很便宜
python3 tools/check_compose_theme_coverage.py    # 只有搬动 setContent 时才需要
```

- 交付必须附 `tests / failures / errors / skipped` 原始数字（解析 `app/build/test-results/testAppDebugUnitTest/TEST-*.xml`），「我跑过了」不算证据。
- `JAVA_HOME` 与上一轮不同会触发 Kotlin daemon 换 JVM、首次全量重编，属正常现象，别当失败。
- 若 `app/build/tmp/kotlin-classes/appDebug` 变成空目录导致 `bundleAppDebugClassesToRuntimeJar` 报 `Could not read path`，`rm -rf` 它再重跑；这是环境问题，不是代码问题。
- **不要**拿 `check_settings_mapping.py` / `check_r58_resources.py` / `check_ui_component_governance.py` 凑数：本计划不碰设置行、`strings.xml`、也不新增 Activity/对话框；这 5 个目标文件在 `tools/ui_component_baseline.json` 里一条都没有，纯搬移不会新增基线项。

---

## 波次总览

| 波次 | 目标 | 动作 | 风险 | 为什么这个顺序 |
|---|---|---|---|---|
| **G1-W0** | `tools/` + CI | 行数 ratchet 门禁（基线 + 新文件上限 + 自检脚本 + verify.yml 接线） | 低 | 唯一能防止半年后原地复发的机制，先上车才有意义 |
| **G1-W1** | `ExploreFragment.kt`(4374L) + `BottomWebViewDialog.kt`(2575L) | 搬 `DiscoverKindsDialogFragment` + 快照存储/写锁；抽 `BottomWebViewPolicy` | 低 | 两处都是已验证的自包含纯逻辑，先上车、立刻减两个撞车点 |
| **G1-W2** | `ExploreFragment.kt` | 搬套件纯数据 + 纯签名函数（不搬 MutableState / suspend / setContent） | 中低 | 上一波已把快照块挪走，这波顺手清空文件尾部声明段 |
| **G1-W3** | `MainActivity.kt`(3265L) | `MainBottomBarPolicy` 纯判定 + 底栏/侧边栏控制器逐字搬移（需定 host 接口） | 中 | 热点 #2；控制器搬移是唯一需要「接口设计」的部分，放后面 |
| **G1-W4** | `ReadBookActivity.kt`(6284L) | `EpubCoreNavigationPolicy`（枚举 + 失效回调判定），复用既有预取调度器 | 中 | 只搬纯逻辑；预取生命周期已经不在 Activity 里了 |
| 可选 | 见文末 | 弹窗分类拆文件 / selection helper / ExploreViews / AppearanceKitActivity | — | 有触发条件才做 |

**任意波次结束后都可以停表**：每波独立提交、独立可回滚。

---

### Task 0 (G1-W0): 行数 ratchet —— 先给巨型文件上锁

**Files:**
- Create: `tools/check_file_size.py`
- Create: `tools/file_size_baseline.json`
- Create: `tools/test_check_file_size.py`
- Modify: `.github/workflows/verify.yml`（加进静态门禁步骤，与其它 `tools/` 脚本并列）
- Modify: `docs/agent-work-ledger.md`（新增 `G1-W0` 行）

**规则（三条，缺一不可）：**

1. 基线内文件行数 **不得超过** 基线值（严格 `+0` 棘轮）；超出即 FAIL，打印 `path actual > baseline (+delta)`。
2. **任何未登记在基线的 `.kt` 文件超过 1200 行 → FAIL**。这条就是防「把 2400 行拆成两个 2000 行」。
3. `--update` 用当前行数重写基线。脚本不判方向，默认**只许下调**；常规小修确需净增时，允许在同一 commit 信息中写清理由并跑 `--update` 放行，无理由上调由评审驳回（同 `ui_component_baseline.json` 纪律）。

**基线内容**：以 `--write-baseline` 对 `app/src/main/java` 下**全部 >1200 行的存量 `.kt` 文件（实测共 59 个：>2400L 15 个 + 1201–2400L 44 个）**的实际输出为准，确保与 Rule 2 完全自洽、当前树立即 Exit 0。其中 >2400L 的 15 个热点为：

`EpubDirectWebLayer` 8494、`ReadBookActivity` 6284、`ExploreFragment` 4374、`MainActivity` 3265、
`UnifiedPackageRepository` 3140、`AiReadAloudRoleService` 3064、`AppearanceKitActivity` 2938、
`TextChapterLayout` 2886、`ReadAloudPlayerUi` 2842、`Restore` 2760、`BookInfoComposeRoute` 2755、
`BottomWebViewDialog` 2575、`EpubFile` 2509、`UnifiedPackageEditorDialogs` 2457、`AppComposeDialogs` 2424。

- [ ] **Step 0: 台账登记。** 在 `docs/agent-work-ledger.md` §1 新增 `G1-W0` 行（状态 `进行中`、认领者、今天）。
  本计划文件必须与台账行**同批提交**——台账 `来源` 列只接受已入库文件，未跟踪即死链（见台账 §6）。
- [ ] **Step 1: 先写自检脚本并确认 FAIL。**
  Create `tools/test_check_file_size.py`：临时目录造 a/b 两个文件，断言「超基线 → Exit 1」「未登记新文件 1300 行 → Exit 1」「`--update` 写入的行数与实际一致」。
  Run: `python3 tools/test_check_file_size.py`
  Expected: FAIL（`check_file_size.py` 尚未存在）。
- [ ] **Step 2: 实现 `check_file_size.py` + 生成基线。**
  Run: `python3 tools/check_file_size.py --write-baseline` → 写出 `file_size_baseline.json`；再 `python3 tools/check_file_size.py` 必须绿。
- [ ] **Step 3: 接进 CI。** 在 `verify.yml` 静态门禁步骤里加一行，位置与其他 `python3 tools/check_*.py` 并列。
- [ ] **Step 4: 验证。** 跑「验证命令」全套（含 `python3 tools/test_check_file_size.py`）。
  Expected: 全绿；`python3 tools/check_file_size.py` 对当前树 Exit 0。
- [ ] **Step 5: 提交。** `chore(tools): add file size ratchet for giant files`（含本计划文件 + 台账行）。
- [ ] **Step 6: 评审。** 台账状态推到 `待评审`，指派非编写方的 harness；确认它真的能红（评审方故意给基线减 1 行跑一次）。

---

### Task 1 (G1-W1): 发现页两处最小切口 + WebView 策略

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverKindsDialogFragment.kt`（搬 `ExploreFragment.kt:4313-4374` 顶层类，逐字）
- Create: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteSnapshotStore.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/explore/DiscoverySuiteSnapshotStoreTest.kt`
- Create: `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewPolicy.kt`
- Create: `app/src/test/java/io/legado/app/ui/widget/dialog/BottomWebViewPolicyTest.kt`
- Modify: `ExploreFragment.kt`（删已搬走的声明段）、`BottomWebViewDialog.kt`（`shouldOverrideUrlLoading` 改调 policy）

**已验证的前提（不要重复怀疑）：**

- `DiscoverKindsDialogFragment` 是自包含顶层类，不引用 `ExploreFragment` 的任何 private 成员，纯搬移安全。
- `DiscoverySuitePageSnapshotStore` / `DiscoveryCacheWriteScope` 是纯内存逻辑（LinkedHashMap LRU 上限 2 + 协程版本号），无 Android 依赖。
- `BottomWebViewDialog` 的门槛判定真实存在：`shouldOverrideUrlLoading`(:2437) 的 `http/https → 放行`、`legado/yuedu → OnLineImportActivity`、`else → snackbar 确认后 openUrl`；`shouldInterceptRequest`(:2466) 的离线模式只拦外部 `http/https`。

**1A 发现页搬移（先做，纯搬移提交）**

- [ ] **Step 0: 台账** `G1-W1` 行，`进行中`；同时确认 `ExploreFragment.kt` / `BottomWebViewDialog.kt` 无他人未提交改动。
- [ ] **Step 1: 搬 `DiscoverKindsDialogFragment`** 到同包新文件，内容逐字不动。
- [ ] **Step 2: 搬快照块**到 `DiscoverySuiteSnapshotStore.kt`：`DiscoverySuitePageSnapshot`(:4146)、`compactForCache`(:4154)、`hasBooks`(:4181)、`DiscoverySuitePageSnapshotStore`(:4185)、`DiscoveryCacheWriteScope`(:4212)。`private → internal`，其余逐字不动。
      **不搬** `ModernDiscoverResultCache`(:4137)、`ClassicDiscoverErrorState`(:4131)——只有 `ExploreFragment` 用，搬了只是 churn。
- [ ] **Step 3: 提交纯搬移** `refactor(explore): move discover kinds dialog and suite snapshot store out of ExploreFragment`，评审按 `--color-moved` 逐段确认。

**1B 快照测试（搬移后才写得了）**

- [ ] **Step 4: 写 `DiscoverySuiteSnapshotStoreTest.kt`**，锁定代码里真实存在的语义：
  - LRU 只留 2 条：依次 put 3 个不同 suite → 第 1 个 `get` 返回 null；
  - `signature` 不匹配 → `get` 返回 null；匹配 → 返回同一快照；
  - 空 `suiteId` 的 `put` 被忽略；
  - `compactForCache`：含不可压缩卡片的 widget 会被从 `widgetSignatures` 剔除，`hasBooks` 语义随之变化；
  - `DiscoveryCacheWriteScope`：连续两次 `launchLatest` 之后第一次的 version `isLatest(...)` 为 false（版本号在 `@Synchronized` 里同步递增，不依赖调度，不会 flaky）。
- [ ] **Step 5: 提交测试** `test(explore): cover suite snapshot store and cache write scope`。

**1C WebView 策略**

- [ ] **Step 6: 写 `BottomWebViewPolicyTest.kt`**：六个输入（`http`/`https`/`legado`/`yuedu`/其它自定义 scheme/空白或 null）严格覆盖现网 3 态决策（空白/null 与其它自定义 scheme 一律走 `ASK_EXTERNAL`，与 `:2437–2455` 保持 1:1 零行为变更）；`shouldBlockOfflineRequest(scheme, offlineMode)` 的四象限；仅这两组，不写 UI 断言。
- [ ] **Step 7: 实现 `BottomWebViewPolicy.kt`**：`internal object`，只放纯判定，返回 3 态决策枚举（`OPEN_IN_APP` / `IMPORT_LEGADO_URI` / `ASK_EXTERNAL`）；`ownsPage`/lease 校验、snackbar、`startActivity` 全部留在 `CustomWebViewClient`。**不放宽也不收紧任何 scheme**（严格对齐 `:2437–2455`）。
- [ ] **Step 8: 在 `BottomWebViewDialog` 接线**，`shouldOverrideUrlLoading` 只调 policy + 执行副作用。
- [ ] **Step 9: 验证**（验证命令全套）。
  Expected: `BUILD SUCCESSFUL`，全量单测 0 failures，附原始数字。
- [ ] **Step 10: 提交 + 评审**。台账 `待评审`；评审重点=「搬移提交里有没有夹带行为改动」+「scheme 决策表与 :2437-2455 逐条一致」。

---

### Task 2 (G1-W2): `ExploreFragment` 套件纯逻辑出班

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuitePagingState.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/explore/DiscoverySuitePagingStateTest.kt`
- Modify: `ExploreFragment.kt`（删文件尾部声明段中已搬走的部分）

**搬走**（全部已验证不读 `AppConfig`，可直接 plain JVM 测；下列行号是 W1 编码前的定位，W1 会把 `:4146-4247` 整段移走，其后的扩展会整体上移约 100 行——**按符号名检索，别死记行号**）：`SuiteRandomDeck`(:4092)、`SuitePreparedBatch`(:4103)、`SuiteDeckPageRequest`(:4108)、`SuiteHorizontalPagingState`(:4115)、`SuiteRankedPagingState`(:4123)，以及纯扩展 `limitDiscoverText`(:4248)、`validRandomTargets`(:4252)、`DiscoverySuite.cacheSignature`(:4256)、`DiscoverySuiteWidget.cacheSignature`(:4262)、`snapshotBookLimit`(:4271)、`deckSignature`(:4280)、`horizontalPagingSignature`(:4284)、`rankedPagingKey`(:4288)、`rankedPagingSignature`(:4292)、`DiscoverySuiteWidgetTarget.deckKey`(:4296)、`isSuiteButtonOnlyWidget`(:4300)、`SearchBook.suiteDeckKey`(:4305) 与相关 `DISCOVERY_SUITE_SNAPSHOT_*` 常量。

**明确不搬**：Fragment 里的 `mutableStateOf` 字段（搬进状态对象会让单测需要 Compose runtime）、`suspend` 加载器（`loadSelectedSuiteWidgets` 157 行等，与 `viewLifecycleOwner` 强绑定）、`ComposeView.setContent` 块。这波之后 `ExploreFragment` 仍是 ~3500 行——**这不是失败，v2 不再给行数目标**。

- [ ] **Step 0: 台账** `G1-W2` 行，`进行中`。
- [ ] **Step 1: 写 `DiscoverySuitePagingStateTest.kt`**，锁定真实语义（不要发明 `requestId`）：
  - `deckSignature` 在 `targetIndex` 变化时**不变**（翻页不使缓存失效），在 `displayLimit`/`type` 变化时变化；
  - `rankedPagingKey` 同一 target 稳定、不同 target 互异（`sourceUrl\ntagUrl` 的分隔符不可省）；
  - `snapshotBookLimit` 四种 `DiscoverySuiteWidgetType` 对应四个上限；
  - `validRandomTargets` 过滤 + `isSuiteButtonOnlyWidget`；
  - `suiteDeckKey` 三级回退（`bookUrl` → `author` → `name`）；
  - `limitDiscoverText` 截断与 `max < 2` 的兜底。
  Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.explore.DiscoverySuitePagingStateTest" --offline`
  Expected: 编译失败（类还没建）。**这是搬移型任务，没有 TDD 意义上的红**——测试只能在搬完后才编译得过，别为了凑 TDD 先建空壳类。
- [ ] **Step 2: 搬移** + `private → internal`，函数体逐字不动。
- [ ] **Step 3: 验证**（验证命令全套）。Expected: 全绿。
- [ ] **Step 4: 提交** `refactor(explore): extract suite paging state and pure signature helpers`。
- [ ] **Step 5: 评审**：重点=「搬出来的签名函数与原实现逐字一致」+「`MainTopBarView` 兄弟采样与 `ExploreGlassBackdrop` 零改动」。

---

### Task 3 (G1-W3): `MainActivity` 底栏三模式与侧边栏

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/MainBottomBarPolicy.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/MainBottomBarPolicyTest.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/MainBottomBarController.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/MainSidebarController.kt`
- Modify: `MainActivity.kt`

**3A 纯判定（先做，独立提交、独立验证）**

- [ ] **Step 0: 台账** `G1-W3` 行，`进行中`。
- [ ] **Step 1: `MainBottomBarPolicy.kt` + 测试**：
  - `enum class LayoutMode { FLOATING, STANDARD, SIDEBAR }` + `fromConfigValue(String?)`：`"sidebar"`→SIDEBAR、`"standard"`→STANDARD、其余（含 null/未知）→FLOATING（对齐 `isSidebarMode`/`isStandardBottomMode` 现状）；
  - `resolveEffectMode(isCustomOverride: Boolean, materialMode: String, exploreGlassMode: String): String`（对齐 `resolvedBottomBarEffectMode` :817）；
  - `isLiquidOrFrostedGlassActive(isEInkMode, layoutMode, effectMode)`（对齐 :825，**注意 eInk/侧边栏判定在这里、不在 `resolveEffectMode` 里，两者不要合并**）；
  - `menuIdForPosition(position, realPositions, rssMerged)`（对齐 :2730，含 `else → R.id.menu_my_config`）；
  - `positionForFragmentId(fragmentId, realPositions, bottomMenuCount)`（对齐 :805 的 `take(bottomMenuCount).indexOf`）。
  测试里可以用 `R.id.*`（仓库已有单测这么用）。
- [ ] **Step 2: Activity 接线**：`isSidebarMode()` 等三个函数改成委托 policy，`AppConfig` 读取留在 Activity。
- [ ] **Step 3: 提交** `refactor(main): extract bottom bar decision policy`。

**3B 控制器逐字搬移（风险最高的一波，按此边界做）**

- [ ] **Step 4: 先定 host 接口再搬家**。`MainBottomBarController(binding: ActivityMainBinding, host: Host)`，`Host` 只允许：`layoutMode`、`isEInk`、`materialMode`、`exploreGlassMode`、`cornerRadiusPx`、`indicatorCornerRadiusPx` 六个取值 + ≤2 个回调（超过 2 个说明边界没划清，回头重划）。需要 `Context` 的地方传 `Context`，**禁止传整个 Activity**、禁止传 `ViewModel`。
- [ ] **Step 5: 仅搬底栏纯视觉/绘制层函数**（`setupLiquidGlass*`、`applyBottomNavigationShape` :1099、`applyBottomNavigationIcons` :2202、`updateBottomNavigationIndicator` :2631、`playBottomNavigationIndicatorAnimation` :2670 及各类 shell/indicator drawable 工厂），逐字不动。
      **明确留在 `MainActivity` 做薄协调层**：`upBottomMenu`(:3082，直接改 `realPositions`/`bottomMenuCount`/`pagePosition`/`adapter`/`viewPagerMain`) 与 `applyBottomLayoutMode`(:1062，联动 `aiFloatingBall` 与 `sideNavigation*`) 不搬进 Controller，避免撑爆 `Host` 接口。
      **`updateBottomNavigationIndicator`/`playBottomNavigationIndicatorAnimation` 入口已有 `isSidebarMode() || isStandardBottomMode()` 早退，函数内任何 standard 分支都是死代码**——原样搬，不要顺手删（删是另一个提交）。
- [ ] **Step 6: `MainSidebarController`** 只接「面板宽度/背景/玻璃/条目绑定」这类纯视图函数（:1498-1865 一带）。**手势不搬**：`dispatchTouchEvent`、`handleSidebarSwipe`( :993)、`PageChangeCallback`、`onNewIntent` 深链留在 Activity（在事件分发链/启动路径上）。若发现必须搬手势 → 视为新波次立项，别顺手。
- [ ] **Step 7: 验证**（验证命令全套）。
- [ ] **Step 8: 提交 + 评审**。控制器**不写单测**（纯 View 代码，JVM 测不了；硬上 Robolectric 属设计不合格），靠纯搬移审查保护。评审重点=「`StableLiquidGlassView` 的兄弟采样源仍是 `binding.contentContainer`」+「三模式切换、书架分组快捷展开、RSS 合并映射无回归」+ `--color-moved` 无夹带。

---

### Task 4 (G1-W4): `ReadBookActivity` EPUB 导航纯判定

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/read/EpubCoreNavigationPolicy.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/read/EpubCoreNavigationPolicyTest.kt`
- Modify: `ReadBookActivity.kt`

**搬走**：`EpubCoreNavigationMode`(:525)、`EpubCoreScheduleMode`(:530，含 `fromKey` 的「未知→Smart」兜底)、`EpubCoreNavigationRequest`(:505)。

**新增纯判定**（这是本波唯一的「新代码」）：`classifyDirectReady(isEpubCoreMode, callbackSeq, requestSeq, isLoading, actualChapter, expectedChapter, committedChapter): DirectReadyAction`，**逐字对齐** `onDirectChapterReady`(:686-712) 的两段判定：
- 续翻页路径：`isEpubCoreMode && callbackSeq == 0L && !isLoading && actual == committed` → `PAGE_TURN_CONTINUATION`；
- 提交路径：`isEpubCoreMode && callbackSeq != 0L && callbackSeq == requestSeq && actual == expected` → `COMMIT`；
- 其余 → `IGNORE`（现状打一条 debug 日志后 return，日志留在调用点）。

- [ ] **Step 0: 台账** `G1-W4` 行。
- [ ] **Step 1: 写 `EpubCoreNavigationPolicyTest.kt`**：`fromKey`（五个已知 key + null/未知→Smart）；`classifyDirectReady` 三分支 + 两个失效条件各一例（`callbackSeq != requestSeq`、`actual != expected`）。
- [ ] **Step 2: 实现 policy，`onDirectChapterReady` 改为调 policy + 保留原有日志与副作用**。
- [ ] **Step 3: 验证**（验证命令）。
- [ ] **Step 4: 提交** `refactor(read): extract epub core navigation policy and direct-ready classification`，台账 `待评审`。

**明确不做（v1 的 W4 在这两点上是错的）：**

- **不新建 `ReadBookDirectPrefetchCoordinator`**。预取生命周期已在 `epub/EpubDirectPrefetchScheduler.kt`(96L，含 owner/plan/重试/去重) + `epub/EpubDirectPrefetchPolicy.kt`(47L candidates) + 3 个既有测试；`ReadBookActivity` 只有 3 个调用点（`:2629 handoff`、`:2983 schedule`、`:3279 cancel`）。若发现调度能力缺口，**先改调度器及其测试**，不要在 Activity 侧包一层。
- **不做 `ReadBookSelectionAuxHelper`**：`SelectedParagraphForImage`(:516)、`SelectedReviewEntry`、`findSelectedReviewEntry`(:1709)、`generateImageBySelection`(:1961) 与 `readView`/`ReadMenu`/选区 UI 状态耦合，搬出去要一串回调。降级为可选。

---

## 可选波次（有触发条件才做）

| 项 | 触发条件 | 做法要点 |
|---|---|---|
| W5A 弹窗分类拆文件（`AppComposeDialogs` 2424L → 4 文件） | 该文件导致同文件冲突或「读 2400 行」卡住 ≥2 次 | 已验证 9 个弹窗互不依赖、私有辅助函数各自只服务单一分类（`formatPickerValue`/`parsePickerValue`/`updateAt`/`updateCheckedAt`/`toggleAt`/`SuggestionInputRow`/`ComposeActionListToggleRow`），纯机械搬移；测试只能覆盖纯辅助函数，需先授权 `private → internal` |
| W5B `ReadBookSelectionAuxHelper` | 选区辅助再次出现缺陷且单测写不出来 | 先定 host 接口（选区状态/回调清单），再搬 |
| W5C `ExploreViews`（把 `ExploreFragment` 剩余 `setContent` 收成独立 Screen） | 发现页再出现布局类回归 | 前提：`MainTopBarView` 兄弟采样与 `ExploreGlassBackdrop` 不动；主题仍包在 Fragment 的 `setContent` 层 |
| W5D `AppearanceKitActivity`（2938L / 近 90 天 20 次提交） | 需要动外观包逻辑时 | 按 G1 同法立项：先 ratchet、再纯逻辑、最后壳 |

---

## 附录 A：v1 行数目标实测

| 文件 | v1 声称 | 实测可搬量 | 判定 |
|---|---|---|---|
| `ExploreFragment.kt` | 4374 → 2400（-1974） | 套件相关成员 ≈867 行 + 文件尾部声明段 ≈221 行 ≈ **1100 行** | 高估约 1.8 倍 |
| `MainActivity.kt` | 3265 → 1700（-1565） | v1 自己指出的三段 `817-1244`/`2202-2730`/`3082-3180` 合计 **1056 行**（且 1238-1247、2725-2730 切在函数中间） | 自相矛盾 |
| `ReadBookActivity.kt` | 6284 → 4200（-2084） | 关键词成员 ≈1164 行，其中预取已不在 Activity 内 | 高估约 1.8 倍 |

统计方式：按顶层成员花括号配平粗算，可能低估 10–20%；结论不受影响——三个目标都至少高估一倍，**作为验收标准只会诱导执行者搬不该搬的代码**。

## 附录 B：代码事实索引

| 符号 | 位置 |
|---|---|
| `AppComposeDialogs` 9 个弹窗 | 447 / 599 / 812 / 1078 / 1366 / 1561 / 1803 / 1938 / 2354；共享设施 109 / 121 / 139 / 219 / 330 / 2141 / 2185 / 2218 / 2288 / 2300 |
| `BottomWebViewDialog` 门槛 | `addJavascriptInterface` 1285；`ReviewErrorBridge` 2096；`JSInterface` 2154；`CustomWebViewClient` 2308；`shouldOverrideUrlLoading` 2437；`shouldInterceptRequest` 2466 |
| `ExploreFragment` 声明段 | 数据类 4092–4145；快照 4146–4184；store 4185；写锁 4212；纯扩展 4248–4311；`DiscoverKindsDialogFragment` 4313 |
| `MainActivity` 关键点 | 模式判定 974–984；效果模式 817；玻璃判定 825；形状 1099；指示器 2631/2670；itemId 映射 2730；position 映射 805；菜单重建 3082 |
| `ReadBookActivity` 关键点 | 请求/枚举 505–570；`onDirectChapterReady` 判定 686–712；预取胶水 2970–3008；handoff 2629；cancel 3279 |
| 既有同类先例（照这个写法） | `ReadBookStartupPolicy.kt`(30L：`internal object` + `enum` + `Decision`)；`EpubDirectPrefetchScheduler.kt`(96L)；`EpubDirectPrefetchPolicy.kt`(47L)；`DiscoveryCachePolicy.kt`(126L，已含 `isSuiteConfigRefreshCurrent` 与 `compact`) |
| 既有防回涨先例 | `tools/ui_component_baseline.json` + `check_ui_component_governance.py --write-baseline` |
| 已有测试目录 | `app/src/test/java/io/legado/app/ui/main/explore/`（6 个）、`.../ui/book/read/epub/`（多个）、`.../ui/widget/compose/`（3 个） |
