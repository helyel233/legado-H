# legado-H 第二轮 UI 组件化设计方案（已拍板：5 类共享原语一轮收口）

> **日期**：2026-12-21  
> **状态**：已确认（Q1–Q6 决策已锁死，一次性连续推进 Wave 1 → Wave 5）  
> **基线**：`main` @ `4d36f7e06`（3.11.5，已完成第一轮描边/密度/按钮/卡片/弹窗/顶栏收口，业务层直用 M3 `Button`、`Switch`、`Slider`、`TextField`、`Card` 均已清零）  
> **红线**：不触碰 6 个冻结文件（`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`）；不触碰 `.dsh/dsh-memory/`；保持 E-Ink `0ms` 动画与 `AppStrokeTokens.resolve(..., isEInk)` 高对比实线边框红线；未获显式授权不执行 `git push`。

---

## 1. 背景与源码实测现状

3.11.5 统一了底层骨架与核心容器，但全量扫描 757 个 UI 文件后，仍有 **5 类高频业务 UI** 在几十个页面里重复手写，或仍直用原生 Material 3 控件。同时，核查 `ui/widget/compose/` 发现已有若干“半通用”组件（`AppDialogTextField`、`AppRuleTextField`、`AppRuleTabRow`、`AppRuleActionBar`、`ListStatePlaceholder`、`ListLoadingIndicator`、`AppManagementIconAction`）——本轮原则是**整合升级既有底座、只补真正缺失的原语，绝不造平行轮子**。

| 类别 | 当前分散情况（排除 `widget/compose/`） | 已有可复用基础 | 本轮目标原语 |
|---|---|---|---|
| **1. 选择胶囊 / 状态徽标** | 手写 `*Chip` 30 函数（23 文件）、`*Pill`/`*Badge` 15 函数（13 文件） | 无 | `AppChoiceChip` + `AppStatusBadge` |
| **2. 表单输入框** | 手写 `*Field` 28 函数（24 文件） | `AppDialogTextField`、`AppRuleTextField`、`AppSearchField` | 统一 `AppTextField`（基于 `LegadoMiuixCard` + `BasicTextField`，旧名保留薄委托） |
| **3. 分段选择器 / Tab 栏** | 手写 `*Tab*`/`*Segment*` 17 函数（9 文件） | `AppRuleTabRow` | 统一 `AppSegmentedTabBar`（支持等宽/滚动两态） |
| **4. 剩余基础控件与占位** | M3 `Checkbox` 15 文件、`RadioButton` 3 文件、`IconButton` 9 文件；手写 `*Empty*` 14 文件、`CircularProgressIndicator` 31 文件 | `LegadoMiuixSwitch`、`AppManagementIconAction`、`ListStatePlaceholder`、`ListLoadingIndicator` | 轻量自绘 `LegadoMiuixCheckbox` / `LegadoMiuixRadioButton`；收口图标按钮、空态与两档加载占位 |
| **5. 底部操作条** | 6 个页面各写一套 `*BottomBar` / `*ActionBar` | `AppManagementSelectionBottomBar`、`AppRuleActionBar` | 统一 `AppBottomActionBar`（4 个标准页直迁，2 个阅读浮层仅对齐 token） |

---

## 2. 已拍板决策清单（Q1–Q6）

