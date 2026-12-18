# 视觉效果统一优化 · 第一轮：层级与阴影收口（`VIS-ELEV-W1..W3`）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在**保留当前偏立体、卡片也带投影**的视觉风格前提下，建立统一的四档 `AppElevationTokens` 阴影层级契约，收口全仓 13 个 UI 文件中散落的 37 处非零硬编码 `shadowElevation` / `Modifier.shadow`（消除 `1/2/3/5/6/7/8/10/12/14/16/18.dp` 十余种随意取值），并补齐单测与静态防回退检查。

**Architecture:** 在 `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt` 中与 `AppLayoutTokens` 并列新增 `AppElevationTokens`（`Subtle = 2.dp`、`Card = 4.dp`、`Floating = 8.dp`、`Overlay = 14.dp`，并提供 `resolve(tier, suppressed = false)` 统一兜底玻璃让位 `glassYielded` 与墨水屏 `isEInk` 归零，实体态保持完整立体投影）。`AppElevationTokens` 仅负责不挂靠外观工坊滑杆的组件级固定四档立体层级；已接入外观工坊动态主题/玻璃阴影的 7 处（`ReadMenu`、`AppSurfaceShell`、`BookListCardComponents`、`BookshelfComposeItems`、`CoverImageView`、`UnifiedPackageEditorDialogs`、`ReadAloudPlayerUi` 透传参数）和 121 处显式 `0.dp` 扁平层全部保持不动。

**Tech Stack:** Kotlin / Jetpack Compose / JUnit4；Python 3 静态门禁脚本。

**Baseline:** `63fee8a4c`（`main`，`v3.10.16` 之后）。提交时**严禁 `git add -A` / `git add .`**，每条任务只暂存本条任务 `Files:` 列出的文件。

## 三轮路线图与本轮边界

本轮仅执行**第一轮**；第二、三轮待第一轮验收后单独立项：

| 轮次 | 主题 | 状态 |
|---|---|---|
| 第一轮（本文） | 层级与阴影收口（`AppElevationTokens` + 37 处硬编码收敛） | **本轮范围** |
| 第二轮 | 跨页玻璃与模糊材质对齐（`LiquidGlassSpec` / `GlassSurface` 统一与低版本降级） | 下一轮单列 |
| 第三轮 | 动态视觉与过渡体系（`AppMotionTokens`、87 处零散 `tween/spring` 收口、列表/顶栏过渡） | 后续单列 |

## Global Constraints

