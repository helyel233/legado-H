> **⚠️ 2026-12-14 评估未通过，勿按此实施。** 逐符号核查发现约 12 处事实错误，
> 其中 6 处会编译失败或造成语义回归；4 个「移出 1200 行基线」目标中 3 个数学上不成立。
> 保留原因：作为「行号靠估算」的反面案例。当前有效任务见
> `docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md`。

# G2 路线 C：`AppConfig` 配置中枢拆委托 + UI 空间契约转硬门禁 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. **一波一提交、一波一台账行、一波一独立评审**，禁止跨波合并提交。

**Goal:** 拔掉全仓近 90 天提交冲突第 1 热点 `AppConfig.kt`（1968L / 51 次提交，拆为按领域划分的委托子模块并移出 1200L 基线），同时清账 `tools/check_ui_layout_tokens.py` 现有 69 条待核查项（61 条 `FIXED_CONTROL_HEIGHT` + 8 条 `SPACER_8DP`）并将其升级为 CI 硬门禁。

**Architecture:** `AppConfig` 作为全仓配置门面，外部调用点极多，采用「外层门面零改动 + 内层按领域拆子配置对象（Reader / Appearance / BackupSync / SourceNetwork）委托」确保零调用方破坏；UI 空间契约治理沿用 `tools/check_file_size.py` 与 `tools/check_ui_component_governance.py` 的基线棘轮模式，先清真问题、再上基线锁与自检单测，最后接入 `.github/workflows/verify.yml`。

**Tech Stack:** Kotlin, Jetpack Compose, SharedPreferences, JUnit 4, Python 3 (`tools/check_ui_layout_tokens.py`), Gradle `--offline`.

**Spec:** 基于 2026-12-14 架构债头脑风暴（路线 C 候选评估稿；选中后可按需沉淀 Spec，台账在每波 Step 0 登记）。

## Global Constraints

- **100% 源码与键名兼容**：`AppConfig` 的所有 `public` 属性名、默认值、getter/setter 副作用（含 `SharedPreferences` 读写和 `onSharedPreferenceChanged` 缓存失效）与 `PreferKey` 键名一律不变。
- **单测隔离红线**：从 `AppConfig` 抽出的纯策略（如 `AppThemeModePolicy`）不得触碰 `AppConfig.<clinit>` 或 `appCtx`，所有输入走参数。
- **UI 空间契约替换边界**：只把**承载文字的按钮/行/输入项**的 `.height(x.dp)` 改为 `.heightIn(min = x.dp)` 或 `.defaultMinSize(minHeight = x.dp)`；纯装饰分割线、图标容器、头像、骨架屏占位保持固定高度，在门禁脚本规则或显式豁免注释里精确排除，不破坏既有视觉比例。
- **文件行数棘轮**：`AppConfig.kt` 及所有新拆子配置对象均须 ≤1200L，同步跑 `python3 tools/check_file_size.py --update`。
- **分工契约（R-1/R-2）**：编写方 ≠ 独立评审方；交付附 `TEST-*.xml` 原始数字与 `check_ui_layout_tokens.py` 实跑输出。

## Review Focus

- **`onSharedPreferenceChanged` 缓存一致性**：拆出子配置对象后，若 `AppConfig` 内部仍有内存缓存字段，偏好变更回调必须同步刷新对应子对象的缓存，不能出现改设置后读到旧值（锁定在 Task 1）。
- **主题模式互斥逻辑**：`resolveDisplayThemeMode` / `setEInkModeEnabled` 在夜间模式、跟随系统、墨水屏三态切换时，优先级必须与 `AppConfig.kt:104–160` 逐条一致（锁定在 Task 1）。
- **大字号下 `heightIn` 布局不塌陷**：将 `.height(x.dp)` 改为 `.heightIn(min = x.dp)` 后，含 `verticalAlignment = Alignment.CenterVertically` 或 `contentPadding` 的控件在默认字号（1.0x）下高度应与改前一致，在大字号（1.3x–1.5x）下允许纵向撑开不裁切（锁定在 Task 2）。
- **门禁脚本误报与逃生口**：`check_ui_layout_tokens.py` 转硬门禁后，对纯图标/分割线/占位块不得误拦，同时必须提供 `--write-baseline` 与 `tools/test_check_ui_layout_tokens.py` 自检，防止后续改动破坏脚本本身（锁定在 Task 3）。
- **CI 门禁全绿**：接进 `.github/workflows/verify.yml` 后，当前树必须 Exit 0，且故意往测试文件插入 `.height(40.dp)` 能稳定 Exit 1（锁定在 Task 3）。

