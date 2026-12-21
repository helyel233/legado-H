# legado-H 第二轮 UI 组件化实施计划（一次性全量 Wave 1–5）

> **关联设计文档**：`docs/superpowers/specs/2026-12-21-ui-componentization-round2-design.md`  
> **执行策略**：一次连续完成 Wave 1 → Wave 5（每个 Wave 独立提交 commit，便于回滚与审查），最终一次性过全量门禁、编译与单测。  
> **硬红线**：
> - 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`
> - 严禁暂存/修改/还原 `.dsh/dsh-memory/`
> - E-Ink 模式下保持 `0ms` 动画与 `AppStrokeTokens.resolve(..., isEInk)` 高对比实线边框
> - 未获用户显式授权不执行 `git push`

---

## Wave 1：共享原语底座 + 规范更新 + 4 项门禁规则接入

### Task 1.1：新增 4 个共享组件文件并扩展既有底座
1. **新建 `app/src/main/java/io/legado/app/ui/widget/compose/AppChipComponents.kt`**：
   - `AppChoiceChip`：固定 `actionRadius`（不设 `pillShape` 开关），选中态 `accent.copy(alpha = 0.16f)` + `AppStrokeTokens.current(Emphasis)`，未选态 `fieldSurface` + `AppStrokeTokens.current(Standard)`，`defaultMinSize(minHeight = AppLayoutTokens.ControlHeightCompact)`；E-Ink 实底高对比。
   - `AppStatusBadge`：固定 `CircleShape`，支持 `AppBadgeTone`（`Neutral` / `Accent` / `Danger`），字号 `MaterialTheme.typography.labelSmall`。
2. **新建 `app/src/main/java/io/legado/app/ui/widget/compose/AppTextField.kt`**：
   - 基于 `LegadoMiuixCard` + `BasicTextField`（与 `AppSearchField` 同源），提供 `String` 与 `TextFieldValue` 两个重载；
   - 支持可选顶部 `label`、占位 `hint`、`singleLine`/`minLines`/`maxLines`、`keyboardType`/`imeAction`、`readOnly`、`focusRequester`、`onFocused`、尾部清除按钮或自定义 `trailingIcon`、底部 `supportingText`/`errorText`；
   - 将 `AppComposeDialogs.kt` 中的 `AppDialogTextField` 与 `RuleEditComposeComponents.kt` 中的 `AppRuleTextField` 改为委托 `AppTextField`（保持签名向后兼容）。
3. **新建 `app/src/main/java/io/legado/app/ui/widget/compose/AppSegmentedTabBar.kt`**：
   - `AppSegmentedTabBar` 支持 `AppTabBarMode.EqualWidth`（等宽分段）与 `AppTabBarMode.Scrollable`（横向滚动）；
   - 将 `RuleEditComposeComponents.kt` 中的 `AppRuleTabRow` 改为委托 `AppSegmentedTabBar(mode = AppTabBarMode.Scrollable)`。
4. **扩展 `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt`**：
   - 新增轻量自绘 `LegadoMiuixCheckbox` 与 `LegadoMiuixRadioButton`（与 `LegadoMiuixSwitch` 共享 `LegadoMiuixPalette`、`AppStrokeTokens`、`AppMotionTokens.currentTween()` 与 E-Ink 0ms 红线）。
5. **扩展 `app/src/main/java/io/legado/app/ui/widget/compose/AppSettingComponents.kt`**：
   - 确保 `AppManagementIconAction` 支持 `enabled: Boolean = true`，供业务层替代 M3 `IconButton`。
6. **扩展 `app/src/main/java/io/legado/app/ui/widget/compose/ListStatePlaceholder.kt`**：
   - `ListStatePlaceholder` 增加 `compact: Boolean = false`（非全屏卡片内嵌空态）；
   - `ListLoadingIndicator` 增加 `AppLoadingSize`（`Small` 16dp / `Medium` 36dp）与可选 `label: String? = null`。
7. **新建 `app/src/main/java/io/legado/app/ui/widget/compose/AppBottomActionBar.kt`**：
   - 统一 `navigationBarsPadding()`、顶边线 `AppStrokeTokens.current(Standard)`、壁纸玻璃/实底自动切换（复用 `LocalAppManagementGlassSignature` + `tokens.bottomBar`）及 `AppLayoutTokens.currentPageHorizontal()`。

### Task 1.2：更新 `docs/visual-design-system.md`
- 补全 `AppChoiceChip`、`AppStatusBadge`、`AppTextField`、`AppSegmentedTabBar`、`LegadoMiuixCheckbox`、`LegadoMiuixRadioButton`、`AppManagementIconAction`、`ListStatePlaceholder(compact)`、`ListLoadingIndicator(Small/Medium)`、`AppBottomActionBar` 的选型与使用契约。

### Task 1.3：扩充 `tools/check_ui_layout_tokens.py` + 单测 + 初始基线
- **文件**：`tools/check_ui_layout_tokens.py`、`tools/test_check_ui_layout_tokens.py`、`tools/ui_layout_baseline.json`
- 新增 4 项规则（均支持 `// ui-token-ignore` 显式豁免，`widget/compose/` 内建底层文件按需白名单）：
  1. `RAW_M3_CHECKBOX`：检测业务层 `Checkbox(`
  2. `RAW_M3_RADIO`：检测业务层 `RadioButton(`
  3. `RAW_M3_ICON_BUTTON`：检测业务层 `IconButton(` / `FilledIconButton(` / `FilledTonalIconButton(` / `OutlinedIconButton(`
  4. `RAW_M3_TEXT_FIELD`：检测业务层 `OutlinedTextField(` / `TextField(`
