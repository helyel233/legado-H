# legado-H 统一视觉设计规范（唯一权威真源）

> **生效范围**：全仓 Jetpack Compose 界面（含 `app/src/main/java/io/legado/app/ui/widget/compose/` 共享组件底座）及 View 桥接层。  
> **运行期真源**：`ResolvedThemeTokens`（`app/src/main/java/io/legado/app/lib/theme/ResolvedThemeTokens.kt`）、`LegadoComposeTheme`（`LegadoComposeTheme.kt`）、`AppUiTokens.kt`、`ComposeUiCorner.kt`。  
> **阅读器正文边界**：书籍正文排版与字号由 `ReadBookConfig` / `TextChapterLayout` 独立管理，不受本规范 UI 排版阶梯影响。

---

## 1. 排版阶梯（`AppTypography` / `MaterialTheme.typography` 映射表）

全仓 UI 文本统一经 `MaterialTheme.typography.*`（由 `LegadoComposeTheme` 通过 `AppTypography.create(bodyFamily, titleFamily)` 注入）取字号、行高与字体族。标题字体族（`titleFamily`）用于 `display*` / `headline*` / `titleLarge`，正文字体族（`bodyFamily`）用于其余槽位。

所有核心档位均满足 **行高安全余量 `lineHeight >= 1.25 × fontSize`**，防止自定义字体与系统放大字号（`1.3x` / `1.5x`）叠加时纵向裁切。

| Typography 槽位 | `fontSize` | `lineHeight` | 字体族 | 适用场景 | 收编旧手写字号 |
|---|---|---|---|---|---|
| `labelSmall` | `11.sp` | `15.sp` | `bodyFamily` | 微标、Badge、次级角标、密集芯片 | `10` / `10.5` / `11` / `11.5.sp` |
| `bodySmall` | `12.sp` | `17.sp` | `bodyFamily` | 辅助说明、时间戳、次级摘要 | `12` / `12.5.sp` |
| `labelMedium` | `13.sp` | `18.sp` | `bodyFamily` | 紧凑列表副标题、胶囊文案、按钮标签 | `13` / `13.5.sp` |
| `bodyMedium` | `14.sp` | `20.sp` | `bodyFamily` | 默认正文、列表主文案、设置项副内容 | `14.sp` |
| `titleSmall` | `15.sp` | `21.sp` | `bodyFamily` | 卡片主标题、分区小标题、输入框文本 | `15.sp` |
| `titleMedium` | `16.sp` | `22.sp` | `bodyFamily` | 二级页区块标题、弹窗标题 | `16` / `17.sp` |
| `titleLarge` | `18.sp` | `24.sp` | `titleFamily` | 顶栏标题、Hero 卡主标题 | `18` / `19.sp` |
| `headlineSmall` | `20.sp` | `27.sp` | `titleFamily` | 大数字指标、专题页头 | `20` / `22.sp` |
| `headlineMedium` | `24.sp` | `32.sp` | `titleFamily` | 概览大数值、空状态主标题 | `24` / `28.sp` |

扩展槽位（保持 M3 完整性与 `>= 1.25x` 行高余量）：
- `labelLarge`: `14.sp` / `19.sp` (`bodyFamily`)
- `bodyLarge`: `15.sp` / `21.sp` (`bodyFamily`)
- `headlineLarge`: `28.sp` / `36.sp` (`titleFamily`)
- `displaySmall`: `28.sp` / `36.sp` (`titleFamily`)
- `displayMedium`: `32.sp` / `40.sp` (`titleFamily`)
- `displayLarge`: `36.sp` / `44.sp` (`titleFamily`)

迁移原则：保留调用点原有的 `fontWeight`、`color`、`maxLines`、`overflow`、`textAlign`，仅替换字号来源为 `style = MaterialTheme.typography.<slot>`（或 `.copy(...)`）。

---

## 2. 圆角语义契约

所有 `>= 6.dp` 的交互与容器圆角必须随主题圆角配置联动，禁止在业务层或共享底座手写固定圆角。

