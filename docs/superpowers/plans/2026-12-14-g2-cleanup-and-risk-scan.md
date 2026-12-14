# G2 收口：零风险清账包（实施任务单）

> **给执行方（antigravity）**：这是任务单，不是评估稿。按 Task 1→5 顺序做，一 Task 一提交、一提交一台账更新。
> **禁止自行 `git commit` 之外的额外流程**：可以提交，但**不要**把状态写成 `完成`——推到 `待评审` 后交回，由 dsh:lead 复核入库。
>
> 本任务单的结论来源：2026-12-14 对 G2 三份候选计划（路线 A/B/C）的逐符号核查 + 用户决策（Q1 只做零风险清账 / Q2 行数不作验收目标 / Q3 高风险文件冻结 / Q4 实施交给其他 harness）。

## 背景（为什么要做这五件事）

G2 三份候选计划（`2026-12-14-g2-route-{a,b,c}-*.md`）经逐符号核查判定**不可直接实施**：合计约 12 处事实错误、6 处会编译失败或语义回归，4 个"移出 1200 行基线"目标里 3 个数学上不成立。

核查中同时发现一个**真实可修的存量问题**：UI 空间契约门禁（`tools/check_ui_layout_tokens.py`）早已接进 CI，但从 2026-11-27 之后没人同步基线，导致它**长期常红**（`--baseline` 模式 EXIT 1，报"新增回归 6 条"，而总数其实是 69 vs 69）。一条常红的门禁等于没有门禁。

本包只做这件事的收尾 + 一个规则固化，**不碰任何业务代码、不改任何布局视觉**。

## 全局约束

1. **禁止写死行号**：本任务单和你的实施记录里，引用代码位置一律用「文件名 + 符号名 + `grep -n` 实测结果」，不要只写 `:123–456`。这是本包 Task 5 要固化的规则，包内先自己遵守。
2. **零视觉变更**：只允许给命中的 `.height(x.dp)` 行**加注释**，不允许改 `.height` → `.heightIn`。原因：`ReaderTemplatePreviewDialog` 的恒定高度是分页稳定性要求，`ArtFontPreviewComponents` 的固定高度是刻意压测夹具，`width(96.dp).height(68.dp)` 是缩略图比例——改了就是行为变更。
3. **不动高风险文件**：`Restore.kt` / `BottomWebViewDialog.kt` / `ReadBook.kt` / `ReadBookActivity.kt` / `EpubDirectWebLayer.kt` / `TextChapterLayout.kt` 本包一行都不改。
4. **证据三件套**：每个 Task 的交付必须包含「命令原文 + 输出摘要 + 原始数字（退出码 / 签名数 / 计数）」。只写"我跑过了"不算。
5. **不得跳过验证**：`:app:compileAppDebugKotlin` 只在本包改到 Kotlin 时才需要（本包只有 Task 4 的 Python 自检 + Task 5 的 Markdown，理论上不需要重编）；但 Task 5 之后仍要跑一次全量单测做安全网。

---

### Task 1（G2-CLEAN-1）：把主题覆盖门禁接进 CI

`tools/check_compose_theme_coverage.py` 本地实跑 EXIT 0（200/200 通过），但在 `.github/workflows/verify.yml` 里**出现 0 次**——三份 G2 计划全都误以为它在跑，说明这个缺口会持续误导后续计划。

**Files:**
- Modify: `.github/workflows/verify.yml`
- Modify: `docs/agent-work-ledger.md`（新增 `G2-CLEAN` 行，状态 `进行中`）

- [ ] **Step 0** 台账登记 `G2-CLEAN`（状态 `进行中`、认领者 `antigravity:<你的会话>`、最后更新当天）。
- [ ] **Step 1** 先本地跑一次确认基线：
      ```bash
      python3 tools/check_compose_theme_coverage.py ; echo "EXIT=$?"
      ```
      预期 `EXIT=0`。**若不为 0，立即停下报告，不要继续**（说明当前树本身有未覆盖文件，属另一件事）。
- [ ] **Step 2** 在 `verify.yml` 的 step `Glass, night-key, and UI governance checks` 的 `run:` 块里，于 `python3 tools/check_ui_component_governance.py` 之后、`python3 tools/check_file_size.py` 之前，插入一行：
      ```yaml
      python3 tools/check_compose_theme_coverage.py
      ```
      同时把该 step 上方的注释从「玻璃/位运算治理门禁、日夜双键唯一注册表、UI 空间契约与 UI 组件收口棘轮门禁」补成「……、Compose 主题覆盖门禁、……」，让读 YAML 的人知道它管什么。
