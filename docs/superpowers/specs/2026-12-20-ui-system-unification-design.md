# legado-H UI 系统统一收口设计方案（已拍板）

> **日期**：2026-12-20  
> **状态**：已确认（Q1–Q6 决策已锁死，一次性全量推进 Wave 1 → Wave 4）  
> **基线**：`main` @ `e0e58b838`（`check_visual_tokens.py --strict` 0 违规，`check_compose_theme_coverage.py` 200/200，`check_ui_component_governance.py` 0 新增回归）  
> **红线**：不触碰 6 个冻结文件（`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`）；不触碰 `.dsh/dsh-memory/`；保持 E-Ink `0ms` 动画与实底高对比边框红线；未获显式授权不执行 `git push`。

---

## 1. 背景与源码实测现状

底层 token（色值、字号、圆角、阴影、动效）已 0 违规，但**业务层绕开既有共享组件**且**描边宽度缺少 token**，导致切换页面时仍有割裂感：

| 维度 | 现状（实测） | 根本原因 |
|---|---|---|
| **1. 顶栏与搜索栏** | `AppComposeTopBar`/`AppManagementScaffold`（32 文件）与遗留 View `TitleBar`（15 文件）、`MainTopBarView`（9 文件）并存；搜索框分为 `AppSearchField`（15 文件）、手写 `BasicTextField`（7 文件）、`view_search`/`SearchView`（7 文件） | 二级工具页未全量收口至 `AppComposeTopBar` / `AppSearchField`；注：`AppSurfaceShell` 仅用于弹窗/底部面板材质外壳，不属顶栏 |
| **2. 卡片、按钮与描边** | 已有 `LegadoMiuixCard` / `LegadoMiuixActionButton` 等原语，但业务层仍手写 `Surface(` 57 文件、直用 M3 按钮 24 文件；描边粗细散落 8 种：`1.dp`(98)、`0.75.dp`(15)、`0.5.dp`(6)、`1.5.dp`(2)、`0.8.dp`(2)、`0.6.dp`(2)、`2.dp`(2)、`1.2.dp`(1) | `AppUiTokens.kt` 缺少描边宽度 token，且缺乏对绕开 `LegadoMiuix*` 与手写描边的硬门禁 |
| **3. 弹窗与底部面板** | `AppDialogFrame` 80 文件、裸 `AlertDialog`/`Dialog(` 20 文件、`AppBottomSheetFrame` 仅 3 文件 | 早期迁移与配置编辑器直用了原生 `Dialog(`/`AlertDialog(`，样式与材质未走统一外壳 |
| **4. 动态密度与空态** | `LocalLayoutTokens` 仅 5 个文件读取（业务页仅 `BookSourceActivity.kt` 1 个）；`ListStatePlaceholder` 仅 17 个文件 | 多数页面写死静态 padding 与各自空态文案/布局，主题密度缩放未生效 |

---

## 2. 已拍板决策清单（Q1–Q6）