| 组件角色 | 标准写法 | 对应来源 | 禁止写法 |
|---|---|---|---|
| 容器 / 卡片 / 弹窗 / 底部面板 / 区块 | `MaterialTheme.shapes.medium` 或 `context.composePanelShape()` | `tokens.corners.panelRadiusDp` / `UiCorner.panelRadius` | `RoundedCornerShape(10/12/14/16.dp)` |
| 按钮 / 输入框 / 芯片 / 小操作块 | `MaterialTheme.shapes.small` 或 `context.composeActionShape()` | `tokens.corners.actionRadiusDp` / `UiCorner.actionRadius` | `RoundedCornerShape(6/8/10.dp)` |
| 全圆胶囊 / 圆形徽标 / 头像 | `CircleShape` | Compose 标准 `CircleShape` | `RoundedCornerShape(999.dp)` |
| 固定微圆角（`<= 4.dp`） | `RoundedCornerShape(2.dp)` / `RoundedCornerShape(4.dp)` | 封面缩略图、进度条轨道、色块样本 | 不受门禁拦截 |

---

## 3. 颜色与材质契约

1. **唯一真源（R2）**：颜色、圆角、材质、玻璃与 E-Ink 参数只允许来自 `ResolvedThemeTokens`、`GlassMaterialPreset`、`UiCorner`、`AppUiTokens`。
2. **禁止业务硬编码色值**：严禁在业务页面与 `ui/widget/compose/` 手写 `Color(0x...)` 或 `0xXXXXXXXX.toInt()` 业务色值，严禁按 `AppConfig.isNightTheme` 在业务层自建颜色分支表。
3. **标准取色路径**：
   - Compose 页面统一读取 `LocalLegadoTokens.current`、`MaterialTheme.colorScheme`、`AppSurfaceShell`。
   - 危险操作 / 错误状态统一走 `MaterialTheme.colorScheme.error`（映射自 `tokens.colors.dangerArgb`）；深色底对比度不足时允许与浅色按比例混色兜底。
   - 保持 `ThemeTokenColors` 精简，不新增单页专属分类色字段（如 `warningArgb` / `infoArgb`）。
4. **光学玻璃与暗黑质感（Wave 1）**：命中液态/毛玻璃的卡片、弹窗壳与底部操作条统一经 `OpticalGlassPolicy` / `Modifier.opticalGlassRim(...)` / `Modifier.tonalSurfaceSheen(...)` / `Modifier.progressiveEdgeFade(...)` 绘制顶边高光与暗黑微高光；`GlassSurfaceCard` 在命中高光描边时自动置零底层 `GlassPanel` 描边避免双边框。
5. **E-Ink 红线**：当 `env.isEInk == true` 时强制 `0ms` / `snap()` 动画（`tokens.transitionDurationMs(...) == 0`、`AppSpringTokens` 零弹簧回弹）、`GlassMaterialPreset.SOLID` 实底（`alpha == 1f`）、零光学玻璃高光/微高光/骨架脉冲、高对比实线边框（`>= AppStrokeTokens.Standard`），禁止引入半透明遮罩、呼吸动效或非零颜色过渡。

---

## 4. 间距与密度契约

1. **动态密度入口**：`LegadoComposeTheme` 已通过 `LocalLayoutTokens` 注入 `ResolvedLayoutTokens`（按主题 `@layout densityScale` 在 `[0.8f, 1.3f]` 区间钳位缩放）。
   - Compose 页面骨架间距（页面外边距、卡片间距、分区间距、卡片内边距）统一使用 `AppLayoutTokens.currentPageHorizontal()`、`currentCardGap()`、`currentSectionGap()`、`currentCardPaddingHorizontal()`、`currentCardPaddingVertical()`、`currentPageContentPadding()`、`currentDetailHorizontal()`。
   - 控件内部微距（`4~8.dp`）保持静态不变；保留静态常量 `AppLayoutTokens.PageHorizontal` 等以兼容非 Compose 场景。
2. **大字号防裁切**：
   - 行高与控件最小高度遵守 `AppLayoutTokens.RowMinHeight`（`56.dp`）、`ControlHeightCompact`（`32.dp`）、`ControlHeightRegular`（`44.dp`）、`ControlHeightProminent`（`48.dp`）。
   - 含文字的交互控件必须使用 `.heightIn(min = ...)` 或 `.defaultMinSize(minHeight = ...)`，严禁改回固定 `.height(...)`，保持 `tools/check_ui_layout_tokens.py` 0 违规。

## 4.1 描边三档契约（`AppStrokeTokens`）