### 验证命令（所有波次共用）

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
rm -rf app/build/test-results/testAppDebugUnitTest
./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
python3 tools/check_file_size.py
python3 tools/check_glass_governance.py
python3 tools/check_compose_theme_coverage.py
python3 tools/check_ui_layout_tokens.py
```

---

### Task 1 (G2C-W1): `AppConfig.kt` 按领域拆委托子模块 + 主题模式纯策略单测

**Files:**
- Create: `app/src/main/java/io/legado/app/help/config/AppThemeModePolicy.kt`
- Create: `app/src/main/java/io/legado/app/help/config/AppReaderConfigDelegate.kt`（阅读排版/翻页/音量键/屏幕常亮类配置）
- Create: `app/src/main/java/io/legado/app/help/config/AppAppearanceConfigDelegate.kt`（主题/底栏/侧边栏/壁纸/玻璃材质类配置）
- Create: `app/src/main/java/io/legado/app/help/config/AppSyncAndSourceConfigDelegate.kt`（WebDAV/S3 备份、书源/网络/并发类配置）
- Create: `app/src/test/java/io/legado/app/help/config/AppThemeModePolicyTest.kt`
- Modify: `app/src/main/java/io/legado/app/help/config/AppConfig.kt`（保留全部 public 属性并委托至 3 个同包 `internal object`，压至 <1200L 移出基线）
- Modify: `tools/file_size_baseline.json`（移除 `AppConfig.kt`，基线数 -1）
- Modify: `docs/agent-work-ledger.md`（新增 `G2C-W1` 行）

**Interfaces:**
- Produces (`AppThemeModePolicy`): `internal object AppThemeModePolicy` 暴露 `resolveDisplayThemeMode(isEInkMode: Boolean, followSystem: Boolean, isNightTheme: Boolean): String`（严格对齐 `AppConfig.kt:104`）。
- 3 个 `*ConfigDelegate` 为同包 `internal object`，对外仅由 `AppConfig` 暴露既有属性，全仓调用方零改动。

- [ ] **Step 0: 台账登记** `G2C-W1`（`进行中`），确认 `AppConfig.kt` 无他人改动。
- [ ] **Step 1: 抽离 `AppThemeModePolicy.kt` 并写 `AppThemeModePolicyTest.kt`**
  覆盖墨水屏优先、跟随系统、日间/夜间全真值表。
- [ ] **Step 2: 按领域拆出 3 个 `*ConfigDelegate.kt` 并在 `AppConfig.kt` 接入委托**
  逐字搬移属性 getter/setter 实现，核对 `onSharedPreferenceChanged`(:200) 所有内存缓存失效路径仍能精准刷新。
- [ ] **Step 3: 更新基线并跑全套验证**
  Run: `python3 tools/check_file_size.py --update` + 验证命令全套。
  Expected: `AppConfig.kt` 移出基线，3 个新文件均 ≤1200L，全量单测 0 failures。
- [ ] **Step 4: 提交与推审**
  `refactor(config): delegate AppConfig domains and extract theme mode policy (G2C-W1)`，台账推至 `待评审`。

---

### Task 2 (G2C-W2): 清账 UI 空间契约 69 条待核查项（`SPACER_8DP` + `FIXED_CONTROL_HEIGHT`）

**Files:**
- Modify: 命中 `python3 tools/check_ui_layout_tokens.py` 的 Compose 屏幕文件（按实测分布：8 条 `SPACER_8DP` + 61 条 `FIXED_CONTROL_HEIGHT`，主要集中在 `DiscoverySuiteHomeScreen.kt`、`AiChatScreen.kt`、`AiChatActivity.kt`、`BookshelfConfigDialog.kt`、`RssSortScreen.kt`、`RssFavoritesActivity.kt` 等）
- Modify: `docs/agent-work-ledger.md`（新增 `G2C-W2` 行）

- [ ] **Step 0: 台账登记** `G2C-W2`（`进行中`），运行 `python3 tools/check_ui_layout_tokens.py` 导出 69 条清单并逐条分类（A 类：文本控件需改 `heightIn(min = ...)`；B 类：8dp 间距对齐 `Spacing` token；C 类：纯图标/分割线/占位块无需改高度）。
- [ ] **Step 1: 清理 8 条 `SPACER_8DP`**
  替换为规范间距 token 或语义明确的布局参数。
- [ ] **Step 2: 清理 A 类 `FIXED_CONTROL_HEIGHT`**
  将所有含 `Text` / 按钮 / 输入行的 `.height(x.dp)` 改为 `.heightIn(min = x.dp)`（确保默认字号下视觉高度与改前一致）。
- [ ] **Step 3: 标记 C 类纯图形固定高度**
  仅对确认不含文字的图标/分割线/装饰占位加统一豁免注释（格式在 Task 3 脚本中约定，如 `// ui-token-exempt: non-text`），杜绝静默忽略文本控件。
- [ ] **Step 4: 跑全套验证**
  Expected: `check_ui_layout_tokens.py` 待核查项归零（或仅余已记录合理豁免），全量单测与门禁全绿。
- [ ] **Step 5: 提交与推审**
  `fix(ui): resolve layout token height and spacer warnings across Compose screens (G2C-W2)`，台账推至 `待评审`。

---

### Task 3 (G2C-W3): `check_ui_layout_tokens.py` 升级为 CI 硬门禁 + 自检单测

**Files:**
- Modify: `tools/check_ui_layout_tokens.py`（从 `REPORT-ONLY` 升级为默认严格模式：发现未豁免违规 Exit 1；支持显式豁免注释 `// ui-token-exempt:`）
- Create: `tools/test_check_ui_layout_tokens.py`
- Modify: `.github/workflows/verify.yml`（将 `python3 tools/check_ui_layout_tokens.py` 接入静态门禁步骤）
- Modify: `docs/agent-work-ledger.md`（新增 `G2C-W3` 行）

- [ ] **Step 0: 台账登记** `G2C-W3`（`进行中`）。
- [ ] **Step 1: 写 `tools/test_check_ui_layout_tokens.py` 并确认 FAIL**
  在临时目录构造 3 个用例：未豁免 `.height(40.dp)` → Exit 1；带 `// ui-token-exempt:` → Exit 0；改用 `.heightIn(min = 40.dp)` → Exit 0。
- [ ] **Step 2: 升级 `tools/check_ui_layout_tokens.py` 并接进 `.github/workflows/verify.yml`**
  保持命令行简洁，默认严格模式对当前树 Exit 0。
- [ ] **Step 3: 跑全套验证**
  Run: `python3 tools/test_check_ui_layout_tokens.py` + 验证命令全套。
  Expected: 自检单测全绿、当前树 Exit 0、全部门禁与单测全绿。
- [ ] **Step 4: 提交与推审**
  `chore(tools): enforce ui layout tokens gate in CI (G2C-W3)`，台账推至 `待评审`。
