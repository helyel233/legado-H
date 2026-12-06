# 书源使用体验优化方案 v2（已定稿，面向 legado-H）

> **状态**：已通过 `@grill-me` 全部 7 项决策确认（2026-12-05），交由 Antigravity 按实施计划逐任务落地。
> **核心原则**：Ponytail 最小完整改动——复用项目现有 Compose 弹窗、DAO 查询、域名分组头与撤销删除机制，不新开页面、不引入新依赖。

## 1. 发现展开加载卡顿（`ExploreAdapter.kt` + `BookSourceExtensions.kt`）

### 已确认边界与决策
- **范围**：仅修经典发现展开路径（`ExploreAdapter.kt`）与公共分类解析（`BookSourceExtensions.kt`），不动本身已是 `LazyColumn` 的 `ExploreModernListScreen.kt`。
- **缓存保留**：移除 `ExploreAdapter.onPause()`（L764）中的 `sourceKinds.clear()`，仅在显式刷新（`refreshExplore`）或源内容变更时失效；底层的 `BookSourceExtensions.kt` 已按 `md5(url + exploreUrl + jsLib + lastUpdateTime + sourceState)` 做键。
- **消除主线程查库**：`BookSourcePart.exploreKinds()`（`BookSourceExtensions.kt:54`）与 `ExploreAdapter.loadExploreKinds()` 把 `getBookSource()` 移入 `Dispatchers.IO`，并返回 `Pair<BookSource?, List<ExploreKind>>` 供 `upKindList` 直接使用，彻底去掉 `upKindList` 内的主线程 `lazy { appDb.bookSourceDao.getBookSource(...) }`。
- **同步快路径 + 幂等防重绘**：`convert()` 展开命中内存缓存时走同步路径、不闪 `rotateLoading`；若 `flexbox` 已绑定同一 `sourceUrl` 且子控件完整，直接 `visible()` 跳过整棵重建。
- **大分类分帧填充**：分类数 `<= 24` 直接同步填充；`> 24` 时首帧渲染前 24 个控件立即可见，剩余按每帧 24 个通过 `flexbox.postOnAnimation` 追加，附带递增 `bindToken`（折叠/复用/切换源时立即中止旧批次，防止串行或重复添加）。

## 2. 导入新书源：可选现有分组 + 可见自带分组

### 已确认边界与决策
- **拉取现有分组**：在 `ImportBookSourceViewModel` 中后台读取 `appDb.bookSourceDao.allGroups()`（`BookSourceDao.kt:361`）暴露给弹窗。
- **改造 `showGroupDialog()`**：采用「顶部输入框（支持手动输入新分组 + 实时过滤下方分组）+ 下方可点选的已有分组标签/列表 + 底部『追加到原分组』复选框」，复用项目现有 Compose 对话框组件风格（与 `SourceGroupFilterDialog` / `KeepOptionChip` 一致）。点击已有分组标签时填入输入框（若勾选追加或已有多分组则逗号去重拼接）。
- **展示新书源自带分组（两处）**：
  1. **弹窗顶部自带分组一览（支持点击快捷勾选）**：加载成功后统计 `allSources` 中的非空 `bookSourceGroup`（按逗号拆分去重并计数，如 `小说(12)`、`漫画(3)`）。点击某个自带分组标签时，快速切换勾选该分组下的全部书源（若该组已全选则取消勾选该组，否则勾选该组）。
  2. **列表每行展示自带分组**：在 `ImportDialogComponents.kt` 的 `ImportSourceItemRow` 中新增可选 `groupText: String?` 参数，非空时在状态旁/副标题行紧凑显示原始 `bookSourceGroup`。

## 3. 重复书源筛选（`BookSourceActivity.kt` + `BookSourceViewModel.kt`）

### 已确认边界与决策
- **统一入口**：在 `BookSourceActivity.kt` 的 `showFilterMenu()`（及 `upBookSource()` / `BookSourceViewModel.getBookSources()`）新增一个 **「重复书源」**（`R.string.duplicate_book_source`）筛选项，不拆双菜单、不新开页面。
- **合并判定口径**：新增纯 Kotlin `BookSourceDuplicateFilter`：
  1. **同域名优先归类**：按 `NetworkUtils.getSubDomainOrNull(url)` 规范化主域名（排除 `#`/空值），同一域名 `>= 2` 条形成同域名重复簇，簇标题如 `example.com（3 条）`。
  2. **剩余按同名归类**：未进入同域名簇的源，按 `bookSourceName.trim().lowercase()` 归类，`>= 2` 条形成同名重复簇，簇标题如 `同名：XX小说（2 条）`（避免同一批源在两类簇里重复出现）。
- **簇内保留优先级**：每簇内按 **已启用优先（`enabled` 降序）→ 更新时间最新优先（`lastUpdateTime` 降序）→ 响应时间更快优先（`respondTime` 升序，无效/0 值排后）** 排序，第 1 条为推荐保留项，其余记入 `redundantUrls`。
- **分组展示与一键选中**：复用 `BookSourceScreen.kt` 现有的 `BookSourceHostHeader`（通过 `showSourceHostState` 与 `sourceHostHeaders`）展示簇标题；处于「重复书源」筛选态时提供 **「一键选中冗余副本」** 快捷按钮，仅勾选 `redundantUrls`、绝不自动删除，用户核对后点现有底栏「删除」并享受 `delWithUndo` 撤销与回收站兜底。

## 推荐实施顺序

1. **Task 1：导入分组可见与可选**（范围最清晰、低风险、纯函数可单测）
2. **Task 2：重复书源筛选与一键选冗余**（纯函数单测先行，直接复用现有吸顶头与撤销删除）
3. **Task 3：发现展开加载卡顿优化**（补单测 + 真机重点验证大分类源与快速展开/折叠）
