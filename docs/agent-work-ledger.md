# Agent 工作台账（跨 harness 唯一协作状态源）

> **这是全项目所有 agent 共享的唯一「谁在做什么」状态源。**
> 适用范围：DSH / Antigravity / WorkBuddy / Codex / Claude Code / Gemini CLI / GitHub Copilot / Cursor，以及人。
>
> 各 harness 的**私有记忆**（DSH `memory` 工具、`.workbuddy/memory/`）只对产生它的那个 harness 可见，
> 别的 harness 读不到——所以私有记忆**不能**替代本台账。你不写在这里，等于你没说。
>
> 机器校验：`python3 tools/check_work_ledger.py`（结构不合法 Exit 1，CI 也会跑）

---

## 0. 你必须做的最小动作

1. **开工前**：读本文档 → 在 §1 找到你的工作项 → 若 `认领者` 是 `未认领`，先改成
   `<harness>:<会话或人>`，`状态` 推进为 `进行中`，`最后更新` 写今天。
2. **收尾前**：`状态` 推进到 `待评审`（或 `完成`），在 `产物 / 证据` 填 commit hash / 分支 / 报告路径，
   `最后更新` 写今天。
3. **提交时**：台账改动与你的改动**放在同一个提交**（最多紧随一个 docs 提交），不要攒着。
4. **发现别人在改同一块代码**：见 §4 冲突规则，不要抢。

> 只读不改等于没参与。`状态` / `认领者` / `最后更新` 三列是你必须维护的契约。

---

## 1. 工作项

<!-- ledger:workitems:begin -->

| ID | 工作项 | 状态 | 认领者 | 最后更新 | 产物 / 证据 | 来源 |
|---|---|---|---|---|---|---|
| TOOL-LEDGER | 建立跨 harness 工作台账与接线（AGENTS/CLAUDE/GEMINI/.agents/rules/Copilot + 校验器 + CI） | 完成 | dsh:lead | 2026-12-10 | 提交 4e015cb89；含「来源」列入库校验（未跟踪文件即死链） | docs/agent-work-ledger.md |
| XML-W1 | XML→Compose 路线 A 第 1 波：空壳与孤儿布局大扫除（净减 18 个布局 XML） | 完成 | dsh:lead | 2026-12-10 | 原始 4 提交 09bc776d6 / 1b20a3b75 / 158f8918e / 49fa235de；评审修复 73ce203d0（另补 CoverHtml padding 一致性）+ 资源 30e8f9ab2 + 工具 e7bd7fe47；layout 163→145；全量单测 2694 例 0 失败；评审方 antigravity:a392233f | docs/superpowers/plans/2026-12-09-xml-wave1-shell-cleanup.md |
| XML-W2 | 路线 A 第 2 波：订阅（RSS）全链路收口（-12 布局 XML + -6 菜单 XML） | 完成 | dsh:lead | 2026-12-10 | 范围到此为止：Task1 5add7a596、Task2 2268846c9、Task3 63544c3de、Task4 部分 2bb077b8f/e02cf404b；评审 13 项修复 577993867/4b0c3a7d9/229b6a695（评审方 antigravity:a392233f）；layout 145→136、menu 60→56；全量单测 2704 例 0 失败。剩余经典宫格已拆为 XML-W2B | docs/superpowers/plans/2026-12-10-xml-wave2-rss-flow.md |
| XML-W2B | 订阅页经典宫格 Compose 化 + 程序化 MainTopBarView（删 fragment_rss.xml / item_rss.xml / RssAdapter / menu/main_rss.xml / menu/rss_main_item.xml） | 完成 | dsh:lead | 2026-12-10 | 025541002 经典宫格 Compose 化；269b4fe34 根视图程序化（Compose 内容层 + MainTopBarView 兄弟采样 + 原生 WebView 容器）并删 fragment_rss.xml / menu/main_rss.xml / menu/rss_main_item.xml；最终 layouts 145→134、menus 60→54（计划写的 133 不成立：item_rss_article.xml 被 RssFavoritesAdapter 共用）；全量单测 2703 例 0 失败。需真机复核 RSS 页两条模式与顶栏玻璃 | docs/superpowers/plans/2026-12-10-xml-wave2-rss-flow.md |
| XML-W3A | 路线 A 第 3 波 3A：常规弹窗 + 2 个共享管理壳收口（-13 布局 XML） | 待开始 | 未认领 | 2026-12-10 | 实施计划已落库并经 `@grill-me` 评审（4 Tasks，含 HomepageModuleManageStateTest）；总交接 `/tmp/legado-h-xml-wave3-handoff.md` | docs/superpowers/plans/2026-12-10-xml-wave3a-dialogs-shells.md |
| XML-W3B | 路线 A 第 3 波 3B：9 个轻中型业务页收口（-12 布局 XML + -8+ 菜单 XML） | 待开始 | 未认领 | 2026-12-10 | 实施计划已落库并经 `@grill-me` 评审（5 Tasks，含 ImportBookSelectionTest、AndroidView ReadHeatmapView 与 ReadRecordFragment 程序化 MainTopBarView）；总交接 `/tmp/legado-h-xml-wave3-handoff.md` | docs/superpowers/plans/2026-12-10-xml-wave3b-business-pages.md |
| XML-W3C1 | 路线 A 3C-1：书源全套迁移（-5 布局 XML + -4 菜单 XML） | 待开始 | 未认领 | 2026-12-10 | 实施计划已落库并经 `@grill-me` 评审（4 Tasks，复用 ComposeKeyboardToolBar + 顶部收纳进基本 Tab + BookSourceEditStateTest）；总交接 `/tmp/legado-h-xml-wave3-handoff.md` | docs/superpowers/plans/2026-12-10-xml-wave3c1-book-source.md |
| XML-W3C2 | 路线 A 3C-2：搜索 + 发现展示迁移（-2 布局 XML + -1 菜单 XML） | 待开始 | 未认领 | 2026-12-10 | DSH 已完成 Task1（2a9801ad0 + 8c0b47fa3，ExploreShowActivity 去壳，layouts 134→133）；已释放交接给 Antigravity 认领收尾 Task2 SearchActivity + Task3（交接提示 `/tmp/legado-h-xml-wave3-antigravity-handoff.md`） | docs/superpowers/plans/2026-12-10-xml-wave3c2-search-explore.md |
| XML-W3C3 | 路线 A 3C-3：书籍详情迁移（-2 布局 XML + -1 菜单 XML） | 待开始 | 未认领 | 2026-12-10 | 实施计划已落库并经 `@grill-me` 评审（3 Tasks，按 BookInfoComponentConfig 动态渲染 + 横屏双栏 + BookInfoUiStateTest，保留 view_book_intro.xml）；总交接 `/tmp/legado-h-xml-wave3-handoff.md` | docs/superpowers/plans/2026-12-10-xml-wave3c3-book-info.md |
| UI-CONV | 全面 UI 组件化收口方案 v4（Wave 1–3） | 搁置 | 未认领 | 2026-12-10 | 方案基线为 3.5.1，仓库已到 3.10.4，需重估后才能开工 | docs/ui-component-convergence-plan.md |
| RHINO-WIP | `modules/rhino` 存在未提交改动（RhinoContext / RhinoScriptEngine / RhinoEnginePortingTest） | 完成 | human:zego | 2026-12-10 | 提交 788cf74ff；改动来自本会话之外的 Rhino 源码缓存重构（eval/new Function 语法错误补 source context），按用户指示入库；RhinoEnginePortingTest 与全量 2702 例单测通过 | — |

