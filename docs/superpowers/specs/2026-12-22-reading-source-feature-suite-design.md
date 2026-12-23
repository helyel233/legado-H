# legado-H 阅读与书源 7 项功能优化设计方案（已拍板 + Ponytail 审查定稿）

> **日期**：2026-12-22  
> **状态**：已确认并完成源码调用链审查修订（Q1–Q6 + Review #1–#6 全部闭环）  
> **基线**：`main` @ `c17bd2940`（3.11.7，UI 组件化与全链路性能优化均已完成）  
> **红线**：严禁触碰 6 个冻结文件（`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`）；严禁触碰 `.dsh/dsh-memory/`；不升级 Room 数据库版本（保持 `v120`）；所有新 UI 严格复用 3.11.6 共享原语并遵守 E-Ink `0ms` 动画与实底边框红线；未获显式授权不执行 `git push`。

---

## 1. 目标与范围（7 个独立高价值功能）

1. **智能换源 + 免切换正文试读**：换源弹窗支持手动按需试读候选源当前章前 300 字纯文本（不改当前书源、不污染阅读进度），并展示响应耗时与 3 档排序（推荐 / 最快 / 最新）。
2. **书源四阶段诊断条 + 校验按病因筛选**：调试页顶部可视化展示「搜索 → 详情 → 目录 → 正文」耗时、状态与病因分类，点失败阶段直达 `BookSourceEditActivity` 对应规则分组；管理页直接复用 `CheckSourceService` 既有的 `R.string.misc_*` 故障分组标签做病因快捷筛选（不造第二套分组标签）。
3. **书内全文搜索增强 + 全部书签筛选与 Markdown 导出**：全文搜索补齐正则/区分大小写/仅已缓存/按章折叠命中数及「一键建替换净化规则」（跳转既有 `ReplaceEditActivity` 预填参数）；全部书签页补齐按书筛选、排序与复用 `BookmarkMarkdownExporter` 的一键导出。
4. **目录缺章 / 重名 / 极短章体检 + 联动单章换源**：纯内存毫秒级解析中文/阿拉伯章号，通过 `BookHelp` 统一读取缓存文件字节数（`File.length() < 600`），标出缺章断点、连续重名章、极短已缓存章并直通 `ChangeChapterSourceDialog`。
5. **替换净化规则实时试跑沙盒 + 慢正则体检**：`ReplaceEditActivity` 支持粘贴样本或一键取最近阅读章原文实时试跑；管理页一键测跑全部启用规则耗时（运行期复用 `utils/RegexExtensions.kt` 的超时与 `@js:` 机制），标出慢规则（`> 30ms`）与超时/报错规则并支持一键禁用。
6. **书源导入语义模块级 Diff 对比与防覆盖合并**：导入冲突项按 9 个语义模块展示新旧差异，支持按模块勾选合并或一键「保留本地规则，仅更新域名与分组」；单条 Diff 合并结果优先于全局 `BookSourceImportOptions`，复走 `ImportBookSourceViewModel.updateEditedSource` 刷新冲突态。
7. **跨源搜书精准筛选 + 慢源卡顿一键跳过**：搜书结果页增加「精确书名」「高收录优先」「按源分组」筛选芯片；在 `model/webBook/SearchModel.kt` 追踪单源搜索 `Job` 与耗时，搜索中可展开慢源浮层，主操作「本次跳过」、次级按钮「禁用此源」。

---

## 2. 已拍板边界与源码审查修订（Q1–Q6 + Review #1–#6）

| 编号 | 决策 / 修订项 | 最终结论 |
|---|---|---|
| **Q1** | 免切换试读定位与触发（Task 1） | 标题模糊匹配优先 → 当前索引兜底；严格仅手动点「试读」按需拉取，不做后台批量预拉 |
| **Q2 / R1** | 校验病因筛选复用既有分组（Task 2） | **删掉重复的 `校验:*` 自定义标签**，直接复用 `CheckSourceService.kt:L154-331` 既有的 `R.string.misc_*` 故障分组标签，在 `BookSourceActivity` 筛选菜单中直接映射 |
| **R2** | 替换规则编辑入口修正（Task 3 & 5） | 仓库不存在 `ReplaceEditDialog.kt`，统一对接真实的 `ui/replace/edit/ReplaceEditActivity.kt` + `ReplaceEditViewModel.kt` |
| **Q3 / R5** | 目录体检性能与缓存读取（Task 4） | 在 `help/book/BookHelp.kt` 新增 10 行公开 helper `getChapterCacheByteSizes(book, chapters)`（本地书返回 `emptyMap()`）；IO 线程懒计算，打开目录零首帧延迟 |
| **Q4 / R4** | 替换沙盒超时复用与样本上限（Task 5） | 样本截断前 3,000 字，单条 500ms 熔断、`> 30ms` 标慢；运行期复用 `utils/RegexExtensions.kt` 既有超时与 `@js:` 支持，不重复造第二套超时实现 |
| **Q5 / R6** | 书源导入 Diff 粒度与合并优先级（Task 6） | 按 9 个语义模块归组勾选 + 一键「保留本地规则，仅更新域名与分组」；单条 Diff 合并结果优先于全局 `BookSourceImportOptions`，经 `updateEditedSource` 刷新冲突态 |
| **Q6 / R3** | 跨源搜书慢源追踪归属与操作（Task 7） | 单源 `Job` 与起始时间归属 `model/webBook/SearchModel.kt` 维护并透传给 `SearchViewModel`；浮层主操作「本次跳过」（无损），次级按钮「禁用此源」 |

---

## 3. 验收标准

1. 全部 15 项既有静态门禁 0 违规（`check_visual_tokens.py --strict`、`check_ui_layout_tokens.py --strict`、`check_ui_perf_hotspots.py --strict`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`）。
2. `./gradlew :app:assembleAppDebug` 通过。
3. 本轮 8 个纯 JVM 单测类全绿（不可跳过单测）。
4. `git diff --name-only c17bd2940..HEAD` 不含 6 个冻结文件与 `.dsh/dsh-memory/`。
