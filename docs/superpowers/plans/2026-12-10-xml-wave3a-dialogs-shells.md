# XML → Compose 第 3 波 Batch 3A（常规弹窗 + 2 个共享管理壳）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成路线 A `XML-W3A`（4 个常规弹窗迁至 `ComposeDialogFragment` + 清理 11 页共用的 2 个共享管理壳 XML），净减 **13 个布局 XML**（2 个共享 Activity 壳 + 3 个轻弹窗 + 1 个首页管理弹窗 + 7 个 `item_homepage_manage_*.xml`）。

**Architecture:** 按风险从低到高拆成 3 个迁移任务 + 1 个验收任务：
1. 11 个管理页（9 个共用 `activity_theme_manage.xml` + 2 个共用 `activity_s3_container_manage.xml`）均已 100% Compose 化，直接切到 `VMBaseActivity/BaseActivity<ViewBinding>` + `ViewBinding { composeView }` 并删除 2 个死壳 XML；
2. 将 3 个轻量弹窗（`IntegerInputDialog`、`BookGroupSelectDialog`、`BookCollectionSelectDialog`）迁至仓库既有 `ComposeDialogFragment` 体系；
3. 将 `HomepageModuleManageSheet`（977 行，含模块排序/开关/数据源/分类选择/字段配置）迁至 Compose 弹窗，一次性删除 `dialog_homepage_manage.xml` 与 7 个 `item_homepage_manage_*.xml`；
4. 验收、XML 计数核对与台账更新。

**Tech Stack:** Kotlin, Jetpack Compose, `ComposeDialogFragment`, `LegadoComposeTheme`, `AppComposeTopBar`, `AppDialogTextField`, `LegadoMiuixSwitch`, Gradle (`--offline`, JDK 17).

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`，所有 Gradle 命令携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- 严格等价迁移，复用仓库既有 `ComposeDialogFragment`、`AppDialogTextField`、`showComposeChoiceListDialog`、`showComposeConfirmDialog`、`LegadoMiuixSwitch`。
- 任何 XML 删除前全仓 `rg` / `python3` 核验零引用；禁止 `git add -A` / `git add .`。
- 开工前与收尾前按 `docs/agent-work-ledger.md` 契约更新 `XML-W3A` 状态并跑 `python3 tools/check_work_ledger.py`。

## Review Focus

1. **11 个共享管理壳页面**：逐页确认脱离 `ActivityThemeManageBinding` / `ActivityS3ContainerManageBinding` 后，`TitleBar` 动作/返回键、Snackbar 锚点（`binding.root`）与系统栏边距无回归；特别注意 `BookInfoManageActivity` 仅清理其对 `activity_theme_manage.xml` 的壳依赖，不动 `activity_book_info.xml`（归 3C-3）。
2. **`IntegerInputDialog`**：校验空输入、非法数字、范围边界（min/max）与取消/确认回调完全等价。
3. **`BookGroupSelectDialog` / `BookCollectionSelectDialog`**：保留单选/多选态、默认选中高亮、长按或管理入口回调、分组新建入口及 `FragmentManager` 传参兼容性。
4. **`HomepageModuleManageSheet`**：977 行含模块排序（上移/下移或拖拽）、模块启停、分组头、数据源绑定、分类选择、字段编辑与操作按钮 7 种行类型，必须抽离纯 Kotlin 状态变换并写单测锁定排序/编辑行为，防止丢配置。

---

### Task 1: 清理 2 个共享管理壳 XML（11 个已 Compose 化 Activity）

**Files:**
- Modify (9 页共用 `activity_theme_manage.xml`):
  - `app/src/main/java/io/legado/app/ui/config/ShareNoteTemplateManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/AdvancedTitleManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/AppearanceKitActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/BubbleManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/EpubLoadingTemplateManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/BookInfoManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/ReadingDecorCenterActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/AdvancedTipManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/main/explore/DiscoverySuiteManageActivity.kt`
- Modify (2 页共用 `activity_s3_container_manage.xml`):
  - `app/src/main/java/io/legado/app/ui/config/S3ContainerManageActivity.kt`
  - `app/src/main/java/io/legado/app/ui/config/LibraryContainerManageActivity.kt`
- Delete: `app/src/main/res/layout/activity_theme_manage.xml`
- Delete: `app/src/main/res/layout/activity_s3_container_manage.xml`

- [ ] **Step 1: 逐一将 11 个 Activity 改为无 XML `ViewBinding { composeView }` 范式**

对上述 11 个 Activity：
1. 将 `ActivityThemeManageBinding` / `ActivityS3ContainerManageBinding` 替换为 `ViewBinding` + `ComposeView(this)`。
2. 若其中任意页面仍依赖 `binding.titleBar` 展示标题/菜单，在 Compose 顶层替换为 `AppComposeTopBar`（等价保留返回与右上角动作）。
3. 删除所有无用的 `binding.recyclerView` / `binding.tvEmpty` 隐藏代码与死导入。

- [ ] **Step 2: 全仓核验 2 个 XML 零引用并删除**

核验 `activity_theme_manage`、`ActivityThemeManageBinding`、`activity_s3_container_manage`、`ActivityS3ContainerManageBinding` 全仓零引用后删除 2 个 XML。

- [ ] **Step 3: 离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
显式 `git add` 上述 13 个文件并提交：`refactor(config): drop shared theme and s3 container XML shells`。

---

### Task 2: 迁移 3 个常规轻弹窗至 `ComposeDialogFragment`

**Files:**
- Modify: `app/src/main/java/io/legado/app/lib/dialogs/IntegerInputDialog.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookGroupSelectDialog.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookCollectionSelectDialog.kt`
- Delete: `app/src/main/res/layout/dialog_edit_text.xml`
- Delete: `app/src/main/res/layout/dialog_book_group_select.xml`
- Delete: `app/src/main/res/layout/dialog_book_collection_select.xml`

- [ ] **Step 1: 迁移 `IntegerInputDialog.kt`**

使用 Compose 弹窗 / `AppDialogTextField`（数字键盘 `KeyboardType.Number`）替换 `dialog_edit_text.xml`，保留对外构造/调用签名、提示文案、数值解析与校验回调。

- [ ] **Step 2: 迁移 `BookGroupSelectDialog.kt` 与 `BookCollectionSelectDialog.kt`**

改为继承或复用 `ComposeDialogFragment` 渲染：
- 保留原 `arguments` 传参（`groupId` / `bookUrl` / 回调接口 `CallBack`）、列表选中态、管理/新建按钮与确认/取消行为；
- 移除内部 `GroupAdapter` / `CollectionAdapter` 与 `DialogBookGroupSelectBinding` / `DialogBookCollectionSelectBinding`。

- [ ] **Step 3: 全仓核验零引用、删除 3 个 XML、编译并提交**

核验 `dialog_edit_text`、`dialog_book_group_select`、`dialog_book_collection_select` 及对应 Binding 零引用后删除，跑 `:app:compileAppDebugKotlin --offline`，显式 `git add` 并提交：`refactor(dialog): migrate integer input, book group and collection dialogs to Compose`。

---

### Task 3: 迁移 `HomepageModuleManageSheet` 至 Compose（含状态单测）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageState.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageContent.kt`
- Create: `app/src/test/java/io/legado/app/ui/main/homepage/HomepageModuleManageStateTest.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageModuleManageSheet.kt`
- Delete: `app/src/main/res/layout/dialog_homepage_manage.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_module.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_set.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_section.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_source.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_field.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_action.xml`
- Delete: `app/src/main/res/layout/item_homepage_manage_kind_picker.xml`

