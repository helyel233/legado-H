# 统一视觉 Token 第一期实施计划：门禁先行、局部试点

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> 本轮（2026-12-17）只修订计划，未实施下面的 Task，也未跑构建或测试。

**Goal:** 先让新增硬编码视觉值可被挡住，再交付第一批真正被使用的排版 Token、一个不再自造色板的 Compose 区域，以及一个可回退的单屏试点。完成标准是**没有新增违规、试点通过验收**，不是全仓归零。

**Architecture:** 静态门禁负责存量，基线上限只降不自动更新；`AppTypographyScale` 通过 CompositionLocal 显式 opt-in，`MaterialTheme.typography` 的默认值保持不变；`AiComposeTheme` 从 `ResolvedThemeTokens` 推导颜色；`ReadRecordScreen` 作为字号和动态横距的第一个消费者。

**Tech Stack:** Kotlin、Jetpack Compose、Python 3（stdlib，沿用 `tools/check_ui_layout_tokens.py` 的无依赖做法）、JUnit4。

---

## 1. 范围与原则

### 本期做

1. 新增 `tools/check_visual_tokens.py`、自测和基线：挡住新增硬编码颜色、字号、圆角，不要求现有代码清零。
2. 在 `AppUiTokens.kt` 增加 10 档显式排版 Token；在 `LegadoComposeTheme` 提供 `LocalAppTypography`，不改 `MaterialTheme.typography`。
3. 把 `AiComposeTheme` 的 17 个颜色字段改为从主题 Token 推导；把两处明确的危险色改用 `MaterialTheme.colorScheme.error`。
4. 只迁移 `ReadRecordScreen.kt`：字号改用排版 Token，页面横距接入已有密度布局 Token，修正顶部图片上“阴影”被误当背景色的语义。
5. 补充对应纯 JVM 单测、真机视觉抽查、台账和 playbook 入口。

### 本期不做

- 不切全局 `MaterialTheme.typography`；不迁移其余约 1100 处 `fontSize` / 181 个文件。
- 不建立“所有圆角必须清零”的波次；剩余圆角由门禁基线冻结，后续另案清理。
- 不清理日志/正则语法高亮、TTS/EPUB 局部配色、遮罩、预览画布等颜色；不承诺颜色归零。
- 不新增 7 个 `AppLayoutTokens.current*` 包装；直接用已有的 `LocalLayoutTokens.current`（`ResolvedLayoutTokens`）。
- 不新建一份会与代码漂移的“视觉规范”文档；本期的数值契约由计划中的表、`AppTypographyScale` 和单测共同锁定。
- 不做全仓性能基准；E-Ink 零动画、阅读器分页/字体渲染均不在改动范围。

## 2. 不变约束

- `LegadoComposeTheme.kt` 中现有 `themedTypography = typography.withUiFontFamilies(...)` 以及传给 `MaterialTheme` 的 `typography` 保持原样。新增 Token 只经 `LocalAppTypography.current` 显式读取。
- Token 只负责字号、行高、字体族。调用点的 `fontWeight`、`color`、`maxLines`、`overflow`、文本缩放行为不改。
- `visual-token-ignore` 必须写明原因；禁止目录级豁免。白名单只能豁免它声明的那条规则。
- 门禁基线是“允许存在的旧债上限”，不是自动修复工具。没有 `--write-baseline` / `--strict` 自动改写模式。
- 遵守 `docs/harness-test-contract.md`：作者自测不等于验收。独立评审或用户做最终验收；若角色合并，按契约在台账记录 `[角色合并]` 及用户授权。
- 引用代码位置用“文件 + 符号名”；需要行号时以 `grep -n` 实测结果为附注。

## 3. 数值契约

### 3.1 排版 Token

`AppTypographyScale` 是 `@Immutable data class`，`AppTypography.create(bodyFamily, titleFamily)` 返回以下 10 个 `TextStyle`：

