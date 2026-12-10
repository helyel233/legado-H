# XML → Compose 第 3 波 Batch 3B（9 个轻中型业务页收口）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A `XML-W3B` 全部 9 个轻中型列表/管理/编辑页的 Compose 收口，净减 **12 个布局 XML**（9 主布局 + `item_bookmark.xml` + `item_rule_sub.xml` + `item_import_book.xml`）、**8+ 个菜单 XML** 与 2 个旧导入 Adapter（`ImportBookAdapter`、`RemoteBookAdapter`）。

**Architecture:** 按「死壳先清 → 单页表单 → 导入继承体系 → 阅读记录双宿主」拆为 4 个迁移任务 + 1 个验收任务：
1. 6 个已 Compose 化管理页（`ReplaceRuleActivity`、`DictRuleActivity`、`TxtTocRuleActivity`、`FileManageActivity`、`AllBookmarkActivity`、`RuleSubActivity`）脱掉 XML 死壳与旧菜单 + 删 2 个已 0 引用孤儿 item XML（`item_bookmark.xml`、`item_rule_sub.xml`）；
2. `AiImageProviderEditActivity` 完成纯 Compose 表单收口并删 `activity_ai_image_provider_edit.xml`；
3. `BaseImportBookActivity` + `ImportBookActivity` + `RemoteBookActivity` 统一迁至 Compose 列表+多选栏，删 `activity_import_book.xml`、`item_import_book.xml` 与 2 个 Adapter；
4. `ReadRecordActivity` + `ReadRecordFragment` 共享的 `activity_read_record.xml` 与 `menu/book_read_record.xml` 收口：内部 6 个 `ComposeView` 合并为统一 `ReadRecordScreen`（热力图 `ReadHeatmapView` 通过 `AndroidView` 托管或纯 Compose 等价绘制），`ReadRecordFragment` 沿用 Wave 2B 范式保留程序化 `MainTopBarView(Mode.READ_RECORD)` 以同步 `MainActivity.refreshMainTopBars()`；
5. 整体验收与台账更新。

