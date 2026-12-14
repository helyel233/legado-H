> **⚠️ 2026-12-14 评估未通过，勿按此实施。** 逐符号核查发现约 12 处事实错误，
> 其中 6 处会编译失败或造成语义回归；4 个「移出 1200 行基线」目标中 3 个数学上不成立。
> 保留原因：作为「行号靠估算」的反面案例。当前有效任务见
> `docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md`。

# G2 路线 A：数据安全与高热外围治理 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. **一波一提交、一波一台账行、一波一独立评审**，禁止跨波合并提交。

**Goal:** 治理剩余超长文件中「高变更热度 + 高数据安全风险 + 单测偏薄」的 4 个核心热点（`Restore.kt` 2760L、`UnifiedPackageEditorDialogs.kt` 2457L、`UnifiedPackageRepository.kt` 3140L、`BottomWebViewDialog.kt` 2573L），抽离纯 JVM 可测策略与独立 UI 壳，压实 `tools/file_size_baseline.json`。

**Architecture:** 沿用 G1 验证有效的「纯 JVM 策略优先 + 纯搬移独立提交」双轨模式：对 `Restore`、`UnifiedPackageRepository`、`BottomWebViewDialog` 先把自然键合并/JSON 清洗/草稿规范化/命名校验/配置判定抽成零 Android 依赖的 `internal object` 并补全 JUnit 4 单测；对 `UnifiedPackageEditorDialogs` 和 `BottomWebViewViews` 做同包逐字搬移，全仓 `import` 零破坏。

**Tech Stack:** Kotlin, Jetpack Compose, AndroidX Fragment / WebView, Gson, JUnit 4, Gradle `--offline`, Python 3 (`tools/check_*.py`).

**Spec:** 基于 2026-12-14 架构债头脑风暴（路线 A 候选评估稿；选中后可按需沉淀 Spec，台账在每波 Step 0 登记）。

## Global Constraints

- **零行为变更**：不改用户可见交互、备份 zip 结构、资源包 manifest JSON 字段名、Preference 键名、WebView 安全边界。
- **向后兼容红线**：旧版备份 zip（含缺失字段、非法 `LocalDate`、旧绝对路径）与旧版外观包/主题包导入行为必须 100% 保持兼容。
- **纯 JVM 单测红线**：所有新 `*Policy` / `*Sanitizer` 必须为 `internal object` 或顶层 `internal fun`，**禁止**读取 `AppConfig` 非 `const` 成员或引入 `android.*` / `Context` / `Robolectric`（防 `ActivityThread` `<clinit>` 崩溃）。
- **纯搬移提交纪律**：搬移类提交不夹带行为改动，提交前用 `git show --color-moved=dimmed-zebra` 自查；允许 `private → internal` 仅限本计划点名符号并在 commit message 注明。
- **文件行数棘轮**：每波完成后同步跑 `python3 tools/check_file_size.py --update` 下调基线（仅允许下调；若移出 >1200L 基线需确认 `check_file_size.py` 0 违规）。
- **分工契约（R-1/R-2）**：编写方 ≠ 独立评审方；每次验证必须附 `TEST-*.xml` 原始 `tests / failures / errors / skipped` 数字。

## Review Focus

- **旧版备份 JSON 畸形字段**：`books.json` 内 `readConfig` 含越界/缺字段 `LocalDate` 或 null/空 `bgStr` 时，清洗器不得抛异常且不得误删合法字段（锁定在 Task 1）。
- **自然键冲突与空值归一化**：备份合并时名称含前后空白、大小写差异或 `id = 0` 新记录并存，`mergeWithIdRemap` / `mergeBatchByNaturalKey` 必须保留稳定映射不丢关联外键（锁定在 Task 1）。
- **外观包编辑草稿非法输入**：颜色十六进制缺 `#`/长度不对、滑块超边界、scope 覆盖为空时，`normalizeParamGlobalDraft` / `formatStrokeColorDraft` 必须安全兜底而非崩溃或写脏 JSON（锁定在 Task 2）。
- **外观包重名与后缀递增边界**：`suggestUniquePackageName` 遇到空白名、已有 `(1)`/`(2)` 后缀、或目标列表为空时必须产出唯一非空名称且不死循环（锁定在 Task 3）。
- **BottomWebView 预加载/离线请求头边界**：`shouldLoadUrlDirectly` 在 `html` 为空白 vs 非空、`preloadJs` 为空白 vs 非空组合下，以及 `webViewExtraHeaders` 遇到 `User-Agent` 大小写变体时，行为必须与现网 1:1 一致（锁定在 Task 4）。

