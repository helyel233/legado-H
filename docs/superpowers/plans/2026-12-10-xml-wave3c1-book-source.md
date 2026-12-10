# XML → Compose 第 3 波 Batch 3C-1（书源全套迁移）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A `XML-W3C1`（书源管理 `BookSourceActivity`、书源调试 `BookSourceDebugActivity`、书源编辑 `BookSourceEditActivity` 全套收口），净减 **5 个布局 XML**（`activity_book_source.xml`、`activity_source_debug.xml`、`activity_book_source_edit.xml`、`item_source_edit.xml`、`item_source_edit_check_box.xml`）、**4 个菜单 XML**（`book_source.xml`、`book_source_sel.xml`、`book_source_debug.xml`、`source_edit.xml`）与 2 个旧 Adapter（`BookSourceDebugAdapter`、`BookSourceEditAdapter`）。

**Architecture:** 直接复用 Wave 2 已验证的 RSS 全套经验与公共组件：
1. `BookSourceActivity`（1498 行）已 100% Compose 化，直接清理死壳 XML 与 2 个废弃菜单；
2. `BookSourceDebugActivity` 参照 `RssSourceDebugScreen` 迁至 Compose（保留搜索/发现/详情/正文调试芯片、长按发现分类弹窗、源码查看与 `isFinishing` 回调保护）；
3. `BookSourceEditActivity` 参照 `RssSourceEditScreen` 迁至 Compose，**直接复用 Wave 2 新建的 `ComposeKeyboardToolBar`**（含 30 步按字段撤销/重做栈 + `keyboardAssistsDao` + 帮助菜单），并通过纯 Kotlin `BookSourceEditState` + 单测锁定全部 6 个 Tab 的规则字段双向映射与补全逻辑；
4. 整体验收与台账更新。

