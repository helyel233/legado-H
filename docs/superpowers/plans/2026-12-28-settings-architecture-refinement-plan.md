# Settings Architecture & Interaction Refinement Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (or superpowers:subagent-driven-development) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eliminate setting entry dead-ends, standardize parent-child visual & enablement hierarchy, upgrade `SettingSpecs` control semantics, and reorganize key config screens (`AiConfig`, `BackupConfig`, `UiLayout`, `AudioConfig`) across 4 incremental waves without breaking any `PreferKey` persistence or file-size baselines.

**Architecture:** First extend the declarative settings engine (`SettingSpecs`, `SettingSpecScreen`, `ComposeSettingFragment`, `SettingsSearchIndex`) with backward-compatible fields (`indentLevel`, `fallbackTargetKey`, `valueBadge`, `danger`, `allowNumericInput`) and unified choice-dialog routing. Then wire unreachable entry points and breadcrumbs across hub activities, apply the binary parent-child rule (`visible + fallbackTargetKey` for exclusive modes; `indentLevel = 1 + enabled` for switch dependents) across all secondary pages, and finally reorganize `AiConfigFragment`, `BackupConfigFragment` (extracting `BackupConfigSpecBuilder` to stay under its 1488-line ratchet), and shared ReadAloud spec items.

**Tech Stack:** Kotlin, Jetpack Compose, AndroidX Fragment, `LegadoComposeTheme` / `AppSettingComponents` / `AppComposeTopBar`, Python static gate scripts (`tools/check_*.py`).

**Spec:** [docs/superpowers/specs/2026-12-28-settings-architecture-refinement-design.md](../specs/2026-12-28-settings-architecture-refinement-design.md)

## Global Constraints

- **Zero `PreferKey` churn**: Never rename, delete, or change defaults of any existing `PreferKey` constant or underlying storage/service logic.
- **File-size ratchet (`tools/file_size_baseline.json`)**:
  - `app/src/main/java/io/legado/app/ui/config/BackupConfigFragment.kt` MUST stay `<= 1488` lines.
  - `app/src/main/java/io/legado/app/ui/config/AppearanceKitActivity.kt` MUST stay `<= 1508` lines.
  - `app/src/main/java/io/legado/app/ui/book/read/config/ReadAloudConfigDialog.kt` MUST stay `<= 1478` lines.
- **Test-compile safety**: Do NOT delete `app/src/main/java/io/legado/app/ui/config/ExploreGlassPreview.kt` (referenced by `ExploreGlassPreviewPipelineTest.kt`); only delete zero-reference `ExploreGlassConfigFragment.kt`.
- **String locales**: Default `app/src/main/res/values/strings.xml` MUST be English; `app/src/main/res/values-zh/strings.xml` MUST be Chinese.
- **Role boundary (per workspace rules & `docs/harness-test-contract.md`)**: Antigravity delivers production code, `./gradlew :app:compileAppDebugKotlin`, and Python static gates only. Unit test authoring/execution (`:app:testAppDebugUnitTest`), APK assembly, and Git commits are explicitly separated for the independent test/review harness or user.

## Review Focus

1. **Search click on a mode-hidden item (e.g., `KEY_DISCOVERY_SUITE` while in classic/modern mode, or `KEY_S3_CONTAINER_MANAGE` while WebDAV is selected)**: Must open the target `ConfigActivity`, detect missing visible item, scroll to and highlight `fallbackTargetKey` (`KEY_DISCOVERY_MODE` / `PreferKey.cloudStorageType`), and display a non-crashing toast instead of silently doing nothing or throwing.
2. **`SettingChoiceSpec` triggered from search deep-link vs. direct tap**: Options with `<= 5` plain items show anchored popup on tap and gracefully fall back to `showComposeChoiceListDialog` if `choiceAnchor` is null on search deep-link; options with `> 5` items, icons, or descriptions always open `showComposeChoiceListDialog` in both paths.
3. **Zero-headroom file-size ratchets**: `BackupConfigFragment.kt` (1488L baseline) must shrink via `BackupConfigSpecBuilder.kt`, `AppearanceKitActivity.kt` (1508L baseline) must stay `<= 1508L`, and `ReadAloudConfigDialog.kt` (1478L baseline) must shrink via `ReadAloudCommonSettingItems.kt`.
4. **Disabled child rows & slider numeric input**: Clicking a disabled indented child (`enabled = false`) or disabled slider value badge must be a no-op; entering an out-of-range number in `allowNumericInput` must be clamped to `valueRange`.
5. **`check_settings_mapping.py` four-way integrity**: After moving `COVER_CONFIG` breadcrumb to `listOf(R.string.config_category_appearance, R.string.appearance_studio_title)` and removing dead `ConfigTag.COVER_CONFIG` from `MyFragment.handleRowClick`, all 5 checks in `check_settings_mapping.py` (including parent section match via `parents[0]`) and `MyFragment.verifySubSearchOwners()` must pass with zero warnings/errors.