- [ ] **Step 3** 验证：
      ```bash
      python3 tools/check_compose_theme_coverage.py ; echo "EXIT=$?"
      python3 -c "import yaml,sys; yaml.safe_load(open('.github/workflows/verify.yml')); print('YAML_OK')"
      ```
      预期 `EXIT=0` + `YAML_OK`。
- [ ] **Step 4** 提交：`ci(gates): wire compose theme coverage check into verify workflow (G2-CLEAN-1)`，台账保持 `进行中`（整包做完再推 `待评审`）。

---

### Task 2（G2-CLEAN-2）：给 6 条纯装饰命中加豁免注释

`check_ui_layout_tokens.py` 的豁免机制是**关键词窗**：命中行的 ±2 行内出现 `ui-token-ignore` 即放行（见脚本里的 `EXEMPT_LINE_KEYWORDS`）。注意**不是** `ui-token-exempt`——三份 G2 计划写错了这个词，按它们写会静默失效。

每条都要带**具体原因**，不要只写 `ui-token-ignore`：
```kotlin
// ui-token-ignore: 96x68 封面缩略图，比例固定，非文本控件
```

**必须加上豁免的 6 处（用 `grep -n` 现场定位，不要用行号硬找）：**

| # | 文件 | 现场定位命令 | 判定依据 |
|---|---|---|---|
| 1 | `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt` | `grep -n "height(68.dp)" <file>` | 与 `.width(96.dp)` 同级，是 `imageUrl` 封面缩略图，比例固定 |
| 2 | `app/src/main/java/io/legado/app/ui/rss/favorites/RssFavoritesActivity.kt` | `grep -n "height(68.dp)" <file>` | 同上，`Glide` 图片的 96×68 缩略图 |
| 3 | `app/src/main/java/io/legado/app/ui/main/ai/compose/AiChatScreen.kt` | `grep -n "height(38.dp)" <file>` | 与 `.width(3.dp)` 同级，是会话选中的 3×38 竖条 |
| 4 | `app/src/main/java/io/legado/app/ui/about/ReadRecordOverviewCard.kt` | `grep -n "height(38.dp)" <file>` | 与 `.width(3.dp)` 同级，是强调色竖条 |
| 5 | `app/src/main/java/io/legado/app/ui/about/ReadRecordOverviewCard.kt` | `grep -n "height(72.dp)" <file>` | `ReadRecordBookCoverImage` 的 `54×72` 封面图 |
| 6 | `app/src/main/java/io/legado/app/ui/book/read/epub/ReaderTemplatePreviewDialog.kt` | `grep -n "height(58.dp)" <file>` | 该行上方已有注释「Reserve a constant status height: an error must not resize the viewport and restart pagination」——**恒定高度是分页稳定性要求，绝不可改成 heightIn** |

**明确不加豁免的 3 处（保留在基线里）**：`ArtFontPreviewComponents.kt` 的 `.height(30.dp)` / `.height(40.dp)` / `.height(32.dp)`。它们所在位置的源码注释自称「压力测试夹具 / 模拟底栏 Tab 标签压力测试微缩区（固定 40dp 高度）」——**故意**固定高度来模拟裁切，豁免掉会削弱门禁的示范意义。保留即可，不参与本次清理。

- [ ] **Step 1** 按上表逐条加注释（6 处，含 `ReadRecordOverviewCard.kt` 两处）。
- [ ] **Step 2** 验证扫描数下降：
      ```bash
      python3 tools/check_ui_layout_tokens.py 2>&1 | tail -1
      ```
      预期末行从「发现 69 条待核查项」变为 **「发现 63 条待核查项」**。若仍为 69，说明注释不在 ±2 行窗口内或写错了关键词。
- [ ] **Step 3** 提交：`chore(ui): exempt fixed-size decoration from layout token scan (G2-CLEAN-2)`。

---

### Task 3（G2-CLEAN-3）：修复 `ui_layout_baseline.json` 的 6 条漂移

**当前状态（实测，勿重新猜）：**
- 扫描 69 条 / 基线 61 个签名计 69 条 / 报「新增回归 6 条」/ `EXIT=1`。
- 基线文件结构：`{ "<repo-relative-path>::<KIND>::<snippet>": <count> }`，是**扁平 dict**，不是列表。

**必须从基线删除的 6 个失效键（这些位置在搬文件后已不存在）：**