| 编号 | 决策项 | 拍板结论 |
|---|---|---|
| **Q1** | 卡片与按钮唯一目标组件族 | 统一收口至既有 `LegadoMiuixCard` / `LegadoMiuixActionButton`，不造新封装、不转向纯 M3 |
| **Q2** | 遗留 View `TitleBar` 边界 | 仅独立工具页（`QrCodeActivity`、`CodeEditViews`、`AudioPlayViews`、`MangaViews`、`ReadRssActivity` 等）迁至 `AppComposeTopBar`；主壳 Tab（书架/发现/主页/我的）、播放器控制层、WebView 壳保留 View `TitleBar`，仅对齐高度、字号、描边与图标间距 |
| **Q3** | 弹窗迁移交互形态 | 原则上保持原有交互形态不变（居中框 → `AppDialogFrame`，本就贴底的面板 → `AppBottomSheetFrame`），不借机破坏用户肌肉记忆；仅极少数轻预览/上下文菜单改用 `AppBottomSheetFrame` |
| **Q4** | 动态密度覆盖深度 | 只接入**骨架间距**（页面左右边距、卡片间距、分区间距、卡片内边距），优先覆盖 `AppManagementScaffold` 及高频列表/设置页；控件内部微距（`4~8.dp`）保持静态 |
| **Q5** | 静态门禁收紧策略 | Wave 1 先建 baseline 棘轮防新增；Wave 2/3 迁移完成后，将“非 token 描边宽度”与“业务层裸 `AlertDialog`/`Dialog(`”收紧为 **0 违规硬门禁**（仅允许预览画布、底层壳等使用显式 `// ui-token-ignore: <reason>` 豁免） |
| **Q6** | 交付与执行节奏 | **一次做完**：在单次连续实施中按 Wave 1 → Wave 2 → Wave 3 → Wave 4 全量完成（每个 Wave 独立 commit 便于回滚与定位，中间不暂停），最终一次性过全量门禁、编译与单测 |

---

## 3. 四波连续实施蓝图（一次做完）

### Wave 1：描边 Token + 规范更新 + 门禁棘轮接入
1. **`AppUiTokens.kt` 新增 `AppStrokeTokens`**：
   - `Hairline = 0.5.dp`（分割线、次级微描边；收编 `0.5 / 0.6.dp`）
   - `Standard = 1.dp`（卡片、输入框、弹窗、顶底栏标准描边；收编 `0.75 / 0.8 / 1.dp`）
   - `Emphasis = 1.5.dp`（选中态、焦点态、强强调边框；收编 `1.2 / 1.5 / 2.dp`）
   - 提供 `resolve(tier: Dp, isEInk: Boolean = false): Dp`（E-Ink 下抬升至 `>= Standard`）与 `@Composable current(tier: Dp): Dp`。
2. **在 `AppLayoutTokens` 补齐 4 个骨架动态密度入口**：
   - `currentPageHorizontal()`、`currentCardGap()`、`currentSectionGap()`、`currentCardPaddingHorizontal()` / `currentCardPaddingVertical()`（底层读取 `LocalLayoutTokens.current`）。
3. **更新 `docs/visual-design-system.md`**：补全描边三档契约、组件唯一选型表（顶栏/搜索框/卡片/按钮/弹窗/底抽屉/空态）与 `// ui-token-ignore` 合法口径。
4. **扩充 `tools/check_ui_layout_tokens.py` + `tools/test_check_ui_layout_tokens.py`**：新增 `HARDCODED_STROKE_DP` 与 `RAW_COMPOSE_DIALOG` 检测规则，先按存量写入基线防新增（Wave 3 结束时清零基线并转 `--strict` 0 违规）。

### Wave 2：卡片、按钮、描边、动态密度与空态统一
1. **描边全量收口**：将全部 30 处非 `1.dp` 硬编码描边（以及核心底座中的 `1.dp` 描边）迁移至 `AppStrokeTokens`（预览微缩画布如 `AppearanceStudioPreviewCard.kt` / `ArtFontPreviewComponents.kt` 按需加 `// ui-token-ignore: preview-canvas`）。
2. **按钮收口**：将 24 个直用 M3 `Button`/`FilledTonalButton`/`OutlinedButton`/`TextButton` 的业务文件迁移至 `LegadoMiuixActionButton`（主按钮/次按钮/危险按钮语义保持不变）；`ListStatePlaceholder.kt` 内部操作按钮同步收口。
3. **卡片与空态收口**：清理无特殊自定义需求的手写 `Surface(` 卡片为 `LegadoMiuixCard`（保留预览画布、阅读器悬浮层等确需自定义场景）；将手写空态文案统一收口至 `ListStatePlaceholder`。
4. **骨架动态密度铺开**：将 `AppManagementScaffold` 及高频列表/设置页（书源管理、订阅源管理、书架/书籍管理、设置页、发现、探索）的骨架边距与卡片/分区间距接入 `AppLayoutTokens.current*()`；内部微距保持静态。