| 编号 | 决策项 | 拍板结论 |
|---|---|---|
| **Q1** | `AppTextField` 底层实现 | 走 **`LegadoMiuixCard` + `BasicTextField`**（与 `AppSearchField` 同源），彻底统一搜索框与表单框的圆角、描边、内边距与 E-Ink 表现，不再包裹 M3 `OutlinedTextField` |
| **Q2** | 胶囊与徽标形状区分 | 可点击筛选胶囊 `AppChoiceChip` 统一固定为 **`actionRadius`**（随主题圆角联动，不留 `pillShape` 分叉开关）；只读状态徽标 `AppStatusBadge` 统一走 **`CircleShape`**，让“可点击项”与“只读状态标”一眼可区分 |
| **Q3** | `Checkbox` / `RadioButton` 实现 | 采用**轻量自绘原语**（`LegadoMiuixCheckbox` / `LegadoMiuixRadioButton`，与 `LegadoMiuixSwitch` 同系，消费 `LegadoMiuixPalette`、`AppStrokeTokens`、`AppMotionTokens` 0ms 红线），不包 M3 原生控件 |
| **Q4** | 阅读器浮层底栏边界 | 4 个标准业务页（`TocBottomBar`、`ChangeSourceBottomBar`、`EditorBottomBar`、`BookInfoBottomActionBar`）直接迁至 `AppBottomActionBar`；阅读器菜单（`ReadMenuComposeComponents`）和分享预览（`ShareNotePreviewOverlay`）保留原有特有布局，仅对齐材质、描边与安全区 token |
| **Q5** | 静态门禁范围 | 在 `tools/check_ui_layout_tokens.py` 新增 4 项硬门禁：`RAW_M3_CHECKBOX`、`RAW_M3_RADIO`、`RAW_M3_ICON_BUTTON`、`RAW_M3_TEXT_FIELD`（Wave 1 建基线，Wave 5 清零转 `--strict` 0 违规）；`Chip`/`Tab`/`BottomBar` 仅靠规范约束，不写易误杀的宽泛正则 |
| **Q6** | 31 处 `CircularProgressIndicator` 收口 | 为 `ListLoadingIndicator` 增加 **`Small (16.dp)` / `Medium (36.dp)`** 两档尺寸预设与可选提示文案，把页面级加载与按钮/行内小菊花的线宽和配色一并统一收口 |

---

## 3. 五类共享组件规格

### 3.1 选择胶囊与状态徽标（新增 `AppChipComponents.kt`）
- **`AppChoiceChip`**：
  - 参数：`text`、`selected`、`onClick`、`modifier`、`enabled = true`、`leadingIconRes: Int? = null`、`palette: LegadoMiuixPalette`（圆角固定 `actionRadius`，不设 `pillShape` 开关）。
  - 视觉契约：选中态 `accent.copy(alpha = 0.16f)` + `AppStrokeTokens.current(Emphasis)`；未选态 `fieldSurface` + `AppStrokeTokens.current(Standard)`；高度 `defaultMinSize(minHeight = AppLayoutTokens.ControlHeightCompact)` 防大字号裁切；E-Ink 下强制高对比实底/反色。
- **`AppStatusBadge`**：
  - 只读状态角标，固定 `CircleShape`，支持 3 种语义 `AppBadgeTone`（`Neutral` / `Accent` / `Danger`），字号固定 `MaterialTheme.typography.labelSmall`。

### 3.2 统一表单输入框（新增 `AppTextField.kt`，旧名薄委托）
- **`AppTextField`**（提供 `String` 与 `TextFieldValue` 两个重载）：
  - 底层架构：基于 `LegadoMiuixCard` + `BasicTextField`（与 `AppSearchField` 同源），消除 M3 `OutlinedTextField` 的默认内边距与浮动标签跳动。
  - 结构：可选顶部 `label`（`bodySmall` Medium）+ 输入容器（圆角 `actionRadius`、常态 `AppStrokeTokens.current(Standard)` / 聚焦态 `AppStrokeTokens.current(Emphasis)`、底色 `fieldSurface`）+ 可选占位提示 + 可选清除按钮 / 尾图标（如 `ic_code`）+ 可选底部 `supportingText` / `errorText`（`MaterialTheme.colorScheme.error`）。
  - 向后兼容：`AppDialogTextField` 与 `AppRuleTextField` 内部委托 `AppTextField`，不破坏既有调用点。

### 3.3 分段选择器与 Tab 栏（新增 `AppSegmentedTabBar.kt`）
- **`AppSegmentedTabBar`**：
  - 支持两种布局模式 `AppTabBarMode`：
    - `EqualWidth`：外层槽容器 + 等宽分段块（用于 `ReaderSegmentedOptions`、`TocTabs` 等 2–4 项切换）；
    - `Scrollable`：横向滚动标签流（用于 `AiProviderTabBar`、`StyleTabBar`、`CoverCollectionTabBar`，并让 `AppRuleTabRow` 内部委托复用）。
  - 选中态底色、字重、描边与 `AppMotionTokens.currentTween()` 动效全仓统一（E-Ink 强制 `0ms`）。