```
app/src/main/java/io/legado/app/ui/book/read/ReadAiSummaryPanel.kt::FIXED_CONTROL_HEIGHT::.height(44.dp)
app/src/main/java/io/legado/app/ui/book/read/ReadAiSummaryPanel.kt::FIXED_CONTROL_HEIGHT::.height(44.dp),
app/src/main/java/io/legado/app/ui/widget/compose/AppComposeDialogs.kt::FIXED_CONTROL_HEIGHT::.height(52.dp)
app/src/main/java/io/legado/app/ui/widget/compose/AppManagementScaffold.kt::FIXED_CONTROL_HEIGHT::.height(32.dp)
app/src/main/java/io/legado/app/ui/widget/compose/SearchBookPreviewOverlay.kt::FIXED_CONTROL_HEIGHT::.height(42.dp)
app/src/main/java/io/legado/app/ui/widget/number/NumberPickerDialog.kt::FIXED_CONTROL_HEIGHT::.height(52.dp)
```

**必须新增进基线的 4 个真文本控件命中（已知保留项，本包不改它们的高度）：**

```
app/src/main/java/io/legado/app/ui/book/import/ImportBookScreen.kt::FIXED_CONTROL_HEIGHT::.height(60.dp)
app/src/main/java/io/legado/app/ui/book/info/BookInfoScreen.kt::FIXED_CONTROL_HEIGHT::.height(48.dp)
app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt::FIXED_CONTROL_HEIGHT::.height(30.dp)
app/src/main/java/io/legado/app/ui/book/search/SearchScreen.kt::FIXED_CONTROL_HEIGHT::.height(46.dp),
```

> 注意键里的 `snippet` 是**逐字**的，`.height(46.dp),` 末尾那个逗号是 key 的一部分，不能省。

**预期终值（可以用来对账）：**
- 扫描：**63 条 / 55 个签名**（Task 2 之后）
- 基线：**63 条 / 55 个签名**
- 门禁：`EXIT=0`，输出「新增回归 0 条」

- [ ] **Step 1** 优先用脚本自带开关重生成，再用 diff 对账。**注意 `--write-baseline` 必须带输出路径参数**（源码里 `default=""`，不传会 argparse 报错）：
      ```bash
      cp tools/ui_layout_baseline.json /tmp/ui_layout_baseline.before.json
      python3 tools/check_ui_layout_tokens.py --write-baseline tools/ui_layout_baseline.json
      git diff --stat tools/ui_layout_baseline.json
      ```
      预期打印 `[BASELINE] 已写入 63 条基线（55 个签名）`。
- [ ] **Step 2** **人工核对 diff 必须严格符合以下三条**，任何一条不符就停手报告：
      1. 删除的键 ⊆ 上面那 6 个失效键 **加上** Task 2 豁免掉且原来在基线里的这 4 个键（必须逐字比对，含 `Box(...)` 那条的长 snippet）：
         ```
         app/src/main/java/io/legado/app/ui/main/ai/compose/AiChatScreen.kt::FIXED_CONTROL_HEIGHT::.height(38.dp)
         app/src/main/java/io/legado/app/ui/about/ReadRecordOverviewCard.kt::FIXED_CONTROL_HEIGHT::.height(38.dp)
         app/src/main/java/io/legado/app/ui/about/ReadRecordOverviewCard.kt::FIXED_CONTROL_HEIGHT::.height(72.dp)
         app/src/main/java/io/legado/app/ui/book/read/epub/ReaderTemplatePreviewDialog.kt::FIXED_CONTROL_HEIGHT::Box(modifier = Modifier.fillMaxWidth().height(58.dp).verticalScroll(rememberScrollState())) {
         ```
      2. 新增的键 == 上面那 4 个真文本控件键，**不多不少**；
      3. 总签名数 = 55、总计数 = 63（可用 `python3 -c "import json;d=json.load(open('tools/ui_layout_baseline.json'));print(len(d),sum(d.values()))"` 复核，应打印 `55 63`）。
- [ ] **Step 3** 验证门禁转绿：
      ```bash
      python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json ; echo "EXIT=$?"
      ```
      预期末行「新增回归 0 条」+ `EXIT=0`。
- [ ] **Step 4** 提交：`chore(tools): resync ui layout baseline after layout migration (G2-CLEAN-3)`。

---

### Task 4（G2-CLEAN-4）：给该门禁补自检单测