### 验证命令（所有波次共用）

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
python3 tools/check_file_size.py
python3 tools/check_glass_governance.py
python3 tools/check_compose_theme_coverage.py
```

---

### Task 1 (G2A-W1): `Restore.kt` 自然键合并与书籍 JSON 清洗纯逻辑抽离

**Files:**
- Create: `app/src/main/java/io/legado/app/help/storage/RestoreNaturalKeyPolicy.kt`
- Create: `app/src/main/java/io/legado/app/help/storage/RestoreBookJsonSanitizer.kt`
- Create: `app/src/test/java/io/legado/app/help/storage/RestoreNaturalKeyPolicyTest.kt`
- Create: `app/src/test/java/io/legado/app/help/storage/RestoreBookJsonSanitizerTest.kt`
- Modify: `app/src/main/java/io/legado/app/help/storage/Restore.kt`（删已搬走函数，改为委托调用；不改 `restore(path)` 事务主干）
- Modify: `tools/file_size_baseline.json`（下调 `Restore.kt` 基线）
- Modify: `docs/agent-work-ledger.md`（新增 `G2A-W1` 行）

**Interfaces:**
- Produces (`RestoreNaturalKeyPolicy`): `internal object RestoreNaturalKeyPolicy` 暴露 `mergeWithIdRemap(...)`、`mergeBatchByNaturalKey(...)` 及 9 个 `*NaturalKey(...)` 函数（`bookCollectionNaturalKey` / `bookIllustrationNaturalKey` / `paragraphRuleNaturalKey` / `readMenuCustomButtonNaturalKey` / `bgmGroupNaturalKey` / `bgmTrackNaturalKey` / `speakerGroupNaturalKey` / `speakerItemNaturalKey` / `pendingReviewCommentNaturalKey`）。
- Produces (`RestoreBookJsonSanitizer`): `internal object RestoreBookJsonSanitizer` 暴露 `sanitizeBookJson(element: JsonElement)`、`sanitizeReadConfigJson(readConfig: JsonObject)`、`readConfigBgFileName(bgType: Int, bgStr: String?): String?`、`remapFilePathByName(rawPath: String?, targetDir: File): String`。

- [ ] **Step 0: 台账登记**
  在 `docs/agent-work-ledger.md` §1 新增 `G2A-W1`（状态 `进行中`），确认 `Restore.kt` 无他人未提交改动。
- [ ] **Step 1: 抽离 `RestoreNaturalKeyPolicy.kt` 并完成 `Restore.kt` 接线**
  逐字搬移 `Restore.kt` 中的 `mergeWithIdRemap`(:2036)、`mergeBatchByNaturalKey`(:2072) 与 9 个 `*NaturalKey` 函数（:2114/:2196/:2239/:2305/:2412/:2422/:2526/:2535/:2631），`private → internal`，零语义改动。
- [ ] **Step 2: 抽离 `RestoreBookJsonSanitizer.kt` 并完成 `Restore.kt` 接线**
  逐字搬移 `sanitizeBookJson`(:1233)、`sanitizeReadConfigJson`(:1246)、`isValidLocalDateJson`(:1262)、`getIntOrNull`(:1269)、`readConfigBgFileName`(:1371)、`remapFilePathByName`(:2749)，`private → internal`，零语义改动。
- [ ] **Step 3: 编写 `RestoreNaturalKeyPolicyTest.kt`**
  覆盖：9 个自然键的稳定输出与区分度；`mergeWithIdRemap` 新旧 ID 重映射（含冲突键保留已有 ID、新键分配新 ID、空白键兜底）；`mergeBatchByNaturalKey` 批次去重与更新语义。
- [ ] **Step 4: 编写 `RestoreBookJsonSanitizerTest.kt`**
  覆盖：合法/非法 `LocalDate` JSON 对象（缺字段、越界月/日、非整型）清洗结果；`readConfigBgFileName` 不同 `bgType` 与空/路径输入；`remapFilePathByName` 旧路径重映射到新目录、空路径返回空。
- [ ] **Step 5: 更新基线并跑全套验证**
  Run: `python3 tools/check_file_size.py --update` + 验证命令全套。
  Expected: `BUILD SUCCESSFUL`，全量单测 0 failures，4 项 Python 门禁全绿。
- [ ] **Step 6: 提交与推审**
  `refactor(storage): extract restore natural-key policy and book json sanitizer (G2A-W1)`，台账推至 `待评审`。

---

### Task 2 (G2A-W2): `UnifiedPackageEditorDialogs.kt` 拆分为 3 个独立编辑器 + 草稿策略单测

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/config/UnifiedPackageDraftPolicy.kt`
- Create: `app/src/main/java/io/legado/app/ui/config/ArtPackageEditorDialog.kt`（逐字搬移 :196–746）
- Create: `app/src/main/java/io/legado/app/ui/config/ParamPackageEditorDialog.kt`（逐字搬移 :845–1889）
- Create: `app/src/main/java/io/legado/app/ui/config/CoverSlotPackageEditorDialog.kt`（逐字搬移 :1890–2457）
- Create: `app/src/test/java/io/legado/app/ui/config/UnifiedPackageDraftPolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/UnifiedPackageEditorDialogs.kt`（仅保留 `PackageNamePromptDialog` / `DeletePackageConfirmDialog` 共享轻弹窗，降至 <200L 移出基线）
- Modify: `tools/file_size_baseline.json`（移除 `UnifiedPackageEditorDialogs.kt`，基线数 -1）
- Modify: `docs/agent-work-ledger.md`（新增 `G2A-W2` 行）