### Wave 3：弹窗与底部面板统一 + 门禁清零收紧
1. **按三批清理 20 个裸 `AlertDialog(`/`Dialog(` 文件**（保持原有交互形态，仅极少数轻预览/上下文菜单改 `AppBottomSheetFrame`）：
   - **Batch A（阅读配置与管理）**：`SelectionSearchEngineManageDialog.kt`、`SpeakEngineDialog.kt`、`SpeakerGroupManageDialog.kt`、`SpeechVoiceRoutePicker.kt`、`RuleEditDialog.kt`、`BookshelfTagManageScreen.kt`、`BookCharacterComposeScreens.kt`。
   - **Batch B（外观与主题编辑器）**：`AppearanceKitActivity.kt`、`AppearanceStudioScreen.kt`、`NavigationBarEditDialog.kt`、`ThemePackageEditDialog.kt`、`UnifiedPackageEditorDialogs.kt`、`CoverHtmlActivity.kt`、`ComposeColorPickerDialog.kt`。
   - **Batch C（AI 与详情页浮层）**：`AiChatActivity.kt`、`AiToolPreviewDialog.kt`、`BookInfoComposeRoute.kt`。
   - **保留/显式豁免**：`AppSheetFrame.kt`（底层承载壳，工具内建豁免）；`ArtFontPreviewComponents.kt` / `ArtWallpaperPreviewComponents.kt`（仅预览微缩画布，按需显式豁免或套壳）。
2. **门禁收紧至 0 违规**：清空 `HARDCODED_STROKE_DP` 与 `RAW_COMPOSE_DIALOG` 基线项，确保 `python3 tools/check_ui_layout_tokens.py --strict` 返回 0。

### Wave 4：搜索框与顶栏收口（处理遗留 View 接缝）
1. **搜索框收口**：将 `TocComposeScreen.kt`、`ExploreClassicScreen.kt` 等列表/页面搜索场景的手写 `BasicTextField` 替换为 `AppSearchField`；AI 多行消息输入框（`AiChatScreen.kt`、`AiChatActivity.kt`、`ReadAiFloatingPanel.kt`）保留多行编辑语义，对齐 `AppStrokeTokens` 与圆角/字体 token。
2. **独立工具页迁至 `AppComposeTopBar`**：`QrCodeActivity`、`CodeEditViews`、`AudioPlayViews`、`MangaViews`、`ReadRssActivity`（逐页保持返回/菜单/搜索交互 1:1）。
3. **主壳与播放器/WebView 参数对齐**：`BookshelfFragment2`、`ExploreFragment`、`HomepageFragment`、`MyFragment`、`VideoPlayerViews`、`MangaMenu`、`WebViewShellBinding` 保留 View `TitleBar`，仅核对并统一高度、标题字号/字重、边框线宽与图标间距。

---

## 4. 全量验收标准

1. **静态门禁全绿**：
   - `python3 tools/check_visual_tokens.py --strict` → 0 违规
   - `python3 tools/check_ui_layout_tokens.py --strict` → 0 违规（含新增 `HARDCODED_STROKE_DP`、`RAW_COMPOSE_DIALOG`）
   - `python3 tools/check_ui_component_governance.py` → 0 新增回归
   - `python3 tools/check_compose_theme_coverage.py` → 100%
   - `python3 -m unittest tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py` → PASS
2. **编译与单测全绿**：
   - `./gradlew :app:compileAppDebugKotlin`（或全量 `assembleAppDebug`）通过
   - `./gradlew :app:testAppDebugUnitTest`（至少覆盖新增 token / dialog / scaffold 相关单测）通过
3. **红线核验**：`git diff --name-only` 不含 6 个冻结文件与 `.dsh/dsh-memory/`。