### 3.4 剩余基础控件与状态占位
- **轻量自绘选择控件（放入 `LegadoMiuixComponents.kt`）**：
  - `LegadoMiuixCheckbox`：圆角方框（`RoundedCornerShape(4.dp)` 或小圆角，遵循 `AppStrokeTokens` 与 `LegadoMiuixPalette`），选中态实底 `accent` + 对勾路径，E-Ink 下 0ms 切换与高对比实底；
  - `LegadoMiuixRadioButton`：圆形外框 + 内圆点，共享同一 `LegadoMiuixPalette`、描边与 E-Ink 规则。
- **图标按钮**：统一复用 `AppManagementIconAction`（补齐 `enabled` 支持，遵守最小触控热区），清零业务层 9 个 M3 `IconButton(` 文件。
- **空态与两档加载占位（扩展 `ListStatePlaceholder.kt`）**：
  - `ListStatePlaceholder` 增加 `compact: Boolean = false`（支持内嵌卡片空态，不再强制 `fillMaxSize()`），收口 14 个手写 `*Empty*` 文件；
  - `ListLoadingIndicator` 增加 `AppLoadingSize`（`Small = 16.dp, strokeWidth = 1.8.dp` / `Medium = 36.dp, strokeWidth = 2.dp`）与可选 `label: String? = null`，收口 31 处 `CircularProgressIndicator`。

### 3.5 底部操作条（新增 `AppBottomActionBar.kt`）
- **`AppBottomActionBar`**：统一承接 `navigationBarsPadding()`、顶边线 `AppStrokeTokens.current(Standard)`、壁纸玻璃/实底自动切换（复用 `LocalAppManagementGlassSignature` + `tokens.bottomBar` Scope）、以及统一水平内边距 `AppLayoutTokens.currentPageHorizontal()`。
- **边界**：4 个标准业务页直迁 `AppBottomActionBar`；阅读器菜单与分享预览浮层保留原有布局，仅对齐材质/描边/安全区 token。

---

## 4. 一次性 5-Wave 连续实施蓝图

| Wave | 核心内容 | 独立 Commit 目标 |
|---|---|---|
| **Wave 1** | 搭建全部新原语底座 + 更新 `docs/visual-design-system.md` + 在 `tools/check_ui_layout_tokens.py` 新增 4 项门禁规则（`RAW_M3_CHECKBOX`、`RAW_M3_RADIO`、`RAW_M3_ICON_BUTTON`、`RAW_M3_TEXT_FIELD`）及基线与单测 | 底座可编译 + 门禁单测通过 |
| **Wave 2** | 迁移 Category 1（23 个 `*Chip` + 13 个 `*Pill`/`*Badge` 文件）与 Category 3（9 个 `*Tab*`/`*Segment*` 文件） | 胶囊/徽标/Tab 全仓视觉统一 |
| **Wave 3** | 迁移 Category 2（24 个 `*Field` 文件，统一至 `AppTextField`；`AppDialogTextField`/`AppRuleTextField` 委托切换） | 所有表单输入框与搜索框彻底同源 |
| **Wave 4** | 迁移 Category 4（15 个 `Checkbox` + 3 个 `RadioButton` + 9 个 `IconButton` + 14 个 `*Empty*` + 31 个 `CircularProgressIndicator`） | 剩余 M3 裸基础控件与加载/空态清零 |
| **Wave 5** | 迁移 Category 5（4 个标准底栏 + 2 个阅读浮层 token 对齐）+ 清空新增 4 项门禁基线转 `--strict` 0 违规 + 全量验证 | 全部静态门禁、编译与单测全绿 |

---

## 5. 全量验收标准

1. `python3 tools/check_visual_tokens.py --strict` → 0 违规
2. `python3 tools/check_ui_layout_tokens.py --strict` → 0 违规（含新增 4 项 `RAW_M3_*` 规则）
3. `python3 tools/check_ui_component_governance.py` → 0 新增回归
4. `python3 tools/check_compose_theme_coverage.py` → 100%
5. `python3 -m unittest tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py` → PASS
6. `./gradlew :app:assembleAppDebug` 与 `./gradlew :app:testAppDebugUnitTest` → PASS
7. `git diff --name-only 4d36f7e06..HEAD` 确认未触碰 6 个冻结文件与 `.dsh/dsh-memory/`。