**Interfaces:**
- Produces (`UnifiedPackageDraftPolicy`): `internal object UnifiedPackageDraftPolicy` 暴露 `summarizeLiveVsSavedDiff(...)`、`normalizeParamGlobalDraft(g: SurfaceGlobalParams): SurfaceGlobalParams`、`formatStrokeColorDraft(rawStroke: String?): String`、`buildScopeDraftMap(scopes: SurfaceScopesParams?): Map<UiScope, SurfaceScopeOverride>`、`buildParamDraftPayload(...)`。
- 3 个编辑器对话框保持原 `internal fun` 签名与同包路径，全仓调用方零改动。

- [ ] **Step 0: 台账登记** `G2A-W2`（`进行中`），确认 `UnifiedPackageEditorDialogs.kt` 无未提交改动。
- [ ] **Step 1: 抽离 `UnifiedPackageDraftPolicy.kt`**
  逐字搬移 :747–844 的 5 个纯草稿函数，`private → internal`。
- [ ] **Step 2: 逐字拆分 3 个编辑器弹窗文件**
  按行段搬入 `ArtPackageEditorDialog.kt`、`ParamPackageEditorDialog.kt`、`CoverSlotPackageEditorDialog.kt`（注意 3 个新文件均须 ≤1200L；其中 `ParamPackageEditorDialog` 约 1045L，留有余量）。
- [ ] **Step 3: 编写 `UnifiedPackageDraftPolicyTest.kt`**
  覆盖：`normalizeParamGlobalDraft` 越界数值钳制、`formatStrokeColorDraft` 空值/无 `#`/非法色值兜底、`buildScopeDraftMap` 空与非空 scope 映射、`buildParamDraftPayload` 与 `summarizeLiveVsSavedDiff` 差异摘要。
- [ ] **Step 4: 更新基线并跑全套验证**
  Run: `python3 tools/check_file_size.py --update` + 验证命令全套。
  Expected: `UnifiedPackageEditorDialogs.kt` 移出基线，3 个新文件均 ≤1200L，全量单测与门禁全绿。
- [ ] **Step 5: 提交与推审**
  `refactor(config): split unified package editor dialogs and extract draft policy (G2A-W2)`，台账推至 `待评审`。

---

### Task 3 (G2A-W3): `UnifiedPackageRepository.kt` 命名策略单测与云同步模块拆离

**Files:**
- Create: `app/src/main/java/io/legado/app/help/config/pkg/UnifiedPackageNamePolicy.kt`
- Create: `app/src/main/java/io/legado/app/help/config/pkg/UnifiedPackageCloudSync.kt`
- Create: `app/src/test/java/io/legado/app/help/config/pkg/UnifiedPackageNamePolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/pkg/UnifiedPackageRepository.kt`（保留原 public 签名委托转发）
- Modify: `tools/file_size_baseline.json`（下调 `UnifiedPackageRepository.kt` 基线）
- Modify: `docs/agent-work-ledger.md`（新增 `G2A-W3` 行）