| 字段 | fontSize / lineHeight | fontFamily | 主要用途 |
|---|---|---|---|
| `caption` | 11sp / 15sp | body | 最小辅助文字、徽标 |
| `meta` | 12sp / 17sp | body | 时间、计数、次要说明 |
| `label` | 13sp / 18sp | body | 表单标签、紧凑按钮 |
| `body` | 14sp / 20sp | body | 默认正文 |
| `bodyLarge` | 15sp / 21sp | body | 强调正文 |
| `titleSmall` | 16sp / 22sp | body | 小节标题、列表主标题 |
| `titleMedium` | 18sp / 24sp | body | 卡片标题 |
| `titleLarge` | 20sp / 27sp | title | 页面内大标题 |
| `headlineSmall` | 24sp / 32sp | title | 空态/区块主标题 |
| `metricLarge` | 28sp / 36sp | title | 数字指标、显著数字 |

说明：

- 这些是**给新代码和试点用的 10 档**，不是全仓现有 15 个字号槽位的机械映射。现有 10 / 10.5 / 11.5 / 12.5 / 13.5 / 17 / 19 / 21 / 22 等字号继续留在基线里，后续按页面迁移，不强行就近归并。
- 1.25–1.33 倍行高只是起点，不是“不裁剪”的证明；验收看真实设备的大字号截图。
- `LocalAppTypography` 放在 `LegadoComposeTheme.kt`，默认值 `AppTypography.create(FontFamily.Default, FontFamily.Default)`；`LegadoComposeTheme` 用已有 `bodyFamily` / `titleFamily` 构造一次并 `remember`，再 `CompositionLocalProvider`。
- 不新增其他 token 类型（间距、阴影、圆角）的工具层。已有 `AppLayoutTokens` 与 `LocalLayoutTokens.current` 足够。

### 3.2 门禁规则

扫描范围：`app/src/main/java/io/legado/app/ui/**/*.kt`。**包含** `ui/widget/compose` 等所有子目录；测试源码不扫。

| 规则 | 报什么 | 不报什么 |
|---|---|---|
| `HARDCODED_COLOR` | 处于颜色语义位置的 6/8 位十六进制或 `Color(...)` 字面量：`Color(0x...)`、颜色工具调用（`ColorUtils.blendColors` / `withAlpha`、`setBackgroundColor` 等）的实参、赋给/命名参数名含 `color(s)` / `bg` / `background` / `surface` / `text` / `stroke` / `danger` / `accent` / `bubble` / `shadow` / `highlight` / `card` / `page` / `black` / `white` 的字面量 | 注释和字符串；纯 alpha 位运算（`or 0xFF000000`、`and 0x00FFFFFF` 等）；字体格式魔数等非颜色数值；不是由颜色字面量推导的透明 overlay |
| `HARDCODED_FONT_SIZE` | `fontSize = 数字.sp`（含 `TextStyle` / `Text` 的字面量） | 主题里的 `sp`、命中的 `AppTypography.*`、非字号数值 |
| `HARDCODED_RADIUS` | 任意 `RoundedCornerShape` 的四角或百分比为字面量且 dp > 4（如 5/6/8.dp、`RoundedCornerShape(50)`） | `0.dp`、`2.dp`、`4.dp` 等微圆角，`CircleShape`，非圆角数值，非字面量（Token/变量） |

规则落地细节：

- 注释（行注释、块注释）和普通字符串先剥离；避免把说明文字中的示例或正则字符串当代码。
- `HARDCODED_COLOR` 必须带颜色上下文，不能简单把所有 `0x...` 都报出来。实现成明确的小型词法扫描器即可，不引入 AST 依赖。
- 颜色白名单**仅对颜色规则**生效：`ui/config/ColorPaletteHelper.kt`、`ComposeColorPickerDialog.kt`、`ArtFontPreviewComponents.kt`、`ArtWallpaperPreviewComponents.kt`。它们自己仍受字号和圆角规则约束。
- 命中但属有意保留（例如图片上的黑白可读性阴影、纯图形装饰）的，在对应行 ±2 行内写 `// visual-token-ignore: <原因>`；原因不能为空，错误的标记词不生效。报告必须输出 `ignored` 的条数与文件，不能静默丢弃。
- 首次用 `--init-baseline` 生成唯一基线；之后所有调用只能读基线。基线里的旧签名消失或次数减少是允许的（说明存量在减少），**不会重新写回基线**。