- 编译：`./gradlew :app:compileAppDebugKotlin --offline`（flavor `app`）。
- 收尾全套门禁：`tools/check_settings_mapping.py`、`check_r58_resources.py`、`check_work_ledger.py`、`check_glass_governance.py`、`check_night_key_pairs.py`、`check_ui_layout_tokens.py --strict`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`、`check_file_size.py`，以及全量 `:app:testAppDebugUnitTest --offline`（末轮必报 `tests / failures / errors / skipped` 原始数字）。
- **冻结红线**：严禁修改 `Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`（已核实 37 处全不涉及冻结文件）。
- **风格与职责边界**：保留立体与卡片投影感，**不得**把非零阴影改扁平为 `0.dp`（`enabled == false` / `selected == false` / `glassYielded` / `isEInk` 等条件归零除外）；`AppElevationTokens` 与外观工坊全局阴影 `ResolvedThemeTokens.shadowElevationDp` 分界清晰，严禁覆盖已接入外观工坊动态阴影的 7 处。
- **最小改动边界**：只替换阴影高度取值与必要的 `AppElevationTokens` import，不顺手改圆角、颜色、padding、组件结构、`ambientColor`/`spotColor` 或 `tonalElevation = 0.dp`。
- **基线零污染纪律**：全程保持 `tools/ui_layout_baseline.json` 为 `{}`，在 Task 3 收口全部 37 处后再启用 `HARDCODED_SHADOW_DP` 门禁直接过 `--strict`。
- **定位与台账纪律**：引用位置写「文件名 + 符号名」（行号为 2026-12-18 实测附注）；开工前在 `docs/agent-work-ledger.md` 登记 `VIS-ELEV-W1..W3`，遵循 `docs/harness-test-contract.md` 四角色分离，无独立评审标「待评审」，不得自签「完成」。

## Review Focus

1. **玻璃让位与墨水屏统一归零**：处于液态玻璃透明让位态（`glassYielded`）或墨水屏（`isEInk`）时，必须通过 `AppElevationTokens.resolve(tier, suppressed = true)` 归零，避免半透明背景后出现灰色脏框或墨水屏灰斑。
2. **条件态阴影不能丢失**：`LegadoMiuixComponents` 中开关/滑块 `enabled` 态、`ReadAloudPlayerUi` 的 `selected` 态、`BookCharacterComposeScreens` 的 `isCenter` 态、`BookInfoComposeRoute` 的 `primary` 态，改为对应两档 Token，不得把条件分支抹平。
3. **`clip = false` 语义保持**：所有 `Modifier.shadow(..., clip = false)` 替换时必须原样保留 `shape` 和 `clip = false`，避免裁剪阴影或影响圆角渲染。
4. **深色模式与卡片立体感**：`Card = 4.dp` / `Floating = 8.dp` / `Overlay = 14.dp` 替换后，深色模式及壁纸模式下卡片/弹窗边缘应保持清晰层次，不出现比旧版更突兀的过重黑影（如原 `18.dp` 降到 `Overlay = 14.dp` 更克制）。
5. **不误伤已接入主题 Token 的动态阴影**：`ReadMenu.kt`（`glassPanelShadowElevationDp`）、`AppSurfaceShell.kt`（`state.shadow`）、`BookListCardComponents.kt`（`palette.cardShadowDp`）、`BookshelfComposeItems.kt`（`coverShadow`）、`CoverImageView.kt`（`style.elevationDp`）均已走动态体系，不得覆盖成静态常量。

---

### Task 1 (`VIS-ELEV-W1`): 定义 `AppElevationTokens` 与纯 JVM 单测

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`
- Create: `app/src/test/java/io/legado/app/ui/widget/compose/AppElevationTokensTest.kt`

**Interfaces:**
- Produces（位于 `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`）:

```kotlin
/**
 * 全 App 统一立体阴影四档契约（与颜色/圆角/间距 Token 并列）。
 * 保留偏立体卡片投影风格，同时收敛零散硬编码 dp 值。
 */
object AppElevationTokens {
    /** 轻量微投影：开关/滑块 thumb、紧凑内嵌控件（收敛原 1–3dp） */
    val Subtle: Dp = 2.dp
    /** 卡片投影：普通立体卡片、次要按钮、列表项（收敛原 4–6dp） */
    val Card: Dp = 4.dp
    /** 悬浮投影：浮动面板、主操作按钮、选中态突出控件（收敛原 7–10dp） */
    val Floating: Dp = 8.dp
    /** 顶层浮层投影：弹窗壳、气泡菜单、抽屉卡片、悬浮球、焦点大头像（收敛原 12–18dp） */
    val Overlay: Dp = 14.dp

    /** 液态玻璃让位态或墨水屏态统一归零，实体态保留对应立体档位 */
    fun resolve(tier: Dp, suppressed: Boolean = false): Dp =
        if (suppressed) 0.dp else tier
}
```

- [ ] **Step 1: 先写 `AppElevationTokensTest.kt`（红测）**

  验证四档单调递增（`0.dp < Subtle < Card < Floating < Overlay`）、精确档位值（`2/4/8/14.dp`），以及 `resolve(tier, suppressed = false) == tier`、`resolve(tier, suppressed = true) == 0.dp`。

- [ ] **Step 2: 运行单测确认未实现前失败**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*AppElevationTokensTest'
  ```

- [ ] **Step 3: 在 `AppUiTokens.kt` 实现 `AppElevationTokens` 并跑绿单测**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*AppElevationTokensTest'
  ./gradlew :app:compileAppDebugKotlin --offline
  ```

