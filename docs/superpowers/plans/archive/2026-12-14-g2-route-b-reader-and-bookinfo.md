> **⚠️ 2026-12-14 评估未通过，勿按此实施。** 逐符号核查发现约 12 处事实错误，
> 其中 6 处会编译失败或造成语义回归；4 个「移出 1200 行基线」目标中 3 个数学上不成立。
> 保留原因：作为「行号靠估算」的反面案例。当前有效任务见
> `docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md`。

# G2 路线 B：阅读入口与书详深度瘦身 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. **一波一提交、一波一台账行、一波一独立评审**，禁止跨波合并提交。

**Goal:** 对阅读外围与书籍详情页的 4 个高频超长文件（`BookInfoComposeRoute.kt` 2755L、`BookInfoActivity.kt` 1566L、`ReadMenu.kt` 1302L、`ReadBook.kt` 1571L）做纯逻辑抽离与 Compose 区块拆包，将其中 3 个文件压至 1200L 以下移出基线，且严守不动阅读翻页绘制与 EPUB WebLayer 热路径。

**Architecture:** 先易后难：前两波在书籍详情页落地（`BookInfoComposeRoute` 按「预览浮层 / 弹窗组 / 主屏」三切 + `BookInfoActivity` 状态与目录行构建抽纯函数），后两波进入阅读外围（`ReadMenu` 玻璃几何与章节 URL 策略抽离、`ReadBook` 跳转历史栈与章节质量追踪器抽离）。全程零 `AppConfig` 非 `const` 访问，所有新策略纯 JVM 单测覆盖。

**Tech Stack:** Kotlin, Jetpack Compose, AndroidX, JUnit 4, Gradle `--offline`, Python 3 (`tools/check_*.py`).

**Spec:** 基于 2026-12-14 架构债头脑风暴（路线 B 候选评估稿；选中后可按需沉淀 Spec，台账在每波 Step 0 登记）。

## Global Constraints

- **零行为变更**：不改书籍详情排版顺序、快捷动作默认项、阅读菜单动画/玻璃采样源、跳转回退行为。
- **不碰极高风险热路径**：明确不改 `ReadBookActivity.kt`（6119L）手势与翻页调度、`ReadView` 绘制、`EpubDirectWebLayer.kt`（8494L）、`TextChapterLayout.kt`（2886L）。
- **玻璃采样不变量**：`ReadMenu` 的 `setLiquidGlassSource` 兄弟采样结构及 `BookInfoActivity` 的 `ContentBackdropHost` 契约不动。
- **纯 JVM 单测红线**：新 `*Policy` / `*Builder` / `*Tracker` 禁止读 `AppConfig` 非 `const` 成员，禁止引入 `Context` / `Robolectric`。
- **纯搬移提交纪律**：UI 区块拆分严格逐字搬移，用 `git show --color-moved=dimmed-zebra` 自查；同步跑 `python3 tools/check_file_size.py --update`。
- **分工契约（R-1/R-2）**：编写方 ≠ 独立评审方；交付必须附 `TEST-*.xml` 原始数字。

## Review Focus

- **书籍详情目录卷折叠边界**：`rebuildCatalogRows` 在无卷章、单卷、多卷折叠/展开、当前章节位于被折叠卷内时，高亮索引与行列表必须一致（锁定在 Task 2）。
- **封面与简介回退稳定性**：`resolveStableCoverPath` / `resolveStableIntro` 在 `intent` 初始值与数据库刷新交替到达、字段为空白时不得闪烁清零（锁定在 Task 2）。
- **阅读菜单玻璃几何零尺寸保护**：`ReadMenu` 在首帧未测量（width/height 为 0）或横竖屏切换瞬间计算顶部/底部玻璃矩形时，不得产生负宽高或越界坐标（锁定在 Task 3）。
- **阅读跳转栈连续跳转与回退边界**：`ReadBookJumpHistory` 在同章重复记录、栈空回退、连续多层跳转后逐层弹出、切换书籍清空时必须无越界或死循环（锁定在 Task 4）。
- **章节质量监听器并发/重复注册**：`ReadBookQualityTracker` 在重复添加同一 listener、回调内移除 listener 时不得抛 `ConcurrentModificationException`（锁定在 Task 4）。

