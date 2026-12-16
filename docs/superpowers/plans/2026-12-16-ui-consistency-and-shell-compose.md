# UI 大字号适配计划（W1–W3）

> 修订日期：2026-12-16。文件名沿用原标题，避免已有链接失效；内容收敛为可独立验收的 W1–W3。
> 本文只修订计划，不包含产品源码改动。当前 `python3 tools/check_ui_layout_tokens.py` 共报告 63 条：`FIXED_CONTROL_HEIGHT` 55 条、`SPACER_8DP` 8 条。

## Goal

在不改变字号、宽度、间距节奏和现有交互布局的前提下，消除 63 条大字号裁切风险：

- **W1**：8 条 `Spacer(modifier = Modifier.height(8.dp))` 改为 `AppLayoutTokens.CardGap`（值同为 8dp）；修正检查器误导文案并补 1 条回归测试。
- **W2**：30 条朗读/TTS/搜索/目录相关固定高度中，29 条文本控件改为 `heightIn(min = 原值)`，1 条滑杆容器保留固定高度并注明原因。
- **W3**：25 条其余固定高度中，21 条文本控件改为 `heightIn(min = 原值)`，4 条纯图形/装饰元素保留固定高度并注明原因。

完成后：50 条文本控件不再被固定高度锁死；8 条间距改用 token（仍为 8dp）；5 条非文本元素有明确豁免；`tools/ui_layout_baseline.json` 收敛为 `{}`，后续新增会直接让严格门禁变红。

## 本轮不做的 W4–W6

这些项不是“顺手改一下”，各自需要独立方案和验收，故从本轮执行清单移除：

| 项目 | 为何暂缓 | 重新纳入的前置条件 |
|---|---|---|
| W4 旧弹窗与组件基线清零（`ui_component_baseline.json` 6 条） | 台账 `UI-CONV`（2026-12-14）已将余 6 条按白名单/第三方限制棘轮锁定；其中 `PermissionActivity` 的 `AlertDialog` 与视频播放器 `ChoiceEpisodeDialog` / `ChoiceSpeedDialog` 涉及权限透明壳回调与全屏视频态交互，不能仅靠布局检查器验收 | W1–W3 入库后单列计划；验收覆盖权限取消/返回/永久拒绝与横屏全屏视频选集/倍速真机路径 |
| W5 `SearchView` 玻璃化重构（拆 `view_search.xml`） | 现有搜索页已含壁纸玻璃；原稿假定的 `AppSearchBar`/`GlassDomain` 接口不存在，且 40dp→44dp 会改变布局 | 先确定与现有玻璃搜索组件的复用边界，另立设计 |
| W6 主壳纯 Compose 迁移（拆 `activity_main.xml`） | 原稿引用的 `MainTabItem` 不存在，400 行硬指标与现状/收益不匹配，改动面远大于本批 | 另行做架构设计与分阶段迁移计划 |

## 执行约束

- 只改本计划列出的 `app/src/main/java/io/legado/app/ui/**`、`tools/check_ui_layout_tokens.py`、`tools/test_check_ui_layout_tokens.py`、`tools/ui_layout_baseline.json`，以及收尾时的 `docs/agent-work-ledger.md`。不修改 W4–W6 涉及文件，不重构组件。
- 文本控件一律用 `heightIn(min = 原 N.dp)`，**保留原 N**，不要四舍五入到 32/44/48 token；不改宽度、padding、字体、省略号逻辑。父容器另有固定高度的，不扩大本次范围，但实施者改动每处时**须顺手检查直接父容器**——若发现直接父容器有固定高度/尺寸锁死导致 `heightIn` 实际不生效，必须在提交说明和台账中逐条登记「文件名 + 符号名」，供真机验收重点盯防。
- `ui-token-ignore` 只允许用于下面列出的 5 条非文本元素；不给文本控件加 ignore 来让门禁变绿。
- 每完成一组就更新基线，让门禁锁住已完成的清理：W1 后应为 55 条，W2 后应为 25 条，W3 后应为 0 条（`{}`）。更新方式：`python3 tools/check_ui_layout_tokens.py --write-baseline tools/ui_layout_baseline.json`，并核对总数。
- 每个任务可独立提交；建议提交标题见各任务末尾。