- [ ] **Step 4: 提交 `VIS-ELEV-W1`**

  仅暂存本任务 `Files:` 列表并提交（不触碰 `tools/ui_layout_baseline.json`），建议信息：`feat(ui): add AppElevationTokens four-tier shadow contract`。

---

### Task 2 (`VIS-ELEV-W2`): 收口公共组件与配置弹窗的 15 处硬编码阴影

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt`（4 处）
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfConfigDialog.kt`（2 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/BgTextConfigDialog.kt`（4 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/PaddingConfigDialog.kt`（3 处）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/ComposeFastScroller.kt`（1 处）
- Modify: `app/src/main/java/io/legado/app/ui/debuglog/DebugFloatingBall.kt`（1 处）

**Interfaces:**
- Consumes: Task 1 的 `AppElevationTokens.Subtle / Card / Floating / Overlay` 与 `resolve(tier, suppressed)`。
- Produces: 上述 6 个文件硬编码非零阴影归零。

- [ ] **Step 1: 按档位映射逐处替换 15 处硬编码阴影**

  行号为 2026-12-18 实测值，动手时以符号与上下文为准：

  | 文件（相对仓库根） | 行 | 当前取值 | 替换为 |
  |---|---:|---|---|
  | `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt` | 383 | `if (enabled) 3.dp else 1.dp` | `if (enabled) AppElevationTokens.Subtle else 0.dp`（禁用态与 616/649 统一归 `0.dp`） |
  | 同上 | 616 | `if (enabled) 1.dp else 0.dp` | `if (enabled) AppElevationTokens.Subtle else 0.dp` |
  | 同上 | 649 | `if (enabled) 3.dp else 0.dp` | `if (enabled) AppElevationTokens.Subtle else 0.dp` |
  | 同上 | 706 | `12.dp` | `AppElevationTokens.Overlay` |
  | `app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfConfigDialog.kt` | 711、948 | `12.dp` ×2 | `AppElevationTokens.Overlay` |
  | `app/src/main/java/io/legado/app/ui/book/read/config/BgTextConfigDialog.kt` | 428、501、636、678 | `1.dp` ×4 | `AppElevationTokens.Subtle` |
  | `app/src/main/java/io/legado/app/ui/book/read/config/PaddingConfigDialog.kt` | 355 | `2.dp` | `AppElevationTokens.Subtle` |
  | 同上 | 380 | `5.dp` | `AppElevationTokens.Card` |
  | 同上 | 440 | `1.dp` | `AppElevationTokens.Subtle` |
  | `app/src/main/java/io/legado/app/ui/widget/compose/ComposeFastScroller.kt` | 75、318 | `ScrollbarHandleShadowElevation = 2.dp` 与 `if (isEInk) 0.dp else ScrollbarHandleShadowElevation` | 常量改 `AppElevationTokens.Subtle`，调用处改 `AppElevationTokens.resolve(ScrollbarHandleShadowElevation, suppressed = isEInk)`，保留 `ambientColor`/`spotColor` |
  | `app/src/main/java/io/legado/app/ui/debuglog/DebugFloatingBall.kt` | 108 | 多行 `.shadow(elevation = 12.dp, ...)` | `elevation = AppElevationTokens.Overlay`，保留 `ambientColor = startColor, spotColor = endColor` |

- [ ] **Step 2: 编译与单测验证**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  python3 tools/check_ui_layout_tokens.py --strict
  ```

- [ ] **Step 3: 提交 `VIS-ELEV-W2`**

  仅暂存本任务 `Files:` 列表并提交，建议信息：`style(ui): unify shadows in shared components and config dialogs`。

---