---

## File Structure

- **Wave 1 (Engine & Search Protocol)**:
  - Modify: `app/src/main/java/io/legado/app/ui/config/compose/SettingSpecs.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/compose/SettingSpecScreen.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/compose/ComposeSettingFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/SettingsSearchIndex.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/main/my/MySettingsScreen.kt`
- **Wave 2 (Entry Closure, Dead-Page Cleanup & Breadcrumbs)**:
  - Modify: `app/src/main/java/io/legado/app/ui/config/AppearanceStudioScreen.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/AppearanceKitActivity.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/ConfigActivity.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/AdvancedConfigFragment.kt`
  - Delete: `app/src/main/java/io/legado/app/ui/config/ExploreGlassConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/RelaySettingsActivity.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/ReadingDecorCenterActivity.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/S3ContainerManageScreen.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/LibraryContainerManageScreen.kt`
  - Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`
- **Wave 3 (Parent-Child Protocol & Control Normalization across Secondary Pages)**:
  - Modify: `app/src/main/java/io/legado/app/ui/config/UiLayoutConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/CoverConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/ReadingConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/NetworkConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/NetworkDnsConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/MangaVideoConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/AdvancedConfigFragment.kt`
- **Wave 4 (Major Screen Reorganization & Deduplication)**:
  - Modify: `app/src/main/java/io/legado/app/ui/config/AiConfigFragment.kt`
  - Create: `app/src/main/java/io/legado/app/ui/config/BackupConfigSpecBuilder.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/BackupConfigFragment.kt`
  - Create: `app/src/main/java/io/legado/app/ui/config/ReadAloudCommonSettingItems.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/config/AudioConfigFragment.kt`
  - Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadAloudConfigDialog.kt`

---

## Wave 1: 控件底座与搜索回退协议升级

