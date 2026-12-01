# Legado-H 全面 UI 组件化收口方案（v4 · 评审后修订）

> **状态**：已修订，待开工（仅方案设计，未修改业务代码、未编译、未打包）
> **适用代码基线**：`main @ 49440670a`（3.5.1）、`app/src/main/java/io/legado/app/`、`tools/`
> **本版定位**：保留 v3 骨架与被验证过的实测数据；按评审意见调整 Wave 2 的取舍、原语交付时机与 `AppSurfaceState` 的所有权规则，并修正 5 处事实性偏差。

---

## 0. 修订记录

### 0.1 v1 → v2 → v3（历史，保留）

| # | v1 的说法 | v2 的修正 | 依据 |
| --- | --- | --- | --- |
| 1 | 手写存量表（8/36/52/28 等） | 存量表必须由脚本生成，手写数字只作交叉校验 | `check_ui_layout_tokens.py` 的基线本就是脚本产出；手写必漂 |
| 2 | `raw-m3-text-field` 匹配 `TextField(` | 改为按 **import** 精确匹配 `androidx.compose.material3.TextField` / `OutlinedTextField` | 业务侧 4 处 `BasicTextField`（AI 聊天、TOC 过滤、AI 面板）无法替换，子串匹配会永久违规 |
| 3 | `raw-dialog-without-frame` 匹配 `Dialog(` | 区分 `androidx.compose.ui.window.Dialog` 与 `android.app.Dialog` | `UrlOptionDialog` 是 `android.app.Dialog(context)`，用 `AppDialogFrame` 修不了 |
| 4 | 扫描范围仅 `ui/` | 扩到 `app/src/main/java`，但排除原语定义目录与 `lib/dialogs/` | `lib/prefs/IconListPreference` 继承 `BaseDialogFragment`；`help/AppFont.kt` 有真实 `alert(...)` |
| 5 | 未覆盖 View 侧 `AlertDialog.Builder` | 新增第四类存量 + 规则 `legacy-view-alert-dialog` | 业务侧 7 文件 / 9 处，既不在 `alert(...)` 也不在 `BaseDialogFragment` 清单 |
| 6 | `AppSheetFrame` 复用 `rememberAppDialogStyle()` 即得三态 | 先抽 `rememberAppSurfaceState()` + `AppSurfaceShell`，`AppDialogFrame` 与 `AppSheetFrame` 共用 | 三态判定在 `AppDialogFrame` 函数体内，`AppDialogStyle` 只有颜色 |
| 7 | 36 处 `TextField` 全换 `AppDialogTextField` | 拆三类：对话框内字段 / 列表页搜索（提升 `AppSearchField`）/ 特殊输入（保留 `BasicTextField` + 白名单） | 列表页搜索栏需要 leading icon 与不同高度 |
| 8 | Wave 2 按业务域分 3 批 | 按**难度**分 3 组 | 同一批里 76 行与 867 行混排，估时无法成立 |
| 9 | Wave 3 迁 30 个 XML 页面 | 降级为 on-touch：门禁只锁「新增 XML 页面」 | 无截图测试兜底，30 页重写收益只是视觉一致 |
| 10 | 验收矩阵 3 外观 × 亮/暗 | 补 eInk 与系统字号（1.3x），并加截图基线 | 1D 同时在删 `.height(...)`，大字截断是典型回归 |
| 11 | v2：`AppSurfaceState` 标 `@Immutable` 且未传裁剪参数 | v3：改 `@Stable`，透传 `corners`/`gravity`/宽高比并将回收收口在内部 | `ContentGlassBackdrop` 含 `Bitmap`/`Drawable` |
| 12 | v2：`AppSearchField` 直接改 public | v3：补默认 `palette` 与 `ImeAction.Search`/`onSearch` | 非管理页调用无需手造调色板 |
| 13 | v2：§4.4 试点写 `ReadAiSummaryPanel` 清 `:624` | v3：移除错位半句（`:624` 属 `ReadAiFloatingPanel`） | 实测 `ReadAiSummaryPanel` 共 622 行无 `AlertDialog.Builder` |

### 0.2 v3 → v4（本次评审修订）

