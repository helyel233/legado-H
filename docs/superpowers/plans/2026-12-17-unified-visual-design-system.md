# 统一视觉规范与全仓 Token 收口实施计划（方案 A + 方案 C，v1.1 评审定稿）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为 `legado-H` 建立单一权威视觉规范文档、补齐中文紧凑排版阶梯与动态密度间距底座、上线三类视觉漂移棘轮门禁，并分波次将全仓（含 `ui/widget/compose/` 共享底座与 `0xXXXXXXXX.toInt()` 样式孤岛）的硬编码颜色、硬编码圆角与手写字号清零至 `--strict` 零容忍状态。

**Architecture:** 先落底座、规范与门禁（方案 A），再按「样式孤岛与全仓颜色 → 全仓圆角 → 高频主链路 → 配置与工具流 → 阅读器与书籍子模块」五个独立可验证波次清零存量并切换 `--strict`（方案 C）。所有运行期颜色、圆角、材质与密度均以 `ResolvedThemeTokens` + `LegadoComposeTheme` 为唯一真源；正文阅读引擎（`ReadBookConfig`）的书籍正文字号不受 UI 排版阶梯影响。

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), `ResolvedThemeTokens` / `LegadoComposeTheme` / `AppUiTokens`, Python 3（零依赖静态门禁与自测脚本）, JUnit 4。

**Spec:** `docs/visual-design-system.md`（由 Task 1 产出，作为全仓视觉规范唯一真源；本计划中所有数值、映射表与白名单口径均与之保持 1:1 一致）。

## Settled Decisions (`@grill-me` 2026-12-17)

- **Q1（已确认）**：`app/src/main/java/io/legado/app/ui/widget/compose/` 纳入收口与 `check_visual_tokens.py` 门禁范围（64 处硬编码字号、5 处 `>= 6.dp` 硬编码圆角全部收口，不再整目录排除）。
- **Q2（已确认）**：`check_visual_tokens.py` 同步拦截 `Color(0x...)` 与 `0x[0-9a-fA-F]{8}\.toInt()`；全仓 12 个 Compose 文件（52 处）及 `BookInfoBackdropSurface.kt`（2 处）等整型硬编码色孤岛纳入 Task 4 清零；纯色板/材质真源（`config/ColorPaletteHelper.kt`、`main/GlassMaterialPreset.kt`）与调色盘/预览画布进门禁内建白名单。
- **Q3（已确认）**：保持 `ThemeTokenColors` 精简不新增全局 `warningArgb`/`infoArgb`；`ReadAloudRoleUi.kt` 危险色收口到 `MaterialTheme.colorScheme.error`（深色听书底做明度兜底），未绑定警告琥珀与心理活动紫标注 `// visual-token-ignore: semantic-role-type`。
- **Q4（已确认）**：坚持 9 档 `AppTypography` + `lineHeight >= 1.25x fontSize` 安全余量；Wave 1–3 每波次结束后抽检高频密集页（首页、详情、听书播放器、角色卡）确认不裁切。
- **Q5（已确认方案 B）**：直接在当前工作区 `/Users/zego/个人/github/legado-H` 叠加实施，不开新 worktree、不强制提前提交既有未提交的 `UI-SETTINGS-STREAMLINE` 改动；实施全程严禁 `git add -A` 或 `git checkout -- .`，必须精确按文件路径暂存，确保既有 17 项设置精简改动完好。

## Global Constraints

- **唯一真源（R2）**：颜色/圆角/材质/玻璃/E-Ink 参数只允许来自 `ResolvedThemeTokens`、`GlassMaterialPreset`、`UiCorner`、`AppUiTokens`，严禁在业务页或组件底座复制颜色表或按 `AppConfig.isNightTheme` 硬编码色值。
- **E-Ink 红线**：`env.isEInk == true` 时强制 `0ms` 动画、`SOLID` 实底、高对比边框，任何新 Token 或主题适配不得引入非零过渡或半透明遮罩。
- **大字号安全**：保持 `tools/check_ui_layout_tokens.py` 0 违规，迁移排版阶梯时不得把 `.heightIn(min = ...)` 改回固定 `.height(...)`，且每档字号均需满足 `lineHeight >= 1.25x fontSize`。
- **豁免纪律**：仅纯色板/材质真源、真实调色盘、字体/壁纸微缩预览画布、语义日志级别色、正则高亮色、听书角色分类色、裁切遮罩允许豁免，必须使用显式行内注释 `// visual-token-ignore: <原因>`（±2 行有效）或门禁脚本内建的 5 个画布/色板文件白名单；严禁批量豁免业务页面。
- **工作区隔离纪律（Q5）**：当前工作区含未提交的 `UI-SETTINGS-STREAMLINE` 改动（17 个已追踪文件 + `docs/superpowers/specs/2026-12-17-settings-hierarchy-streamline-design.md`），执行各 Task 时只 `git add` 本 Task 明确修改的文件，严禁覆盖或回滚设置精简改动。
- **静态门禁不回退**：每个 Task 提交前必须确保既有门禁（`check_compose_theme_coverage.py`、`check_ui_component_governance.py`、`check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`、`check_glass_governance.py`、`check_settings_mapping.py`）与新增 `check_visual_tokens.py` 全部通过。

## Review Focus