### 3.3 命令行与基线

- `python3 tools/check_visual_tokens.py --report-only [--root PATH]`：列出当前命中，退出 0，用于摸底。默认模式同此。
- `python3 tools/check_visual_tokens.py --baseline tools/visual_token_baseline.json [--root PATH]`：当前任一签名不在基线，或当前次数大于基线上限，打印 `[REGRESSION]` 并退出 1；否则退出 0。
- `python3 tools/check_visual_tokens.py --init-baseline tools/visual_token_baseline.json [--root PATH]`：目标已存在就退出 1，**不覆盖**；文件不存在才创建排序后的 JSON。
- 基线键：`<相对路径>::<规则名>::<去缩进/合并空白的代码片段>`，值为次数。JSON 顶层带版本号与规则说明；打印按规则汇总的当前/基线/新增数量，便于人工抽查。
- 初始基线生成后在提交说明/台账里记录各规则实际条数（以脚本输出为准，不在计划里预填数字）。

## 4. Task 1：先上静态门禁与基线（不动产品代码）

**Files**

- Create: `tools/check_visual_tokens.py`
- Create: `tools/test_check_visual_tokens.py`
- Create: `tools/visual_token_baseline.json`（实现并手工抽查后生成一次）
- Modify: `.github/workflows/verify.yml`（仅在 CI 既有快速门禁列表中加一行；先确认该工作流的命令风格）

**Interfaces**

- 输出格式至少包含每条命中的 `<file>:<line> [RULE] <snippet>`，以及末尾 `HARDCODED_COLOR=… HARDCODED_FONT_SIZE=… HARDCODED_RADIUS=… ignored=…` 汇总。
- 文件读取与扫描函数可被自测直接导入，不依赖当前工作目录；自测使用临时目录与临时基线。

**Steps**

- [ ] 先写 `tools/test_check_visual_tokens.py`，至少覆盖以下行为，并确认实现前失败：
  - `Color(0xFFF44336)` 与赋给颜色命名变量（如 `val pageBackground = 0xfff3f6f8.toInt()`）都会报 `HARDCODED_COLOR`；
  - 纯 alpha 位运算 `Color(it or 0xFF000000)`、字体格式魔数 `0x00010000` 不误报；
  - `fontSize = 13.5.sp` 报，`style = AppTypography.body` / 主题中的 `.sp` 不报；
  - `RoundedCornerShape(4.dp)` 放行，`5.dp` / `8.dp` / `50` 报；`CircleShape` 不报；
  - 注释和字符串里的内容不报；`// visual-token-ignore: 原因` 只豁免对应命中且不跨行；错误关键词/无原因不豁免；
  - 颜色白名单文件免颜色规则，但里面的字号/圆角仍会报；
  - `widget/compose` 下的字号会被扫到，没有被目录排除；
  - 基线未登记签名报回归、已登记但次数增加报回归、次数减少或签名消失允许通过；
  - `--init-baseline` 对已存在文件返回非零且内容不变，对新路径生成后 `--baseline` 通过。
- [ ] 实现 `tools/check_visual_tokens.py`，直到 `python3 tools/test_check_visual_tokens.py` 全绿。
- [ ] 在一个干净且明确的当前分支上运行 `--report-only`，抽查每种规则的至少 1 条真命中、各白名单 suppressed 数量、颜色规则不误报字体魔数和 alpha mask。不要把其它未提交 UI 改动的结果悄悄算入基线。
- [ ] 用 `--init-baseline tools/visual_token_baseline.json` 生成一次，检查 JSON 已排序、不是空文件；再用 `--baseline` 验证退出 0。记录实际条数/规则到台账。
- [ ] 在 `.github/workflows/verify.yml` 现有快速检查段加入 `python3 tools/test_check_visual_tokens.py` 和 `python3 tools/check_visual_tokens.py --baseline tools/visual_token_baseline.json`；若现有工作流没有合适位置，只改本仓库已有的静态检查入口，不另起 CI 系统。
- [ ] 单独提交本 Task，提交信息如 `chore(ui): add visual token ratchet gate`。不要在这个提交里改 `AppUiTokens` 或任何业务 UI。