### Task 3 (`VIS-ELEV-W3`): 收口业务页、AI 与朗读浮层的 22 处硬编码阴影并启用 `HARDCODED_SHADOW_DP` 严格门禁

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/character/compose/BookCharacterComposeScreens.kt`（5 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoComposeRoute.kt`（3 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadAiFloatingPanel.kt`（2 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt`（4 处，不含 817 行参数透传）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadAloudRoleUi.kt`（2 处）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/TextActionMenu.kt`（1 处）
- Modify: `app/src/main/java/io/legado/app/ui/main/ai/compose/AiChatScreen.kt`（5 处）
- Modify: `tools/check_ui_layout_tokens.py`（新增 `HARDCODED_SHADOW_DP` 规则，排除 `AppUiTokens.kt`）
- Modify: `tools/test_check_ui_layout_tokens.py`（新增阴影硬编码检测与放行回归用例）

**Interfaces:**
- Consumes: Task 1 的 `AppElevationTokens`。
- Produces: 全仓 `HARDCODED_SHADOW_DP` 归零，全程不污染 `tools/ui_layout_baseline.json`（保持 `{}`），`--strict` 返回 0。

- [ ] **Step 1: 按档位映射逐处替换 22 处硬编码阴影**

  行号为 2026-12-18 实测值，保留全部 `shape` 与 `clip = false`：

  | 文件（相对仓库根） | 行 | 当前取值 | 替换为 |
  |---|---:|---|---|
  | `app/src/main/java/io/legado/app/ui/book/character/compose/BookCharacterComposeScreens.kt` | 392 | `12.dp` | `AppElevationTokens.Overlay` |
  | 同上 | 463、1279、1796 | `10.dp`、`8.dp`、`10.dp` | `AppElevationTokens.Floating` |
  | 同上 | 1516 | `if (isCenter) 14.dp else 8.dp` | `if (isCenter) AppElevationTokens.Overlay else AppElevationTokens.Floating` |
  | `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoComposeRoute.kt` | 816 | `2.dp` | `AppElevationTokens.Subtle` |
  | 同上 | 988 | `14.dp` | `AppElevationTokens.Overlay` |
  | 同上 | 2083 | `if (primary) 7.dp else 4.dp` | `if (primary) AppElevationTokens.Floating else AppElevationTokens.Card` |
  | `app/src/main/java/io/legado/app/ui/book/read/ReadAiFloatingPanel.kt` | 1575、1953 | `8.dp` ×2 | `AppElevationTokens.Floating` |
  | `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt` | 1633 | 多行 `.shadow(elevation = if (current) 8.dp else 4.dp, ...)` | `elevation = if (current) AppElevationTokens.Floating else AppElevationTokens.Card` |
  | 同上 | 2194、2365 | `16.dp`、`12.dp` | `AppElevationTokens.Overlay` |
  | 同上 | 2316 | `if (selected) 8.dp else 0.dp` | `if (selected) AppElevationTokens.Floating else 0.dp` |
  | `app/src/main/java/io/legado/app/ui/book/read/ReadAloudRoleUi.kt` | 145、613 | `14.dp`、`16.dp` | `AppElevationTokens.Overlay` |
  | `app/src/main/java/io/legado/app/ui/book/read/TextActionMenu.kt` | 493 | `12.dp` | `AppElevationTokens.Overlay` |
  | `app/src/main/java/io/legado/app/ui/main/ai/compose/AiChatScreen.kt` | 788、1856 | `8.dp` ×2 | `AppElevationTokens.Floating` |
  | 同上 | 879 | `18.dp` | `AppElevationTokens.Overlay` |
  | 同上 | 1291 | `2.dp` | `AppElevationTokens.Subtle` |
  | 同上 | 1811 | `6.dp` | `AppElevationTokens.Card` |