1. **大字号（`fontScale = 1.3x` / `1.5x`）与自定义字体叠加溢出**：切换到 `MaterialTheme.typography` 带 `>= 1.25x` `lineHeight` 后，胶囊标签、双列卡片和阅读器工具栏按钮在放大字号下可能纵向裁切；由 Task 2 单元测试锁死 `lineHeight >= fontSize * 1.25`，Task 6–8 每波次结束做密集页核查，Task 9 真机 1.3x 抽检。
2. **E-Ink 模式下 `AiComposeTheme` 与 TTS/详情样式孤岛退化**：`AiComposeTheme` 与 4 个 TTS 弹窗、`BookInfoBackdropSurface` 接入 `ResolvedThemeTokens` 后，在 E-Ink 模式下气泡背景、分割边框与文字对比度不得发灰或丢失边框；由 Task 4 单元测试锁死 E-Ink / 日间 / 夜间三态实底与对比度。
3. **动态密度缩放（`densityScale` 0.8–1.3）双向生效**：静态 `AppLayoutTokens.PageHorizontal` 不会随主题包 `@layout densityScale` 变化，必须通过 `AppLayoutTokens.current*()` 读取 `LocalLayoutTokens.current`；由 Task 2 单元测试验证 `0.8f` / `1.0f` / `1.3f` 与越界钳位。
4. **门禁误报与绕过**：`RoundedCornerShape(4.dp)`（微圆角 `<= 4.dp`）不得误报；`RoundedCornerShape(999.dp)`、`0xFF123456.toInt()`、`ui/widget/compose/` 内漂移以及错误豁免关键字（如 `// visual-token-exempt`）必须被拦截；由 Task 3 `test_check_visual_tokens.py` 逐条锁死。
5. **非 UI 字号误伤**：`ReadBookConfig` 书籍正文排版、EPUB/CSS 模板字符串或预览画布里的字号演示不可被粗暴替换成 UI 排版阶梯；Task 7/8 仅替换 Compose `Text(...)` 的 UI 控件字号，预览画布显式标注 `// visual-token-ignore: preview-canvas`。

---

### Task 1: 建立单一权威视觉规范文档 `docs/visual-design-system.md`

**Files:**
- Create: `docs/visual-design-system.md`

**Interfaces:**
- Consumes: 仓库既有底座 `ResolvedThemeTokens.kt`、`AppUiTokens.kt`、`LegadoComposeTheme.kt`、`ComposeUiCorner.kt`
- Produces: 全仓统一的视觉规范文档（排版阶梯映射表、圆角语义表、颜色与材质红线、间距与密度规则、豁免标注规范），供后续 Task 2–9 与所有人工/AI 改动直接引用。

- [ ] **Step 1: 编写 `docs/visual-design-system.md`**

文档必须包含以下 6 个硬性章节与精确数值表：
1. **排版阶梯（`AppTypography` / `MaterialTheme.typography` 映射表）**：
   - `labelSmall` = `11.sp` / `lineHeight = 15.sp`（微标、Badge、次级角标；收编旧 `10/10.5/11/11.5sp`）
   - `bodySmall` = `12.sp` / `lineHeight = 17.sp`（辅助说明、时间戳、次级摘要；收编旧 `12/12.5sp`）
   - `labelMedium` = `13.sp` / `lineHeight = 18.sp`（紧凑列表副标题、芯片/胶囊文案、按钮标签；收编旧 `13/13.5sp`）
   - `bodyMedium` = `14.sp` / `lineHeight = 20.sp`（默认正文、列表主文案、设置项副内容；收编旧 `14sp`）
   - `titleSmall` = `15.sp` / `lineHeight = 21.sp`（卡片主标题、分区小标题、输入框文本；收编旧 `15sp`）
   - `titleMedium` = `16.sp` / `lineHeight = 22.sp`（二级页区块标题、弹窗标题；收编旧 `16/17sp`）
   - `titleLarge` = `18.sp` / `lineHeight = 24.sp`（顶栏标题、Hero 卡主标题；收编旧 `18/19sp`）
   - `headlineSmall` = `20.sp` / `lineHeight = 27.sp`（大数字指标、专题页头；收编旧 `20/22sp`）
   - `headlineMedium` = `24.sp` / `lineHeight = 32.sp`（概览大数值、空状态主标题；收编旧 `24/28sp`）
2. **圆角语义契约**：
   - 容器/卡片/弹窗/底部面板：`MaterialTheme.shapes.medium` 或 `context.composePanelShape()`
   - 按钮/输入框/芯片/操作项：`MaterialTheme.shapes.small` 或 `context.composeActionShape()`
   - 全圆胶囊/徽标：`CircleShape`（禁止 `RoundedCornerShape(999.dp)`）
   - 固定微圆角（`<= 4.dp`，封面缩略图、进度条轨道、色块样本）：允许显式写出，不受门禁拦截。
3. **颜色与材质契约**：
   - 严禁在业务页面与 `ui/widget/compose/` 手写 `Color(0x...)` 或 `0xXXXXXXXX.toInt()` 业务色值。
   - 统一通过 `LocalLegadoTokens.current` / `MaterialTheme.colorScheme` / `AppSurfaceShell` 取色；危险操作统一走 `MaterialTheme.colorScheme.error`（对应 `tokens.colors.dangerArgb`）；不向 `ThemeTokenColors` 新增单页分类色字段。
   - E-Ink 红线：`0ms` 动画、`SOLID` 实底、清晰边框。
4. **间距与密度契约**：
   - Compose 页面优先使用 `AppLayoutTokens.currentPageHorizontal()` 等密度联动方法（底层读 `LocalLayoutTokens.current`）；固定行高/控件最小高度遵守 `AppLayoutTokens.RowMinHeight` / `ControlHeight*` 且必须用 `.heightIn(min = ...)`。
5. **通用页面模板规范**（列表页、设置页、Hero 概览页、弹窗/底栏四类标准结构）。
6. **白名单与豁免规范**：明确 `// visual-token-ignore: <原因>` 的合法场景（`preview-canvas`、`preview-mockup`、`semantic-log-level`、`regex-highlight`、`semantic-role-type`、`crop-overlay`）与 5 个内建色板/画布白名单文件。