| # | v3 的做法 | v4 的修正 | 依据 |
| --- | --- | --- | --- |
| 1 | Wave 2 全量迁移 28 个 XML 弹窗 + 121 处 `alert(...)` | 降级为**证据驱动 + on-touch**：门禁锁新增，旧弹窗只在其被功能改动触及时或命中缺陷清单时迁移。全量对齐的前置条件是**截图基线先落地**（§5） | 与 §6 同一纪律：无截图兜底的大批量重写，风险与收益不成比例；且全文未引用任何一条当前用户可见缺陷 |
| 2 | Wave 0 先造 `AppSheetFrame`（两形态 + 拖拽条 + 标题栏） | `AppSheetFrame` **延到 1D 试点 PR 内诞生**；Wave 0 只出 `rememberAppSurfaceState` / `AppSurfaceShell` 并把 `AppDialogFrame` 改为消费它 | 首个消费者在 1D；提前定义等于把未验证参数冻结进公共 API |
| 3 | `AppSurfaceState` 只声明 `@Stable` + 内部回收 | 改为普通 `@Stable class`（编译器消灭 `copy()`）、明确 `DisposableEffect(contentGlass)` 回收（非 `state` 也非 `Unit`），并将纯决策抽成 `resolveAppSurfaceDecision` 供免 Robolectric 单测 | `ContentGlassBackdrop` 含 `Bitmap`；普通 `class` 杜绝共享位图；key 为 `contentGlass` 才能在切主题换图与退场时都正确回收 |
| 4 | `AppSurfaceShell(state, shape, ...)` 双传圆角 | 去掉 `shape` 参数，形状由 `state.corners` 派生 | 两个圆角来源必然出现「背景 crop 与裁剪不一致」 |
| 5 | 适配器按 `showComposeConfirmDialog` / `showComposeChoiceListDialog` / `showComposeInputDialog` 使用 | 名称按实测更正为 `showComposeTextInputDialog`；并**补 `Context.showComposeConfirmDialog`**（Wave 0） | 适配器共有 10 个 Fragment 版，但 `Context` 版只有 `showComposeChoiceListDialog`；View/Widget 侧没有 Fragment 可调 |
| 6 | 基线「与 `ui_layout_baseline.json` 同构（规则→路径→计数）」 | 改为**命中级 key**（`path::RULE::snippet`），与现有工具真正同构；若坚持按文件计数，必须写明「接受更弱的语义」 | `ui_layout_baseline.json` 实测是扁平命中级集合；按文件计数挡不住「一处违规挪到另一行」 |
| 7 | 数字：`alert(...)` 126 处 / 73 文件；`AppDialogStyle:120` | 更正为 121 处（`ui/` 120 处 / 68 文件 + `help/AppFont.kt` 1 处）；`AppDialogStyle` 在 `AppComposeDialogs.kt:127` | 本轮 grep 实测 |
| 8 | 1A「4 个半迁移弹窗转正」当作最容易的一批 | 拆成 4 个 PR，按行数估时（471 / 840 / 993 / 1117 行） | `SpeakerGroupManageDialog` 1117 行不是「顺手」级 |
| 9 | 验收只有全局视觉矩阵 | 增加**每批外观对等清单**与新原语无障碍项（48dp / contentDescription / 焦点顺序） | 28 个弹窗靠人肉记忆对不齐；外壳定稿后 28 处继承，改起来是乘数成本 |

---

## 1. 现状基线与收口边界

### 1.1 已有底座（无需推倒重来）

`app/src/main/java/io/legado/app/ui/widget/compose/`：

- **主题覆盖率 100%**：`check_compose_theme_coverage.py` 实测 `137/137 (100%)`；`check_glass_governance.py` 通过。
- **设置页与弹窗已大量收口**：`ComposeSettingFragment` 19 个（`PreferenceFragment` 已零残留）、`ComposeDialogFragment` **53** 个、`AppManagementScaffold` **10 处调用** / `AppComposeTopBar` **17 处调用**；业务层已无裸 Material3 `Scaffold` / `TopAppBar` / `Card`（grep import 实测 0）。
- **核心原语已就位**：`LegadoMiuixComponents.kt`（按钮/开关/滑块/卡片/选项行）、`AppComposeDialogs.kt`（`AppDialogStyle:127` / `AppDialogFrame:225` / `AppDialogTextField:461` / `AppDialogSwitchRow` / `ComposeConfirmDialog`）、`AppSettingComponents.kt`、`AppPackageManageComponents.kt`、`RuleEditComposeComponents.kt`、`ComposeDialogAdapters.kt`。
- **弹窗适配器实况（10 个 Fragment 版）**：`showComposeConfirmDialog` / `showComposeActionListDialog` / `showComposeSingleChoiceDialog` / `showComposeChoiceListDialog` / `showComposeMultiChoiceDialog` / `showComposeTextInputDialog` / `showComposeTextFormDialog` / `showComposeTextFormDialogWithChecks` / `showComposeNumberPickerDialog` / `Context.showComposeChoiceListDialog`（**唯一 Context 版**）。
- **已有一套 View 侧底部抽屉基类**：`base/BaseBottomSheetDialogFragment`（玻璃/实底 + 圆角 + eInk 降级，3 个子类）。Compose 侧缺同构物——这是 `AppSheetFrame` 要补的位置，不是新造第三套材质口径。

### 1.2 存量量化基线

> 下表数字为本轮实测；**最终以 Wave 0 脚本重算为准**（见 §1.3）。「形态」列决定迁移难度，比行数更能预测工时。