## Task 1（W1）：8dp 间距统一为 `CardGap`，顺带修正检查器文案

**改动文件**：`tools/check_ui_layout_tokens.py`、`tools/test_check_ui_layout_tokens.py`、下列 7 个 UI 文件、`tools/ui_layout_baseline.json`。

1. 在 `tools/check_ui_layout_tokens.py::scan_file` 中，将 `SPACER_8DP` 的过时提示文案修正为：「`核实是否为主副标题间距（请用 AppLayoutTokens.TextMetaSpacing）或卡片/区块间距（请用 AppLayoutTokens.CardGap）`」。两者均定义在 `app/src/main/java/io/legado/app/ui/widget/compose/AppUiTokens.kt`（`TextMetaSpacing = 3.dp`、`CardGap = 8.dp`）。
2. 在 `tools/test_check_ui_layout_tokens.py::main` 增加第 7 例。现有 `write_sample` 只写 `ui/SampleScreen.kt`，而 `SPACER_8DP` 只在 `/ui/config/` 或 `/ui/main/my/` 路径生效，所以要单独写一个 `ui/config/SampleConfigScreen.kt`（或让 `write_sample` 接受相对路径）：
   - 写入 `Spacer(modifier = Modifier.height(8.dp))`，断言 stdout 含 `[REPORT][SPACER_8DP]`，且提示同时含 `AppLayoutTokens.TextMetaSpacing` 与 `AppLayoutTokens.CardGap`、不含 `TitleToSummaryGap`。
   - 改成 `Spacer(modifier = Modifier.height(AppLayoutTokens.CardGap))` 后断言 `发现 0 条待核查项`。
   - 把收尾输出从 “all 6 cases passed” 改为 7。
3. 将 8 处 `Spacer(modifier = Modifier.height(8.dp))` 改为 `Spacer(modifier = Modifier.height(AppLayoutTokens.CardGap))`，需要时补 import。以下行号是 2026-12-16 的实测值，以符号名为准：