- [ ] **Step 2: 校验文档完整性**

Run: `python3 -c "p='docs/visual-design-system.md'; t=open(p,encoding='utf-8').read(); assert all(k in t for k in ['11.sp','12.sp','13.sp','14.sp','15.sp','16.sp','18.sp','20.sp','24.sp','CircleShape','visual-token-ignore','LocalLayoutTokens','0xXXXXXXXX.toInt()']); print('OK', len(t))"`
Expected: `OK <length>`

- [ ] **Step 3: Commit（仅暂存本 Task 文件）**

```bash
git add docs/visual-design-system.md
git commit -m "docs(ui): add unified visual design system specification"
```

---

### Task 2: 升级排版阶梯、动态密度 Token 底座并收口 `ui/widget/compose/`（Q1）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/LegadoComposeTheme.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/*.kt`（清零组件底座内 64 处硬编码 `fontSize` 与 5 处 `>= 6.dp` 硬编码圆角）
- Test: `app/src/test/java/io/legado/app/lib/theme/AppTypographyAndLayoutTokensTest.kt`

**Interfaces:**
- Consumes: `ResolvedLayoutTokens.fromDensityScale(Float)`、`LocalLayoutTokens`、`LocalLegadoTokens`
- Produces:
  - `AppTypography.create(bodyFamily: FontFamily, titleFamily: FontFamily): Typography`（并由 `LegadoComposeTheme` 注入 `MaterialTheme.typography`）
  - `AppLayoutTokens.currentPageHorizontal(): Dp`（`@Composable @ReadOnlyComposable`）
  - `AppLayoutTokens.currentDetailHorizontal(): Dp`
  - `AppLayoutTokens.currentSectionTitleOutsideHorizontal(): Dp`
  - `AppLayoutTokens.currentSectionGap(): Dp`
  - `AppLayoutTokens.currentCardGap(): Dp`
  - `AppLayoutTokens.currentGridGap(): Dp`
  - `AppLayoutTokens.currentPageContentPadding(top: Dp = 0.dp, bottom: Dp = 24.dp, horizontal: Dp = currentPageHorizontal()): PaddingValues`

- [ ] **Step 1: 编写失败单元测试 `AppTypographyAndLayoutTokensTest.kt`**

```kotlin
package io.legado.app.lib.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import io.legado.app.ui.widget.compose.AppTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTypographyAndLayoutTokensTest {

    @Test
    fun compactScaleMatchesSpecAndLineHeightSafety() {
        val typo = AppTypography.create(FontFamily.SansSerif, FontFamily.Serif)
        assertEquals(11.sp, typo.labelSmall.fontSize)
        assertEquals(12.sp, typo.bodySmall.fontSize)
        assertEquals(13.sp, typo.labelMedium.fontSize)
        assertEquals(14.sp, typo.bodyMedium.fontSize)
        assertEquals(15.sp, typo.titleSmall.fontSize)
        assertEquals(16.sp, typo.titleMedium.fontSize)
        assertEquals(18.sp, typo.titleLarge.fontSize)
        assertEquals(20.sp, typo.headlineSmall.fontSize)
        assertEquals(24.sp, typo.headlineMedium.fontSize)

        val styles = listOf(
            typo.labelSmall, typo.bodySmall, typo.labelMedium,
            typo.bodyMedium, typo.titleSmall, typo.titleMedium,
            typo.titleLarge, typo.headlineSmall, typo.headlineMedium
        )
        styles.forEach { style ->
            assertTrue(
                "lineHeight ${style.lineHeight} must be >= 1.25x fontSize ${style.fontSize}",
                style.lineHeight.value >= style.fontSize.value * 1.25f
            )
        }
        assertEquals(FontFamily.Serif, typo.titleLarge.fontFamily)
        assertEquals(FontFamily.SansSerif, typo.bodyMedium.fontFamily)
    }

    @Test
    fun resolvedLayoutTokensClampsDensityScale() {
        val compact = ResolvedLayoutTokens.fromDensityScale(0.5f)
        val normal = ResolvedLayoutTokens.fromDensityScale(1.0f)
        val spacious = ResolvedLayoutTokens.fromDensityScale(2.0f)
        assertEquals(0.8f, compact.densityScale, 0.001f)
        assertEquals(12f * 0.8f, compact.pageHorizontalDp, 0.001f)
        assertEquals(12f, normal.pageHorizontalDp, 0.001f)
        assertEquals(1.3f, spacious.densityScale, 0.001f)
        assertEquals(8f * 1.3f, spacious.cardGapDp, 0.001f)
    }
}
```

- [ ] **Step 2: 运行单测确认当前失败（`AppTypography` 尚未定义）**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.lib.theme.AppTypographyAndLayoutTokensTest" --offline`
Expected: FAIL（`Unresolved reference: AppTypography`）

- [ ] **Step 3: 实现 `AppTypography` 与 `AppLayoutTokens.current*()` 并接入 `LegadoComposeTheme`**

