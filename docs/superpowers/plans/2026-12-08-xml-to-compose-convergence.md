# legado-H Remaining Business XML Activities → Compose Convergence Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Migrate all 19 remaining high-ROI business XML Activities (11 management/list pages + 8 form/search pages) to the existing `LegadoComposeTheme` + `AppManagementScaffold` / `AppComposeTopBar` / `AppDialogTextField` / `AppSearchField` Compose architecture, remove orphan `dialog_simulated_reading.xml` and newly unused XML layouts/Adapters, and tighten `tools/ui_component_baseline.json` to zero business-page debt.

**Architecture:** Reuse existing `ui/widget/compose/` primitives exclusively (zero new third-party dependencies, zero new material/glass forks). Keep all 6 system/video trampolines, 4 heavy book/RSS source editor/debugger pages, and the 9 main-tab Fragment shells untouched. Execute in 2 batches split into 5 independently verifiable tasks (Tasks 1–3 for 11 management pages; Tasks 4–5 for 8 form/search pages), deleting obsolete XML layouts & Adapters in the same commit as each migration and gating every task with all 5 Python governance scripts + JDK 17 unit tests + `lintAppDebug`.

**Tech Stack:** Kotlin 2.3+, Jetpack Compose + Material 3 + Miuix (`LegadoComposeTheme`, `AppManagementScaffold`, `AppComposeTopBar`, `AppSearchField`, `AppDialogTextField`, `LegadoMiuixComponents`, `AppSurfaceShell`), AndroidX Activity/Lifecycle, Gradle with JDK 17.

**Spec:** Live 3.9.1 audit of `tools/ui_component_baseline.json` (29 remaining entries) & `docs/ui-component-convergence-plan.md` (v4), plus user-confirmed decisions from `@grill-me` (2026-12-08): migrate 19 business XML Activities in 2 batches; exempt 6 system/video trampolines + 4 heavy source edit/debug pages + main-tab Fragment shells; delete orphan `dialog_simulated_reading.xml`; clean obsolete XML/Adapter & tighten baseline per batch.

## Global Constraints

- `minSdk 21` is non-negotiable; never suppress real API compatibility issues with `@SuppressLint("NewApi")`.
- Always run Gradle with `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` and `--offline`.
- Every migrated Activity MUST wrap its Compose content in `LegadoComposeTheme` and use `ui/widget/compose/` primitives (`AppManagementScaffold`, `AppComposeTopBar`, `AppSearchField`, `AppDialogTextField`, `LegadoMiuixActionButton`, `LegadoMiuixSwitch`, `LegadoMiuixSlider`) — zero raw M3 `AlertDialog` / `Button` / `TextField` / `Switch` / `Slider`.
- Never delete a shared layout XML (notably `activity_theme_manage.xml` shared by 4 Activities and `activity_paragraph_rule_edit.xml` shared by 2 Activities) until `grep` across `app/src/main` confirms zero remaining references.
- Every task must update `tools/ui_component_baseline.json` in the same commit via `python3 tools/check_ui_component_governance.py --write-baseline` (reviewing the diff to confirm strictly decreasing counts) and pass all governance checks:
  - `python3 tools/check_ui_component_governance.py`
  - `python3 tools/check_compose_theme_coverage.py`
  - `python3 tools/check_glass_governance.py`
  - `python3 tools/check_r58_resources.py`
  - `python3 tools/check_settings_mapping.py`

## Review Focus