`tools/test_check_work_ledger.py`、`tools/test_check_file_size.py` 都有自检单测，唯独 `check_ui_layout_tokens.py` 没有——这正是它能悄悄漂移两个月而没人发现的原因。

**Files:**
- Create: `tools/test_check_ui_layout_tokens.py`
- Modify: `.github/workflows/verify.yml`（在 `Work ledger check` 那个 step 里，`python3 tools/test_check_work_ledger.py` 之后加一行 `python3 tools/test_check_ui_layout_tokens.py`）

参照 `tools/test_check_file_size.py` 的写法（临时目录 + 写最小 Kotlin 片段 + 以 `--root` 指向临时目录 + 断言退出码）。

> **`--root` 的硬前提**：脚本会先检查 `<root>/app/src/main/java/io/legado/app/ui` 是否存在，不存在直接打印 `[FATAL] 找不到 UI 源码目录` 并 `EXIT=1`。所以临时目录里必须**手工建出这条空目录链**再放 `.kt` 片段，否则用例 1/4/5/6 会因为 FATAL 而不是因为"有违规"退出 1——这种"假绿/假红"是自检单测最容易骗自己的地方，务必断言**输出里含 `[REPORT]`/`[REGRESSION]` 之类的规约标记**，而不只是断言退出码。
> 另外 `--baseline` 与 `--write-baseline` 的相对路径都相对于 `--root` 解析，临时目录里请用绝对路径避免歧义。

**必须覆盖的用例（脚本有 `--root` 参数，正好可以喂临时目录）：**

| # | 场景 | 预期 |
|---|---|---|
| 1 | `.height(40.dp)` 无任何豁免关键词 | EXIT 1 |
| 2 | 同一处带 `// ui-token-ignore: test`（在 ±2 行窗口内） | EXIT 0 |
| 3 | 改成 `.heightIn(min = 40.dp)` | EXIT 0 |
| 4 | `30.dp` 以下 / `80.dp` 以上（区间外） | EXIT 0 |
| 5 | 基线模式：`--baseline <临时json>` 且该 json 缺当前命中键 | EXIT 1 |
| 6 | 基线模式：json 含该键 | EXIT 0 |

- [ ] **Step 1** 写 `tools/test_check_ui_layout_tokens.py`，6 个用例全绿：
      ```bash
      python3 tools/test_check_ui_layout_tokens.py ; echo "EXIT=$?"
      ```
- [ ] **Step 2** 确认它同时锁住了「豁免关键词是 `ui-token-ignore`」这件事（用例 2 就是在锁这个，防止将来有人又写成 `ui-token-exempt`）。
- [ ] **Step 3** 接进 `verify.yml` 的 `Work ledger check` step，并本地复跑：
      ```bash
      python3 tools/test_check_work_ledger.py && python3 tools/test_check_ui_layout_tokens.py ; echo "EXIT=$?"
      ```
- [ ] **Step 4** 提交：`test(tools): add self-check tests for ui layout token gate (G2-CLEAN-4)`。

---

### Task 5（G2-CLEAN-5）：固化「计划不得写死行号」规则

这次 12 处事实错误的根因是：计划文档里的行号是估算出来的，没做符号边界与跨文件私有依赖核查。规则比记性可靠。

**Files:**
- Modify: `AGENTS.md`

- [ ] **Step 1** 在 `AGENTS.md` 的 `## Build, Static Gates & Delivery` 小节末尾追加一条（保持简短，不复制长文）：
      ```markdown
      - **计划与评审文档禁止只写行号区间**：引用代码位置必须给「文件名 + 符号名」，
        并在写计划时用 `grep -n` 实测一次；`file:123-456` 这类区间只能作为实测结果的附注，
        不能作为唯一定位依据（2026-12-14 三份 G2 计划因行号估算产生 12 处事实错误、
        其中 6 处会编译失败）。
      ```
- [ ] **Step 2** 验证台账校验器仍通过（它自检 5 个入口文件是否仍指向台账与测试契约）：
      ```bash
      python3 tools/check_work_ledger.py ; echo "EXIT=$?"
      ```
- [ ] **Step 3** 提交：`docs(agents): forbid estimated line-range refs in plans (G2-CLEAN-5)`。

---

### Task 6（G2-ARCH-1）：归档三份 G2 候选计划 + 挂起 Restore 小任务