**Tech Stack:** Kotlin, Jetpack Compose, `ComposeKeyboardToolBar`, `ComposeTextUndoStack`, `AppManagementScaffold`, `AppComposeTopBar`, `AppRuleTabRow`, `AppRuleTextField`, `AppRuleSwitchRow`, Gradle (`--offline`, JDK 17).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`，所有 Gradle 命令携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- **明确保留（本批不可删除）**：
  - `res/layout/item_text.xml`（仍被 `PopupAction.kt`、`ExploreFragment.kt`、`ExploreAdapter.kt` 共用）；
  - `KeyboardToolPop.kt`（仍被豁免页 `CodeEditActivity.kt` 使用）。
- 任何 XML / `menu/*.xml` / Adapter 删除前全仓核验零引用；禁止 `git add -A` / `git add .`。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W3C1` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **`BookSourceActivity`（1498 行）**：确认批量校验进度、分组管理、导入/导出、撤销删除 `undoSnackbar`（锚点 `binding.root`）与排序筛选零回归。
2. **`BookSourceDebugActivity`**：保留搜索/发现/URL/正文四种调试入口、长按发现分类芯片弹窗、源码菜单（搜索/发现/详情/目录/正文源码）与 `onDestroy` `isFinishing` 防护。
3. **`BookSourceEditActivity`（869 行）**：全部 6 个 Tab（基本 / 搜索 / 发现 / 详情 / 目录 / 正文）全部字段、`ruleComplete` 规则补全、`ComposeKeyboardToolBar` 光标插入与按字段撤销/重做、全屏 `CodeEditActivity` 双向回写、`VariableDialog`、以及 `finish()` 未保存修改弹窗拦截必须 100% 等价并有单测锁定。

---

### Task 1: 清理 `BookSourceActivity` 死 XML 壳与 2 个废弃菜单 XML

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/source/manage/BookSourceActivity.kt`
- Delete: `app/src/main/res/layout/activity_book_source.xml`
- Delete: `app/src/main/res/menu/book_source.xml`
- Delete: `app/src/main/res/menu/book_source_sel.xml`

- [ ] **Step 1: 脱离 `ActivityBookSourceBinding` 与旧菜单回调**

改为 `VMBaseActivity<ViewBinding, BookSourceViewModel>()` + `ViewBinding { composeView }`，清理死掉的 `onCompatCreateOptionsMenu` / `onCompatOptionsItemSelected` / `SelectActionBar.CallBack` 代码，确保 `Snackbar` / `undoSnackbar` 锚点继续使用 `binding.root`。

- [ ] **Step 2: 核验零引用、删除 3 个 XML、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(source): drop dead XML shell and legacy menus from BookSourceActivity`。

---

### Task 2: 迁移 `BookSourceDebugActivity` 至 Compose

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugScreen.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/book/source/debug/BookSourceDebugAdapter.kt`
- Delete: `app/src/main/res/layout/activity_source_debug.xml`
- Delete: `app/src/main/res/menu/book_source_debug.xml`

> **注意**：`item_text.xml` 仍被 `PopupAction` / `ExploreFragment` / `ExploreAdapter` 使用，**不得删除**。

- [ ] **Step 1: 实现 `BookSourceDebugScreen.kt`（参照 Wave 2 `RssSourceDebugScreen.kt`）**

包含：`AppComposeTopBar`（返回、搜索框、右上角 5 项源码查看菜单：搜索/发现/详情/目录/正文）、帮助面板（`"我的"` / `"系统"` / 发现分类芯片支持点击与长按选分类 / 详情 URL / 目录 URL / 正文 URL 提示）、加载指示器、`LazyColumn` 可选中日志列表（新日志自动滚底）。

- [ ] **Step 2: 切换 `BookSourceDebugActivity.kt` 为无 XML Compose 并删旧文件**

保留 `viewModel.initData`、`viewModel.observe`、`onDestroy` 的 `isFinishing` 防护。全仓核验 `activity_source_debug`、`ActivitySourceDebugBinding`、`BookSourceDebugAdapter`、`menu/book_source_debug` 零引用后删除。

- [ ] **Step 3: 离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 并提交：`refactor(source): migrate BookSourceDebugActivity to Compose`。

---

### Task 3: 迁移 `BookSourceEditActivity` 至 Compose（复用 `ComposeKeyboardToolBar` + 状态单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditState.kt`
- Create: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditScreen.kt`
- Create: `app/src/test/java/io/legado/app/ui/book/source/edit/BookSourceEditStateTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditActivity.kt`
- Delete: `app/src/main/java/io/legado/app/ui/book/source/edit/BookSourceEditAdapter.kt`
- Delete: `app/src/main/res/layout/activity_book_source_edit.xml`
- Delete: `app/src/main/res/layout/item_source_edit.xml`
- Delete: `app/src/main/res/layout/item_source_edit_check_box.xml`
- Delete: `app/src/main/res/menu/source_edit.xml`

- [ ] **Step 1: 编写失败单测 `BookSourceEditStateTest.kt`**

验证：
1. `fromSource(BookSource)` → `toBookSource(base, ruleComplete)` 对全部 6 个 Tab（基本 / 搜索 / 发现 / 详情 / 目录 / 正文）所有字段、布尔开关与 `bookSourceType` 无损往返；
2. 各类规则字段（`checkKeyWord`、`ruleSearch`、`ruleExplore`、`ruleBookInfo`、`ruleToc`、`ruleContent`）的 `ruleComplete` 模式参数准确无误；
3. 复用 `ComposeTextUndoStack` 的光标插入、按字段撤销/重做与跨 Tab 焦点隔离；
4. 修改任意字段后 `equal(origin)` 准确触发未保存拦截。

- [ ] **Step 2: 实现 `BookSourceEditState.kt` 与 `BookSourceEditScreen.kt`**

- 顶栏 `AppComposeTopBar` 完整承接 `menu/source_edit.xml` 所有动作（保存、全屏编辑、调试、条件登录、设置源变量、清除 Cookie、自动补全勾选、复制、扫码导入、粘贴、分享文本、分享二维码、日志、帮助）；
- 6 个 Tab（`AppRuleTabRow`）：基本（顶部卡片收纳原顶部 CheckBox + 书源类型选择器，沿用 Wave 2 收口方案）/ 搜索 / 发现 / 详情 / 目录 / 正文；
- 底部直接复用 `ComposeKeyboardToolBar`（`appDb.keyboardAssistsDao.flowByType(0)` + 帮助弹窗 + 撤销/重做）。

- [ ] **Step 3: 切换 `BookSourceEditActivity.kt` 为无 XML Compose 并删除 5 个旧文件**

全仓核验 `activity_book_source_edit`、`item_source_edit`、`item_source_edit_check_box`、`menu/source_edit`、`BookSourceEditAdapter` 零引用后删除。

- [ ] **Step 4: 跑单测、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.source.edit.BookSourceEditStateTest" --offline
```
显式 `git add` 并提交：`refactor(source): migrate BookSourceEditActivity to Compose reusing ComposeKeyboardToolBar`。

---

### Task 4: `XML-W3C1` 整体验收与台账更新

- [ ] **Step 1: 核对布局 XML 与菜单 XML 净减数量**

Expected: 相比 3B 基线精确净减 **5 个布局 XML** + **4 个菜单 XML**，且 `item_text.xml` 与 `KeyboardToolPop.kt` 完好保留。

- [ ] **Step 2: 全量编译、单测与台账校验**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
```
更新 `docs/agent-work-ledger.md` 中 `XML-W3C1` 状态、commit 列表与 §5 变更日志。
