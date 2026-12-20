# legado-H UI 系统统一收口实施计划（一次性全量 Wave 1–4）

> **关联设计文档**：`docs/superpowers/specs/2026-12-20-ui-system-unification-design.md`  
> **执行策略**：一次连续完成 Wave 1 → Wave 2 → Wave 3 → Wave 4（每个 Wave 独立提交 commit，便于回滚与审查），最终一次性过全量门禁、编译与单测。  
> **硬红线**：
> - 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`
> - 严禁暂存/修改/还原 `.dsh/dsh-memory/`
> - E-Ink 模式下保持 `0ms` 动画与实底高对比边框（`AppStrokeTokens.resolve` 强制 `>= Standard`）
> - 未获用户显式授权不执行 `git push`

---

## Wave 1：描边 Token + 动态密度入口 + 规范与门禁棘轮

### Task 1.1：`AppUiTokens.kt` 新增 `AppStrokeTokens` 与 `AppLayoutTokens` 动态密度读取入口
- **文件**：`app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`
- **改动**：
  1. 新增 `object AppStrokeTokens`：
     - `val Hairline: Dp = 0.5.dp`
     - `val Standard: Dp = 1.dp`
     - `val Emphasis: Dp = 1.5.dp`
     - `fun resolve(tier: Dp, isEInk: Boolean = false): Dp = if (isEInk && tier < Standard) Standard else tier`
     - `@Composable @ReadOnlyComposable fun current(tier: Dp = Standard): Dp`（读取 `LocalLegadoTokens.current?.env?.isEInk == true`）
  2. 在 `AppLayoutTokens` 新增 4 组 `@Composable @ReadOnlyComposable` 动态骨架间距读取函数（读取 `LocalLayoutTokens.current`）：
     - `currentPageHorizontal(): Dp`
     - `currentCardGap(): Dp`
     - `currentSectionGap(): Dp`
     - `currentCardPaddingHorizontal(): Dp` / `currentCardPaddingVertical(): Dp`
     - `currentPageContentPadding(top: Dp = 0.dp, bottom: Dp = 24.dp): PaddingValues`
- **单测**：在对应单元测试目录下补充 `AppStrokeTokens`（含 E-Ink 抬升逻辑）与 `AppLayoutTokens` 动态密度读取单测。

### Task 1.2：更新 `docs/visual-design-system.md`
- **文件**：`docs/visual-design-system.md`
- **改动**：
  - 新增「描边三档契约（`AppStrokeTokens`）」章节；
  - 新增「共享组件唯一选型表」（顶栏 `AppComposeTopBar`、搜索框 `AppSearchField`、卡片 `LegadoMiuixCard`、按钮 `LegadoMiuixActionButton`、弹窗 `AppDialogFrame`、底抽屉 `AppBottomSheetFrame`、空态 `ListStatePlaceholder`）；
  - 明确 `ui-token-ignore: <reason>` 允许的合法豁免口径。

### Task 1.3：扩充 `tools/check_ui_layout_tokens.py` 及单测
- **文件**：`tools/check_ui_layout_tokens.py`、`tools/test_check_ui_layout_tokens.py`、`tools/ui_layout_baseline.json`
- **改动**：
  1. 在 `scan_file` 新增两项规则（均支持 `// ui-token-ignore` 行内豁免）：
     - `HARDCODED_STROKE_DP`：检测 `BorderStroke(N.dp, ...)` / `.border(width = N.dp, ...)` / `.border(N.dp, ...)`（`AppUiTokens.kt` 内建豁免）；
     - `RAW_COMPOSE_DIALOG`：检测业务层直接调用 `AlertDialog(` / `Dialog(`（`AppSheetFrame.kt` 内建豁免）。
  2. 在 `tools/test_check_ui_layout_tokens.py` 补充上述两项规则的正反用例与豁免用例。
  3. 生成当前存量 baseline（Wave 3 完成后清零）。
- **Wave 1 验证 & Commit**：
  - `python3 -m unittest tools/test_check_ui_layout_tokens.py`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`feat(ui): add AppStrokeTokens, dynamic layout helpers, and layout gate rules`

---

## Wave 2：描边、按钮、卡片、动态密度与空态统一

### Task 2.1：全仓描边收口至 `AppStrokeTokens`
- **优先替换核心底座**：
  - `app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt`
  - `app/src/main/java/io/legado/app/ui/widget/compose/AppManagementScaffold.kt`
  - `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt`
  - `app/src/main/java/io/legado/app/ui/widget/compose/AppSettingComponents.kt`（含 `1.2.dp` → `AppStrokeTokens.Emphasis`）
  - `app/src/main/java/io/legado/app/ui/widget/compose/PackageActionRow.kt`（3 处 `0.75.dp` → `AppStrokeTokens.Standard`）