### Task 1: 扩展 `SettingSpecs` 契约与 `SettingSpecScreen` 渲染能力

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/compose/SettingSpecs.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/compose/SettingSpecScreen.kt`

**Interfaces:**
- Produces:
  - `SettingItemSpec.indentLevel: Int` (default `0`), `SettingItemSpec.fallbackTargetKey: String?` (default `null`) on all 4 `Setting*Spec` data classes.
  - `SettingActionSpec.valueBadge: CharSequence? = null`, `SettingActionSpec.danger: Boolean = false`.
  - `SettingSliderSpec.allowNumericInput: Boolean = false`.
  - Top-level pure helper `internal fun shouldUseChoiceListDialog(item: SettingChoiceSpec): Boolean` in `SettingSpecs.kt` (`item.options.size > 5 || item.options.any { !it.description.isNullOrBlank() || !it.iconName.isNullOrBlank() }`).

- [ ] **Step 1: Extend `SettingSpecs.kt` data classes and add `shouldUseChoiceListDialog`**
  - Add `val indentLevel: Int` and `val fallbackTargetKey: String?` to `SettingItemSpec` and with defaults `= 0` / `= null` to `SettingSwitchSpec`, `SettingChoiceSpec`, `SettingSliderSpec`, `SettingActionSpec`.
  - Add `val valueBadge: CharSequence? = null` and `val danger: Boolean = false` to `SettingActionSpec`.
  - Add `val allowNumericInput: Boolean = false` to `SettingSliderSpec`.
  - Add `internal fun shouldUseChoiceListDialog(item: SettingChoiceSpec): Boolean`.

- [ ] **Step 2: Render `indentLevel`, `valueBadge`, `danger`, unified Choice dispatch, and slider numeric tap in `SettingSpecScreen.kt`**
  - In `SettingRow`:
    - When `item is SettingActionSpec && item.danger`, pass `danger = true, dangerColor = colors.danger` to `appSettingRowDecoration(...)`, and render title text with `if (item.enabled) colors.danger else colors.disabledText` inside `SettingText`.
    - When `item.indentLevel > 0`, add leading indent padding `(item.indentLevel.coerceAtMost(2) * 16).dp` and a subtle `2.dp` vertical guide bar (`colors.divider` when enabled, `colors.disabledText.copy(alpha = 0.35f)` when disabled) inside the row before `SettingText`.
    - In `openChoicePopup(choice)`, check `if (shouldUseChoiceListDialog(choice) || choiceAnchor == null) { onItemClick(choice); return }` so `>5` items or rich options use the unified list dialog.
    - In the `is SettingActionSpec` trailing slot: if `!item.valueBadge.isNullOrBlank()`, render a compact neutral pill (`Color(colors.slot)` background, `RoundedCornerShape(miuixPalette.actionRadius ?: 12.dp)`, `labelMedium` text in `if (item.enabled) colors.secondaryText else colors.disabledText`) before the optional `ic_arrow_right` chevron.
  - In `SettingSliderRow`:
    - Support `item.indentLevel > 0` with the same leading indent + vertical guide bar.
    - When `item.allowNumericInput && item.enabled`, make the trailing value text a clickable neutral pill that invokes `onItemClick(item)` (pass `onItemClick` into `SettingSliderRow`).

---

### Task 2: 升级 `ComposeSettingFragment`、`SettingsSearchIndex` 与 `MySettingsScreen`

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/compose/ComposeSettingFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/SettingsSearchIndex.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MySettingsScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- Consumes: Task 1's `SettingItemSpec.indentLevel`, `SettingItemSpec.fallbackTargetKey`, `SettingActionSpec.valueBadge`, `SettingActionSpec.danger`, `SettingSliderSpec.allowNumericInput`.
- Produces:
  - Updated helper signatures in `ComposeSettingFragment`:
    - `protected fun switch(..., enabled: Boolean = true, indentLevel: Int = 0, fallbackTargetKey: String? = null)`
    - `protected fun choice(..., enabled: Boolean = true, indentLevel: Int = 0, fallbackTargetKey: String? = null)` (no longer auto-fills `summary` with `choiceDisplayLabel`)
    - `protected fun intChoice(..., enabled: Boolean = true, indentLevel: Int = 0, fallbackTargetKey: String? = null)` (same)
    - `protected fun numberAction(..., valueBadge: CharSequence? = null, enabled: Boolean = true, indentLevel: Int = 0, fallbackTargetKey: String? = null)`
  - `SettingsSearchIndex.Entry.fallbackTargetKey: String? = null`
  - `MySettingsSubSearchItem.fallbackTargetKey: String? = null`

- [ ] **Step 1: Update `ComposeSettingFragment.kt` helpers, slider numeric input, and hidden-item fallback routing**
  - Update `switch`, `choice`, `intChoice`, `numberAction` signatures as above; remove `?: choiceDisplayLabel(options, selectedValue)` from `choice` and `intChoice`.
  - In `handleItemClick(item)`: for `is SettingSliderSpec`, when `item.allowNumericInput && item.enabled`, open `showComposeNumberPickerDialog(title = item.title, value = item.value, minValue = item.valueRange.first, maxValue = item.valueRange.last) { next -> item.onValueChange(next.coerceIn(item.valueRange)); item.onValueChangeFinished?.invoke() }`.
  - In `consumeMissingTarget()`: before falling through to `onTargetKeyUnresolved`, resolve fallback key from `activity?.intent?.getStringExtra("fallbackTargetKey")?.takeIf { it.isNotBlank() }` or by scanning all `buildPageSpec().sections.flatMap { it.items }` for matching `key == unresolvedKey || unresolvedKey in searchKeys` and reading `fallbackTargetKey`. If resolved and not yet retried (`fallbackAttempted`), set `fallbackAttempted = true`, clear `fallbackTargetKey` extra, call `requestScrollTo(fallbackKey)`, and show `toastOnUi(R.string.setting_search_switch_parent_hint)`.

- [ ] **Step 2: Index fallback-bearing hidden items in `SettingsSearchIndex.kt` and forward in `MyFragment.kt`**
  - Add `val fallbackTargetKey: String? = null` to `SettingsSearchIndex.Entry` and `MySettingsSubSearchItem`.
  - In `SettingsSearchIndex.build()`, change `.filter { it.visible }` to `.filter { it.visible || it.fallbackTargetKey != null }` and copy `fallbackTargetKey = fallbackTargetKey` in `SettingItemSpec.toEntry()`.
  - In `MyFragment.buildSubSearchItems()` and `MyFragment.handleRowClick()`, forward `fallbackTargetKey` via `putExtra("fallbackTargetKey", it)` when launching `ConfigActivity`.
  - Add bilingual string `setting_search_switch_parent_hint` (ZH: `当前模式下未启用此项，已定位到上级模式开关` / EN: `Not active in the current mode; jumped to its parent mode switch`).

- [ ] **Step 3: Fix `MySettingsScreen.ServiceSwitchRow` accessibility**
  - Replace `.clickable(interactionSource = interactionSource, indication = null, role = Role.Switch, onClick = onClick)` in `ServiceSwitchRow` with `.toggleable(value = state.checked, interactionSource = interactionSource, indication = null, role = Role.Switch, onValueChange = onCheckedChange)` (aligning with `SettingSpecScreen.settingRowClick`). Check `MyFragment` `AutoTaskService` click behavior (`handleAutoTaskServiceClick` simply negates pref boolean, identical to `onCheckedChange`).

- [ ] **Step 4: Wave 1 verification (compile + static gates)**
  - Run `./gradlew :app:compileAppDebugKotlin`
  - Run `python3 tools/check_settings_mapping.py && python3 tools/check_r58_resources.py && python3 tools/check_ui_component_governance.py && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_file_size.py`
  - Expected: Compile SUCCESS + all static gates PASS.

---

## Wave 2: 入口闭环、死页下线与全独立页面包屑

### Task 3: 闭环封面设置入口并清理 `MyFragment` 死分支

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/AppearanceStudioScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AppearanceKitActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/ConfigActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/my/MyFragment.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- Produces: `AppearanceStudioScreen(..., onOpenCoverConfig: () -> Unit)` parameter; `ConfigActivity.breadcrumbOf(ConfigTag.COVER_CONFIG)` returning `外观与界面 › 外观中心`.

- [ ] **Step 1: Add Cover Config entry in `AppearanceStudioScreen.kt` & wire in `AppearanceKitActivity.kt`**
  - Add `onOpenCoverConfig: () -> Unit` to `AppearanceStudioScreen`.
  - Inside `item("5_cover_slot_packages")`'s `headerExtra`, below `CoverSlotFollowModeBanner`, render a compact clickable row (`CoverConfigEntryBanner`) with title `stringResource(R.string.cover_config)`, subtitle `stringResource(R.string.cover_config_summary)`, and trailing `ic_arrow_right`, invoking `onOpenCoverConfig`.
  - In `AppearanceKitActivity.installComposeContent()`, pass `onOpenCoverConfig = { startActivity<ConfigActivity> { putExtra("configTag", ConfigTag.COVER_CONFIG) } }`. Verify `AppearanceKitActivity.kt` stays `<= 1508` lines (compact an existing blank line or multi-line call if needed so net line delta `<= 0`).

- [ ] **Step 2: Align `ConfigActivity.breadcrumbOf` and remove dead branch in `MyFragment.handleRowClick`**
  - In `ConfigActivity.breadcrumbOf()`, move `ConfigTag.COVER_CONFIG` into its own branch returning `listOf(R.string.config_category_appearance, R.string.appearance_studio_title)`.
  - In `MyFragment.handleRowClick()`, remove unused `ConfigTag.COVER_CONFIG` from the direct-launch `when` branch.

---

### Task 4: 迁移失联玻璃性能开关、下线 `ExploreGlassConfigFragment`、补独立页面包屑与搜索

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/AdvancedConfigFragment.kt`
- Delete: `app/src/main/java/io/legado/app/ui/config/ExploreGlassConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/RelaySettingsActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/SettingsSearchIndex.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AppearanceStudioScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/ReadingDecorCenterActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/S3ContainerManageScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/LibraryContainerManageScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

- [ ] **Step 1: Move glass performance toggles into `AdvancedConfigFragment.kt` and delete `ExploreGlassConfigFragment.kt`**
  - In `AdvancedConfigFragment.buildPageSpec()` under `perf_rendering_section`, append:
    - `switch(key = PreferKey.exploreGlassHardwareBlur, title = str(R.string.explore_glass_hardware_blur), summary = str(R.string.explore_glass_hardware_blur_summary), defaultValue = true, visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S, searchKeys = listOf("真高斯", "硬件加速", "GPU", "RenderEffect", "软件模糊"))`
    - `switch(key = PreferKey.exploreGlassAnimatedSolid, title = str(R.string.explore_glass_animated_solid), summary = str(R.string.explore_glass_animated_solid_summary), defaultValue = true, searchKeys = listOf("动图", "gif", "webp", "壁纸", "首帧"))`
  - Delete `app/src/main/java/io/legado/app/ui/config/ExploreGlassConfigFragment.kt` (leave `ExploreGlassPreview.kt` untouched because `ExploreGlassPreviewPipelineTest.kt` depends on it).

- [ ] **Step 2: Add `ActivitySearchSource` to `RelaySettingsActivity` and breadcrumbs to 5 standalone screens**
  - Add `companion object : ActivitySearchSource` on `RelaySettingsActivity` returning an `Entry` with `ownerKey = "publicWebRelay"`, `key = "activity_public_web_relay"`, title `context.getString(R.string.public_web_relay)`, summary `context.getString(R.string.public_web_relay_summary)`, aliases `listOf("Cloudflare", "Worker", "公网", "转发", "配对", "分享链接", "relay")`, and register `RelaySettingsActivity::class.java.name to RelaySettingsActivity` in `SettingsSearchIndex.activitySourceRegistry`.
  - Pass `subtitle` to `AppComposeTopBar` in:
    - `AppearanceStudioScreen`: `stringResource(R.string.config_category_appearance)`
    - `ReadingDecorCenterScreen`: `stringResource(R.string.config_category_reading_experience)`
    - `RelaySettingsScreen`: `stringResource(R.string.config_category_network_sync)`
    - `S3ContainerManageScreen` & `LibraryContainerManageScreen`: `"${stringResource(R.string.config_category_network_sync)} › ${stringResource(R.string.backup_restore)}"`

- [ ] **Step 3: Refresh outdated top-level summaries in `values/strings.xml` and `values-zh/strings.xml`**
  - Update `web_dav_set_import_old` and `ai_setting_summary` in both `values/strings.xml` (English) and `values-zh/strings.xml` (Chinese).

- [ ] **Step 4: Wave 2 verification (compile + static gates)**
  - Run `./gradlew :app:compileAppDebugKotlin`
  - Run `python3 tools/check_settings_mapping.py && python3 tools/check_r58_resources.py && python3 tools/check_ui_component_governance.py && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_file_size.py`
  - Expected: Compile SUCCESS + all static gates PASS (including `AppearanceKitActivity.kt <= 1508`).

---

## Wave 3: 全量父子联动规范与控件统一

### Task 5: 规范 `UiLayoutConfigFragment`、`CoverConfigFragment`、`ReadingConfigFragment`

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/UiLayoutConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/CoverConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/ReadingConfigFragment.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

- [ ] **Step 1: Refine `UiLayoutConfigFragment.kt`**
  - Move `PreferKey.uiTactileHaptics` out of `ui_layout_section_structure` into the 3rd section and update `theme_category_status_bar` copy (or introduce `ui_layout_section_system_haptics`: ZH `图标、状态栏与触觉` / EN `Icons, Status Bar & Haptics`).
  - Set `homepageLayoutMode`: `enabled = MainBottomNavConfig.isVisible(MainBottomNavConfig.KEY_HOMEPAGE), indentLevel = 1` (and call `refreshSettings()` when `KEY_HOMEPAGE_VISIBLE` toggles).
  - Add `fallbackTargetKey = PreferKey.mainLayoutPreset` on `defaultTopBarShowSearch`, `floatingBottomBarHideSearch`, `bottomBarSidebarGravity`, `topBarExpandFilters`, `topBarHideFilterToggle`; `fallbackTargetKey = KEY_DISCOVERY_MODE` on `KEY_DISCOVERY_SUITE` and `PreferKey.discoveryPageLayout`; `fallbackTargetKey = KEY_RSS_MODE` on `PreferKey.rssSourceLayout`.
  - Remove redundant selected-label echo from `KEY_DISCOVERY_MODE` and `KEY_RSS_MODE` summaries (set `summary = null` on `KEY_RSS_MODE` and descriptive summary on `KEY_DISCOVERY_MODE`).

- [ ] **Step 2: Refine `CoverConfigFragment.kt`**
  - Split into 2 titled sections: `cover_section_loading` (`封面加载与规则` / `Cover Loading & Rules`: `loadCoverOnlyWifi`, `loadCoverHighQuality`, `bookCoverShadow`, `KEY_COVER_RULE` with `navigates = true`) and `cover_section_default_html` (`默认与 HTML 封面` / `Default & HTML Cover`: `useDefaultCover`, `coverHtmlEnable`, `KEY_COVER_HTML_CODE` with `enabled = coverHtmlEnabled, indentLevel = 1, navigates = true`).

- [ ] **Step 3: Refine `ReadingConfigFragment.kt`**
  - Add section title `reading_content_interaction_section` (`正文交互` / `Text Interaction`) to section 0 and set `navigates = true` on `contentSelectMenuConfig`.
  - On `preDownloadNum`: add `valueBadge = AppConfig.preDownloadNum.toString()`.
  - On `preDownloadWifiOnly`: set `enabled = AppConfig.preDownloadNum > 0 || booleanSetting(PreferKey.prefetchNextChapter, true), indentLevel = 1`.
  - On `onlyUpdateRead`: switch from `visible = autoRefresh` to `visible = true, enabled = booleanSetting(PreferKey.autoRefresh, false), indentLevel = 1`.
  - On review cache children (`reviewSnapshotTtlDays`, `autoPruneOldReviewCache`, `reviewPreheatWifiOnly`): switch from `visible = cacheEnabled` to `visible = true, enabled = cacheEnabled, indentLevel = 1`.
  - Remove duplicate selected-label `summary` on `reviewSnapshotTtlDays` and `reviewOpenMode`.
  - Set `danger = true` on `KEY_CLEAR_ALL_REVIEW_CACHE`.

---

### Task 6: 规范 `NetworkConfigFragment`、`NetworkDnsConfigFragment`、`MangaVideoConfigFragment`、`AdvancedConfigFragment`

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/NetworkConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/NetworkDnsConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/MangaVideoConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AdvancedConfigFragment.kt`

