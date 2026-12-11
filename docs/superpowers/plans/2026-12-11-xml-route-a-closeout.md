# XML → Compose 路线 A 收官关账（方案 A）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清理 Wave 1–3 留下的 25 个全仓 0 引用孤儿 XML（11 布局 + 14 菜单），跑通全量离线编译、全量单元测试与仓库门禁，并将 `docs/agent-work-ledger.md` 中 `XML-W3A` ~ `XML-W3C3` 全部从 `待评审` 正式推进至 `完成`，彻底闭环路线 A。

**Architecture:** 仅做最小完备收口（零业务代码改写）：① 删除已全仓核验 0 引用且无 `getIdentifier` 动态引用的 11 个布局 XML 与 14 个菜单 XML（布局 `98 → 87`，菜单 `37 → 23`）；② 实跑全量 `:app:compileAppDebugKotlin`、`:app:testAppDebugUnitTest`（确认 4 个 Wave 3 新增单测及全部存量单测 0 失败）与仓库既有门禁脚本；③ 更新台账状态、产物、终值与 §5 变更日志并提交。

**Tech Stack:** Gradle (`--offline`, JDK 17), Python (`tools/check_work_ledger.py`), Git.

**Spec:** `docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`

## Global Constraints

- 所有 Gradle 命令必须携带 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home` 与 `--offline`。
- 严禁 `git add -A` / `git add .`，只显式 `git add` 本计划涉及的删除项与台账文件。
- 不得删除仍被引用的 `item_1line_text_and_del.xml`（被 `CodeViewExtensions.kt` 与 `AutoCompleteTextView.kt` 引用）。
- 仅在全量单测与全部门禁真实返回 Exit 0 后，才可将 `XML-W3A` ~ `XML-W3C3` 改为 `完成`（若发现单测失败或真实缺陷，先修完再关账）。

## Review Focus

1. **孤儿 XML 误删防护**：虽然已提前核验 25 个 XML 均无直接/Binding/子串引用，但删完后必须跑 `:app:compileAppDebugKotlin --offline` 验证 AAPT 资源编译与所有 R 引用零报错。
2. **4 个 Wave 3 新增单测全部真实运行且通过**：`HomepageModuleManageStateTest`、`ImportBookSelectionTest`、`BookSourceEditStateTest`、`BookInfoUiStateTest` 不得跳过或被过滤。
3. **台账状态跃迁合法性**：`XML-W3A` ~ `XML-W3C3` 全部从 `待评审 → 完成`、`最后更新` 写 `2026-12-11`、`产物 / 证据` 保留原提交 hash 并补充最终单测总数与收官清理 commit，`python3 tools/check_work_ledger.py` 必须 `[PASS]`。

---

### Task 1: 删除 25 个已核实 0 引用孤儿 XML 并编译验证

**Files:**
- Delete (11 个孤儿布局 XML):
  - `app/src/main/res/layout/item_1line_text.xml`
  - `app/src/main/res/layout/item_1line_text_and_close.xml`
  - `app/src/main/res/layout/item_bg_image.xml`
  - `app/src/main/res/layout/item_bookshelf_collection_list.xml`
  - `app/src/main/res/layout/item_check_box.xml`
  - `app/src/main/res/layout/item_discover_tag_chip.xml`
  - `app/src/main/res/layout/item_log.xml`
  - `app/src/main/res/layout/item_radio_button.xml`
  - `app/src/main/res/layout/item_read_style.xml`
  - `app/src/main/res/layout/popup_action_menu.xml`
  - `app/src/main/res/layout/view_tab_layout.xml`
- Delete (14 个孤儿菜单 XML):
  - `app/src/main/res/menu/app_log.xml`
  - `app/src/main/res/menu/app_update.xml`
  - `app/src/main/res/menu/book_read_source.xml`
  - `app/src/main/res/menu/book_search_scope.xml`
  - `app/src/main/res/menu/book_source_item.xml`
  - `app/src/main/res/menu/book_toc.xml`
  - `app/src/main/res/menu/dict_rule_edit.xml`
  - `app/src/main/res/menu/explore_item.xml`
  - `app/src/main/res/menu/import_replace.xml`
  - `app/src/main/res/menu/import_source.xml`
  - `app/src/main/res/menu/replace_rule_item.xml`
  - `app/src/main/res/menu/source_sub_item.xml`
  - `app/src/main/res/menu/speak_engine_edit.xml`
  - `app/src/main/res/menu/txt_toc_rule_item.xml`

- [ ] **Step 1: 删除上述 25 个文件并核对剩余 XML 计数**

Run:
```bash
echo "layouts=$(find app/src/main/res/layout* -name '*.xml' | wc -l) menus=$(find app/src/main/res/menu -name '*.xml' | wc -l)"
```
Expected: `layouts=87`（路线 A 累计 `163 → 87`，共 -76），`menus=23`（累计 `60 → 23`，共 -37）。

- [ ] **Step 2: 离线编译验证资源与代码零报错**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:compileAppDebugKotlin --offline
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: 显式 `git add` 这 25 个已删除文件并提交**

```bash
git commit -m "chore(res): drop 25 orphaned layout and menu XMLs left after route-A migration"
```

---

### Task 2: 全量单元测试与仓库门禁总验收

- [ ] **Step 1: 跑全量离线单元测试**

Run:
```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home ./gradlew :app:testAppDebugUnitTest --offline
```
Expected: `BUILD SUCCESSFUL`，全部存量单测与 4 个 Wave 3 新增单测（`HomepageModuleManageStateTest`、`ImportBookSelectionTest`、`BookSourceEditStateTest`、`BookInfoUiStateTest`）0 失败；记录精确通过用例数。

- [ ] **Step 2: 跑 `tools/` 下的台账与治理门禁校验**

Run:
```bash
python3 tools/check_work_ledger.py
```
同时复核仓库既有质量门禁脚本（如 `AGENTS.md` 列出的相关检查），确保全绿。若发现任何失败，先定位修复并独立提交，再进入 Task 3。

---

### Task 3: 台账关账与路线 A 闭环提交

**Files:**
- Modify: `docs/agent-work-ledger.md`

- [ ] **Step 1: 更新 `docs/agent-work-ledger.md`**

1. 将 `XML-W3A`、`XML-W3B`、`XML-W3C1`、`XML-W3C2`、`XML-W3C3` 的 `状态` 全部从 `待评审` 推进至 `完成`，`最后更新` 写 `2026-12-11`；
2. 在各行 `产物 / 证据` 保留原实现 commit，并补充「全量单测 `<N>` 例 0 失败 + 收官孤儿清理 `<commit>`（最终 layouts `163→87`、menus `60→23`）」；
3. 在 §5 状态变更日志追加一条关账记录（记录验收人与最终数据）。

- [ ] **Step 2: 校验台账并提交**

Run:
```bash
python3 tools/check_work_ledger.py && git add docs/agent-work-ledger.md && git commit -m "docs(agents): close out XML-W3A..W3C3 and complete route-A convergence" && git status -s
```
Expected: `[PASS]`，工作区干净。