| 类别 | 存量规模（实测） | 主要分布 |
| --- | ---: | --- |
| Compose 裸 `AlertDialog` | 2 文件 / 6 处 | `CoverHtmlActivity`(3)、`BookCharacterComposeScreens`(3) |
| Compose 裸 `ModalBottomSheet` | 1 文件 / 1 处 | `BookInfoComposeRoute`(1177) |
| Compose 裸 `Dialog(` | 8 文件 | 含 `UrlOptionDialog`（`android.app.Dialog`，**非** Compose 组合项） |
| **View 侧 `AlertDialog.Builder` / `MaterialAlertDialogBuilder`** | **9 文件 / 11 处**（业务侧 7 文件 / 9 处；`lib/dialogs/AndroidAlertBuilder.kt` 是 `alert(...)` DSL 实现本体须排除，`lib/permission/PermissionActivity.kt` 为权限理由框） | `AiContentConsent`(2)、`ReadRecordWidgetUi`(2)、`ReadRecordComponentConfigDialog`、`ReadAiFloatingPanel:624`、`ReaderLibraryCloudController`、`AdvancedTitleConfigDialog`、`ExploreFragment` |
| Compose 裸 `Button` / `TextButton` / `IconButton` | **4 / 8 / 7 文件**；调用 **4 / 40 / 12 处** | 裸 `Button` 量很小；`TextButton`/`IconButton` 已拍板进白名单 |
| Compose 裸 `Switch` / `Slider` | 3 / 3 文件 | `AiWorldBookManageScreen`、`SmartGroupRuleActivity`、`ReadAloudPlayerUi`、`ReadAloudSystemFloatingWindow` |
| Compose 裸 `OutlinedTextField` / `TextField` | **39 文件**（已排除 `ui/widget/compose/`、`ui/config/compose/`） | 对话框内 ~20、列表页搜索 ~7、特殊输入 4（`BasicTextField`） |
| 半迁移弹窗（`BaseDialogFragment` 套 `ComposeView`） | 4 文件，**471 / 840 / 993 / 1117 行** | `BgTextConfigDialog`、`HttpTtsEditDialog`、`SpeakEngineDialog`、`SpeakerGroupManageDialog` |
| 纯 XML `BaseDialogFragment` | **28 文件**（`BaseDialogFragment` 子类合计 32 = 28 + 4 半迁移） | 见 §5.1 |
| 旧 `alert(...)` DSL | **业务侧 121 处**（`ui/` 内 120 处 / 68 文件 + `help/AppFont.kt` 1 处）；另有 **19 处属 DSL 定义本体**（`lib/dialogs/AndroidDialogs.kt` 18、`IntegerInputDialog.kt` 1），规则必须排除 | `main` 最密集；定义本体在 `lib/dialogs/` |
| 大型手搓面板 | 4 个 | `ReadAloudPlayerUi`(2842)、`BookInfoComposeRoute`(2758)、`ReadAiFloatingPanel`(2031)、`ReadAloudSystemFloatingWindow`(1488)；各含 **2–3 处** `widget/compose` 引用 |
| 可迁纯 XML Activity / 永久豁免 | 30 / 17（待脚本核对） | 粗筛得 29 个无 `setContent` 的 Activity，与 30 差 1：多行类声明会漏计 |

### 1.3 基线必须由脚本生成（Wave 0 第一件产物）

手写基线有两个必然失败点：一是本表已出现过 3 处偏差（`ComposeDialogFragment` 52→53、`TextField` 36→39、`alert` 126→121）；二是门禁要拿这些数字写进 `ui_component_baseline.json`，错一位就会让某条规则首日即红或永久漏检。

做法：
- `tools/ui_component_baseline.json` 由 `check_ui_component_governance.py --write-baseline` 生成，**禁止手编**。
- **结构与 `ui_layout_baseline.json` 同构 = 扁平命中级 key**：`<相对路径>::<规则ID>::<命中片段>` 的集合。**不要**改成「规则 → 路径 → 计数」三层：按文件计数挡不住「删掉一处违规、同时在同文件另加一处」，命中级能挡住。
- 同一规则同一文件的多处命中各自成 key；命中片段取该行去空白后的稳定前缀（`ui_layout_baseline.json` 已有先例，照抄其取片段方式）。
- Activity 分类必须用能跨行的匹配（`class\s+\w+\s*(<[^>]*>)?\s*:\s*(VMBaseActivity|BaseActivity|...)`），否则多行声明会被漏计。

### 1.4 三层解耦红线（防「组件库胖化」）

1. **Token 层**：`LegadoComposeTheme`、`rememberResolvedThemeTokens()`、玻璃/CLEAR/实底三态语义。
2. **薄原语层（`widget/compose/`）**：只负责视觉外壳、交互状态、系统内边距（`imePadding` / `navigationBarsPadding`）与无障碍热区，**严禁持有 ViewModel、数据库实体、网络请求或业务枚举**。
3. **领域组合层（各业务包内）**：组装业务状态、动画与领域逻辑。

**新增硬约束（材质单一来源）**：本方案不新增任何材质参数与判定。表面态只能来自 `rememberAppSurfaceState()`，其内部只消费 `rememberResolvedThemeTokens()` / `GlassSurface` / `SurfaceStyles`，与 `BaseBottomSheetDialogFragment` 读同一来源。`ui-architecture-v4-plan.md` 与 `glass-appwide-adoption-plan.md` 仍是上游定义方。

---

## 2. 策略选择（保留 v1 结论）

| 方案 | 判定 |
| --- | --- |
| **A：棘轮门禁 + 薄壳原语 + 按波横切** | **主干采用**。第一周即可锁住新增手搓；单 PR 体积小 |
| B：按业务域垂直切穿 | 吸收其「迁完即删旧 XML」纪律，不作主节奏 |
| C：全站 Spec / Schema 驱动 | **否决**。`BookSourceEdit` 等异构页面塞不进 Spec，引擎本身会变成最大技术债 |

跨领域参照：ESLint / clippy 的**棘轮**、Radix 的 **Headless Primitive**、Strangler Fig 的**逐批绞杀**。

---

## 3. Wave 0：门禁 + 共享表面态 + 两块原语 + Context 适配器

Wave 0 体量最小、风险最低，必须在任何业务迁移前先合入。

### 3.1 组件治理棘轮门禁