1. 在 `AppUiTokens.kt` 新增 `object AppTypography` 提供 `fun create(bodyFamily: FontFamily, titleFamily: FontFamily): Typography`，严格按 Task 1 规范表设置 9 档核心槽位（`labelSmall=11/15`、`bodySmall=12/17`、`labelMedium=13/18`、`bodyMedium=14/20`、`bodyLarge=15/21`、`labelLarge=14/19`、`titleSmall=15/21`、`titleMedium=16/22`、`titleLarge=18/24`、`headlineSmall=20/27`、`headlineMedium=24/32`、`headlineLarge=28/36`、`displaySmall=28/36`、`displayMedium=32/40`、`displayLarge=36/44`），标题族用于 `display* / headline* / titleLarge`，正文族用于其余槽位。
2. 在 `AppUiTokens.kt` 的 `AppLayoutTokens` 中新增 `@Composable @ReadOnlyComposable` 密度联动入口：`currentPageHorizontal()`、`currentDetailHorizontal()`、`currentSectionTitleOutsideHorizontal()`、`currentSectionGap()`、`currentCardGap()`、`currentGridGap()`、`currentPageContentPadding(...)`，内部直接读取 `LocalLayoutTokens.current.*Dp.dp`；保留原有静态常量确保向后兼容。
3. 在 `LegadoComposeTheme.kt` 将 `typography.withUiFontFamilies(bodyFamily, titleFamily)` 替换为 `AppTypography.create(bodyFamily, titleFamily)`，并删除不再使用的私有扩展函数 `withUiFontFamilies`。

- [ ] **Step 4: 清零 `ui/widget/compose/` 内部 64 处硬编码 `fontSize` 与 5 处 `>= 6.dp` 硬编码圆角（Q1）**

将 `ui/widget/compose/` 下所有非 `AppUiTokens.kt` 文件中的 `fontSize = N.sp` 按 Task 1 映射表迁至 `MaterialTheme.typography.*`，并将 5 处 `RoundedCornerShape(>= 6.dp)` 迁至 `MaterialTheme.shapes.medium` / `small` / `CircleShape`。

- [ ] **Step 5: 运行单元测试、编译与既有静态门禁**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.lib.theme.AppTypographyAndLayoutTokensTest" --offline`
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_compose_theme_coverage.py`
- `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
Expected: 全部 PASS。

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/widget/compose/ \
        app/src/test/java/io/legado/app/lib/theme/AppTypographyAndLayoutTokensTest.kt
git commit -m "feat(ui): add AppTypography, density-aware AppLayoutTokens, and unify widget/compose base"
```

---

### Task 3: 上线统一视觉棘轮门禁 `tools/check_visual_tokens.py` 及自测（含 Q1 + Q2 规则）

**Files:**
- Create: `tools/check_visual_tokens.py`
- Create: `tools/test_check_visual_tokens.py`
- Create: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: `app/src/main/java/io/legado/app/ui/**/*.kt`（**包含** `ui/widget/compose/`；仅排除 `AppUiTokens.kt` 自身对 `HARDCODED_FONT_SIZE` 的定义）
- Produces:
  - 命令行接口：`python3 tools/check_visual_tokens.py [--root PATH] [--report-only | --baseline PATH | --write-baseline [PATH] | --strict]`
  - 3 条规则 ID：
    - `HARDCODED_COLOR`：同时匹配 `Color(0x...)` 与 `0x[0-9a-fA-F]{8}\.toInt()`（Q2）
    - `HARDCODED_RADIUS`：匹配 `RoundedCornerShape(N.dp)` 且 `N >= 6.0`（含 `999.dp` 提示改 `CircleShape`）
    - `HARDCODED_FONT_SIZE`：匹配 `fontSize = N.sp`
  - 豁免语法：±2 行内含 `visual-token-ignore`；颜色画布/色板文件白名单（仅豁免 `HARDCODED_COLOR`）：
    - `config/ColorPaletteHelper.kt`
    - `main/GlassMaterialPreset.kt`
    - `config/ComposeColorPickerDialog.kt`
    - `config/ArtFontPreviewComponents.kt`
    - `config/ArtWallpaperPreviewComponents.kt`
  - 初始基线文件：`tools/visual_token_baseline.json`

- [ ] **Step 1: 编写失败自测 `tools/test_check_visual_tokens.py`**

参照 `tools/test_check_ui_layout_tokens.py` 风格，编写 11 条断言用例：
1. 未豁免 `Color(0xFFD44848)` 在 `--strict` 下报 `HARDCODED_COLOR` 且退出码 1；错误关键字 `// visual-token-exempt` 不得生效。
2. 未豁免 `val bg = 0xfff3f6f8.toInt()` 在 `--strict` 下同样报 `HARDCODED_COLOR`（Q2）。
3. 同行 ±2 行带 `// visual-token-ignore: semantic-log` 通过。
4. 画布/色板白名单文件（`config/ColorPaletteHelper.kt`、`main/GlassMaterialPreset.kt`、`config/ComposeColorPickerDialog.kt`）的硬编码颜色豁免 `HARDCODED_COLOR`，但该文件内未豁免的 `fontSize = 13.sp` 仍须报 `HARDCODED_FONT_SIZE`。
5. `widget/compose/SampleBase.kt` 内未豁免的 `fontSize = 13.sp` 与 `RoundedCornerShape(10.dp)` 必须被拦截（Q1），而 `widget/compose/AppUiTokens.kt` 的 `AppTypography` 定义自身不误报 `HARDCODED_FONT_SIZE`。
6. `RoundedCornerShape(8.dp)` 与 `RoundedCornerShape(999.dp)` 报 `HARDCODED_RADIUS`（且 `999.dp` 提示改用 `CircleShape`）。
7. `RoundedCornerShape(4.dp)`、`RoundedCornerShape(2.dp)`、`RoundedCornerShape(5.dp)` 放行（门禁阈值 `>= 6.dp`）。
8. `fontSize = 13.5.sp` 报 `HARDCODED_FONT_SIZE`，改用 `style = MaterialTheme.typography.labelMedium` 后通过。
9. 注释行内的 `Color(0xFF000000)` / `0xff112233.toInt()` / `fontSize = 12.sp` / `RoundedCornerShape(10.dp)` 不得误报（支持行注释与块注释剥离）。
10. `--baseline` 模式：基线中未登记的新增项触发 `[REGRESSION]` 返回 1；已登记且次数未超过基线返回 0。
11. `--write-baseline` 模式：生成排序稳定的 JSON，随后 `--baseline` 运行返回 0。