| 文件（相对仓库根） | 符号 | 行 | 当前值 |
|---|---|---:|---|
| `app/src/main/java/io/legado/app/ui/config/AdvancedTipManageScreen.kt` | `AdvancedTipItem` | 192 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/AdvancedTitleManageScreen.kt` | `AdvancedTitleItem` | 194 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/AiImageProviderEditScreen.kt` | `AiImageProviderEditScreen` | 238 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/BookInfoManageScreen.kt` | `BookInfoManageScreen` | 124 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/BubbleManageScreen.kt` | `BubbleItemRow` | 278 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/CoverCollectionManageScreen.kt` | `CoverCollectionManageScreen` | 106 | 8dp Spacer |
| `app/src/main/java/io/legado/app/ui/config/ExploreGlassPreview.kt` | `ExploreGlassPreview` | 93、106 | 8dp Spacer ×2 |

4. 验证：`python3 tools/test_check_ui_layout_tokens.py` 全过；`python3 tools/check_ui_layout_tokens.py --strict` 应报告 55 条（只剩 `FIXED_CONTROL_HEIGHT`）。重写基线并确认也为 55 条。不要在这一步修改任何 30–80dp 的固定高度。
5. 建议提交信息：`fix(ui): use CardGap for 8dp spacer baseline findings`

## Task 2（W2）：朗读/TTS/搜索/目录相关 30 条固定高度

**改动文件**：下表 10 个文件及基线。除 `ReadAloudPlayerUi.kt::MinimalProgress` 外，把 `.height(N.dp)` 或 `Modifier.height(N.dp)` 改为 `heightIn(min = N.dp)`；保留原 N、逗号和命名参数。行号为 2026-12-16 实测值，以符号名为准。

| 文件（相对仓库根） | 符号 | 行 | 当前 N | 处理 |
|---|---|---:|---:|---|
| `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt` | `MinimalHeader` | 913 | 46 | `heightIn(min = 46.dp)` |
| 同上 | `SceneFullscreenTopBar` | 955 | 44 | `heightIn(min = 44.dp)` |
| 同上 | `ModeSwitch` | 1046 | 32 | `heightIn(min = 32.dp)` |
| 同上 | `MinimalProgress` | 2117 | 32 | **保留 `.height(32.dp)`**，行尾加 `// ui-token-ignore: 进度滑杆容器，纯滑动控件，非文本块` |
| 同上 | `PlayerControlDock` | 2230 | 40 | `heightIn(min = 40.dp)` |
| 同上 | `ChapterSheet` | 2475 | 40 | `heightIn(min = 40.dp)` |
| 同上 | `ChapterPreviewRow` | 2513 | 44 | `heightIn(min = 44.dp)` |
| 同上 | `TimerSheet` | 2607 | 38 | `heightIn(min = 38.dp)` |
| 同上 | `EngineRow` | 2687 | 42 | `heightIn(min = 42.dp)` |
| 同上 | `CharactersSheet` | 2759 | 72 | `heightIn(min = 72.dp)` |
| 同上 | `CharactersSheet` | 2783 | 40 | `heightIn(min = 40.dp)` |
| 同上 | `CharacterPreviewRow` | 2805 | 44 | `heightIn(min = 44.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/ReadAloudSystemFloatingWindow.kt` | `FloatingReaderTopBar` | 1138 | 58 | `heightIn(min = 58.dp)` |
| 同上 | `FloatingReaderTopBar` | 1145 | 42 | `heightIn(min = 42.dp)` |
| 同上 | `FloatingChapterPicker` | 1306 | 46 | `heightIn(min = 46.dp)` |
| 同上 | `FloatingChapterStepButton` | 1369 | 42 | `heightIn(min = 42.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/ReadAiFloatingPanel.kt` | `ReadAiPanelContent` | 1407 | 48 | `heightIn(min = 48.dp)` |
| 同上 | `ReadAiPanelContent` | 1413 | 48 | `heightIn(min = 48.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/ReadMenuComposeComponents.kt` | `ReadMenuActionBar` | 426 | 34 | `heightIn(min = 34.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/config/AutoReadDialog.kt` | `AutoReadModeButton` | 331 | 40 | `heightIn(min = 40.dp)` |
| 同上 | `AutoReadAction` | 363 | 50 | `heightIn(min = 50.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/config/SpeakEngineDialog.kt` | `CompactEngineAction` | 634 | 34 | `heightIn(min = 34.dp)` |
| 同上 | `InlineEngineAction` | 781 | 32 | `heightIn(min = 32.dp)` |
| 同上 | `DetailEngineAction` | 789 | 34 | `heightIn(min = 34.dp)` |
| 同上 | `SmallEngineAction` | 803 | 34 | `heightIn(min = 34.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/config/SpeakerGroupManageDialog.kt` | `SpeakerActionButton` | 1059 | 42 | `heightIn(min = 42.dp)` |
| 同上 | `SpeakerSubActionButton` | 1080 | 42 | `heightIn(min = 42.dp)` |
| `app/src/main/java/io/legado/app/ui/book/read/config/TipConfigDialog.kt` | `TipCompactValue` | 621 | 44 | `heightIn(min = 44.dp)` |
| `app/src/main/java/io/legado/app/ui/book/toc/TocComposeScreen.kt` | `TocTabButton` | 852 | 34 | `heightIn(min = 34.dp)` |
| `app/src/main/java/io/legado/app/ui/book/info/BookInfoScreen.kt` | `BottomPillButton` | 1309 | 48 | `heightIn(min = 48.dp)` |

验证：`python3 tools/check_ui_layout_tokens.py --strict` 应报告 25 条（只剩 W3 的 25 条）；`--write-baseline` 后核对 25 条。运行 `./gradlew :app:compileAppDebugKotlin --offline`。

建议分两笔提交（便于回归定位）：`ReadAloudPlayerUi.kt` 一笔；其余 9 个文件加基线一笔。每笔提交信息形如 `fix(ui): let TTS/reader controls grow with font scale`。