### 验证命令（所有波次共用）

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
python3 tools/check_file_size.py
python3 tools/check_glass_governance.py
python3 tools/check_compose_theme_coverage.py
```

---

### Task 1 (G2B-W1): `BookInfoComposeRoute.kt` 拆分为预览浮层 + 弹窗组 + 快捷动作策略

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoPreviewOverlays.kt`（逐字搬移 :801–1166）
- Create: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoDialogs.kt`（逐字搬移 :1167–1714）
- Create: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoQuickActionPolicy.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/info/compose/BookInfoQuickActionPolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoComposeRoute.kt`（删已搬走段落）
- Modify: `tools/file_size_baseline.json`（下调 `BookInfoComposeRoute.kt` 基线）
- Modify: `docs/agent-work-ledger.md`（新增 `G2B-W1` 行）

**Interfaces:**
- Produces (`BookInfoPreviewOverlays` / `BookInfoDialogs`): 同包 `internal fun` 组件，保持调用签名与原文件一致。
- Produces (`BookInfoQuickActionPolicy`): 暴露快捷动作默认集合与别名解析纯函数（无 Compose/Android 依赖）。

- [ ] **Step 0: 台账登记** `G2B-W1`（`进行中`），确认 `BookInfoComposeRoute.kt` 无他人改动。
- [ ] **Step 1: 逐字搬移预览浮层与弹窗组**
  将 `BookInfoMetricBox`..`BookInfoPreviewLine`(:801–1166) 搬入 `BookInfoPreviewOverlays.kt`；将 `BookInfoMoreActionSheet`..`defaultAliasPlaceholder`(:1167–1714) 搬入 `BookInfoDialogs.kt`；`private → internal`。
- [ ] **Step 2: 抽离 `BookInfoQuickActionPolicy.kt` 并写 `BookInfoQuickActionPolicyTest.kt`**
  锁定默认快捷动作排序、空别名兜底与编辑标题映射。
- [ ] **Step 3: 更新基线并跑全套验证**
  Expected: 2 个新文件均 ≤1200L，全量单测 0 failures，`check_compose_theme_coverage.py` 全绿。
- [ ] **Step 4: 提交与推审**
  `refactor(book-info): split preview overlays and dialogs out of BookInfoComposeRoute (G2B-W1)`，台账推至 `待评审`。

---

### Task 2 (G2B-W2): `BookInfoActivity.kt` 状态与目录行纯构建抽离（移出基线）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/info/BookInfoStateBuilder.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/info/BookInfoStateBuilderTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`（1566L → 目标 <1200L 移出基线）
- Modify: `tools/file_size_baseline.json`
- Modify: `docs/agent-work-ledger.md`（新增 `G2B-W2` 行）

**Interfaces:**
- Produces (`BookInfoStateBuilder`): `internal object BookInfoStateBuilder` 暴露纯函数 `resolveStableCoverPath(current: String?, nextPath: String?): String?`、`resolveStableIntro(current: String?, targetIntro: String?): String`、`formatReadDurationParts(millis: Long): Pair<Int, Int>`（小时/分钟纯拆分，字符串格式化留在 Activity）、`buildCatalogRows(...)`（目录卷折叠与行构建纯逻辑，对齐 `:734`）。

- [ ] **Step 0: 台账登记** `G2B-W2`（`进行中`）。
- [ ] **Step 1: 实现 `BookInfoStateBuilder.kt` 并在 `BookInfoActivity.kt` 接线**
  保留 `ContentBackdropHost` 与云备份弹窗逻辑，仅替换上述 4 处纯逻辑调用。
- [ ] **Step 2: 编写 `BookInfoStateBuilderTest.kt`**
  覆盖封面/简介空值防闪烁、阅读时长边界（0 / 59s / 60m / 跨小时）、无卷/多卷/折叠态目录行生成。
- [ ] **Step 3: 更新基线并跑全套验证**
  Expected: `BookInfoActivity.kt` 下调（若 ≤1200L 自动移出基线），全量单测与门禁全绿。
- [ ] **Step 4: 提交与推审**
  `refactor(book-info): extract BookInfoStateBuilder from BookInfoActivity (G2B-W2)`，台账推至 `待评审`。