- [ ] **Step 2: 运行自测确认失败**

Run: `python3 tools/test_check_visual_tokens.py`
Expected: FAIL（`check_visual_tokens.py` 不存在）

- [ ] **Step 3: 实现 `tools/check_visual_tokens.py`**

- 复用 `check_ui_component_governance.py` 的注释剥离策略（保留行号 1:1 映射），扫描 `app/src/main/java/io/legado/app/ui/**/*.kt`（含 `ui/widget/compose/`）。
- 签名格式：`<rel_posix>::<RULE_ID>::<stripped_snippet>`，默认基线路径 `tools/visual_token_baseline.json`。
- 汇总输出按规则分项计数（`[SUMMARY] 规则分布：HARDCODED_COLOR=..., HARDCODED_FONT_SIZE=..., HARDCODED_RADIUS=...`）。

- [ ] **Step 4: 运行自测并生成初始基线**

Run:
- `python3 tools/test_check_visual_tokens.py`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 tools/check_visual_tokens.py`
Expected: 自测 11 例全过；基线生成成功；默认 `--baseline` 检查返回 0 且 `新增回归 0 条`。

- [ ] **Step 5: Commit**

```bash
git add tools/check_visual_tokens.py tools/test_check_visual_tokens.py tools/visual_token_baseline.json
git commit -m "chore(ui): add check_visual_tokens ratchet gate with hex-int and widget/compose coverage"
```

---

### Task 4: 消灭样式孤岛与全仓硬编码颜色（`HARDCODED_COLOR` → 0，含 Q2 + Q3）

**Files:**
- Modify（`AiComposeTheme` 样式孤岛）:
  - `app/src/main/java/io/legado/app/ui/main/ai/compose/AiComposeTheme.kt`
- Modify（`Color(0x...)` 业务页）:
  - `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoComposeRoute.kt`
  - `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/ReadAloudRoleUi.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/config/BgTextConfigDialog.kt`
  - `app/src/main/java/io/legado/app/ui/about/DebugLogDialog.kt`
  - `app/src/main/java/io/legado/app/ui/debug/RegexTestScreen.kt`
- Modify（Q2 扩展的 `0xXXXXXXXX.toInt()` 孤岛文件）:
  - `app/src/main/java/io/legado/app/ui/book/read/config/HttpTtsEditDialog.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/config/SpeakEngineDialog.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/config/SpeakerGroupManageDialog.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/config/SpeechVoiceRoutePicker.kt`
  - `app/src/main/java/io/legado/app/ui/config/UnifiedPackageEditorDialogs.kt`
  - `app/src/main/java/io/legado/app/ui/book/character/compose/BookCharacterComposeScreens.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/ShareNotePreviewOverlay.kt`
  - `app/src/main/java/io/legado/app/ui/config/BubbleEditDialog.kt`
  - `app/src/main/java/io/legado/app/ui/book/info/BookInfoBackdropSurface.kt`
  - `app/src/main/java/io/legado/app/ui/book/read/ReaderLibraryCloudController.kt`
  - `app/src/main/java/io/legado/app/ui/widget/ImageCropOverlayView.kt`
- Test: `app/src/test/java/io/legado/app/ui/main/ai/compose/AiComposeThemeTokensTest.kt`
- Modify: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: `ResolvedThemeTokens`、`LocalLegadoTokens`、`rememberResolvedThemeTokens()`、`MaterialTheme.colorScheme`
- Produces: `resolveAiComposeColors(tokens: ResolvedThemeTokens): AiComposeColors`（纯函数，不依赖 `Context`），保留 `aiComposeStyle(context: Context)` 并新增 `@Composable fun rememberAiComposeStyle(): AiComposeStyle`。

- [ ] **Step 1: 编写失败单元测试 `AiComposeThemeTokensTest.kt`**

测试 `resolveAiComposeColors(tokens: ResolvedThemeTokens)` 在三种 `AppearanceEnv` 下：
1. **日间模式**：`pageBackground == Color(tokens.colors.backgroundArgb)`、`cardSurface == Color(tokens.colors.cardArgb)`、`danger == Color(tokens.colors.dangerArgb)`、`accent == Color(tokens.colors.accentArgb)`。
2. **夜间模式**：`primaryText == Color(tokens.colors.primaryTextArgb)`、`secondaryText == Color(tokens.colors.secondaryTextArgb)`，不再出现旧硬编码值 `0xfff3f6f8` / `0xff24262b` / `0xfff44336`。
3. **E-Ink 模式**：`pageBackground`、`cardSurface`、`assistantBubble`、`composerSurface` 的 `alpha == 1f`（严格实底），且 `stroke == Color(tokens.colors.borderArgb ?: tokens.colors.dividerArgb)`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.ai.compose.AiComposeThemeTokensTest" --offline`
Expected: FAIL（`Unresolved reference: resolveAiComposeColors`）

- [ ] **Step 3: 重构 `AiComposeTheme.kt` 并清理全部 `Color(0x...)` 与 `0xXXXXXXXX.toInt()` 业务色**