所有 Compose 描边宽度（`BorderStroke` / `Modifier.border`）统一取自 `AppStrokeTokens`（`AppUiTokens.kt`），禁止在业务层手写非零 dp 描边字面量：

| 档位 | 值 | 适用场景 | 收编旧写法 |
|---|---|---|---|
| `AppStrokeTokens.Hairline` | `0.5.dp` | 分割线、次级微描边（E-Ink 下经 `resolve()`/`current()` 抬升至 `Standard`） | `0.5.dp` / `0.6.dp` |
| `AppStrokeTokens.Standard` | `1.dp` | 卡片、输入框、弹窗、顶底栏标准描边 | `0.75.dp` / `0.8.dp` / `1.dp` |
| `AppStrokeTokens.Emphasis` | `1.5.dp` | 选中态、焦点态、强强调边框 | `1.2.dp` / `1.5.dp` / `2.dp` |

E-Ink 模式下调用 `AppStrokeTokens.resolve(tier, isEInk)` 或 `AppStrokeTokens.current(tier)`，确保描边宽度 `>= Standard`。

---

## 5. 通用页面模板与共享组件唯一选型表

| 界面角色 | 唯一目标组件 | 说明 |
|---|---|---|
| 顶栏 | `AppComposeTopBar` | 二级管理页与独立工具页统一使用；主壳 Tab、播放器浮层与 WebView 壳保留 View `TitleBar` 并对齐高度/字号/描边 |
| 搜索框 | `AppSearchField` | 单行列表/页面搜索统一复用；表单输入统一走 `AppTextField` |
| 表单输入框 | `AppTextField` | 基于 `LegadoMiuixCard` + `BasicTextField`（与 `AppSearchField` 同源），支持 `String`/`TextFieldValue`、可选清除按钮与校验文案；`AppDialogTextField` / `AppRuleTextField` 为兼容薄委托 |
| 卡片 | `LegadoMiuixCard` | 统一标准圆角、`outline` 描边与内边距 |
| 按钮 | `LegadoMiuixActionButton` | 统一主/次/危险/强调描边按钮语义，禁止业务层直用 M3 `Button`/`TextButton`/`OutlinedButton`/`FilledTonalButton` |
| 图标按钮 | `AppManagementIconAction` | 统一触控尺寸、`enabled` 与禁用淡化语义，禁止业务层直用 M3 `IconButton` |
| 复选/单选 | `LegadoMiuixCheckbox` / `LegadoMiuixRadioButton` | 轻量自绘原语，共享 `LegadoMiuixPalette`、`AppStrokeTokens` 与 `AppMotionTokens`（E-Ink 0ms），禁止业务层直用 M3 `Checkbox`/`RadioButton` |
| 选择胶囊 / 徽标 | `AppChoiceChip` / `AppStatusBadge` | 可点击胶囊固定 `actionRadius`，只读徽标固定 `CircleShape`（支持 `Neutral`/`Accent`/`Danger`） |
| 分段 / Tab 栏 | `AppSegmentedTabBar` | 支持 `EqualWidth`（等宽分段）与 `Scrollable`（横向滚动）两态，动效兜底 E-Ink 0ms；`AppRuleTabRow` 为兼容薄委托 |
| 底部操作条 | `AppBottomActionBar` | 统一安全区 `navigationBarsPadding()`、顶边线 `AppStrokeTokens.Standard`、壁纸玻璃/实底自动切换与水平留白 |
| 弹窗 | `AppDialogFrame` | 居中模态窗口统一走 `AppDialogFrame`，禁止业务层直用裸 `AlertDialog(`/`Dialog(` |
| 底部抽屉 | `AppBottomSheetFrame` | 贴底面板与轻预览抽屉统一走 `AppBottomSheetFrame` |
| 空态 / 加载 / 骨架 | `ListStatePlaceholder` / `ListLoadingIndicator` / `AppSkeletonBox`（`AppBookRowSkeletonList` / `AppBookGridSkeletonRow`） | 空态支持 `compact = true`；加载指示支持 `AppLoadingSize.Small/Medium`；列表/宫格骨架共享单实例呼吸脉冲，E-Ink 下静态实线框 |
| 弹簧动效与触感反馈 | `AppSpringTokens` / `Modifier.tactilePressScale` / `rememberSemanticHaptic`（`AppHapticType`） | 三档弹簧（`Snappy`/`Expressive`/`Gentle`）与四档语义触觉（`Tick`/`Tap`/`Confirm`/`Threshold`），统一遵守 `LocalReducedMotion` 与 E-Ink `snap()` 零动效 |
| 书脊工艺与书架焦点 | `Modifier.bookSpineRealismOverlay` / `BookshelfHeroSpotlightCard` | 零位图解码的书脊高光折痕与封面微进度轨；书架顶部在读焦点 Hero 卡支持配置开关 |
| 阅读统计概览与书摘模板 | `ReadRecordBentoDashboard` / `ShareNoteTemplateManager.builtinTemplates` | 非对称两列 Bento 仪表盘（7 日柱状趋势 + 连续阅读 + 日均时长，零 DB 改动）；内置 4 套离线出版物级书摘模板（邮票/杂志衬线/活版纸笺/封面氛围） |