- [ ] **Step 1: Refine `NetworkConfigFragment.kt` & `NetworkDnsConfigFragment.kt`**
  - In `NetworkConfigFragment`: fold `networkDns` into the top of `network_connection_section` (eliminating untitled 1-item section); add `indentLevel = 1, fallbackTargetKey = PreferKey.webService` on `webServiceCopyAddress` and `webServiceOpenBrowser`; add `valueBadge` to `webPort` and `threadCount`; add `navigates = true` to `checkSource` and `uploadRule`.
  - In `NetworkDnsConfigFragment`:
    - Convert `dns_provider` from `SettingActionSpec` to `SettingChoiceSpec` backed by `DohProvider.presets` (`selectedValue = selected?.id.orEmpty()`, `labelOverride = if (selected == null) str(R.string.dns_provider_custom) else null`, `enabled = config.enabled`, `indentLevel = 1`).
    - Apply `enabled = config.enabled` to `dns_custom` (`indentLevel = 1`), all `dns_scope_*` items, `dns_rule_add` & `dns_rule_*` items, and `dns_ipv6` / `dns_local` / `dns_fallback`. Keep `dns_restart`, `dns_test_host`, `dns_benchmark`, `customHosts`, and `dns_help` enabled regardless of `config.enabled`.

- [ ] **Step 2: Refine `MangaVideoConfigFragment.kt` & `AdvancedConfigFragment.kt`**
  - In `MangaVideoConfigFragment`: set `indentLevel = 1, allowNumericInput = true` on `PreferKey.mangaEInkThreshold`; set `valueBadge = AppConfig.mangaPreDownloadNum.toString()` on `mangaPreDownloadNum`; set `navigates = true` on `mangaFooterConfig`, `mangaColorFilter`, and `videoSetting`.
  - In `AdvancedConfigFragment`: set `danger = true` on `PreferKey.cleanCache`, `PreferKey.clearWebViewData`, `PreferKey.shrinkDatabase`; set `valueBadge` on `bitmapCacheSize` (`"${AppConfig.bitmapCacheSize} MB"`), `imageRetainNum`, `sourceEditMaxLine`.