新增 `tools/check_ui_component_governance.py` + `tools/ui_component_baseline.json`，架构照抄 `check_ui_layout_tokens.py`（`--baseline` / `--write-baseline` / `--strict`，已实测该 CLI 存在）。

**扫描范围**：`app/src/main/java`，排除 `ui/widget/compose/`、`ui/config/compose/`、`lib/dialogs/`（DSL 实现本体）；`lib/prefs/IconListPreference` 所在目录需显式纳入（它继承 `BaseDialogFragment`）。

| 规则 ID | 匹配方式 | 推荐替代 | 豁免 |
| --- | --- | --- | --- |
| `raw-alert-dialog` | **import 级**：`androidx.compose.material3.AlertDialog` + `AlertDialog(` | `ComposeConfirmDialog` / `AppDialogFrame` | 无 |
| `raw-modal-bottom-sheet` | `ModalBottomSheet(` | `AppBottomSheetFrame` | 无 |
| `raw-compose-dialog-without-frame` | `androidx.compose.ui.window.Dialog` 且 `Dialog(` 后固定窗口内（或同文件）未配 `AppDialogFrame`/`AppSheetFrame`（不写微型 Kotlin 括号解析器） | `AppDialogFrame` / `AppFloatingSheetFrame` | 全屏图片/媒体预览可单文件白名单注释 |
| `raw-android-dialog` | `android.app.Dialog` / `Dialog(context)` | 改 `ComposeDialogFragment`（**不是**包 `AppDialogFrame`） | 无 |
| `legacy-view-alert-dialog` | `AlertDialog.Builder` / `MaterialAlertDialogBuilder` | `showComposeConfirmDialog` | 基线棘轮 |
| `raw-m3-button` | import 级 `Button` / `FilledTonalButton` / `OutlinedButton` | `LegadoMiuixActionButton` | **`TextButton` / `IconButton` 白名单**（已拍板） |
| `raw-m3-switch` | import 级 `Switch` | `LegadoMiuixSwitch` / `AppDialogSwitchRow` | 无 |
| `raw-m3-slider` | import 级 `Slider` | `LegadoMiuixSlider` / `AppThemedStepperSlider` | 无 |
| `raw-m3-text-field` | import 级 `TextField` / `OutlinedTextField`（**不含** `BasicTextField`） | 见 §4.3 三分法 | `BasicTextField` 特殊输入 4 处白名单 |
| `legacy-base-dialog` | `: BaseDialogFragment(`（跨行匹配） | `ComposeDialogFragment` | 基线棘轮 |
| `legacy-alert-dsl` | `alert(` / `alert {`，来源 `io.legado.app.lib.dialogs` | `showComposeConfirmDialog` / `showComposeChoiceListDialog` | 基线棘轮 |
| `legacy-xml-activity` | 非 Compose Activity（跨行匹配基类，且无 `setContent`） | `AppManagementScaffold` | 仅 §6.3 的 17 个永久豁免 |

**门禁纪律**：
- 默认模式：任意规则在任意文件计数**只许持平或下降**；出现新违规命中直接失败。
- `--strict`：全仓清零后启用，删除基线文件。
- `--write-baseline` **必须与迁移改动在同一个 PR**，且 diff 需人工确认——基线文件是整表覆盖，单独跑一次会把别处新产生的上升一起洗掉。

### 3.2 抽 `rememberAppSurfaceState()` + `AppSurfaceShell`

v1 让 `AppSheetFrame` 复用 `rememberAppDialogStyle()`，核对后不可行：`AppDialogStyle`（`AppComposeDialogs.kt:127`）只有颜色、圆角、字体；三态判定在 `AppDialogFrame`（`:225`）函数体内，含 `glassEnabled`（`usesGlassSampling` + `GlassSurface.dialogGlassAllowed` + backdrop host）、`dialogClear`（`isClearMode` / `dialogClearAllowed` / `isCustomOverride`）、`contentGlass`（`buildContentGlassBackdrop` + 回收）、`dialogShadow` 四组逻辑，外加 `LocalMiuixContainerSurfaceColor` 注入。复制即漂移。

Wave 0 抽出：

```kotlin
internal enum class AppSurfaceMode { WALLPAPER_GLASS, CLEAR, CONTENT_GLASS, SOLID }

internal data class AppSurfaceDecision(
    val mode: AppSurfaceMode,
    val shadow: Dp,
)

/** 纯函数：只做三态与阴影决策，不依赖 Context/Bitmap，可免 Robolectric 单测 */
internal fun resolveAppSurfaceDecision(
    domain: AppSurfaceDomain,
    tokens: ResolvedThemeTokens,
    wallpaperGlassAllowed: Boolean,
    clearAllowed: Boolean,
    hasContentBackdropHost: Boolean,
): AppSurfaceDecision

/** 普通 class（非 data class）：从编译器层面消灭 copy()，避免共享同一张 Bitmap */
@Stable
class AppSurfaceState(
    val glassEnabled: Boolean,
    val clearOnly: Boolean,                   // CLEAR 档：透底不模糊
    val contentGlass: ContentGlassBackdrop?,  // 内容域弱玻璃（含 Bitmap/Drawable）
    val shadow: Dp,
    val surfaceColor: Color,                  // glass/contentGlass 时 = Color.Unspecified
    val style: AppDialogStyle,
    val corners: Int,
)

@Composable
fun rememberAppSurfaceState(
    domain: AppSurfaceDomain,
    corners: Int = SurfaceCorners.ALL,
    gravity: BackdropCropGravity = BackdropCropGravity.CENTER,
): AppSurfaceState

@Composable
fun AppSurfaceShell(state: AppSurfaceState, content: @Composable () -> Unit)
```