- [ ] **Step 2: 在 `tools/check_ui_layout_tokens.py` 启用 `HARDCODED_SHADOW_DP` 并补脚本单测**

  - 排除 `AppUiTokens.kt` 自身定义；
  - 同时匹配单行 `shadowElevation = ...<N>.dp` 与多行 `.shadow(...elevation = ...<N>.dp)`（含三目表达式中的非零 `<N>.dp`），放行 `0.dp`、`AppElevationTokens.*`、注释行及 `ui-token-ignore`；
  - 在 `tools/test_check_ui_layout_tokens.py` 补回归用例（覆盖单行 `shadowElevation = 12.dp`、多行 `.shadow(
 elevation = 12.dp`、三目 `if (x) 8.dp else 0.dp` 均报 `[REPORT][HARDCODED_SHADOW_DP]`，改用 `AppElevationTokens.*` 或 `0.dp` 归零）。

  跑：

  ```bash
  python3 tools/test_check_ui_layout_tokens.py
  python3 tools/check_ui_layout_tokens.py --strict
  python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
  ```

  期望全部返回 0，且 `tools/ui_layout_baseline.json` 始终保持 `{}`。

- [ ] **Step 3: 提交 `VIS-ELEV-W3`**

  仅暂存本任务 `Files:` 列表并提交，建议信息：`style(ui): unify shadows across feature screens and enable shadow gate`。

---

### Task 4: 整体验收与收尾

**Files:**
- Modify: `docs/agent-work-ledger.md`（登记并更新 `VIS-ELEV-W1..W3`）

- [ ] **Step 1: 跑通全量编译、全量单测与仓库全套静态门禁**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline
  python3 tools/test_check_ui_layout_tokens.py
  python3 tools/check_ui_layout_tokens.py --strict
  python3 tools/check_settings_mapping.py
  python3 tools/check_r58_resources.py
  python3 tools/check_work_ledger.py
  python3 tools/check_glass_governance.py
  python3 tools/check_night_key_pairs.py
  python3 tools/check_ui_component_governance.py
  python3 tools/check_compose_theme_coverage.py
  python3 tools/check_file_size.py
  ```

  末轮全量单测必报原始 `tests / failures / errors / skipped`；所有门禁须返回 0。

- [ ] **Step 2: 真机日/夜/壁纸三态抽查**

  在浅色、深色、开启壁纸液态玻璃三种外观下，分别抽查：
  - 书情页（`BookInfoComposeRoute` 封面、主/次按钮）；
  - 角色页（`BookCharacterComposeScreens` 头像焦点与卡片）；
  - 朗读播放器与角色切换（`ReadAloudPlayerUi`、`ReadAloudRoleUi`）；
  - AI 对话页与悬浮面板（`AiChatScreen`、`ReadAiFloatingPanel`）；
  - 阅读设置弹窗（`BgTextConfigDialog`、`PaddingConfigDialog`、`BookshelfConfigDialog`、`TextActionMenu`）。
  确认卡片立体投影感完整保留、深色/玻璃态无灰色脏边。如未连真机，在台账如实写「待真机视觉抽查」。

- [ ] **Step 3: 更新台账并等待独立评审**

  在 `docs/agent-work-ledger.md` 写入 `VIS-ELEV-W1..W3` 的 commit 哈希、单测原始数据与门禁结果，遵循 `docs/harness-test-contract.md` 标「待评审」，严禁自签「完成」。

---

## 交付清单

- [ ] `AppElevationTokens`（`Subtle = 2.dp`、`Card = 4.dp`、`Floating = 8.dp`、`Overlay = 14.dp` + `resolve(tier, suppressed)`）已落地且有纯 JVM 单测。
- [ ] `tools/check_ui_layout_tokens.py` 已覆盖单行与多行 `HARDCODED_SHADOW_DP` 防回退（排除 `AppUiTokens.kt`），`tools/ui_layout_baseline.json` 全程保持 `{}` 且 `--strict` 返回 0。
- [ ] 全仓 13 个 UI 文件共 37 处非零硬编码阴影已统一收口，保留立体投影感、墨水屏归零与自定义阴影色，且不碰已接入外观工坊动态阴影的 7 处。
- [ ] 全量编译、全量单测、全套静态门禁与台账校验全绿；冻结文件未动。