## 5. Task 2：新增可选的字号 Token（不切换全局默认）

**Files**

- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/LegadoComposeTheme.kt`
- Test: `app/src/test/java/io/legado/app/ui/widget/compose/AppTypographyTokensTest.kt`

**Interfaces**

- `@Immutable data class AppTypographyScale(val caption: TextStyle, …, val metricLarge: TextStyle)`
- `object AppTypography { fun create(bodyFamily: FontFamily, titleFamily: FontFamily): AppTypographyScale }`
- `val LocalAppTypography: ProvidableCompositionLocal<AppTypographyScale> = staticCompositionLocalOf { AppTypography.create(FontFamily.Default, FontFamily.Default) }`
- `LegadoComposeTheme` 内部提供 `LocalAppTypography`；已有 `MaterialTheme.typography` 仍由原来的 `withUiFontFamilies` 结果提供。

**Steps**

- [ ] 先写 `AppTypographyTokensTest.kt`：对默认字体族和自定义 `FontFamily` 两组校验 10 个字段的 `fontSize` / `lineHeight` 精确值，断言 body 组用 `bodyFamily`、title 组用 `titleFamily`；断言行高均大于字号。测试不应依赖 Android Context 或 Compose runtime。
- [ ] 在 `AppUiTokens.kt` 实现 `AppTypographyScale` 与 `AppTypography.create`；只构造上表 10 个 `TextStyle`，不复制 `Typography` 的其余槽位，不覆盖其他对象。
- [ ] 在 `LegadoComposeTheme.kt` 添加 `LocalAppTypography` 和 `CompositionLocalProvider`。对照 diff 确认 MaterialTheme 的 `typography = themedTypography`（实际变量名以现场为准）没有改，且没有代码读取 `LocalAppTypography` 以外的默认样式作为主路径。
- [ ] 运行目标单测 `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.widget.compose.AppTypographyTokensTest" --offline`，再跑 Task 5 的静态门禁；确认新 Token 文件自身不引入门禁回归。
- [ ] 提交本 Task，提交信息如 `feat(ui): add opt-in typography scale tokens`。不要在这里迁移任何页面。

## 6. Task 3：清掉 AI Compose 色板孤岛与两处明确危险色

**Files**

- Modify: `app/src/main/java/io/legado/app/ui/main/ai/compose/AiComposeTheme.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/compose/BookInfoComposeRoute.kt`（危险色 `Color(0xffd64545)`）
- Modify: `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt`（危险色 `Color(0xFFD44848)`）
- Test: `app/src/test/java/io/legado/app/ui/main/ai/compose/AiComposeThemeTokensTest.kt`

**Interfaces**

- 新增纯函数 `fun resolveAiComposeColors(tokens: ResolvedThemeTokens): AiComposeColors`，无 `Context` / `AppConfig` 依赖。
- 保留现有 `aiComposeStyle(context: Context): AiComposeStyle` 签名和现有 metrics 半径来源，只把颜色计算替换为纯函数结果。不要为 17 个调用点做大规模重构。
- 映射以 `ResolvedThemeTokens` 的语义角色为准：

| `AiComposeColors` | 来源 |
|---|---|
| `accent` | `scheme.primary` |
| `background` / `pageBackground` | `scheme.background` |
| `primaryText` / `secondaryText` | `scheme.onSurface` / `scheme.onSurfaceVariant` |
| `cardSurface` | `scheme.surface` |
| `composerSurface` | `scheme.surfaceVariant` |
| `userBubble` / `userText` | `scheme.primaryContainer` / `scheme.onPrimaryContainer` |
| `assistantBubble` | `scheme.surface` |
| `processSurface` | `scheme.surfaceVariant` |
| `toolSurface` | `scheme.surface` |
| `danger` | `scheme.error` |
| `stroke` / `composerStroke` / `userBubbleStroke` / `assistantBubbleStroke` | `scheme.outline`（即 `borderArgb ?: dividerArgb` 的单一来源） |