---

### Task 3 (G2B-W3): `ReadMenu.kt` 玻璃几何与章节链接策略抽离（移出基线）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/read/ReadMenuPolicy.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/read/ReadMenuPolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadMenu.kt`（1302L → 目标 <1200L 移出基线）
- Modify: `tools/file_size_baseline.json`
- Modify: `docs/agent-work-ledger.md`（新增 `G2B-W3` 行）

**Interfaces:**
- Produces (`ReadMenuPolicy`): `internal object ReadMenuPolicy` 暴露 `data class GlassRect(val left: Int, val top: Int, val width: Int, val height: Int)`、`computeGlassRect(containerWidth: Int, containerHeight: Int, offsetX: Float, offsetY: Float, rectWidth: Float, rectHeight: Float): GlassRect?`、`resolveChapterUrl(chapterUrl: String?, baseUrl: String?, isLocal: Boolean): String?`（对齐 `:1218`）。

- [ ] **Step 0: 台账登记** `G2B-W3`（`进行中`）。
- [ ] **Step 1: 实现 `ReadMenuPolicy.kt` 并写 `ReadMenuPolicyTest.kt`**
  覆盖零尺寸/负尺寸返回 null、边界钳制、本地书 vs 在线书章节 URL 解析。
- [ ] **Step 2: 在 `ReadMenu.kt` 接线**
  `updateBottomGlassGeometry`(:567) / `updateTopGlassGeometry`(:623) / `resolveChapterUrl`(:1218) 改为调 policy；不碰 `StableLiquidGlassView` 采样树绑定。
- [ ] **Step 3: 更新基线并跑全套验证**
  Expected: `ReadMenu.kt` ≤1200L 移出基线，全量单测与门禁全绿。
- [ ] **Step 4: 提交与推审**
  `refactor(read): extract ReadMenuPolicy and move ReadMenu under baseline (G2B-W3)`，台账推至 `待评审`。

---

### Task 4 (G2B-W4): `ReadBook.kt` 跳转历史栈与章节质量追踪器抽离

**Files:**
- Create: `app/src/main/java/io/legado/app/model/ReadBookJumpHistory.kt`
- Create: `app/src/main/java/io/legado/app/model/ReadBookQualityTracker.kt`
- Create: `app/src/test/java/io/legado/app/model/ReadBookJumpHistoryTest.kt`
- Create: `app/src/test/java/io/legado/app/model/ReadBookQualityTrackerTest.kt`
- Modify: `app/src/main/java/io/legado/app/model/ReadBook.kt`（保留全部既有 public 签名，委托给两个新组件）
- Modify: `tools/file_size_baseline.json`（下调 `ReadBook.kt` 基线）
- Modify: `docs/agent-work-ledger.md`（新增 `G2B-W4` 行）

**Interfaces:**
- Produces (`ReadBookJumpHistory`): `internal class ReadBookJumpHistory(maxSize: Int = ...)` 暴露 `record(...)`、`pop(): JumpOrigin?`、`clear()`、`isEmpty(): Boolean`。
- Produces (`ReadBookQualityTracker`): `internal class ReadBookQualityTracker` 暴露 `addListener(...)`、`removeListener(...)`、`notify(report: ReadBook.ChapterQualityReport)`（内部用快照遍历防并发修改）。

- [ ] **Step 0: 台账登记** `G2B-W4`（`进行中`）。
- [ ] **Step 1: 实现 `ReadBookJumpHistory.kt` + `ReadBookJumpHistoryTest.kt`**
  覆盖栈空回退、同位置去重、容量上限淘汰、清空重置。
- [ ] **Step 2: 实现 `ReadBookQualityTracker.kt` + `ReadBookQualityTrackerTest.kt`**
  覆盖重复注册去重、回调中移除 listener 不崩、移除后不再收到通知。
- [ ] **Step 3: 在 `ReadBook.kt` 接线并更新基线**
  保留 `ReadBook.recordJumpOrigin` / `returnToPreviousJump` / `addChapterQualityListener` 等全部 public API，跑全套验证。
- [ ] **Step 4: 提交与推审**
  `refactor(read): extract jump history and chapter quality tracker from ReadBook (G2B-W4)`，台账推至 `待评审`。