**Interfaces:**
- Produces (`UnifiedPackageNamePolicy`): `internal object UnifiedPackageNamePolicy` 暴露 `normalizePackageName(raw: String): String`、`isPackageNameUnique(name: String, existingNames: Collection<String>, excludeName: String? = null): Boolean`、`suggestUniquePackageName(baseName: String, existingNames: Collection<String>): String`、`paramDirtyKey(isNight: Boolean): String`、`paramDirtyPackageIdKey(isNight: Boolean): String`。
- Produces (`UnifiedPackageCloudSync`): 承载 `listCloudPackages` / `uploadEntry` / `downloadAndImportCloudPackage` / `deleteCloudPackage` 实现，由 `UnifiedPackageRepository` 原签名薄委托。

- [ ] **Step 0: 台账登记** `G2A-W3`（`进行中`）。
- [ ] **Step 1: 抽离 `UnifiedPackageNamePolicy.kt` 并写单测 `UnifiedPackageNamePolicyTest.kt`**
  锁定空白折叠、大小写/重名判定、`(1)`/`(2)` 递增去重、昼夜 dirty key 区分。
- [ ] **Step 2: 搬移云端同步 4 个方法至 `UnifiedPackageCloudSync.kt`**
  逐字搬移 :1667–1738，原 `UnifiedPackageRepository` 保留 1 行转发方法，确保全仓零破坏。
- [ ] **Step 3: 更新基线并跑全套验证**
  Expected: 全量单测 0 failures（含既有 5 个 `help/config/pkg/*Test.kt`），门禁全绿。
- [ ] **Step 4: 提交与推审**
  `refactor(config): extract package name policy and cloud sync out of UnifiedPackageRepository (G2A-W3)`，台账推至 `待评审`。

---

### Task 4 (G2A-W4): `BottomWebViewDialog.kt` 视图壳与加载配置纯逻辑抽离

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewViews.kt`（逐字搬移 `private class BottomWebViews` :156–465，改为 `internal class`）
- Create: `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewConfig.kt`（搬移 `data class Config` :2194–2244 + `shouldLoadUrlDirectly` :1432 + `webViewExtraHeaders` :1798）
- Create: `app/src/test/java/io/legado/app/ui/widget/dialog/BottomWebViewConfigTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewDialog.kt`（保留 `typealias Config = ...` 或兼容入口，不动 `CustomWebViewClient` / `WebViewRequestLifecycle`）
- Modify: `tools/file_size_baseline.json`（下调 `BottomWebViewDialog.kt` 基线）
- Modify: `docs/agent-work-ledger.md`（新增 `G2A-W4` 行）

**Interfaces:**
- Produces (`BottomWebViewConfigPolicy`): `internal object BottomWebViewConfigPolicy` 暴露 `shouldLoadUrlDirectly(rawUrl: String, html: String?, preloadJs: String?): Boolean`、`webViewExtraHeaders(headerMap: Map<String, String>): Map<String, String>`。

- [ ] **Step 0: 台账登记** `G2A-W4`（`进行中`）。
- [ ] **Step 1: 逐字搬移 `BottomWebViews` 至 `BottomWebViewViews.kt`**
  仅将 `private class BottomWebViews` 改为 `internal class BottomWebViews`，其余逐字不动。
- [ ] **Step 2: 抽离 `BottomWebViewConfig.kt` 并写 `BottomWebViewConfigTest.kt`**
  覆盖 `shouldLoadUrlDirectly` 的 `rawUrl` / `html` / `preloadJs` 全组合，以及 `webViewExtraHeaders` 过滤 `User-Agent`（大小写不敏感）与保留自定义头。
- [ ] **Step 3: 更新基线并跑全套验证**
  Expected: 编译通过，全量单测 0 failures，门禁全绿。
- [ ] **Step 4: 提交与推审**
  `refactor(dialog): extract BottomWebViewViews and config policy from BottomWebViewDialog (G2A-W4)`，台账推至 `待评审`。