**所有权规则（写进 KDoc，不可省）**：
1. `AppSurfaceState` 拥有 `contentGlass.bitmap`，调用方只读，不得自行 recycle；
2. 在 `rememberAppSurfaceState` 内部使用 `DisposableEffect(contentGlass)` 回收（key 必须是 `contentGlass`，**既不能是 `state` 也不能是 `Unit`**）：`contentGlass` 包在 `remember(...)` 内，普通重组不会触发回收，而切主题/旋转产生新位图或组件退场时都会及时回收旧位图；
3. `AppSurfaceState` 使用普通 `@Stable class`（不提供 `copy()`），避免浅拷贝共享位图；
4. `AppSurfaceShell` 的形状由 `state.corners` 与 `state.style.panelRadius` 派生，**不再单独传 `shape`**——双传必然出现「背景 crop 与裁剪不一致」。

`gravity` 保留（对话框居中裁剪、贴底壳底部裁剪是两种真实形态）；`widthFraction` / `heightFraction` 本轮不加，等 1D 试点确有需要再补。

### 3.3 提升 `AppSearchField`（列表页搜索的正确落点）

`AppManagementScaffold.kt:432` 已有 `private fun AppManagementSearchField`（`BasicTextField` + 卡片壳 + 放大镜 + 提示文字），结构与列表页搜索栏一致。改为 public `AppSearchField`，补两处最小适配：

- `palette: AppManagementPalette = rememberAppManagementPalette()`（非管理页调用无需手造调色板）
- `onSearch: (() -> Unit)? = null`（配合 `ImeAction.Search` 与 `KeyboardActions(onSearch = ...)`）

涉及列表页（实测）：`LibrarySearchActivity`、`DiscoverySuiteManageActivity`、`FileManageScreen`、`BookSourceActivity`、`RelaySettingsActivity`、`CheckSourceConfig`。

### 3.4 `AppDialogTextField` 只补对话框需要的东西

现状（`AppComposeDialogs.kt:461`）：`value` / `label` / `minLines` / `maxLines` / `singleLine` / `readOnly` / `visualTransformation` / `keyboardOptions`。缺三项：

- `placeholder: String? = null`
- `trailingIcon: (@Composable () -> Unit)? = null`
- `keyboardActions: KeyboardActions = KeyboardActions.Default`

> 顺手清理：改动 `AppComposeDialogs.kt` 时，一并将文件内 `ComposeNumberPickerDialog` 残留的 1 处裸 `OutlinedTextField` 换成 `AppDialogTextField`。

**明确不承担**：列表页搜索栏、代码编辑器、AI 聊天输入。这三类留在 `BasicTextField` + 白名单（`TocComposeScreen`、`ReadAiFloatingPanel`、`AiChatScreen`、`AiChatActivity`）。

### 3.5 `AppSheetFrame`：不在 Wave 0，随 1D 试点落地

设计要点保留（供 1D 实现时对照），但**不在 Wave 0 提前造**：

- **只做**：① 消费 `AppSurfaceState`（不自算三态）；② 可选拖拽条与可选标题栏；③ `maxHeightFraction`（默认 0.88）、`imePadding()`、`navigationBarsPadding()`、遮罩与返回键；④ 贴底形态 `AppBottomSheetFrame` 优先。
- **本轮不做**：浮层形态 `AppFloatingSheetFrame`（等 `ReadAiFloatingPanel` 试点时再判断是否需要）、分页 Tab、播放控制条、列表虚拟化、任何业务状态。
- **性能约束**：面板本身已自绘背景/玻璃，包壳后不得双层采样；1D 验收必须采首帧与滑动帧耗时（§4.4）。
- 参照物：`LegadoMiuixFloatingPanel`（`LegadoMiuixComponents.kt:679`）是固定 `304.dp` 的锚点小面板，不能承载底部抽屉。

### 3.6 补 `Context.showComposeConfirmDialog`

适配器 10 个里只有 `Context.showComposeChoiceListDialog`（`ComposeDialogAdapters.kt:126`）一个 Context 版。1B-3 的 9 处 View 侧 `AlertDialog.Builder` 大多在 View / Widget / Controller 里（`ReadRecordWidgetUi`、`ReadAiFloatingPanel:624`、`ReaderLibraryCloudController`），没有 Fragment 可调；Wave 2D–2F 同样会遇到。

Wave 0 补一个 `fun Context.showComposeConfirmDialog(...)`，shape 与 Fragment 版一致。**不补**其余 Context 版（清单/输入框在 View 侧暂无需求），避免为假想调用面扩 API。

---

## 4. Wave 1：清零 Compose 内部手搓

**目标**：已迁入 Compose 的页面与弹窗 100% 收口到统一原语，玻璃/实底、暗色、字号、热区零割裂。

### 4.1 Batch 1A：4 个半迁移弹窗转正（拆 4 个 PR）

`BgTextConfigDialog`(471) / `HttpTtsEditDialog`(840) / `SpeakEngineDialog`(993) / `SpeakerGroupManageDialog`(1117)：`BaseDialogFragment` + `ComposeView` → 直接继承 `ComposeDialogFragment`，并清掉文件内裸 `Dialog` / 裸 `Button` / 裸 `OutlinedTextField`。