- 在 `tools/test_check_ui_layout_tokens.py` 补充 4 项规则的正反用例与豁免用例；生成当前存量基线。
- **Wave 1 验证 & Commit**：
  - `python3 -m unittest tools/test_check_ui_layout_tokens.py`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`feat(ui): add round-2 shared primitives and M3 raw-control gates`

---

## Wave 2：胶囊/徽标（Category 1）+ 分段/Tab 栏（Category 3）收口

### Task 2.1：23 个 `*Chip` 文件收口至 `AppChoiceChip`
- **完整清单**：
  - `association/ImportDialogComponents.kt`、`book/info/compose/BookInfoComposeRoute.kt`
  - `book/read/ReadAloudPlayerUi.kt`、`book/read/ReadAloudRoleUi.kt`、`book/read/TextActionMenu.kt`
  - `book/read/config/SpeakerGroupManageDialog.kt`、`book/read/config/SpeechVoiceRoutePicker.kt`
  - `book/search/SearchInputHelpScreen.kt`、`book/search/SearchScopeDialog.kt`、`book/search/SearchScreen.kt`
  - `book/source/debug/BookSourceDebugScreen.kt`、`code/config/ChangeThemeDialog.kt`
  - `main/ai/AiChatActivity.kt`、`main/ai/compose/AiProcessChain.kt`、`main/ai/compose/AiWorldBookManageScreen.kt`
  - `main/bookshelf/BookshelfConfigDialog.kt`、`main/bookshelf/BookshelfTagManageScreen.kt`、`main/bookshelf/compose/BookshelfComposeList.kt`
  - `main/explore/DiscoverySuiteManageActivity.kt`、`main/homepage/HomepageModuleManageContent.kt`
  - `rss/source/debug/RssSourceDebugScreen.kt`、`rss/subscription/RuleSubScreen.kt`、`widget/dialog/UrlOptionDialog.kt`

### Task 2.2：13 个 `*Pill` / `*Badge` 文件收口至 `AppStatusBadge`
- **完整清单**（纯预览画布如 `ArtFontPreviewComponents.kt` 保留示意逻辑，仅对齐 token）：
  - `book/character/compose/BookCharacterComposeScreens.kt`、`book/info/BookInfoScreen.kt`
  - `book/read/ReadAloudPlayerUi.kt`、`book/read/config/SpeakEngineDialog.kt`
  - `config/AiImageProviderManageScreen.kt`、`config/AiProviderManageActivity.kt`、`config/ArtFontPreviewComponents.kt`、`config/ReadingDecorCenterActivity.kt`
  - `main/ai/compose/AiChatScreen.kt`、`main/bookshelf/compose/BookshelfComposeItems.kt`、`main/bookshelf/compose/BookshelfComposeList.kt`
  - `main/explore/ExploreClassicScreen.kt`、`main/homepage/HomepageStateViews.kt`