- [ ] **Step 3: Wave 3 verification (compile + static gates)**
  - Run `./gradlew :app:compileAppDebugKotlin`
  - Run `python3 tools/check_settings_mapping.py && python3 tools/check_r58_resources.py && python3 tools/check_ui_component_governance.py && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_file_size.py`
  - Expected: Compile SUCCESS + all static gates PASS.

---

## Wave 4: 重点页架构重整与朗读配置去重

### Task 7: 重排 `AiConfigFragment` 并升级其控件与联动

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/config/AiConfigFragment.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

- [ ] **Step 1: Reorder sections into 5 task-ordered groups and upgrade controls**
  - Group 1 (`ai_section_model_image`, moved to top): `KEY_MANAGE_PROVIDERS`, `KEY_DEFAULT_MODEL_SETTINGS` (`navigates = true`), `KEY_IMAGE_PROVIDER_MANAGE`, `KEY_IMAGE_GALLERY`.
  - Group 2 (`ai_assistant`): `PreferKey.aiAssistantEnabled` (master switch), followed by dependent items (`indentLevel = 1, enabled = aiEnabled`): `PreferKey.aiEnterToSend`, `PreferKey.aiThinkingToolbarEnabled`, `KEY_CONTEXT_COMPRESSION` (`navigates = true`), `KEY_AI_WORKSPACE`.
  - Group 3 (`ai_section_tools_knowledge`: `工具、技能与知识` / `Tools, Skills & Knowledge`, items gated by `enabled = aiEnabled`): `PreferKey.aiSkillPrompt` (fold「导入默认技能」as first action inside `showManageSkillsDialog`, removing standalone `KEY_IMPORT_DEFAULT_SKILL` row), `KEY_MANAGE_NATIVE_TOOLS`, `PreferKey.aiAgentMaxToolRounds` (`valueBadge = AppConfig.aiAgentMaxToolRounds.toString()`), `PreferKey.aiReadToolMode` (convert to **`SettingChoiceSpec`**), `KEY_WORLD_BOOK_MANAGE`, `KEY_MANAGE_MCP_SERVERS` (fold「添加 MCP 服务器」into `showManageMcpServersDialog`, removing separate `KEY_ADD_MCP_SERVER` row).
  - Group 4 (`ai_section_privacy_usage`): `KEY_CONTENT_CONSENT`, `KEY_USAGE_BUDGET`.
  - Group 5 (`ai_web_tools` + collapsible advanced tuning): put `PreferKey.aiTavilyApiKey` first; gate `PreferKey.aiTavilyEnabled` with `enabled = AppConfig.aiTavilyApiKey.isNotBlank() || booleanSetting(PreferKey.aiTavilyEnabled, false)` (allows turning off if somehow on, prevents turning on with empty key); convert `aiTavilyTopic` & `aiTavilySearchDepth` to **`SettingChoiceSpec`**, convert `aiTavilyMaxResults` (1..10) to **`SettingSliderSpec`**, and gate all 4 tuning items with `enabled = tavilyEnabled`.
  - Delete now-unused dialog helpers (`showReadToolModeDialog`, `showTavilyTopicDialog`, `showTavilySearchDepthDialog`, `showTavilyMaxResultsDialog`) so file stays lean.