<!-- ledger:workitems:end -->

> `来源` 必须填**已入库**的仓库相对路径（或 `—`）。未跟踪的文档在别的 harness 全新 clone 上并不存在，
> 台账引用就成了死链——校验器会拦住。

---

## 2. 状态定义

| 状态 | 含义 | 硬约束（校验器会查） |
|---|---|---|
| 待开始 | 已排期未动工 | 认领者通常为 `未认领` |
| 进行中 | 有 harness 正在改 | **必须有认领者** |
| 待评审 | 产物已出，等人/另一个 harness 评审 | **必须有认领者** + 产物 |
| 变更中 | 评审后返工 | **必须有认领者** |
| 阻塞 | 在等人/等外部条件 | **必须有认领者**，且工作项文字里要写清阻塞条件 |
| 待确认 | 口径或归属需要人先拍板 | 认领者必须是 `未认领`；**任何人不得据此开工** |
| 完成 | 已合入 | 产物必须有 commit / PR |
| 搁置 | 明确不做或延期 | 建议在产物列写原因 |

不要自造状态值——校验器只认这 8 个。

## 3. 认领者命名

`<harness>:<标识>`，例如：

- `dsh:lead`、`dsh:session-fa2a67a5`
- `antigravity:abc123`
- `workbuddy:2026-12-10`
- `codex:pr-1234`、`claude:review`、`gemini:main`
- `human:zego`

合法前缀：`dsh` / `antigravity` / `workbuddy` / `codex` / `claude` / `gemini` / `copilot` / `cursor` / `human`。

## 4. 冲突规则

- **同一文件/模块被两条 `进行中` 覆盖**：后来者停手，先在交付对话里协商；不要并行改同一批文件。
- **以 `最后更新` 更早者为占位者**。需要抢占时，把对方的行改成 `阻塞` 并在工作项文字里写明原因，
  **不要直接覆盖别人的认领**。