**Tech Stack:** Kotlin, Jetpack Compose, `AppManagementScaffold`, `AppComposeTopBar`, `AppSearchField`, `AppRuleTextField`, `MainTopBarView`, Gradle (`--offline`, JDK 17).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`，所有 Gradle 命令携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- 任何 XML / `menu/*.xml` / Adapter 删除前全仓核验零引用；禁止 `git add -A` / `git add .`。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W3B` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **6 个规则/管理死壳页**：脱离 XML 后保留 `Snackbar` / `undoSnackbar` 锚点（`binding.root`）、多选全选/反选/批量启停/删除/导出、分组过滤及 `ActivityResult` 导入回调。
2. **`BaseImportBookActivity` 双子类（本地/远程）**：保留路径面包屑/上级返回、目录进入、已导入状态灰显标记、多选加入书架、批量删除、排序与搜索过滤，以及 `ImportBookActivity` / `RemoteBookActivity` 各自专属菜单动作。
3. **`ReadRecordActivity` & `ReadRecordFragment`**：独立页用 `AppComposeTopBar`，主 Tab `ReadRecordFragment` 用程序化 `MainTopBarView(Mode.READ_RECORD)`（作为 Compose 内容层的兄弟节点，保 `MainActivity.refreshMainTopBars()` 同步与液态玻璃一致）；保留排序切换、清空记录、阅读目标卡、热力图点击与详情跳转。

---

### Task 1: 清理 6 个已 Compose 化管理页的 XML 死壳、旧菜单与 2 个孤儿 item XML

**Files:**
- Modify:
  - `app/src/main/java/io/legado/app/ui/replace/ReplaceRuleActivity.kt`
  - `app/src/main/java/io/legado/app/ui/dict/rule/DictRuleActivity.kt`
  - `app/src/main/java/io/legado/app/ui/book/toc/rule/TxtTocRuleActivity.kt`
  - `app/src/main/java/io/legado/app/ui/file/FileManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/book/bookmark/AllBookmarkActivity.kt`
  - `app/src/main/java/io/legado/app/ui/rss/subscription/RuleSubActivity.kt`
- Delete (8 布局 XML):
  - `app/src/main/res/layout/activity_replace_rule.xml`
  - `app/src/main/res/layout/activity_dict_rule.xml`
  - `app/src/main/res/layout/activity_txt_toc_rule.xml`
  - `app/src/main/res/layout/activity_file_manage.xml`
  - `app/src/main/res/layout/activity_all_bookmark.xml`
  - `app/src/main/res/layout/activity_rule_sub.xml`
  - `app/src/main/res/layout/item_bookmark.xml`（已核实全仓 0 引用）
  - `app/src/main/res/layout/item_rule_sub.xml`（已核实全仓 0 引用）
- Delete (7 菜单 XML):
  - `app/src/main/res/menu/replace_rule.xml`
  - `app/src/main/res/menu/replace_rule_sel.xml`
  - `app/src/main/res/menu/dict_rule.xml`
  - `app/src/main/res/menu/dict_rule_sel.xml`
  - `app/src/main/res/menu/txt_toc_rule.xml`
  - `app/src/main/res/menu/bookmark.xml`
  - `app/src/main/res/menu/source_subscription.xml`

- [ ] **Step 1: 逐页改用 `ViewBinding { composeView }` 并清理死菜单回调**

参照 Wave 2 `RssSourceActivity` 范式，6 页全部移除原 XML Binding、`onCompatCreateOptionsMenu` / `onCompatOptionsItemSelected` / `SelectActionBar.CallBack` 死代码（确认对应动作均已由 `AppManagementScaffold` / `AppComposeTopBar` 承接；若 `AllBookmarkActivity` 或 `RuleSubActivity` 仍有菜单项走旧 `TitleBar`，同步迁入 `AppComposeTopBar`）。

- [ ] **Step 2: 核验零引用、删除 15 个 XML、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(ui): drop dead XML shells and legacy menus from 6 management activities`。

---

### Task 2: 迁移 `AiImageProviderEditActivity` 至纯 Compose

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/config/AiImageProviderEditScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/AiImageProviderEditActivity.kt`
- Delete: `app/src/main/res/layout/activity_ai_image_provider_edit.xml`

- [ ] **Step 1: 实现 `AiImageProviderEditScreen.kt` 并切换宿主**

将 `activity_ai_image_provider_edit.xml` 中的 `TitleBar`、6 个输入字段、CheckBox 与操作按钮（保存 / 测试连接 / 删除等）等价迁至 Compose（使用 `AppComposeTopBar`、`AppRuleTextField`、`AppRuleSwitchRow`、`imePadding()`）。

- [ ] **Step 2: 核验零引用、删除 XML、编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(ai): migrate AiImageProviderEditActivity to Compose`。

---

### Task 3: 迁移 `BaseImportBookActivity` + 本地/远程导入至 Compose（含单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/import/ImportBookScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/import/ImportBookSelectionTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/import/BaseImportBookActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/import/local/ImportBookActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/import/remote/RemoteBookActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/book/import/local/ImportBookAdapter.kt`
- Delete: `app/src/main/java/io/legado/app/ui/book/import/remote/RemoteBookAdapter.kt`
- Delete: `app/src/main/res/layout/activity_import_book.xml`
- Delete: `app/src/main/res/layout/item_import_book.xml`
- Conditional Delete（若全仓确认零引用）: `menu/import_local_book.xml`、`menu/import_remote_book.xml` 等专属菜单 XML

- [ ] **Step 1: 编写失败单测 `ImportBookSelectionTest.kt`**

验证：目录与文件混合列表的全选/反选规则（跳过目录与已入书架项）、选中计数与批量操作状态。

- [ ] **Step 2: 实现统一 `ImportBookScreen.kt` 并重构 `BaseImportBookActivity` 及两子类**

`BaseImportBookActivity` 改为 `VMBaseActivity<ViewBinding, VM>()` + `ViewBinding { composeView }`，提供统一的：
- `AppComposeTopBar`（标题、搜索栏、子类菜单动作）
- 路径栏 + 返回上级按钮 + 顶部刷新进度条
- `LazyColumn` 文件/目录行（图标、文件名、大小/时间/后缀标签、已入书架标识、复选框）
- 底部 Compose 多选操作栏（全选、反选、加入书架、删除）

- [ ] **Step 3: 核验零引用、删除旧文件、跑单测编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.import.ImportBookSelectionTest" --offline
```
显式 `git add` 并提交：`refactor(import): migrate local and remote book import screens to Compose`。

---

### Task 4: 迁移共享阅读记录页 `ReadRecordActivity` & `ReadRecordFragment` 至 Compose

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/about/ReadRecordActivity.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/readrecord/ReadRecordFragment.kt`
- Delete: `app/src/main/res/layout/activity_read_record.xml`
- Delete: `app/src/main/res/menu/book_read_record.xml`

- [ ] **Step 1: 抽出共享 `ReadRecordScreen.kt`**

整合原 `activity_read_record.xml` 中分散的 6 个 `ComposeView`、总时长统计头、阅读目标卡以及各区块展开/收起交互；`ReadHeatmapView` 直接通过 `AndroidView` 稳妥嵌入复用（不做高风险 Canvas 重写，`@grill-me` Q1 锁定），暴露 `topContentPadding: Dp` 与 `bottomContentPadding: Dp`。

- [ ] **Step 2: 迁 `ReadRecordActivity` 与 `ReadRecordFragment`**

- `ReadRecordActivity`：无 XML `ViewBinding { composeView }` + `AppComposeTopBar`（完整承接 `menu/book_read_record.xml` 排序/搜索/清空/配置项）。
- `ReadRecordFragment`：继承 `VMBaseFragment<...>(0)`，沿用 Wave 2B 范式返回程序化 `FrameLayout`（子节点 0 = `ComposeView`，子节点 1 = 兄弟 `MainTopBarView(Mode.READ_RECORD)`），保留 `MainActivity.refreshMainTopBars()` 与顶栏液态玻璃采样同步。

- [ ] **Step 3: 核验零引用、删除 2 个 XML、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(readrecord): unify ReadRecordActivity and ReadRecordFragment onto Compose`。

---

### Task 5: `XML-W3B` 整体验收与台账更新

- [ ] **Step 1: 核对布局 XML 与菜单 XML 净减数量**

```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: 相比 3A 基线精确净减 **12 个布局 XML** + **8+ 个菜单 XML**。

- [ ] **Step 2: 全量编译、单测与台账校验**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
```
更新 `docs/agent-work-ledger.md` 中 `XML-W3B` 状态、commit 列表与 §5 变更日志。