1. **列表页**：`AppManagementScaffold` / `AppSurfaceShell` 外壳 + `AppLayoutTokens.currentPageContentPadding()` + `Arrangement.spacedBy(AppLayoutTokens.currentCardGap())` + `LegadoMiuixCard` + `titleSmall`/`bodySmall` 双行信息结构。
2. **设置页**：`AppSettingSection` 分区标题（`labelMedium` / `titleSmall`）+ `LegadoMiuixCard` / `MaterialTheme.shapes.medium` + `AppLayoutTokens.RowMinHeight` 最小行高 + `bodyMedium` 主标题与 `bodySmall` 说明。
3. **Hero 概览页**：顶部 Hero 卡片（`MaterialTheme.shapes.medium`、`titleLarge` 标题、`headlineSmall`/`headlineMedium` 关键指标）+ 分区卡片流（`AppLayoutTokens.currentSectionGap()`）。
4. **弹窗 / 底部面板**：统一通过 `AppDialogFrame` / `AppBottomSheetFrame` 承载，`titleMedium`/`titleLarge` 标题、`bodyMedium` 内容、`LegadoMiuixActionButton` 操作按钮与 `AppDialogTextField` 输入框。

---

## 6. 白名单与豁免规范

### 6.1 行内豁免语法

仅当代码处于合法语义豁免场景时，允许在对应行**同行或上一行**标注显式注释（原因不能为空）：

```kotlin
// visual-token-ignore: <原因>
// ui-token-ignore: <原因>
```

合法原因口径：
- `preview-canvas`：字体、壁纸、排版等真实微缩预览画布的演示字号/色块/描边或全屏交互预览浮层
- `preview-mockup`：外观工作室中用于展示固定圆角/描边示意的微缩模型
- `fixed-decoration`：固定尺寸装饰性元素（不含可缩放文本）
- `semantic-log-level`：调试日志级别（V/D/I/W/E）语义色
- `regex-highlight`：正则调试命中高亮语义色
- `semantic-role-type`：听书角色分类色（未绑定警告琥珀、心理活动紫等非全局错误色）
- `crop-overlay`：图片裁切暗色半透明遮罩层

严禁使用其他自定义关键字（如 `visual-token-exempt`、`ui-token-exempt`），严禁对业务页面批量豁免。

### 6.2 内建颜色白名单文件（仅豁免 `HARDCODED_COLOR`，仍受字号与圆角门禁约束）

1. `app/src/main/java/io/legado/app/ui/config/ColorPaletteHelper.kt`（纯色板真源）
2. `app/src/main/java/io/legado/app/ui/main/GlassMaterialPreset.kt`（材质参数真源）
3. `app/src/main/java/io/legado/app/ui/config/ComposeColorPickerDialog.kt`（真实调色盘）
4. `app/src/main/java/io/legado/app/ui/config/ArtFontPreviewComponents.kt`（字体微缩预览画布）
5. `app/src/main/java/io/legado/app/ui/config/ArtWallpaperPreviewComponents.kt`（壁纸微缩预览画布）

另外，`app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt` 自身作为 `AppTypography` 排版定义真源，不触发 `HARDCODED_FONT_SIZE`。

### 6.3 静态门禁命令

```bash
python3 tools/check_visual_tokens.py --strict
python3 tools/check_ui_layout_tokens.py --strict
```