- **清理剩余非 `1.dp` 描边（共 30 处）及业务层 `1.dp` 硬编码描边**：
  - `ServersDialog.kt`、`TxtTocRuleDialog.kt`（`2.dp` → `Emphasis`）
  - `AppearanceStudioScreen.kt`、`ComposeColorPickerDialog.kt`、`ReadingDecorCenterActivity.kt`、`UnifiedPackageEditorDialogs.kt`（`0.75.dp` → `Standard`）
  - `DebugFloatingBall.kt`（`1.5.dp` → `Emphasis`）
  - `ExploreClassicScreen.kt`、`ExploreModernListScreen.kt`、`HomepageScreen.kt`（`0.5.dp` → `Hairline` 或 `AppStrokeTokens.current(AppStrokeTokens.Hairline)`）
  - `AppearanceStudioPreviewCard.kt`、`ArtFontPreviewComponents.kt`（微缩预览画布，核实后保留并标注 `// ui-token-ignore: preview-canvas`）
  - 其余全部硬编码 `BorderStroke(1.dp, ...)` / `.border(1.dp, ...)` 统一替换为 `AppStrokeTokens.Standard`。

### Task 2.2：24 个 M3 按钮文件收口至 `LegadoMiuixActionButton`
- **完整清单（24 文件）**：
  - `association/OpenUrlConfirmDialog.kt`、`association/VerificationCodeDialog.kt`
  - `book/cache/CacheChapterDialog.kt`、`book/changecover/ChangeCoverDialog.kt`、`book/changesource/ChangeSourceComposeItems.kt`、`book/character/compose/BookCharacterComposeScreens.kt`
  - `book/import/remote/ServersDialog.kt`、`book/info/compose/BookInfoComposeRoute.kt`
  - `book/read/ContentEditDialog.kt`、`book/read/SelectionSearchEngineManageDialog.kt`、`book/read/config/HttpTtsEditDialog.kt`、`book/read/config/SpeakEngineDialog.kt`、`book/read/config/SpeakerGroupManageDialog.kt`、`book/read/config/SpeechVoiceRoutePicker.kt`
  - `book/toc/rule/TxtTocRuleDialog.kt`
  - `config/coverhtml/CoverHtmlActivity.kt`
  - `file/FilePickerDialog.kt`、`font/FontSelectDialog.kt`
  - `main/ai/AiImagePreviewDialog.kt`、`main/ai/compose/AiWorldBookManageScreen.kt`、`main/homepage/HomepageModuleEditDialog.kt`
  - `widget/compose/ListStatePlaceholder.kt`、`widget/dialog/CodeDialog.kt`、`widget/keyboard/KeyboardAssistsConfig.kt`
- **原则**：保留原有 `primary` / `danger` / `enabled` / 点击回调与文案语义，确保高度遵守 `defaultMinSize(minHeight = ...)` 不触犯固定高度门禁。

### Task 2.3：手写 `Surface(` 卡片与空态收口
- 逐目录盘点 57 个 `Surface(` 文件：将普通信息卡片、列表行卡片、区块容器迁移为 `LegadoMiuixCard`；保留明确不适合卡片抽象的场景（微缩预览画布、阅读器悬浮工具层、底部输入条、头像/徽标容器）。
- 将各列表/管理页手写空态文本迁移至 `ListStatePlaceholder`。

### Task 2.4：骨架动态密度接入
- 接入 `AppLayoutTokens.currentPageHorizontal()` / `currentCardGap()` / `currentSectionGap()` / `currentCardPadding*()`：
  - 底座：`AppManagementScaffold.kt`、`AppSettingComponents.kt`
  - 高频业务页：书源管理（`BookSourceActivity` 已接，核查补全）、订阅源管理（`RssSourceActivity`）、书籍管理（`BookshelfManage*`）、设置页（`Config*` / `My*`）、发现与探索（`ExploreClassicScreen`、`ExploreModernListScreen`、`HomepageScreen`）。