- **Shared layout premature deletion**: `activity_theme_manage.xml` is used by `AiReadAloudUsageRecordActivity`, `ParagraphRuleManageActivity`, `ReadAloudBgmManageActivity`, and `ReadMenuButtonManageActivity`; `activity_paragraph_rule_edit.xml` is used by `ParagraphRuleEditActivity` and `ReadMenuCustomButtonEditActivity`. Deleting either before its last consumer is migrated breaks compilation (pinned in Tasks 3 and 4).
- **WebView preview inside `HighlightRuleEditActivity`**: `HighlightRuleEditActivity` (333L) renders a live HTML/CSS preview via `WebView`; it must be hosted via `AndroidView` with proper lifecycle cleanup (`destroy()` on dispose) rather than dropped or rewritten (pinned in Task 4).
- **Large management pages with batch selection, drag-reorder, and audio playback**: `ReadAloudBgmManageActivity` (1272L), `BookCollectionActivity` (848L), and `ReadMenuButtonManageActivity` (755L) contain multi-select batch actions, reorderable lists (`libs.reorderable` already in project), or media preview; all existing ViewModel/Activity result contracts and Intent extras must remain 100% compatible (pinned in Task 3).
- **`RssSortActivity` / `RssFavoritesActivity` tab & article-list integration**: Both use `ViewPager` (`ActivityRssArtivlesBinding` / `ActivityRssFavoritesBinding`); migrating the Activity shell must preserve tab switching, menu actions, and `RssArticlesFragment` reuse without breaking `RssFragment` (pinned in Tasks 1 and 5).
- **Dark mode, eInk, 1.3x font scaling, and IME insets**: Migrated forms (`BookInfoEditActivity`, `ReplaceEditActivity`, `HighlightRuleEditActivity`, `ParagraphRuleEditActivity`, `ReadMenuCustomButtonEditActivity`) must apply `imePadding()` / `navigationBarsPadding()` and avoid fixed `.height(...)` on text rows so keyboard open and 1.3x font size never clip inputs or buttons (pinned in Task 4).

---

### Task 1: Cleanup Orphan Dialog XML + Migrate First 3 Management Activities (Batch 1A)