**按行数分 4 个独立 PR，从最小开始**；每个 PR 都要过「对话框尺寸 / 返回键 / IME / 三态外观」四项检查（§7.2）。不要当成一批「顺手」改动。

### 4.2 Batch 1B：清零裸原语

| 子批 | 内容 |
| --- | --- |
| 1B-1 | 裸 `AlertDialog` 2 文件 6 处 → `ComposeConfirmDialog` / `AppDialogFrame` |
| 1B-2 | 裸 Compose `Dialog` 7 文件 → `AppDialogFrame`；`UrlOptionDialog`（`android.app.Dialog`，55 行）单列，改为 `ComposeDialogFragment`，调用方从 `Context` 改为 `Fragment` 承载 |
| 1B-3 | **View 侧 `AlertDialog.Builder` 业务侧 9 处** → `Context.showComposeConfirmDialog`；`AdvancedTitleConfigDialog:332` 用 `setView(container)`，需连自定义视图一起搬；`lib/permission/PermissionActivity` 单独决策（权限框常需系统语义，可豁免） |
| 1B-4 | 裸 `Button` 4 处 → `LegadoMiuixActionButton`；裸 `Switch`/`Slider` 各 3 文件 → `LegadoMiuixSwitch` / `LegadoMiuixSlider` |

### 4.3 Batch 1C：输入框三分法

| 子批 | 范围 | 目标 |
| --- | --- | --- |
| 1C-1 | 对话框内字段（`UnifiedPackageEditorDialogs`(6)、`BookshelfTagManageScreen`(3)、`AiWorldBookManageScreen`(2)、`AiProviderEditScreen`(2) 等 ~20 处） | `AppDialogTextField` |
| 1C-2 | 列表页搜索 ~7 处 | 先提升 `AppSearchField`（§3.3），再替换 |
| 1C-3 | 特殊输入 4 处（`TocComposeScreen`、`ReadAiFloatingPanel`、`AiChatScreen`、`AiChatActivity`） | 保留 `BasicTextField`，写入白名单 |

**重点验证**：IME 顶起、多行滚动、`keyboardActions` 搜索触发、焦点自动请求。

### 4.4 Batch 1D：面板换壳——先试点一个，再决定其余

4 个面板（2842 / 2758 / 2031 / 1488 行）本来就自绘背景/玻璃，再包一层有双重采样风险。

1. **先在 `ReadAiSummaryPanel`（622 行，最小）试点**：最外层换 `AppBottomSheetFrame`（`AppSheetFrame` 在此 PR 内新增，§3.5），并把固定 `.height(...)` 改 `heightIn(min = ...)`。注：`AlertDialog.Builder` 在 `ReadAiFloatingPanel.kt:624`，已归入 1B-3。
2. 采集首帧耗时、滑动帧耗时、内存峰值，与试点前对比；**劣化 > 5% 则放弃包壳**，改为只做原语替换。
3. 达标后再按 `ReadAiFloatingPanel` → `ReadAloudPlayerUi` → `ReadAloudSystemFloatingWindow` → `BookInfoComposeRoute` 逐个推进，每个独立 PR；浮层形态此时再评估。

**Wave 1 退出标准**：`raw-*` 与 `legacy-view-alert-dialog` 在 Wave 1 涉及范围内归零；`ui_component_baseline.json` 同 PR 收紧。

---

## 5. Wave 2：改为「证据驱动 + on-touch」

### 5.1 为什么改（与 §6 同一纪律）

v3 把 28 个 XML 弹窗 + 121 处 `alert(...)` 排成多批迁移，但 §6 用来否决 30 个 XML 页面的理由完全适用：无截图兜底、焦点/IME/返回键/eInk/暗色全要重验，且全文未引用任何一条当前用户可见缺陷。用户能直接感知的差别恰好在这里——「确认删除？」这类弹窗是全 App 最高频的交互之一。

### 5.2 新规则

1. **门禁锁新增**：`legacy-base-dialog` / `legacy-alert-dsl` / `legacy-view-alert-dialog` 三条规则继续棘轮，任何**新增**命中直接失败。
2. **旧弹窗 on-touch**：只在这些弹窗被功能改动 / 缺陷修复触及时顺手迁移，迁完即删对应 `res/layout/dialog_*.xml` 与孤立 Adapter。
3. **缺陷清单优先**：出现下列任一症状的弹窗，不等 on-touch，直接排期迁移——eInk 下不降级/发灰、暗色下玻璃透底变成实黑、CLEAR 档错位、1.3x 字号截断、键盘顶起遮挡输入。
4. **全量对齐的前置条件**：若要一次性清零 121 处 `alert(...)`，必须先落地截图基线（Roborazzi / Paparazzi，仓库已有 Robolectric 基础）并至少覆盖 6 个高频弹窗；否则不做全量。

### 5.3 待迁清单（on-touch 时按此表就近处理）

**易（无 Adapter、无 RecyclerView）——11 个**