其中 `scheme = tokens.toMaterialColorScheme()`；不保留 `ColorUtils.blendColors` 的自造浅色/夜间色替代值。若实现时发现 `scheme` 角色在 E-Ink 下有透明表面，优先使用该主题内不透明且对比度达标的同角色（如 `surface`/`onSurface`），不要退回硬编码。

**Steps**

- [ ] 先写 `AiComposeThemeTokensTest.kt`：为 light / dark / E-Ink 构造 `ResolvedThemeTokens`（`AppearanceEnv`、`ThemeTokenColors`、布局/签名用默认样本即可），断言所有 17 个输出字段与 `toMaterialColorScheme()` 对应字段一致或符合上表；断言不读取 `AppConfig.isNightTheme`（纯函数无需它）；对样本色断言 `primaryText` 在 `background`、`userText` 在 `userBubble`、`danger` 在 `surface` 的对比度分别达到 WCAG AA（正文 4.5:1；非文本图形/大号 3:1 按实际用途）；E-Ink 断言页面/卡片/气泡表面 alpha 为 1。样本对比度不达标时换用同主题的达标语义角色并调整测试断言，不放宽到无意义阈值或写死颜色。
- [ ] 实现 `resolveAiComposeColors`；`aiComposeStyle(context)` 继续取 metrics，并通过已有 `ThemeTokenCompiler.compileFromContext(context)` 取得 `ResolvedThemeTokens`（已有缓存与失效联动），不新建缓存或第二套监听器。Composable 新代码若直接需要 tokens，用已有的 `rememberResolvedThemeTokens()`。
- [ ] 将两个危险色替换为 `MaterialTheme.colorScheme.error`；其它同文件硬编码不顺手改，留给基线/后续。
- [ ] 运行 `AiComposeThemeTokensTest`、相关 compose 主题门禁与 Task 5 静态清单；在 `--report-only` 中确认颜色实际条数下降、基线仍通过。
- [ ] 提交本 Task，提交信息如 `fix(ui): source AI compose colors from tokens`。不要更新基线来“消掉”下降的旧债。

## 7. Task 4：单屏试点 — `ReadRecordScreen` 接线与语义修正

**Files**

- Modify: `app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt`

**Steps**

- [ ] 先看清 `ReadRecordScreen` 与内部 `ReadRecordPanelCard`（实际符号如有不同以文件为准）各文本角色。只在这个文件用 `val typography = LocalAppTypography.current`；把现有 `28sp` 改为 `typography.metricLarge`，`16sp` 角色改为 `titleSmall`，`13sp → label`、`12sp → meta`、`11sp → caption`。逐处保留 `fontWeight`、颜色、`maxLines`、`overflow`、对齐；不要按数值批量替换或顺手改其它页面。
- [ ] 页面外层横向 16dp 改用 `LocalLayoutTokens.current.detailHorizontalDp.dp`（densityScale=1.0 时仍为 16dp）；顶部/底部已有的 `+12`、`+24` 和其它 padding 不动。不要新增 helper 或改 `AppLayoutTokens` 常量。
- [ ] 将顶部头像上的 `headerShadow` 黑白透明色改为显式的可读性阴影（例如 `Color.Black.copy(alpha=0.70f)` / `Color.White.copy(alpha=0.70f)`，仍按背景亮度选择），保留“文字阴影”语义；不要套 `surface`/`scrim` Token。若门禁仍命中，用带原因的行内 ignore，不把它加入全局颜色白名单。
- [ ] 从最终 diff 核对：`ReadRecordScreen.kt` 不再有 `fontSize = <数字>.sp`；没有新增全局 `MaterialTheme.typography` 配置；外部行为只在动态布局缩放和 Token 化样式上变化。
- [ ] 做一次编译和真机抽查，至少覆盖：有壁纸/无壁纸、亮/暗/E-Ink（若此页可达）、系统字号 1.0/1.3/1.5、密度设置 0.8/1.0/1.3；检查标题不裁剪、正文不重叠、顶部阴影可读、边距不溢出。截图使用项目已有的设备交互/截图工具（如 ComposeProof `cp_take_device_screenshot`），不要用裸 `adb screencap` 写文件。
- [ ] 提交本 Task，提交信息如 `feat(ui): pilot typography tokens on read records`。