## Task 3（W3）：其余 25 条固定高度

**改动文件**：下表 13 个文件及基线。同样：21 条文本控件改为 `heightIn(min = 原 N.dp)`；4 条非文本元素保留 `.height(N.dp)` 并在该行行尾加带原因的 `// ui-token-ignore: ...`。行号为 2026-12-16 实测值，以符号名为准。

| 文件（相对仓库根） | 符号 | 行 | 当前 N | 处理 |
|---|---|---:|---:|---|
| `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteHomeScreen.kt` | `DiscoverySuiteSearchBar` | 311 | 44 | `heightIn(min = 44.dp)` |
| 同上 | `DiscoverySuiteEmptyState` | 439 | 42 | `heightIn(min = 42.dp)` |
| 同上 | `DiscoverySuiteTagBarWidget` | 839 | 36 | `heightIn(min = 36.dp)` |
| 同上 | `DiscoverySuiteRankButtonsWidget` | 886 | 54 | `heightIn(min = 54.dp)` |
| 同上 | `DiscoverySuiteWidgetRetryCard` | 1247 | 64 | `heightIn(min = 64.dp)` |
| 同上 | `DiscoverySuiteRefreshButton` | 1277 | 46 | `heightIn(min = 46.dp)` |
| `app/src/main/java/io/legado/app/ui/book/character/compose/BookCharacterComposeScreens.kt` | `CharacterRoleBottomTabs` | 407 | 44 | `heightIn(min = 44.dp)` |
| 同上 | `GenderSelector` | 1027 | 38 | `heightIn(min = 38.dp)` |
| 同上 | `RoleSelector` | 1074 | 38 | `heightIn(min = 38.dp)` |
| `app/src/main/java/io/legado/app/ui/config/ArtFontPreviewComponents.kt` | `ArtTypographyPreviewCard` | 224 | 30 | `heightIn(min = 30.dp)` |
| 同上 | `ArtTypographyPreviewCard` | 256 | 40 | `heightIn(min = 40.dp)` |
| 同上 | `ArtTypographyPreviewCard` | 268 | 32 | `heightIn(min = 32.dp)` |
| `app/src/main/java/io/legado/app/ui/book/cache/CacheManageScreen.kt` | `CacheModeTabRow` | 210 | 42 | `heightIn(min = 42.dp)` |
| 同上 | `CacheActionButton` | 297 | 42 | `heightIn(min = 42.dp)` |
| `app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt` | `SearchScreen` | 274 | 46 | `heightIn(min = 46.dp)` |
| 同上 | `SearchSourceGroupChip` | 323 | 30 | `heightIn(min = 30.dp)` |
| `app/src/main/java/io/legado/app/ui/config/AiProviderEditScreen.kt` | `AppDialogTitleBar` | 73 | 56 | `heightIn(min = 56.dp)` |
| 同上 | `AiProviderTabBar` | 118 | 34 | `heightIn(min = 34.dp)` |
| `app/src/main/java/io/legado/app/ui/book/import/ImportBookScreen.kt` | `ImportBookRow` | 234 | 60 | `heightIn(min = 60.dp)` |
| `app/src/main/java/io/legado/app/ui/config/UnifiedPackageEditorDialogs.kt` | `CoverSingleSlotRow` | 2331 | 46 | **保留**；行尾加 `// ui-token-ignore: 封面缩略图，纯图片，非文本块` |
| `app/src/main/java/io/legado/app/ui/main/ai/AiChatActivity.kt` | `CharacterSelectedBookCardV2` | 1058 | 72 | **保留**；行尾加 `// ui-token-ignore: 书籍封面图，纯图片，非文本块` |
| `app/src/main/java/io/legado/app/ui/main/ai/compose/AiChatScreen.kt` | `AiSessionDrawerItem` | 1191 | 32 | **保留**；行尾加 `// ui-token-ignore: 会话选中指示竖条，纯装饰，非文本块` |
| `app/src/main/java/io/legado/app/ui/main/ai/compose/AiProcessChain.kt` | `TimelineMarker` | 410 | 32 | **保留**；行尾加 `// ui-token-ignore: 时间线装饰线，纯装饰，非文本块` |
| `app/src/main/java/io/legado/app/ui/main/ai/compose/AiWorldBookManageScreen.kt` | `WorldBookTopBar` | 426 | 58 | `heightIn(min = 58.dp)` |
| `app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfConfigDialog.kt` | `BookshelfDisplaySwitchRow` | 996 | 46 | `heightIn(min = 46.dp)` |