- [ ] **Step 1: 编写失败单测 `HomepageModuleManageStateTest.kt`**

覆盖：模块启停切换、模块上下移动边界（首项上移/末项下移不越界）、配置集切换、数据源/分类选择回写与最终序列化持久化结果一致。

- [ ] **Step 2: 实现 `HomepageModuleManageState.kt` 与 `HomepageModuleManageContent.kt`**

在 `Compose` 列表中完整承接原 `ManageAdapter` 的 7 种视图类型（`section` / `set` / `module` / `source` / `field` / `kind_picker` / `action`），保留所有既有持久化逻辑与弹窗联动。

- [ ] **Step 3: 切换 `HomepageModuleManageSheet.kt` 为 Compose 宿主并删除 8 个 XML**

全仓核验 `dialog_homepage_manage`、`item_homepage_manage_*` 及 `ItemHomepageManage*Binding` 零引用后删除 8 个 XML。

- [ ] **Step 4: 跑单测、离线编译并提交**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.homepage.HomepageModuleManageStateTest" --offline
```
显式 `git add` 并提交：`refactor(homepage): migrate HomepageModuleManageSheet to Compose`。

---

### Task 4: `XML-W3A` 整体验收与台账更新

- [ ] **Step 1: 核对布局 XML 净减 13 个**

```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: 相比基线 134 精确净减 13 个（`134 → 121`）。

- [ ] **Step 2: 全量编译、单测与台账校验**

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
python3 tools/check_work_ledger.py
```
更新 `docs/agent-work-ledger.md` 中 `XML-W3A` 状态、commit 列表与 §5 变更日志。