**Files:**
- Create: `docs/superpowers/plans/archive/`（目录）
- Move: `docs/superpowers/plans/2026-12-14-g2-route-a-data-safety-and-webview.md` → `archive/`
- Move: `docs/superpowers/plans/2026-12-14-g2-route-b-reader-and-bookinfo.md` → `archive/`
- Move: `docs/superpowers/plans/2026-12-14-g2-route-c-config-and-ui-tokens.md` → `archive/`
- Create: `docs/superpowers/plans/2026-12-14-g2-restore-policy-extraction.md`（Restore 小任务单）
- Modify: `docs/agent-work-ledger.md`（新增 `G2-ARCH` 行 + `G2-RESTORE` 行）

- [ ] **Step 1** 三份文件移入 `archive/`，每个文件头加一行引用块：
      ```markdown
      > **⚠️ 2026-12-14 评估未通过，勿按此实施。** 逐符号核查发现约 12 处事实错误，
      > 其中 6 处会编译失败或造成语义回归；4 个「移出 1200 行基线」目标中 3 个数学上不成立。
      > 保留原因：作为「行号靠估算」的反面案例。当前有效任务见
      > `docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md`。
      ```
- [ ] **Step 2** 写 Restore 小任务单 `2026-12-14-g2-restore-policy-extraction.md`，内容要点（**只写符号名，不写行号**）：
      - 目标文件 `app/src/main/java/io/legado/app/help/storage/Restore.kt`（2760 行）
      - 可抽符号（全部零外部引用，`grep -rn` 验证过）：`mergeWithIdRemap`、`mergeBatchByNaturalKey`、9 个 `*NaturalKey` 函数、`sanitizeBookJson`、`sanitizeReadConfigJson`、`isValidLocalDateJson`、`getIntOrNull`、`readConfigBgFileName`、`remapFilePathByName`
      - 预期净减：约 **204 行**（不是"移出基线"——抽完仍约 2556 行，只能下调基线）
      - 两个必须一起处理的连带项：① `mergeBatchByNaturalKey` 依赖 `Restore` 内的 `RESTORE_INSERT_BATCH_SIZE`（私有 `const`），逐字搬移会 unresolved；② `Restore` 内约 **28 处**调用点需要改写为限定调用
      - **阻塞条件**：属备份恢复链路（Phase1 覆盖磁盘 / Phase2 单事务整库回滚 / Phase3 偏好收口），按用户 2026-12-14 决策，**必须有真机验收窗口才开工**
- [ ] **Step 3** 台账新增两行：`G2-ARCH`（状态 `完成`，在本 Task 提交后填 commit）、`G2-RESTORE`（状态 `搁置`，认领者 `未认领`，产物列写「等真机验收窗口；任务单见 …」）。
- [ ] **Step 4** 提交：`docs(agents): archive rejected G2 plans and park restore extraction (G2-ARCH-1)`。

---

## 交付格式（交回 dsh:lead 时必须包含）

```
包名：G2-CLEAN（+ G2-ARCH）
提交：<6 个 commit hash，按顺序>
验证证据：
  1) python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
     → 末行原文 + EXIT=
  2) python3 tools/check_ui_layout_tokens.py
     → 末行原文（应为「发现 63 条待核查项」）
  3) python3 tools/test_check_ui_layout_tokens.py → EXIT=
  4) python3 tools/check_compose_theme_coverage.py → EXIT=
  5) python3 tools/check_work_ledger.py → EXIT=
  6) ./gradlew :app:testAppDebugUnitTest --offline
     → app/build/test-results/testAppDebugUnitTest/TEST-*.xml 汇总的
       tests / failures / errors / skipped 四个原始数字（跑前先 rm -rf 该目录）
异常：<任何一步与预期不符的地方，如实写，不要修饰>
```

## 明令禁止

1. **不要**把 `.height(x.dp)` 改成 `.heightIn(min = x.dp)`——本包不含任何视觉变更。
2. **不要**用 `--write-baseline` 之外的手段"手改基线让它变绿"；用 `--write-baseline` 时也必须按 Task 3 Step 2 的三条核对 diff。
3. **不要**在本包里顺手修那 4 条真文本控件的固定高度（`ImportBookScreen` / `BookInfoScreen` / `SearchScreen` ×2）——它们已作为已知保留项写入基线，留待大字号专项。
4. **不要**碰 `Restore.kt` / `BottomWebViewDialog.kt` / `ReadBook.kt` / `ReadBookActivity.kt` / `EpubDirectWebLayer.kt` / `TextChapterLayout.kt`。
5. **不要**把台账状态推成 `完成`，也不要只在自己那份私有记忆里记进度。