注意：`ArtTypographyPreviewCard` 的 3 处是艺术字体预览里的文本控件，必须 `heightIn`，不能因为叫 Preview 就豁免。`ReadAloudSystemFloatingWindow.kt` 在 W2 已处理固定高度，本任务**不要**顺手改它的窗口生命周期。

验证：`python3 tools/check_ui_layout_tokens.py --strict` 应为 0 条；`--write-baseline` 后 `tools/ui_layout_baseline.json` 为 `{}`。运行 `./gradlew :app:compileAppDebugKotlin --offline`。

建议提交信息：`fix(ui): let remaining text controls grow with font scale`

## Task 4：整体验收

在 W1–W3 全部应用后执行：

1. `python3 tools/test_check_ui_layout_tokens.py`（7 例全过）以及 `python3 tools/check_ui_layout_tokens.py --strict`（0 条）。
2. `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`（新增回归 0，基线 `{}`）。
3. 编译、全量单测与仓库全套静态门禁（末轮全量单测必报原始 `tests / failures / errors / skipped`）：
   ```bash
   ./gradlew :app:compileAppDebugKotlin --offline
   ./gradlew :app:testAppDebugUnitTest --offline
   python3 tools/check_settings_mapping.py
   python3 tools/check_r58_resources.py
   python3 tools/check_work_ledger.py
   python3 tools/check_glass_governance.py
   python3 tools/check_night_key_pairs.py
   python3 tools/check_ui_component_governance.py
   python3 tools/check_compose_theme_coverage.py
   python3 tools/check_file_size.py
   ```
4. 真机/模拟器把系统字体调到设备支持的最大档（能到 200% 就到 200%）抽查（并重点复查实施阶段登记的父容器锁死点）：
   - 朗读播放器：`MinimalHeader`、`SceneFullscreenTopBar`、`PlayerControlDock`、`ChapterSheet`、`TimerSheet`、`EngineRow`、`CharactersSheet`。
   - 阅读菜单、搜索、目录：`ReadMenuActionBar`、`SearchScreen`、`TocTabButton`，以及搜索来源 chip。
   - 配置列表与 AI/发现页：`AdvancedTitleItem`、`BubbleItemRow`、`WorldBookTopBar`、`DiscoverySuiteSearchBar`、`DiscoverySuiteTagBarWidget`、`DiscoverySuiteRankButtonsWidget`、`DiscoverySuiteWidgetRetryCard`、`DiscoverySuiteRefreshButton`、`BookshelfDisplaySwitchRow`。
   - 核对：文字不被裁切/重叠；5 条豁免项的尺寸和外观不变；没有因为 `heightIn` 把原本并排的按钮挤成两行或挤出屏。
5. 把真机截图或“未抽查”的说明写进交付记录；不能只凭静态脚本宣称真机已验收。

## 收尾

- 在 `docs/agent-work-ledger.md` 登记并更新 `UI-LAYOUT-W1..W3` 的状态、认领者、产物、父容器锁死遗留清单（如有）与全量单测/门禁证据；遵循 `docs/harness-test-contract.md` 四角色分离，无独立评审时状态标「待评审」，不得自签「完成」。
- 若 `python3 tools/check_work_ledger.py` 因来源文件未入库报错，先只暂存本计划相关文件再校验，不要把 `.dsh/dsh-memory/`、`.gemini-task/` 或其它无关文件带入提交。
- 回滚边界：按 Task 1/2/3 的提交分别 revert；5 条 `ui-token-ignore` 只影响检查器可见性，不代表真实布局已修复，改动它们前先确认是预期的非文本元素。