---

### Task 8: 重排 `BackupConfigFragment`（抽离 `BackupConfigSpecBuilder`）与朗读配置去重

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/config/BackupConfigSpecBuilder.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/BackupConfigFragment.kt`
- Create: `app/src/main/java/io/legado/app/ui/config/ReadAloudCommonSettingItems.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AudioConfigFragment.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadAloudConfigDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-zh/strings.xml`

**Interfaces:**
- Produces:
  - `internal object BackupConfigSpecBuilder` with `fun build(callbacks: Callbacks): SettingPageSpec`
  - `internal object ReadAloudCommonSettingItems` with `fun buildPlaybackControlItems(...)` and `fun buildReadAloudCoreItems(...)`

- [ ] **Step 1: Extract `BackupConfigSpecBuilder.kt` and reorganize `BackupConfigFragment` into 3 clear sections**
  - Move `buildPageSpec()` section construction into `BackupConfigSpecBuilder.kt` with 3 sections:
    1. `backup_section_actions` (`备份与恢复操作` / `Backup & Restore Actions`): `backupPath`, `KEY_WEB_DAV_BACKUP` (on click: when `AppConfig.backupAssetsSeparately`, open explicit choice sheet「完整备份 / 仅备份资产包」instead of hiding split backup behind long-press; keep `onLongClick` intact), `KEY_WEB_DAV_RESTORE` (on click: when cloud account configured, offer「云端恢复 / 本地恢复」explicitly; keep `onLongClick` intact), `KEY_IMPORT_OLD`.
    2. `web_dav_set` (Cloud Storage & Sync): `cloudStorageType` → WebDAV group (`KEY_WEB_DAV_ACCOUNT_MANAGE`, `webDavDir` with `fallbackTargetKey = PreferKey.cloudStorageType`) / S3 group (`KEY_S3_CONTAINER_MANAGE`, `autoSwitchS3Container` with `fallbackTargetKey = PreferKey.cloudStorageType`) → shared cloud items (`webDavDeviceName`, `KEY_LIBRARY_CONTAINER_MANAGE`, `webDavDeleteOldBackup`, `webDavBackupCover`, `syncThemePackages`, `syncBookProgress`, `syncBookProgressPlus` with `indentLevel = 1, enabled = syncBookProgress`).
    3. `backup_section_policy` (`备份与恢复策略` / `Backup & Restore Policy`): `restoreIgnore` (`navigates = true`), `backupBookFiles`, `backupAssetsSeparately`, `backupLargeMediaAssets` (`indentLevel = 1, enabled = AppConfig.backupAssetsSeparately`), `onlyLatestBackup`, `autoCheckNewBackup`, `autoBackupOnShelfChange`, `overwriteShelfOnRestore`.
  - Verify `BackupConfigFragment.kt` drops well below its 1488-line baseline.

- [ ] **Step 2: Deduplicate shared ReadAloud specs into `ReadAloudCommonSettingItems.kt`**
  - Create `ReadAloudCommonSettingItems.kt` holding the 10 shared `SettingItemSpec` builders (with `pauseReadAloudWhilePhoneCalls` having `indentLevel = 1, enabled = AppConfig.ignoreAudioFocus`, `ttsSpeechRate` having `indentLevel = 1, enabled = !AppConfig.ttsFlowSys` and `summary = null` to remove duplicate speed readout).
  - Update `AudioConfigFragment` (also setting `navigates = true` on `KEY_READ_ALOUD_DETAIL`) and `ReadAloudConfigDialog.ReadAloudPreferenceFragment` (`baseItems()` + `readingItems()`) to consume `ReadAloudCommonSettingItems`.
  - Verify `ReadAloudConfigDialog.kt` shrinks below its 1478-line baseline.

- [ ] **Step 3: Final Wave 4 verification (compile + full static gate suite)**
  - Run `./gradlew :app:compileAppDebugKotlin`
  - Run:
    ```bash
    python3 tools/check_settings_mapping.py && \
    python3 tools/check_r58_resources.py && \
    python3 tools/check_ui_component_governance.py && \
    python3 tools/check_ui_layout_tokens.py --strict && \
    python3 tools/check_ui_perf_hotspots.py --strict && \
    python3 tools/check_visual_tokens.py --strict && \
    python3 tools/check_compose_theme_coverage.py && \
    python3 tools/check_file_size.py && \
    python3 tools/check_work_ledger.py
    ```
  - Expected: Compile SUCCESS + all 9 static gates PASS with zero baseline regressions.

---

## Independent Test / Review Harness Handoff Checklist (Non-Antigravity)

Per `docs/harness-test-contract.md` and workspace boundaries, after production implementation is complete, the independent test/review party should:
1. Update `app/src/test/java/io/legado/app/ui/config/SettingsSearchRoutingTest.kt` to include `RelaySettingsActivity::class.java.name` in `allowedManageActivities_passWhitelistCheck`.
2. Add pure JVM unit tests for:
   - `shouldUseChoiceListDialog()` (plain <=5 vs >5 vs descriptions vs icons)
   - `SettingsSearchIndex` indexing of `fallbackTargetKey != null` hidden items & exclusion of unsupported OS items (`fallbackTargetKey == null, visible == false`).
3. Run full regression: `./gradlew :app:testAppDebugUnitTest`.
4. (Optional cleanup) Remove `ExploreGlassPreview.kt` together with `ExploreGlassPreviewPipelineTest.kt` once confirmed no longer needed.
5. Build debug APK and verify on device: CoverConfig entry in Appearance Studio, hidden-item search fallback, AI/Backup layouts, DNS DoH toggle dimming, slider numeric tap, and breadcrumbs across standalone screens.