1. **`AiComposeTheme.kt`**：提取纯函数 `resolveAiComposeColors(tokens: ResolvedThemeTokens): AiComposeColors`，所有基底色严格从 `tokens.colors` 读取；提供 `@Composable fun rememberAiComposeStyle(): AiComposeStyle`，`aiComposeStyle(context)` 委托给 `ThemeTokenCompiler` 编译后的 `ResolvedThemeTokens`。
2. **`Color(0x...)` 业务页**：
   - `BookInfoComposeRoute.kt`（`0xffd64545`）与 `DiscoverySuiteManageActivity.kt`（`0xFFD44848`）：改用 `MaterialTheme.colorScheme.error`。
   - `ReadRecordScreen.kt`（`0xB3000000` / `0xB3FFFFFF`）：改用 `MaterialTheme.colorScheme.surface.copy(alpha = 0.70f)` / `scrim.copy(alpha = 0.70f)`。
   - `ReadAloudRoleUi.kt`（Q3）：危险色（`0xFFFF8A9A`、`0xFFFFB3BB`）收口到 `MaterialTheme.colorScheme.error`（若深色底对比度不足，使用 `ColorUtils.blendColors` 与 `Color.White` 做轻度明度兜底）；未绑定警告琥珀（`0xFFFFC46B`）与心理活动紫（`0xFFBFA7FF`）标注 `// visual-token-ignore: semantic-role-type`。
   - `BgTextConfigDialog.kt`：默认色值改读主题 accent 或预设常量并按语义标注。
   - `DebugLogDialog.kt` 与 `RegexTestScreen.kt`：语义日志级别色 / 正则命中高亮色逐处标注 `// visual-token-ignore: semantic-log-level` / `// visual-token-ignore: regex-highlight`。
3. **Q2 扩展的 `0xXXXXXXXX.toInt()` 孤岛**：
   - `HttpTtsEditDialog.kt`、`SpeakEngineDialog.kt`、`SpeakerGroupManageDialog.kt`、`SpeechVoiceRoutePicker.kt`、`BookCharacterComposeScreens.kt`、`BookInfoComposeRoute.kt`、`ReadAloudPlayerUi.kt`、`UnifiedPackageEditorDialogs.kt`、`BubbleEditDialog.kt`、`ShareNotePreviewOverlay.kt`、`BookInfoBackdropSurface.kt`、`ReaderLibraryCloudController.kt`：全部改为从 `ResolvedThemeTokens` / `MaterialTheme.colorScheme` / `ThemeStore` 取色；确属预设样例色或遮罩层的极个别点显式标注 `// visual-token-ignore: <原因>`。
   - `ImageCropOverlayView.kt`：裁切遮罩半透明黑标注 `// visual-token-ignore: crop-overlay`。

- [ ] **Step 4: 验证单测、编译与 `HARDCODED_COLOR == 0`**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.ai.compose.AiComposeThemeTokensTest" --offline`
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 -c "import json; d=json.load(open('tools/visual_token_baseline.json')); c=[k for k in d if '::HARDCODED_COLOR::' in k]; assert not c, c; print('HARDCODED_COLOR = 0')"`
Expected: 单测与编译 PASS，`HARDCODED_COLOR = 0`。

- [ ] **Step 5: Commit（仅暂存本 Task 修改文件）**

```bash
git add app/src/main/java/io/legado/app/ui/main/ai/compose/AiComposeTheme.kt \
        app/src/main/java/io/legado/app/ui/book/info/ \
        app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt \
        app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt \
        app/src/main/java/io/legado/app/ui/about/DebugLogDialog.kt \
        app/src/main/java/io/legado/app/ui/debug/RegexTestScreen.kt \
        app/src/main/java/io/legado/app/ui/book/read/ \
        app/src/main/java/io/legado/app/ui/book/character/compose/BookCharacterComposeScreens.kt \
        app/src/main/java/io/legado/app/ui/config/UnifiedPackageEditorDialogs.kt \
        app/src/main/java/io/legado/app/ui/config/BubbleEditDialog.kt \
        app/src/main/java/io/legado/app/ui/widget/ImageCropOverlayView.kt \
        app/src/test/java/io/legado/app/ui/main/ai/compose/AiComposeThemeTokensTest.kt \
        tools/visual_token_baseline.json
git commit -m "refactor(ui): unify theme islands onto ResolvedThemeTokens and clear hardcoded colors"
```

---

### Task 5: 全仓硬编码圆角清零（`HARDCODED_RADIUS` → 0）

**Files:**
- Modify: 14 个模块共 ~37 个含 `RoundedCornerShape(>= 6.dp)` 或 `999.dp` 的文件（`config/` 13、`main/homepage/` 3、`book/info/` 2、`book/read/` 5、`main/explore/` 3、`book/toc/` 1、`file/` 1、`main/readrecord/` 1、`rss/` 2、`about/` 1、`book/search/` 1、`login/` 1、`main/bookshelf/` 1、`main/rss/` 1）
- Modify: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: `MaterialTheme.shapes.medium`（面板/卡片）、`MaterialTheme.shapes.small`（按钮/输入框/芯片）、`CircleShape`（胶囊/全圆）
- Produces: 全仓 `HARDCODED_RADIUS` 基线归零。

- [ ] **Step 1: 导出当前全部 `HARDCODED_RADIUS` 清单用于逐项核对**

Run: `python3 tools/check_visual_tokens.py --report-only | grep "\[REPORT\]\[HARDCODED_RADIUS\]"`
Expected: 输出完整待处理列表。

- [ ] **Step 2: 替换 `RoundedCornerShape(999.dp)` → `CircleShape`**

修改 `config/AppearanceStudioPreviewCard.kt`、`config/ArtWallpaperPreviewComponents.kt`、`config/UnifiedPackageEditorDialogs.kt` 中所有 `RoundedCornerShape(999.dp)` 为 `CircleShape`。

- [ ] **Step 3: 替换所有容器/控件 `RoundedCornerShape(>= 6.dp)` 为主题 Shape**

按组件角色映射：
- 卡片、弹窗、面板、区块容器（原 `10/12/14/16.dp`）→ `MaterialTheme.shapes.medium`。
- 按钮、输入框、标签芯片、小操作块（原 `6/8/10.dp`）→ `MaterialTheme.shapes.small`。
- 仅对**展示固定圆角示意的微缩预览图**（如 `AppearanceStudioPreviewCard.kt`）标注 `// visual-token-ignore: preview-mockup`。