- 控件内部微距（`4~8.dp`）保持静态不变。
- **Wave 2 验证 & Commit**：
  - `python3 tools/check_visual_tokens.py --strict`
  - `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`refactor(ui): unify strokes, buttons, cards, empty states, and skeleton density`

---

## Wave 3：弹窗与底部面板统一 + 门禁清零收紧

### Task 3.1：Batch A — 阅读配置与管理弹窗（7 文件）
- `book/read/SelectionSearchEngineManageDialog.kt`
- `book/read/config/SpeakEngineDialog.kt`
- `book/read/config/SpeakerGroupManageDialog.kt`
- `book/read/config/SpeechVoiceRoutePicker.kt`
- `main/bookshelf/smartgroup/RuleEditDialog.kt`
- `main/bookshelf/BookshelfTagManageScreen.kt`
- `book/character/compose/BookCharacterComposeScreens.kt`
- **规则**：居中交互统一迁至 `AppDialogFrame`（选用匹配的 `AppDialogSize`）；本就贴底的面板迁至 `AppBottomSheetFrame`。

### Task 3.2：Batch B — 外观与主题编辑器弹窗（7 文件）
- `config/AppearanceKitActivity.kt`
- `config/AppearanceStudioScreen.kt`
- `config/NavigationBarEditDialog.kt`
- `config/ThemePackageEditDialog.kt`
- `config/UnifiedPackageEditorDialogs.kt`
- `config/coverhtml/CoverHtmlActivity.kt`
- `config/ComposeColorPickerDialog.kt`

### Task 3.3：Batch C — AI 与详情页浮层 + 预览画布确认（5 文件）
- `main/ai/AiChatActivity.kt`
- `main/ai/compose/AiToolPreviewDialog.kt`
- `book/info/compose/BookInfoComposeRoute.kt`（轻预览/附属操作优先用 `AppBottomSheetFrame`）
- `config/ArtFontPreviewComponents.kt`、`config/ArtWallpaperPreviewComponents.kt`（确属全屏/微缩预览画布的加 `// ui-token-ignore: preview-canvas`，否则套 `AppDialogFrame`）

### Task 3.4：收紧静态门禁至 0 违规
- 清空 `tools/ui_layout_baseline.json` 中的 `HARDCODED_STROKE_DP` 与 `RAW_COMPOSE_DIALOG` 存量。
- **Wave 3 验证 & Commit**：
  - `python3 tools/check_ui_layout_tokens.py --strict` → **0 违规**
  - `python3 tools/check_visual_tokens.py --strict` → **0 违规**
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`refactor(ui): unify dialogs onto AppDialogFrame/AppBottomSheetFrame and tighten gates`

---

## Wave 4：搜索框与顶栏收口（处理遗留 View 接缝）

### Task 4.1：搜索框统一至 `AppSearchField`
- 将列表/页面搜索场景的手写 `BasicTextField` 替换为 `AppSearchField`：
  - `book/toc/TocComposeScreen.kt`
  - `main/explore/ExploreClassicScreen.kt`
  - 核查 `widget/compose/AppComposeDialogs.kt` 中的搜索输入框是否复用 `AppSearchField`
- 保留多行消息编辑语义（`main/ai/AiChatActivity.kt`、`main/ai/compose/AiChatScreen.kt`、`book/read/ReadAiFloatingPanel.kt`），仅统一对齐 `AppStrokeTokens`、圆角与排版 token。

### Task 4.2：独立工具页 `TitleBar` 迁至 `AppComposeTopBar`
- 逐页迁移并验证返回、菜单、搜索/副标题交互 1:1：
  - `qrcode/QrCodeActivity.kt`
  - `code/CodeEditViews.kt`
  - `book/audio/AudioPlayViews.kt`
  - `book/manga/MangaViews.kt`
  - `rss/read/ReadRssActivity.kt`
  - （核查 `book/info/BookInfoBackdropSurface.kt` 是否为沉浸式详情顶栏，若属透明渐变覆层则仅对齐视觉参数）

### Task 4.3：主壳与播放器/WebView `TitleBar` 视觉参数对齐（不迁 Compose）
- 保留 View `TitleBar`，仅核对并统一顶栏高度、标题字号/字重、边框线宽与动作图标间距：
  - 主壳：`BookshelfFragment2.kt`、`ExploreFragment.kt`、`ExploreViews.kt`、`HomepageFragment.kt`、`MyFragment.kt`、`widget/TitleBar.kt`
  - 播放器/浏览器：`video/VideoPlayerViews.kt`、`book/read/MangaMenu.kt`、`browser/WebViewShellBinding.kt`
- **Wave 4 验证 & Commit**：
  - 提交 commit：`refactor(ui): unify search fields and align/migrate legacy TitleBar chrome`

---

## 最终全量验收清单（全部必须 PASS）

1. `python3 tools/check_visual_tokens.py --strict`
2. `python3 tools/check_ui_layout_tokens.py --strict`
3. `python3 tools/check_ui_component_governance.py`
4. `python3 tools/check_compose_theme_coverage.py`
5. `python3 -m unittest tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py`
6. `./gradlew :app:assembleAppDebug`
7. `./gradlew :app:testAppDebugUnitTest`
8. `git status --short` 与 `git diff --name-only e0e58b838..HEAD` 确认未触碰 6 个冻结文件与 `.dsh/dsh-memory/`。