| 文件 | 行数 | 备注 |
| --- | ---: | --- |
| `widget/dialog/CodeDialog` | 76 | 语法高亮内核保留 |
| `rss/favorites/RssFavoritesDialog` | 84 | |
| `code/config/ChangeThemeDialog` | 105 | 9 处 `AppConfig`，**触发 settings 门禁** |
| `code/config/SettingsDialog` | 111 | 用构造参数传 context/callback，迁移时须改 `arguments` |
| `association/OpenUrlConfirmDialog` | 140 | |
| `main/homepage/HomepageModuleEditDialog` | 154 | |
| `association/VerificationCodeDialog` | 165 | |
| `main/ai/AiImagePreviewDialog` | 173 | 手势缩放内核保留 |
| `book/read/ContentEditDialog` | 177 | |
| `association/AddToBookshelfDialog` | 180 | |
| `book/toc/rule/TxtTocRuleEditDialog` | 184 | |

**中（有列表/搜索/适配器）——11 个**

| 文件 | 行数 | Adapter | 备注 |
| --- | ---: | ---: | --- |
| `rss/article/ReadRecordDialog` | 112 | 5 | 2 处 RecyclerView |
| `book/changecover/ChangeCoverDialog` | 124 | 2 | |
| `book/import/remote/ServersDialog` | 171 | 4 | 3 处 `AppConfig` |
| `widget/keyboard/KeyboardAssistsConfig` | 213 | 4 | 4 处 `AppConfig`，**触发 settings 门禁** |
| `dict/DictDialog` | 219 | 0 | 词典查询 + 多词典切换 |
| `book/read/config/ReadAloudDialog` | 232 | 0 | 10 处 `AppConfig` |
| `book/read/ReadSelectionImageDialog` | 248 | 0 | 图片手势 |
| `widget/dialog/PhotoDialog` | 259 | 3 | 图片手势 + 7 处 RecyclerView |
| `book/cache/CacheChapterDialog` | 269 | 2 | `SearchView` + `activityViewModels`，搜索与缓存状态分属两侧 |
| `book/read/SelectionSearchEngineManageDialog` | 280 | 3 | 6 处 RecyclerView |
| `book/toc/rule/TxtTocRuleDialog` | 335 | 4 | 规则列表 + 编辑入口 |

**难（异步 IO / 动态表单 / 预览渲染）——6 个（逐个评审）**

| 文件 | 行数 | 难点 |
| --- | ---: | --- |
| `font/FontSelectDialog` | 279 | 字体预览渲染、5 处 `AppConfig` |
| `file/FilePickerDialog` | 315 | 13 处 Adapter、权限申请、异步目录加载、面包屑 |
| `book/changesource/ChangeChapterSourceDialog` | 456 | 23 处 Adapter 引用，全表最高 |
| `book/read/config/IllustrationEditDialog` | 452 | 7 处 Adapter、图片编辑 |
| `book/changesource/ChangeBookSourceDialog` | 519 | 6 Adapter / 5 RecyclerView / 15 `AppConfig` |
| `login/SourceLoginDialog` | 867 | 6 处 Adapter、动态表单生成、验证码流程 |

> 3 组 = 28，与 §1.2 一致。迁移一项就在表内划掉。

### 5.4 `alert(...)` 覆盖顺序（on-touch 时按域就近处理）

| 域 | 说明 |
| --- | --- |
| `main/` | 高频：删书、分组、清缓存、导入确认 |
| `book/read/`、`book/info/`、`book/changesource/`、`book/manage/` | 阅读器内确认、换源确认 |
| `config/`、`rss/`、`book/cache/`、`book/character/`、`book/import/`、`file/` | 设置重置、备份/恢复确认 |
| 长尾域 + `help/AppFont.kt:303` | 收尾 |

---

## 6. Wave 3：XML 页面——保持 on-touch

### 6.1 为什么不排期

30 个页面能正常工作，重写的主要收益是「视觉一致」；代价是 ViewBinding、RecyclerView 滚动位置、搜索状态、Adapter 全部重验，而仓库没有截图测试兜住这类回归。

### 6.2 两条规则

1. **门禁锁增量**：`legacy-xml-activity` 只拦**新增**文件；新页面必须 Compose。
2. **旧页面 on-touch**：有功能需求/缺陷修复时顺手迁，迁完即删旧 XML。

若要跑通一次完整链路，只做轻量组 4 个页面（`CoverCollectionDetailActivity` 134 / `EpubLoadingTemplatePreviewActivity` 71 / `ReaderAssetPreviewActivity` 83 / `AboutActivity` 88），不再扩展。

### 6.3 17 个永久豁免（门禁白名单）

- **渲染/媒体内核（7）**：`ReadBookActivity`、`BaseReadBookActivity`、`ReadMangaActivity`、`VideoPlayerActivity`、`AudioPlayActivity`、`WebViewActivity`、`ReadRssActivity`
- **专用原生控件（3）**：`ImageCropActivity`、`QrCodeActivity`、`CodeEditActivity`
- **启动/协议/跳板（7）**：`WelcomeActivity`、`FileAssociationActivity`、`OnLineImportActivity`、`OpenUrlConfirmActivity`、`VerificationCodeActivity`、`SourceLoginActivity`、`HandleFileActivity`

> 其上弹出的弹窗/菜单仍走 Compose 原语。

---

## 7. 风险防线与验收

### 7.1 风险