### Task 2.3：9 个 `*Tab*` / `*Segment*` 文件收口至 `AppSegmentedTabBar`
- **完整清单**：
  - `book/character/compose/BookCharacterComposeScreens.kt`、`book/read/ReadAloudPlayerUi.kt`、`book/read/ReadAloudRoleUi.kt`
  - `book/read/config/ReaderComposeComponents.kt`、`book/toc/TocComposeScreen.kt`
  - `config/AiProviderEditScreen.kt`、`config/BookInfoManageScreen.kt`、`config/CoverCollectionManageScreen.kt`、`main/homepage/HomepageScreen.kt`
- **Wave 2 验证 & Commit**：
  - `python3 tools/check_visual_tokens.py --strict`
  - `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`refactor(ui): unify chips, status badges, and segmented tab bars`

---

## Wave 3：24 个表单输入框文件收口至 `AppTextField`（Category 2）

- **完整清单（24 文件）**：
  - `autoTask/AutoTaskEditScreen.kt`、`book/bookmark/BookmarkDialog.kt`、`book/character/compose/BookCharacterComposeScreens.kt`
  - `book/import/remote/ServerConfigDialog.kt`、`book/read/config/HttpTtsEditDialog.kt`、`book/read/config/PageKeyDialog.kt`、`book/read/config/ReaderTemplateDialog.kt`
  - `book/toc/TocComposeScreen.kt`、`config/AiImageProviderEditScreen.kt`、`config/AiProviderEditScreen.kt`
  - `config/BubbleEditDialog.kt`、`config/CheckSourceConfig.kt`、`config/ComposeDirectLinkUploadDialog.kt`、`config/CoverRuleConfigDialog.kt`
  - `config/RelaySettingsActivity.kt`、`config/TopBarEditDialog.kt`、`config/UnifiedPackageEditorDialogs.kt`
  - `login/SourceLoginDialog.kt`、`main/ai/AiChatActivity.kt`、`main/ai/compose/AiWorldBookManageScreen.kt`
  - `main/bookshelf/smartgroup/RuleEditDialog.kt`、`main/explore/DiscoverySuiteManageActivity.kt`、`main/homepage/HomepageModuleManageContent.kt`
  - `rss/subscription/RuleSubEditComposeDialog.kt`
- **原则**：保持原有校验、键盘类型、多行高度和焦点联动逻辑不变，彻底移除业务层手写输入框样板代码。
- **Wave 3 验证 & Commit**：
  - `python3 tools/check_visual_tokens.py --strict`
  - `python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`refactor(ui): unify form text fields onto AppTextField`

---

## Wave 4：剩余基础控件与状态占位收口（Category 4）

### Task 4.1：15 个 `Checkbox` + 3 个 `RadioButton` 收口至 `LegadoMiuixCheckbox` / `LegadoMiuixRadioButton`
- **Checkbox（15 文件）**：
  - `association/ImportDialogComponents.kt`、`book/cache/CacheChapterDialog.kt`、`book/group/GroupEditDialog.kt`、`book/group/GroupSelectDialog.kt`
  - `book/import/ImportBookScreen.kt`、`book/info/compose/BookInfoComposeRoute.kt`、`book/read/config/ContentSelectMenuConfigDialog.kt`、`book/read/config/SpeakerGroupManageDialog.kt`
  - `book/search/SearchScopeDialog.kt`、`code/config/SettingsDialog.kt`、`config/AiImageProviderEditScreen.kt`、`config/AiProviderEditScreen.kt`
  - `config/AppearanceStudioScreen.kt`、`config/ComposeDirectLinkUploadDialog.kt`、`main/explore/DiscoverySuiteManageActivity.kt`