## 8. Task 5：收尾、文档入口与验收

**Files**

- Modify: `docs/development-playbook.md`（只加短小的视觉门禁/opt-in Token 说明与命令）
- Modify: `docs/agent-work-ledger.md`（实施时认领一个新行；本计划修订行已在另一提交）
- 不改产品代码，不新建 `docs/visual-design-system.md`

**Steps**

- [ ] 在 `development-playbook.md` 的静态门禁/UI 约定处加一条：新增 Compose UI 用 `LocalAppTypography` 与 `LocalLayoutTokens.current`，禁止新增裸字号/硬编码颜色/超 4dp 圆角；新命中用说明或基线处理，禁止自动重写基线；列出两条门禁命令。
- [ ] 运行并记录最终命令结果（每项都要有真实输出，不凭预期写“通过”）：
  - `python3 tools/test_check_visual_tokens.py`
  - `python3 tools/check_visual_tokens.py --baseline tools/visual_token_baseline.json`
  - `python3 tools/check_compose_theme_coverage.py`
  - `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
  - `python3 tools/check_ui_component_governance.py`
  - `python3 tools/check_file_size.py`
  - `./gradlew :app:compileAppDebugKotlin --offline`
  - 新增两个纯 JVM 单测类（按 Task 2/3 的测试名）
  - `./gradlew :app:testAppDebugUnitTest --offline`（全量回归；作者自测不等于签收，如耗时/环境不允许，按测试契约交独立方执行并如实记未做）
- [ ] 人工验收矩阵（由非作者执行或按契约记录角色合并）：
  - `ReadRecordScreen`：壁纸/无壁纸 × day/night/E-Ink（可达时）× 系统字号 1.0/1.3/1.5 × 布局密度 0.8/1.0/1.3；重点看无裁剪、无重叠、阴影可读、左右边距不溢出。
  - AI 对话/摘要面板：day/night/E-Ink；用户/助手气泡、输入框、危险按钮、描边可读，外观与同屏其它 Material 控件协调。
  - `BookInfoComposeRoute` 与 `DiscoverySuiteManageActivity` 的危险按钮：day/night/E-Ink 下使用主题错误色，未出现对比丢失。
  - 普通界面回归：`themedTypography` 的旧页面（如设置列表、书源列表）字号与之前一致；E-Ink 仍无动画、无新增阴影/模糊。
- [ ] 更新台账：写清改了哪些文件、门禁真实条数、单测/编译/真机覆盖、仍未做的项与独立评审状态；不要宣称未执行的验证通过。
- [ ] 汇总最终 diff，确认没有带入其它 harness 的台账改动或未提交 UI 文件；只提交本 Task 的文档和台账行，必要时分“功能”和“文档/台账”提交。

## 9. 完成定义（Definition of Done）

- [ ] `check_visual_tokens.py` 自测全绿；带基线运行时 0 条新增回归（原始存量允许非零）。
- [ ] 新增 `AppTypographyScale` / `LocalAppTypography` 被 `ReadRecordScreen` 真实使用，且未改全局 `MaterialTheme.typography`。
- [ ] `AiComposeTheme` 不再自造颜色，17 个颜色字段有纯 JVM 测试；两处明确危险色改走 `colorScheme.error`。
- [ ] `ReadRecordScreen` 字号与横距试点通过编译和人工矩阵；顶部阴影仍是黑白可读性阴影。
- [ ] playbook、台账已更新；相关静态门禁与 compile 的输出有记录；独立验收人或用户完成验收（或按契约记录角色合并）。
- [ ] 没有对全仓字号/圆角/颜色的“清零”承诺，没有自动改写基线的开关。