| 风险 | 防线 |
| --- | --- |
| 原语膨胀成 God Component | 参数 > 8 个或出现业务实体依赖即打回，改插槽 |
| **表面态位图被提前回收或泄漏** | §3.2 约束：普通 `@Stable class`（无 `copy()`）、只读、`DisposableEffect(contentGlass)` 回收 |
| 焦点/键盘回归 | 1C 与 1A/2A 真机回归「横竖屏 + 键盘弹起 + 返回键 + 三态切换」 |
| 面板包壳双重采样 | 1D 先单面板试点并采帧耗时，劣化 > 5% 放弃包壳 |
| 双轨僵尸代码 | 每批 PR 检查项：删旧 XML + 删孤立 Adapter + 收紧基线 |
| 基线被一次全量重写洗掉 | `--write-baseline` 与迁移同 PR，diff 人工确认；基线用命中级 key 而非文件计数 |
| 三套材质口径并存 | 表面态只走 `rememberAppSurfaceState()`，不新增材质参数（§1.4） |
| **on-touch 变成「永不迁移」** | 缺陷清单（§5.2-3）是硬触发；每个版本检查一次清单是否仍为空 |

### 7.2 验收矩阵

1. **静态门禁全绿**：`check_compose_theme_coverage.py` / `check_glass_governance.py` / `check_ui_layout_tokens.py` / `check_ui_component_governance.py` / `check_night_key_pairs.py`（夜间/eInk 键对）/ `check_settings_mapping.py`（涉及 `ChangeThemeDialog`、`SettingsDialog`、`KeyboardAssistsConfig`、`ReadAloudDialog` 等改 `AppConfig`/`PreferKey` 的文件）/ `check_r58_resources.py`（删 XML 后）。
2. **视觉矩阵**：3 外观（实底/玻璃/CLEAR）× 亮/暗 × (常规字号 / 1.3x) × (非 eInk / eInk)。
3. **每批外观对等清单**（新增）：每个迁移批次交一张勾选表——三态 × 暗色 × eInk × 1.3 字号，逐项标注「与迁移前一致 / 有意改进 / 待确认」。没有这张表不算完成。
4. **新原语无障碍**（新增）：`AppSurfaceShell` / `AppSheetFrame` / `AppSearchField` / `AppDialogTextField` 的 `contentDescription`、触摸目标 ≥48dp、TalkBack 焦点顺序；外壳一旦定稿会被后续 28 处继承。
5. **截图基线**：至少 6 页（书架、发现、书籍详情、听书面板、换源弹窗、设置）建人工基线；**全量 Wave 2 的前置条件是接上 Roborazzi/Paparazzi**（仓库已有 Robolectric 基础）。
6. **编译**：`./gradlew compileAppDebugKotlin`（不必每批出包）。
7. **提交粒度**：按 Batch/PR 独立提交，任意单批可无痛回滚。

---

## 8. 落地顺序

| 步骤 | 内容 | 依赖 / 说明 |
| --- | --- | --- |
| 0 | 按 §3.1 终版规则写 `check_ui_component_governance.py`（import 级、排除原语与 `lib/dialogs/`、Activity 跨行匹配、`legacy-view-alert-dialog`、按钮白名单），`--write-baseline` 生成真实基线；**同 PR 补 `Context.showComposeConfirmDialog`（§3.6）** | 无 |
| 1 | 抽 `rememberAppSurfaceState` / `AppSurfaceShell` + 纯函数 `resolveAppSurfaceDecision`；`AppDialogFrame` 改为消费它；提升 `AppSearchField`；`AppDialogTextField` 补三参 | 无（与步骤 0 并行） |
| 2 | 1B（裸原语）→ 1C-1（对话框字段） | 步骤 0、1 |
| 3 | 1A：4 个半迁移弹窗，**4 个 PR**，按行数从小到大 | 步骤 2 |
| 4 | 1D：`ReadAiSummaryPanel` 试点（`AppSheetFrame` 在此新增）+ 性能数据；达标后再逐个推进其余大面板 | 步骤 2 |
| 5 | 1C-2：列表页搜索（`AppSearchField` 就位后） | 步骤 1 |
| 6 | Wave 2：on-touch + 缺陷清单驱动；全量清零前置 = 截图基线 | 步骤 2 |
| 7 | Wave 3：靠步骤 0 门禁锁「新增 XML 页面」；旧页 on-touch | 步骤 0 |

**若只能做三件事**：步骤 0（门禁 + Context confirm）、步骤 1（表面态 + 搜索框 + 输入框三参）、步骤 4（单面板试点 + 性能数据）。其余都建立在这三步之上。

---

## 9. 已拍板决策

1. **Wave 3 降级为 on-touch**：门禁只锁「禁止新增 XML 页面」，现有 30 个可迁旧页仅在有功能需求或缺陷修复时顺手迁移（v3 已定）。
2. **`TextButton` / `IconButton` 进白名单**：`raw-m3-button` 仅拦截 `Button` / `FilledTonalButton` / `OutlinedButton`（v3 已定）。
3. **Wave 2 降级为证据驱动 + on-touch**（v4 新定）：不再为「视觉一致」批量重写 28 个 XML 弹窗与 121 处 `alert(...)`；全量对齐的前置条件是截图基线（§5.2）。
4. **`AppSheetFrame` 随 1D 试点落地**（v4 新定）：Wave 0 不提前定义公共 API；只做贴底形态，浮层形态等真实需求。
5. **表面态单一所有权**（v4 新定）：state 拥有位图、只读、禁止 copy；形状由 `state.corners` 派生。
6. **基线用命中级 key**（v4 新定）：与 `ui_layout_baseline.json` 同构，不用文件计数。