- **RadioButton（3 文件）**：
  - `book/read/config/ContentSelectMenuConfigDialog.kt`、`book/search/SearchScopeDialog.kt`、`config/coverhtml/CoverHtmlActivity.kt`

### Task 4.2：9 个 `IconButton` 文件收口至 `AppManagementIconAction`
- **完整清单**：
  - `book/changesource/ChangeSourceComposeItems.kt`、`book/group/GroupManageDialog.kt`、`book/group/GroupSelectDialog.kt`
  - `book/read/config/ClickActionConfigDialog.kt`、`book/toc/TocComposeScreen.kt`、`login/SourceLoginDialog.kt`
  - `main/ai/compose/AiChatScreen.kt`、`main/ai/compose/AiWorldBookManageScreen.kt`、`widget/dialog/PhotoDialog.kt`

### Task 4.3：14 个手写 `*Empty*` + 31 个 `CircularProgressIndicator` 文件收口
- **空态（14 文件）**：`autoTask/AutoTaskScreen.kt`、`book/character/compose/BookCharacterComposeScreens.kt`、`book/toc/TocComposeScreen.kt`、`config/AiImageProviderManageScreen.kt`、`config/AiProviderManageActivity.kt`、`main/ai/AiChatActivity.kt`、`main/ai/compose/AiChatScreen.kt`、`main/ai/compose/AiToolPreviewDialog.kt`、`main/bookshelf/BookshelfTagManageScreen.kt`、`main/explore/DiscoverySuiteHomeScreen.kt`、`main/explore/DiscoverySuiteManageActivity.kt`、`main/homepage/HomepageStateViews.kt`、`main/librarysearch/LibrarySearchActivity.kt`、`main/my/MySettingsScreen.kt`。
- **加载指示器（31 文件）**：按场景替换至 `ListLoadingIndicator(size = AppLoadingSize.Small / Medium)`（特殊自定义动画如听书波形除外）。
- **Wave 4 验证 & Commit**：
  - `python3 tools/check_visual_tokens.py --strict`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`refactor(ui): unify checkboxes, radios, icon actions, empty states, and loading indicators`

---

## Wave 5：底部操作条收口（Category 5）+ 门禁收紧至 0 违规

### Task 5.1：4 个标准业务底栏迁至 `AppBottomActionBar`
- `book/changesource/ChangeSourceComposeItems.kt`（`ChangeSourceBottomBar`）
- `book/info/BookInfoScreen.kt`（`BookInfoBottomActionBar`）
- `book/toc/TocComposeScreen.kt`（`TocBottomBar`）
- `main/explore/DiscoverySuiteManageActivity.kt`（`EditorBottomBar`）

### Task 5.2：2 个阅读器浮层底栏仅对齐 Token（不改特有布局）
- `book/read/ReadMenuComposeComponents.kt`（`ReadMenuActionBar`）
- `book/read/ShareNotePreviewOverlay.kt`（`ShareNoteActionBar`）
- 核对并统一顶边线（`AppStrokeTokens.current(Standard)`）、安全区（`navigationBarsPadding()`）与玻璃/E-Ink 材质口径。

### Task 5.3：清零门禁基线并执行最终全量验收
- 清空 `tools/ui_layout_baseline.json` 中新增 4 项（`RAW_M3_CHECKBOX`、`RAW_M3_RADIO`、`RAW_M3_ICON_BUTTON`、`RAW_M3_TEXT_FIELD`）的全部存量记录。
- **Wave 5 Commit**：`refactor(ui): unify bottom action bars and tighten round-2 M3 control gates`

---

## 最终全量验收清单（全部必须 PASS）

1. `python3 tools/check_visual_tokens.py --strict`
2. `python3 tools/check_ui_layout_tokens.py --strict`
3. `python3 tools/check_ui_component_governance.py`
4. `python3 tools/check_compose_theme_coverage.py`
5. `python3 -m unittest tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py`
6. `./gradlew :app:assembleAppDebug`
7. `./gradlew :app:testAppDebugUnitTest`
8. `git status --short` 与 `git diff --name-only 4d36f7e06..HEAD` 确认未触碰 6 个冻结文件与 `.dsh/dsh-memory/`。