**Files:**
- Delete: `app/src/main/res/layout/dialog_simulated_reading.xml` (verified 0 references across `app/src/main/java`)
- Modify: `app/src/main/java/io/legado/app/ui/rss/favorites/RssFavoritesActivity.kt` (241L, `ActivityRssFavoritesBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/AiReadAloudUsageRecordActivity.kt` (354L, `ActivityThemeManageBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/main/ai/AiImageGalleryActivity.kt` (356L, `ActivityAiImageGalleryBinding`)
- Delete (if 0 remaining refs): `activity_rss_favorites.xml`, `activity_ai_image_gallery.xml`, and any now-unused item XMLs/Adapters exclusive to these 3 Activities
- Modify: `tools/ui_component_baseline.json` (via `--write-baseline`)

**Interfaces:**
- Consumes: `LegadoComposeTheme`, `AppManagementScaffold`, `AppComposeTopBar`, `AppSearchField`, `ComposeDialogAdapters`.
- Produces: 3 Compose-based management Activities with identical Intent extras, ActivityResult contracts, and batch-delete/filter behaviors; `dialog_simulated_reading.xml` removed.

- [ ] **Step 1: Delete orphan `dialog_simulated_reading.xml` and verify 0 references**

Confirm via `grep` across `app/src/main` that `dialog_simulated_reading` has 0 references, then delete `app/src/main/res/layout/dialog_simulated_reading.xml`. (Leave the other 6 `dialog_*.xml` files untouched—all 6 have active consumers.)

- [ ] **Step 2: Migrate `AiReadAloudUsageRecordActivity.kt` (354L) to Compose**

Replace `ActivityThemeManageBinding` with `setContent { LegadoComposeTheme { ... } }` built on `AppManagementScaffold`. Preserve type/book filtering, token summary header, multi-select batch delete confirmation (`showComposeConfirmDialog`), and empty state. Do NOT delete `activity_theme_manage.xml` yet (still used by 3 other Activities).

- [ ] **Step 3: Migrate `AiImageGalleryActivity.kt` (356L) to Compose**

Replace `ActivityAiImageGalleryBinding` with Compose `AppManagementScaffold` + `LazyVerticalGrid` (loading thumbnails via existing Glide/Coil/Compose image helper used in the repo). Preserve multi-select batch count, delete confirmation, and click-to-preview `AiImagePreviewDialog`. Delete `activity_ai_image_gallery.xml` and any exclusive item XML/Adapter after confirming 0 references.

- [ ] **Step 4: Migrate `RssFavoritesActivity.kt` (241L) to Compose**

Replace `ActivityRssFavoritesBinding` with Compose `AppManagementScaffold` + `ScrollableTabRow` / `HorizontalPager` (preserving group tabs, favorite list, click-to-read `ReadRssActivity`, and delete/edit actions). Delete `activity_rss_favorites.xml` and any exclusive Adapter/item XML after confirming 0 references.

- [ ] **Step 5: Tighten baseline, run governance scripts + JDK 17 tests & lint**

Run:
```bash
python3 tools/check_ui_component_governance.py --write-baseline
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_glass_governance.py
python3 tools/check_r58_resources.py
python3 tools/check_settings_mapping.py
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest :app:lintAppDebug --offline
```
Expected: All 5 Python scripts PASS; `ui_component_baseline.json` drops by 3 entries; unit tests PASS; `lintAppDebug` 0 new errors.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor(ui): migrate RssFavorites, AiReadAloudUsageRecord, AiImageGallery to Compose and drop orphan dialog XML"
```

---

### Task 2: Migrate 4 Rule & Bookshelf Management Activities (Batch 1B)

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReaderAssetManageActivity.kt` (444L, `ActivityReaderAssetManageBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/HighlightRuleManageActivity.kt` (458L, `ActivityHighlightRuleManageBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ParagraphRuleManageActivity.kt` (494L, `ActivityThemeManageBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/manage/BookshelfManageActivity.kt` (481L, `ActivityArrangeBookBinding`)
- Delete (if 0 remaining refs): `activity_reader_asset_manage.xml`, `activity_highlight_rule_manage.xml`, `activity_arrange_book.xml`, and exclusive item XMLs/Adapters
- Modify: `tools/ui_component_baseline.json` (via `--write-baseline`)

**Interfaces:**
- Consumes: `LegadoComposeTheme`, `AppManagementScaffold`, `AppSearchField`, `LegadoMiuixSwitch`, `ComposeDialogAdapters`.
- Produces: 4 Compose management screens preserving all import/export, enable/disable toggle, multi-select, and group-filter behaviors.

- [ ] **Step 1: Migrate `ReaderAssetManageActivity.kt` (444L) to Compose**

Replace `ActivityReaderAssetManageBinding` with Compose `AppManagementScaffold`. Preserve asset type tabs/filters, import/delete/preview actions, and `ActivityResult` launchers. Delete `activity_reader_asset_manage.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 2: Migrate `HighlightRuleManageActivity.kt` (458L) to Compose**

Replace `ActivityHighlightRuleManageBinding` with Compose `AppManagementScaffold`. Preserve search, rule enable/disable switch (`LegadoMiuixSwitch`), import/export (`Intent.data` URI import from `FileAssociationActivity`), and jump to `HighlightRuleEditActivity`. Delete `activity_highlight_rule_manage.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 3: Migrate `ParagraphRuleManageActivity.kt` (494L) to Compose**

Replace `ActivityThemeManageBinding` with Compose `AppManagementScaffold`. Preserve rule list, enable/disable toggle, batch selection, import/export, and jump to `ParagraphRuleEditActivity`. (Keep `activity_theme_manage.xml` until Task 3 completes.)

- [ ] **Step 4: Migrate `BookshelfManageActivity.kt` (481L) to Compose**

Replace `ActivityArrangeBookBinding` with Compose `AppManagementScaffold`. Preserve group selector, search (`AppSearchField`), multi-select bottom action bar (move group, clear cache, delete, allow/disable update), and book-count summary. Delete `activity_arrange_book.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 5: Tighten baseline, run governance scripts + JDK 17 tests & lint**

Run the same verification block as Task 1 Step 5.
Expected: `ui_component_baseline.json` drops by 4 entries; all 5 governance scripts PASS; unit tests PASS; `lintAppDebug` 0 new errors.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor(ui): migrate ReaderAsset, HighlightRule, ParagraphRule, BookshelfManage to Compose"
```

---

### Task 3: Migrate 4 Heavy Management Activities + Clean Shared `activity_theme_manage.xml` (Batch 1C)

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/cache/CacheActivity.kt` (539L, `ActivityCacheBookBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadMenuButtonManageActivity.kt` (755L, `ActivityThemeManageBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookCollectionActivity.kt` (848L, `ActivityBookCollectionBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadAloudBgmManageActivity.kt` (1272L, `ActivityThemeManageBinding`)
- Delete (after confirming 0 remaining refs): `activity_cache_book.xml`, `activity_book_collection.xml`, `activity_theme_manage.xml`, and exclusive item XMLs/Adapters
- Modify: `tools/ui_component_baseline.json` (via `--write-baseline`)

**Interfaces:**
- Consumes: `LegadoComposeTheme`, `AppManagementScaffold`, `libs.reorderable` (for drag-reorder where present), `LegadoMiuixSwitch`, `LegadoMiuixSlider`.
- Produces: All 11 Batch 1 management Activities on Compose; shared `activity_theme_manage.xml` removed if 0 callers remain.

- [ ] **Step 1: Migrate `CacheActivity.kt` (539L) to Compose**

Replace `ActivityCacheBookBinding` with Compose `AppManagementScaffold`. Preserve live cache-task progress rows, pause/resume/cancel controls, group filter, and batch cache export/clear. Delete `activity_cache_book.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 2: Migrate `ReadMenuButtonManageActivity.kt` (755L) to Compose**

Replace `ActivityThemeManageBinding` with Compose `AppManagementScaffold` + `reorderable` lazy list (preserving drag-to-reorder, show/hide toggles, reset default, and jump to `ReadMenuCustomButtonEditActivity`).

- [ ] **Step 3: Migrate `BookCollectionActivity.kt` (848L) to Compose**

Replace `ActivityBookCollectionBinding` with Compose `AppManagementScaffold`. Preserve collection list/grid display, cover previews, create/rename/delete collection, and book membership management. Delete `activity_book_collection.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 4: Migrate `ReadAloudBgmManageActivity.kt` (1272L) to Compose**

Split UI composables into a sibling file `ReadAloudBgmManageScreen.kt` (keeping Activity slim and focused on lifecycle/audio preview/SAF file import). Preserve category tabs, track audition playback, default volume slider (`LegadoMiuixSlider`), multi-select batch delete, and import actions.

- [ ] **Step 5: Verify 0 remaining refs to `activity_theme_manage.xml` and delete if unused**

Grep for `activity_theme_manage` and `ActivityThemeManageBinding` across `app/src/main`; delete `activity_theme_manage.xml` only if 0 references remain.

- [ ] **Step 6: Tighten baseline, run governance scripts + JDK 17 tests & lint**

Run the same verification block as Task 1 Step 5.
Expected: `ui_component_baseline.json` drops by 4 entries (all 11 Batch 1 management pages done); all 5 governance scripts PASS; unit tests PASS; `lintAppDebug` 0 new errors.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "refactor(ui): migrate Cache, ReadMenuButton, BookCollection, ReadAloudBgm management pages to Compose"
```

---

### Task 4: Migrate 5 Edit Form Activities (Batch 2A)

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadMenuCustomButtonEditActivity.kt` (174L, `ActivityParagraphRuleEditBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/replace/edit/ReplaceEditActivity.kt` (227L, `ActivityReplaceEditBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/info/edit/BookInfoEditActivity.kt` (228L, `ActivityBookInfoEditBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ParagraphRuleEditActivity.kt` (306L, `ActivityParagraphRuleEditBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/HighlightRuleEditActivity.kt` (333L, `ActivityHighlightRuleEditBinding`, hosts preview `WebView`)
- Delete (after confirming 0 remaining refs): `activity_replace_edit.xml`, `activity_book_info_edit.xml`, `activity_paragraph_rule_edit.xml`, `activity_highlight_rule_edit.xml`
- Modify: `tools/ui_component_baseline.json` (via `--write-baseline`)

**Interfaces:**
- Consumes: `LegadoComposeTheme`, `AppComposeTopBar`, `AppDialogTextField`, `LegadoMiuixSwitch`, `LegadoMiuixActionButton`, `RuleEditComposeComponents`.
- Produces: 5 Compose form Activities with `imePadding()`, `navigationBarsPadding()`, and 1.3x font-safe non-fixed-height inputs.

- [ ] **Step 1: Migrate `ReadMenuCustomButtonEditActivity.kt` (174L) and `ParagraphRuleEditActivity.kt` (306L)**

Replace `ActivityParagraphRuleEditBinding` in both with Compose `AppComposeTopBar` + scrollable `Column` (`verticalScroll` + `imePadding()` + `navigationBarsPadding()`) using `AppDialogTextField` and `LegadoMiuixSwitch`. Preserve save/validate/delete actions and Intent extras. After both are migrated, grep for `activity_paragraph_rule_edit` / `ActivityParagraphRuleEditBinding` and delete `activity_paragraph_rule_edit.xml` if 0 references remain.

- [ ] **Step 2: Migrate `ReplaceEditActivity.kt` (227L) and `BookInfoEditActivity.kt` (228L)**

- `ReplaceEditActivity`: preserve regex/scope/timeout fields, group selector, regex test jump, and save/copy/paste menu actions.
- `BookInfoEditActivity`: preserve cover thumbnail preview + cover picker/cropper launcher, book name/author/type/intro fields, and save action.
Delete `activity_replace_edit.xml` and `activity_book_info_edit.xml` if 0 references remain.

- [ ] **Step 3: Migrate `HighlightRuleEditActivity.kt` (333L) preserving `WebView` live preview**

Replace `ActivityHighlightRuleEditBinding` with Compose form + `AndroidView` hosting the existing preview `WebView` (with `DisposableEffect` calling `webView.destroy()` on dispose to prevent leaks). Delete `activity_highlight_rule_edit.xml` if 0 references remain.

- [ ] **Step 4: Tighten baseline, run governance scripts + JDK 17 tests & lint**

Run the same verification block as Task 1 Step 5.
Expected: `ui_component_baseline.json` drops by 5 entries; all 5 governance scripts PASS; unit tests PASS; `lintAppDebug` 0 new errors.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor(ui): migrate 5 edit form activities to Compose"
```

---

### Task 5: Migrate 3 Search & RSS Article Activities + Final Baseline Lock (Batch 2B)

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSearchActivity.kt` (111L, `ActivityRssSearchBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/book/searchContent/SearchContentActivity.kt` (283L, `ActivitySearchContentBinding`)
- Modify: `app/src/main/java/io/legado/app/ui/rss/article/RssSortActivity.kt` (793L, `ActivityRssArtivlesBinding`)
- Delete (after confirming 0 remaining refs): `activity_rss_search.xml`, `activity_search_content.xml`, `activity_rss_artivles.xml`, and exclusive item XMLs/Adapters
- Modify: `tools/ui_component_baseline.json` (via `--write-baseline`)

**Interfaces:**
- Consumes: `LegadoComposeTheme`, `AppComposeTopBar`, `AppSearchField`, `AppManagementScaffold`.
- Produces: Final 3 target business Activities on Compose; `tools/ui_component_baseline.json` reduced from 29 entries to only the 10 intentionally exempted entries (6 system/video trampolines + 4 heavy source edit/debug pages).

- [ ] **Step 1: Migrate `RssSearchActivity.kt` (111L) to Compose**

Replace `ActivityRssSearchBinding` with Compose `AppComposeTopBar` + `AppSearchField` + `LazyColumn` of search results (preserving click-to-read `ReadRssActivity`). Delete `activity_rss_search.xml` if 0 references remain.

- [ ] **Step 2: Migrate `SearchContentActivity.kt` (283L) to Compose**

Replace `ActivitySearchContentBinding` with Compose `AppComposeTopBar` + `AppSearchField` (with `ImeAction.Search`) + replace-rule toggle + `LazyColumn` of highlighted chapter match snippets (returning selected `chapterIndex` + `chapterPos` via `setResult(RESULT_OK, ...)`). Delete `activity_search_content.xml` and exclusive Adapter/item XML if unreferenced.

- [ ] **Step 3: Migrate `RssSortActivity.kt` (793L) to Compose**

Split UI composables into `RssSortScreen.kt` if helpful to keep the Activity clean. Preserve sort tabs, list/grid layout switch, article refresh/load-more pagination, read-state styling, and source edit/login/favorites menu actions. Keep `fragment_rss_articles.xml` if still referenced elsewhere; delete `activity_rss_artivles.xml` and any exclusively owned XML/Adapter if 0 references remain.

- [ ] **Step 4: Final baseline tighten + full verification suite**

Run:
```bash
python3 tools/check_ui_component_governance.py --write-baseline
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_glass_governance.py
python3 tools/check_r58_resources.py
python3 tools/check_settings_mapping.py
python3 tools/check_night_key_pairs.py
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest :app:lintAppDebug --offline
```
Expected:
- `tools/ui_component_baseline.json` contains ONLY the 10 intentionally exempted entries (3 `raw-android-dialog`, 1 `legacy-view-alert-dialog`, 2 system trampoline `legacy-xml-activity`, 4 heavy source edit/debug `legacy-xml-activity`).
- All 6 Python governance scripts PASS.
- `:app:testAppDebugUnitTest` PASSES with 0 failures; `:app:lintAppDebug` reports 0 errors.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor(ui): migrate RssSearch, SearchContent, RssSort to Compose and lock baseline"
```