- [ ] **Step 4: 编译校验并确认 `HARDCODED_RADIUS == 0`**

Run:
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 -c "import json; d=json.load(open('tools/visual_token_baseline.json')); r=[k for k in d if '::HARDCODED_RADIUS::' in k]; assert not r, r; print('HARDCODED_RADIUS = 0')"`
Expected: Kotlin 编译通过，`HARDCODED_RADIUS = 0`。

- [ ] **Step 5: Commit（精确暂存本 Task 修改文件，不碰 `UI-SETTINGS-STREAMLINE` 改动）**

```bash
git add <本次修改的圆角文件列表> tools/visual_token_baseline.json
git commit -m "refactor(ui): migrate hardcoded RoundedCornerShape to MaterialTheme.shapes and CircleShape"
```

---

### Task 6: Wave 1 — 高频主链路字号与动态间距收口（`main/*`、`book/info`、`book/toc`、`book/search`、`about`、`rss`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/main/`（`ai/`、`explore/`、`bookshelf/`、`homepage/`、`my/`、`readrecord/`、`librarysearch/`、`rss/`；注意 `MyFragment.kt` 有未提交的 `UI-SETTINGS-STREAMLINE` 改动，如涉及只做增量编辑且暂存时核对 diff）
- Modify: `app/src/main/java/io/legado/app/ui/book/info/`、`book/toc/`、`book/search/`
- Modify: `app/src/main/java/io/legado/app/ui/about/`、`app/src/main/java/io/legado/app/ui/rss/`
- Modify: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: Task 2 的 `MaterialTheme.typography`（9 档紧凑中文阶梯）与 `AppLayoutTokens.current*()`
- Produces: 高频主链路 0 处 `HARDCODED_FONT_SIZE`、0 处小数点非标字号，页面/卡片外边距接入动态密度。

- [ ] **Step 1: 列出 Wave 1 范围的 `HARDCODED_FONT_SIZE` 清单**

Run: `python3 tools/check_visual_tokens.py --report-only | grep "\[REPORT\]\[HARDCODED_FONT_SIZE\]" | grep -E "ui/(main/|book/(info|toc|search)/|about/|rss/)"`
Expected: 输出 Wave 1 目标约 ~390 条命中。

- [ ] **Step 2: 迁移 Wave 1 全部手写字号到 `MaterialTheme.typography`**

严格按 Task 1 映射表替换（保留原 `fontWeight`、`color`、`maxLines`、`overflow`），同时将硬编码页面左右 `12.dp`/`16.dp` 与卡片间距 `8.dp`/`12.dp` 收口为 `AppLayoutTokens.currentPageHorizontal()` / `currentCardGap()` / `currentSectionGap()`。

- [ ] **Step 3: 验证 Wave 1 清零、编译、静态门禁与密集页核查（Q4）**

Run:
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 tools/check_visual_tokens.py --report-only | grep -E "ui/(main/|book/(info|toc|search)/|about/|rss/)" | wc -l`
- `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
并人工复核 `HomepageScreen.kt`、`BookInfoScreen.kt`、`BookInfoComposeRoute.kt` 中带 `maxLines = 1` 的紧缩行，确认无固定 `.height(...)` 导致的文字裁切风险。
Expected: Kotlin 编译通过，Wave 1 剩余命中数为 `0`，layout 门禁 0 回归。

- [ ] **Step 4: Commit**

```bash
git add <Wave 1 修改文件列表> tools/visual_token_baseline.json
git commit -m "refactor(ui): migrate primary screens typography and layout spacing to unified tokens (Wave 1)"
```

---

### Task 7: Wave 2 — 配置中心与工具流字号/间距收口（`config/` 及辅助模块）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/`（30 个文件；注意避免误覆盖 `UI-SETTINGS-STREAMLINE` 在 `ConfigActivity`/`ReadingConfigFragment`/`UiLayoutConfigFragment`/`AdvancedConfigFragment` 的未提交改动）
- Modify: `app/src/main/java/io/legado/app/ui/` 下 `association/`、`autoTask/`、`code/`、`debug/`、`debuglog/`、`dict/`、`file/`、`font/`、`login/`、`source/`、`video/`、`widget/`（`widget/compose/` 已在 Task 2 清零）
- Modify: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: Task 2 的 `MaterialTheme.typography` 与 `AppLayoutTokens.current*()`
- Produces: 配置中心与所有工具流模块 `HARDCODED_FONT_SIZE` 归零。

- [ ] **Step 1: 列出 Wave 2 范围的 `HARDCODED_FONT_SIZE` 清单**

Run: `python3 tools/check_visual_tokens.py --report-only | grep "\[REPORT\]\[HARDCODED_FONT_SIZE\]" | grep -E "ui/(config|association|autoTask|code|debug|debuglog|dict|file|font|login|source|video|widget)/"`
Expected: 输出 Wave 2 目标约 ~350 条命中。

- [ ] **Step 2: 迁移 Wave 2 字号与页面间距**

- 按 Task 1 映射表替换全部 UI 控件 `fontSize = N.sp`；
- 对 `AppearanceStudioPreviewCard.kt`、`ArtFontPreviewComponents.kt` 中**真实微缩预览字样**标注 `// visual-token-ignore: preview-canvas`，不得强行放大破坏微缩比例；
- 同步将 `config/` 内列表与设置页外边距接入 `AppLayoutTokens.currentPageContentPadding()` / `currentCardGap()`。

- [ ] **Step 3: 验证 Wave 2 清零、编译与门禁全绿（Q4）**

Run:
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 tools/check_visual_tokens.py --report-only | grep -E "ui/(config|association|autoTask|code|debug|debuglog|dict|file|font|login|source|video|widget)/" | wc -l`
- `python3 tools/check_settings_mapping.py`
- `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
Expected: Kotlin 编译通过，Wave 2 剩余命中数为 `0`，设置映射与 layout 门禁全绿。

- [ ] **Step 4: Commit**

```bash
git add <Wave 2 修改文件列表> tools/visual_token_baseline.json
git commit -m "refactor(ui): migrate config and utility flows typography to unified tokens (Wave 2)"
```

---

### Task 8: Wave 3 — 阅读器、听书、漫画与书籍子模块字号收口（`book/*` 剩余全量清零）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/read/`（39 个文件）
- Modify: `app/src/main/java/io/legado/app/ui/book/` 下 `character/`、`cache/`、`source/`、`changesource/`、`import/`、`manga/`、`bookmark/`、`changecover/`、`explore/`、`searchContent/`、`audio/`、`group/`、`manage/`
- Modify: `tools/visual_token_baseline.json`

**Interfaces:**
- Consumes: Task 2 的 `MaterialTheme.typography` 与 `AppLayoutTokens.current*()`
- Produces: `book/*` 全部 Compose UI 控件 `HARDCODED_FONT_SIZE` 归零，全仓基线清零。

- [ ] **Step 1: 列出 Wave 3 剩余全部 `HARDCODED_FONT_SIZE` 清单**

Run: `python3 tools/check_visual_tokens.py --report-only | grep "\[REPORT\]\[HARDCODED_FONT_SIZE\]"`
Expected: 仅剩 `book/` 子模块约 ~370 条命中。

- [ ] **Step 2: 迁移 Wave 3 字号（严守阅读正文边界）**

- 仅替换 Compose UI 控件（菜单面板、听书播放器、角色卡、目录/缓存/换源/导入/漫画控制栏）的 `Text(..., fontSize = N.sp)`；
- 严禁修改 `ReadBookConfig` 书籍正文排版参数或 `TextChapterLayout` 排版绘制逻辑；
- 复核 `ReadAloudPlayerUi.kt`、`ReadAloudRoleUi.kt`、`BookCharacterComposeScreens.kt` 的密集按钮/胶囊区域确保 `lineHeight >= 1.25x` 不裁切（Q4）。

- [ ] **Step 3: 验证全仓 0 条剩余命中并编译通过**

Run:
- `./gradlew :app:compileAppDebugKotlin --offline`
- `python3 tools/check_visual_tokens.py --write-baseline`
- `python3 tools/check_visual_tokens.py --strict`
Expected: Kotlin 编译通过，`check_visual_tokens.py --strict` 返回 `0`（`发现 0 条待核查项`），`tools/visual_token_baseline.json` 为 `{}`。

- [ ] **Step 4: Commit**

```bash
git add <Wave 3 修改文件列表> tools/visual_token_baseline.json
git commit -m "refactor(ui): complete typography token migration for reader and book modules (Wave 3)"
```

---

### Task 9: 固化 `--strict` 门禁接入与全量真机视觉回归

**Files:**
- Modify: `docs/development-playbook.md`（在静态门禁清单登记 `python3 tools/check_visual_tokens.py --strict` 与 `python3 tools/test_check_visual_tokens.py`）
- Modify: `docs/agent-work-ledger.md`（登记本项任务与验证证据）

**Interfaces:**
- Consumes: Task 1–8 全部交付物
- Produces: 全仓 `--strict` 零容忍视觉规范治理闭环与真机截图验收证据。

- [ ] **Step 1: 在 `docs/development-playbook.md` 登记视觉门禁命令**

在既有静态门禁章节加入：
- `python3 tools/check_visual_tokens.py --strict`
- `python3 tools/test_check_visual_tokens.py`
并链接 `docs/visual-design-system.md`。

- [ ] **Step 2: 运行全套静态门禁与 JVM 单元测试**

Run:
```bash
python3 tools/check_visual_tokens.py --strict
python3 tools/test_check_visual_tokens.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_ui_component_governance.py
python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
python3 tools/test_check_ui_layout_tokens.py
python3 tools/check_glass_governance.py
python3 tools/check_settings_mapping.py
./gradlew :app:testAppDebugUnitTest --offline
```
Expected: 全部退出码 `0`。

- [ ] **Step 3: 真机视觉矩阵抽检（`adb exec-out screencap`）**

安装 Debug 包并覆盖 5 组高风险视口：
1. **日间实底**：首页、书架、书籍详情、AI 对话、设置主页。
2. **夜间模式**：AI 对话（气泡/输入框对比度）、书籍详情（危险按钮）、阅读器菜单与听书角色页。
3. **玻璃材质 + 自定义主题圆角**：确认首页卡片、书架、发现/订阅、AI 对话圆角与材质同步变化。
4. **E-Ink 模式**：确认 0ms 直切、AI 对话与 TTS 弹窗实底清晰边框、无发灰半透明遮罩。
5. **1.3x 系统大字号**：确认书籍详情、设置页、听书播放器、角色卡无文字裁切或按钮溢出。

- [ ] **Step 4: 更新 `docs/agent-work-ledger.md` 并最终提交**

```bash
git add docs/development-playbook.md docs/agent-work-ledger.md
git commit -m "chore(ui): enforce strict visual token gate and record verification"
```