- **`待评审` 期间不得改对方产物**。评审意见写进交付对话或对方工作项的备注，等认领者自己返工。
- **`待确认` 项一律不许开工**，先让人拍板。

## 5. 状态变更日志

只追加「状态跃迁」，不记录每次小改。

| 时间 | 谁 | 工作项 | 变化 |
|---|---|---|---|
| 2026-12-10 | dsh:lead | TOOL-LEDGER | 进行中 → 完成（台账 + 5 处接线 + 校验器 + CI 门禁，4e015cb89） |
| 2026-12-10 | dsh:lead | XML-W1 | 待开始 → 待评审（4 提交落库，等 Antigravity 代码评审） |
| 2026-12-10 | dsh:lead | XML-W2..W3C3 | 建账时登记为待开始 |
| 2026-12-10 | dsh:lead | RHINO-WIP | 建账时登记为待确认（工作区既有改动，归属未知） |
| 2026-12-10 | antigravity:a392233f | XML-W1 | 待评审 → 变更中（评审发现 2 阻断 + 2 应修，退回返工） |
| 2026-12-10 | antigravity:a392233f | XML-W1 | 变更中 → 待评审（已修 2 阻断 + 2 应修 + 3 可忽略项，工作区待复核与单测） |
| 2026-12-10 | dsh:lead | XML-W1 | 待评审 → 完成（修复已验收：编译 + 2694 例单测 + 5 个门禁全绿；另补 CoverHtml padding 一致性与台账校验器单测接线） |
| 2026-12-10 | dsh:lead | XML-W2 | 待开始 → 进行中（接收第 2 波计划并认领） |
| 2026-12-10 | human:zego | RHINO-WIP | 待确认 → 完成（用户指示提交 788cf74ff） |
| 2026-12-10 | antigravity:a392233f | XML-W2 | 进行中 → 变更中（评审发现 5 阻断 + 5 应修，退回返工；经典宫格与程序化 MainTopBarView 尚未迁移） |
| 2026-12-10 | antigravity:a392233f | XML-W2 | 变更中 → 待评审（已修全部 5 阻断 + 5 应修 + 3 可忽略项，工作区待复核与补单测） |
| 2026-12-10 | dsh:lead | XML-W2 | 待评审 → 完成（13 项评审修复已验收：编译 + 2704 例单测 + 3 个门禁全绿） |
| 2026-12-10 | dsh:lead | XML-W2B | 新建（从 XML-W2 拆出：经典宫格 + 程序化 MainTopBarView，待真机验证条件） |
| 2026-12-10 | dsh:lead | XML-W2B | 待开始 → 进行中（经典宫格 Compose 化已落 025541002） |
| 2026-12-10 | dsh:lead | XML-W2B | 进行中 → 完成（269b4fe34；wave2 全部删除项落地） |
| 2026-12-10 | dsh:lead | XML-W3C2 | 待开始 → 进行中（2a9801ad0 Task1 完成，剩 SearchActivity） |
| 2026-12-10 | gemini:main | XML-W3C2 | 进行中 → 待开始（Task1 ExploreShowActivity 含评审修复 8c0b47fa3 已完成，释放认领交接给 Antigravity 接手 Task2 SearchActivity） |

## 6. 机器校验

```bash
python3 tools/check_work_ledger.py          # 结构与接线自检，Exit 1 = 台账不合法
python3 tools/check_work_ledger.py --quiet  # 只输出结论行
```

校验内容：表格标记与列头、ID 唯一性、状态取值、日期格式、活跃项必须有认领者、完成项必须有产物、
`来源` 列必须指向**已入库**的文件（存在但未被 git 跟踪也算错——全新 clone 上是死链），
以及「各 harness 的指针文件是否仍指向本文件」（防止接线被静默删掉）。

git 不可用时（例如从 tarball 跑）降级为只查文件存在性，并在结论行注明「未校验入库状态」；
`--skip-wiring` / `--skip-sources` 只用于排查台账本身，不要用来绕过门禁。

## 7. 与本仓库其它文档的关系

| 文档 | 作用 | 与本台账的关系 |
|---|---|---|
| `AGENTS.md` | 跨 harness 的工作区规则（构建、门禁、不变量） | 它要求读写本台账；本台账不重复规则 |
| `docs/development-playbook.md`、`docs/change-safety.md` | 详细开发约定与变更安全 | 不涉及排期，不替代台账 |
| `docs/superpowers/specs/*`、`plans/*` | 某一波的规格与实施计划 | 台账的 `来源` 列指向它们 |
| `.workbuddy/memory/`、DSH `memory` | harness 私有记忆 | **跨 harness 不可见**，不能替代台账 |
