# 主界面与四大 Tab 收口设计（路线 B1：渐进低风险优先，主壳豁免）

> 本文件是路线 B1 的设计依据；实施计划（route-b1-stepwise-plan）已随 UI-B1..UI-B1K 全部落地而清理归档，
> 提交记录见 `docs/agent-work-ledger.md` 的 UI-B1 系列。
> 并列候选 `docs/superpowers/plans/2026-12-11-route-b2-shell-first-plan.md` 已搁置（未选），
> 理由见本文 §2 与 §8。落地实施由 Antigravity 认领，真机验收人是 `human:zego`。

## 1. 背景与意图

路线 A（`docs/superpowers/specs/2026-12-09-xml-to-compose-route-a-design.md`）已把业务页、
弹窗、订阅全链路收口完毕，收官值：布局 `163 → 87`（含 `layout-land`）、菜单 `60 → 23`，
全量单测 2730 例 0 失败。路线 A 当时**明确把 `activity_main` 与书架/发现/首页三大主 Tab
列为「另行评估」**。本次评估的就是这项遗留。

**目标口径（用户 2026-12-11 拍定）**：收口目的是**消除维护割裂与视觉一致性**，
不是「终局全部 Compose」。因此「某块永远保留 View 实现」是合法终态，不必假装还有后半程。

## 2. 为什么不选 B2（主壳先行）

| 事实（已核对） | 影响 |
|---|---|
| B2 相对 B1 的净增量只有 **2 个布局 + 1 个菜单**（`activity_main.xml`、`view_navigation_badge.xml`、`menu/main_bnv.xml`） | 收益差几乎为零 |
| `MainActivity.kt` 3265 行，`activity_main.xml` 551 行 / 49 个 id，Activity 直接操作其中 19 个 id | 一次重写等于重写整个应用骨架 |
| 三块液态玻璃（悬浮底栏 / 指示器 / 搜索按钮 / 侧边栏）的采样源是 `content_container` 等**原生 View 兄弟**；守卫 `LiquidGlassSourceGuard.selfOrAncestorContains` 只判「祖先」，**挡不住「同一棵 AndroidComposeView 内两个 sibling AndroidView 互录」**这种新形态，B2 Step 2 只有「设计隔离层」一句，无设计、无 spike 判据 | 最高危项被排到第一位且无验证手段 |
| B2 的过渡托管依赖 `androidx.fragment:fragment-compose` 的 `AndroidFragment`：仓库 `fragment = 1.8.9` 但**未声明该 artifact，Gradle 缓存中亦不存在**（`~/.gradle/caches/modules-2/files-2.1/androidx.fragment/` 仅 `fragment`、`fragment-ktx`） | 在两份计划自己写的 `--offline` 约束下 Task 1 Step 3 直接编译失败 |
| 仓库无 Roborazzi/Paparazzi 截图测试；本仓规则禁止用 adb 做功能验收 | 主壳改写的验收 100% 落在人工真机，一次改 3265 行等于把全部回归风险压到一次验收 |
| B2 的半途状态是「Compose 主壳 + `AndroidFragment`」，B2 自己的 Review Focus 第 5 条也承认 | 「可随时停表」这一唯一缓释手段被放弃 |

结论：**B2 用同样的收益，把最大风险排到最前，并取消了可停表性。**

## 3. 目标 / 非目标 / 反目标

- **目标**：按「预清 → My → Homepage → Bookshelf1 → Explore」五批，把主界面与四大 Tab 的
  剩余旧 XML/旧 Adapter 收口到既有 Compose 基座，每批独立编译、独立门禁、独立真机验收、独立可回滚。
- **非目标（本轮明确不做）**：
  - **`MainActivity` 主壳永久豁免**：不动 `activity_main.xml`、`view_navigation_badge.xml`、
    `menu/main_bnv.xml`，不把 `ViewPager2` 换成 Compose `HorizontalPager`，不新增任何 Fragment 托管依赖。
  - 阅读器/漫画/视频/听书/WebView/扫码/代码编辑/桌面小组件（路线 A 已定的永久豁免）。
- **反目标（出现即视为失败）**：
  - 迁移后丢失 `Intent` 传参、`ActivityResult`、长按菜单、拖拽排序、批量多选、搜索过滤、横屏适配。
  - 液态玻璃采样源指向自身或祖先；顶栏/底栏在全面屏上被状态栏或导航栏遮挡。
  - 为「过渡态」引入新依赖或破坏 `--offline` 可复现性。

## 4. 已定决策（2026-12-11，用户逐条确认）

| # | 决策 |
|---|---|
| D1 | 目标口径 = 维护/一致性，**不是**终局全 Compose |
| D2 | `MainActivity` 主壳**本轮不入范围**，登记豁免；触发重评条件见 §7 |
| D3 | 批次顺序 = 预清 → My → Homepage → Bookshelf1 → Explore |
| D4 | 每批出一个验收包交 `human:zego` 按清单验收，未经真机验收不得进入下一批；**验收包由用户指派其它 harness 构建**，Antigravity 不出包（用户 2026-12-11 明确禁止） |
| D5 | 禁止新增依赖（含 `androidx.fragment:fragment-compose`）；主壳一律保留 `FragmentStateAdapter` |
| D6 | 选定计划当天 commit 入库 + 台账新增 `UI-B1` 一行并认领（不再把台账写进最后一步） |
| D7 | 主壳豁免只写进本 spec + 台账，**不动** `tools/check_ui_component_governance.py` 的 `EXEMPT_XML_ACTIVITIES`（该名单语义是「渲染内核/启动跳板」；且 `legacy-xml-activity` 命中条件是「继承 Activity 基类且不含 `setContent`」，`MainActivity` 内有 `ComposeView.setContent`，规则本就不命中） |
| D8 | My 批顶栏走**程序化原生** `TitleBar` + `SearchView`，保留 `TopBarSearchStyle.apply`、`applyGlassDomain(WALLPAPER)`、`applyUiBodyTypefaceDeep` 三个钩子 |
| D9 | Homepage 用**单层 `LazyColumn`** 承载模块（模块内横向 `LazyRow`/`HorizontalPager`，分源 Tab 用 `HorizontalPager`） |
| D10 | 保留两条隐式行为：`onScrolled → updateVisibleModuleIds → HomepageLoadScheduler` 的可见优先级、`refreshVisibleCardSurfaces` 的玻璃表面刷新 |
| D11 | 立「旧调用 → 新实现」行为契约表，每批验收清单单列 |
| D12 | 每批 = 一个功能 commit（最多跟一个台账/文档 commit）；验收不过以 `git revert` 该批为准，不留半成品；台账 `UI-B1` 一行推进 |

## 5. 全局约束

### 5.1 构建与门禁（每批必须全绿）

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home \
  ./gradlew :app:compileAppDebugKotlin :app:testAppDebugUnitTest --offline
```

```bash
python3 tools/check_work_ledger.py          # 台账结构 + 来源入库 + 入口接线
python3 tools/check_compose_theme_coverage.py   # 新 Screen 的主题必须在 Activity/Fragment 的 setContent 层
python3 tools/check_ui_component_governance.py  # 棘轮基线：只许持平或下降
python3 tools/check_glass_governance.py         # 涉及 ui/glass、BitmapUtils、ColorUtils、shl 24 时必跑
python3 tools/check_ui_layout_tokens.py         # report-only，仅作线索
python3 tools/check_settings_mapping.py         # 仅当改动 PreferKey / BackupConfigFragment / SettingsSearchIndex
python3 tools/check_r58_resources.py            # 仅当改动 strings.xml
python3 tools/check_night_key_pairs.py          # 新增颜色/键对时必跑
```

### 5.2 外观对等清单（`docs/ui-component-convergence-plan.md §7.2-3` 既定要求，本路线必交）

每批交一张勾选表：**3 材质（实底 / 玻璃 / CLEAR）× 亮/暗 × eInk / 非 eInk × 常规字号 / 1.3 字号**，
逐项标注「与迁移前一致 / 有意改进 / 待确认」。没有这张表不算完成。

### 5.3 玻璃采样红线

`StableLiquidGlassView.bind(source)` / `MainTopBarView.setBackdropBlur(source)` 的采样源必须是
宿主视图的**平级原生 View 兄弟子树**（仓库唯一跑通形态：原生根 + `ComposeView` 内容 + 原生玻璃兄弟，
见 `RssFragment`）。禁止把采样源指向自身、祖先，或指向承载玻璃的同一棵 `ComposeView`。

### 5.4 依赖与可复现

新增第三方/AndroidX 依赖一律禁止（D5）。所有 Gradle 命令带 `--offline`；若某步因缺依赖无法离线执行，
视为该步设计错误，先改设计而不是联网。

## 6. 批次与顺序

| 批次 | 范围 | 删减 | 风险 | 验收要点 |
|---|---|---|---|---|
| **B1-0** | 零代码预清：死 Adapter + 0 引用布局 | −4 布局 | 无 | 编译 + 门禁即可，无需真机 |
| **B1-1** | `MyFragment` 去壳（程序化原生顶栏 + 搜索） | −1 布局 / −1 菜单 | 低 | 我的页搜索过滤、帮助菜单、壁纸玻璃域 |
| **B1-2** | `HomepageFragment` 全量 Compose（6 类模块 + 分源 Tab） | −11 布局 / −1 菜单 | 中 | 模块加载优先级、玻璃卡片表面、双排榜、瀑布流 |
| **B1-3** | `BookshelfFragment1` 程序化根视图（兄弟玻璃采样） | −1~2 布局 / −1 菜单 | 中高 | 覆盖式顶栏玻璃、分组/标签过滤、下拉刷新 |
| **B1-4** | `ExploreFragment` 收口（经典发现 + 瀑布流） | −3~4 布局 / −1 菜单 | 高 | 经典/现代切换、`DiscoverySuiteManage` 预览、压缩动作 |
| — | `MainActivity` 主壳 | 不删 | — | **豁免**，见 §7 |

批次 3、4 属「在范围内但开工前单独确认」：若当时没有真机验收窗口，允许标「搁置」而不算违约；
但**不得**以「反正没人看」为由跳过外观对等清单。

## 7. 主壳豁免条款

- 豁免对象：`MainActivity.kt`、`activity_main.xml`、`view_navigation_badge.xml`、`menu/main_bnv.xml`、
  `ThemeBottomNavigationVIew`、三模式几何/指示器/AI 球/侧边栏滚动联动。
- 本轮任何批次**不得**顺手改这些文件（除主壳自身缺陷修复，需单独立项）。
- 重评触发条件（满足任一即重新评估，且届时仍应排在所有 Tab 之后）：
  1. Tab 之间需要 Compose 级转场动画；
  2. `ViewPager2` 出现本仓可复现的缺陷（状态丢失、嵌套滚动冲突、离屏页生命周期错误）；
  3. 有性能证据表明主壳是掉帧主因；
  4. 五大 Tab 全部变成纯 Composable（此时 Fragment 归零，才谈得上 `HorizontalPager`）。

## 8. 实施交接（Antigravity）

1. **认领**：在 `docs/agent-work-ledger.md` 找到 `UI-B1` 行，把 `认领者` 改为 `antigravity:<标识>`、
   `状态` 改为 `进行中`、`最后更新` 写当天，与第一个批次提交**同一个 commit**。
2. **按批推进**：每批读计划里对应 Task 的 Files/Steps，先跑通门禁，再向用户申请验收包（**不要自己编译 debug 包**）。
3. **交验收材料**：验收包由用户指派的 harness 构建；Antigravity 提供该批 `versionName`（`H.dev.<yy.MMddHH>`）、
   §5.2 外观对等清单与 §9 行为契约表的勾选结果给 `human:zego`。
4. **状态推进**：每批验收通过后把 `产物 / 证据` 追加该批 commit hash；全部批次完成后
   `状态` 推进 `待评审`，由 `dsh:lead` 复核后 `完成`。
5. **待实施方补的清单**（本 spec 明确留空，不视为已决，不得默默假设）：
   - Homepage 6 类模块与 `HomepageAdapter` / `HomepageBooksAdapter` 的 **1:1 映射表**（开工前补齐）；
   - Explore 经典发现与瀑布流的**范围切法**（哪些 `ExploreAdapter` 分支必须搬、哪些随现代发现废弃）；
   - `BookshelfFragment1` 是否启用 `item_bookshelf_group_tag.xml` 的 Compose 化（默认**保留**，因
     `RoundedTagBarView` 仍依赖它）。

## 9. 行为契约表（旧调用 → 新实现，每批验收单列）

| 旧入口 | 现状 | 迁移后必须等价的新入口 |
|---|---|---|
| `MainActivity.kt:469` `(findTabFragment(...) as? BookshelfFragment2)?.back()` | 返回键先让书架二级页退栈 | 同语义；Fragment 仍在主壳 `ViewPager2` 中，入口不得删除 |
| `MainActivity.kt:678` `BaseBookshelfFragment.gotoTop()` | 双击 Tab 回顶 | 同语义（Compose 侧用 `LazyListState`/`LazyGridState` 回顶） |
| `MainActivity.kt:687` `ExploreFragment.compressExplore()` | 重复点发现页压缩/收起 | 同语义 |
| `MainActivity.kt:688` `RssFragment.gotoTop()` | 双击订阅回顶 | 同语义（本期不迁移，勿改动） |
| `HomepageFragment:78` `onScrolled → updateVisibleModuleIds` | 可见模块优先加载 | 由 `LazyListState.layoutInfo` 派生，加载优先级判定的纯函数补单测 |
| `HomepageFragment:477` `refreshVisibleCardSurfaces(rv)` | 外观变更时刷新玻璃卡片表面 | 提供空实现的等价入口 `refreshVisibleCardSurfaces()`，由外观/主题事件触发 |

## 10. 风险与防线

| 风险 | 防线 |
|---|---|
| 首页迁移后「首屏变慢、首模块不优先」 | 先把可见性判定抽成纯函数补测，再把 `HomepageAdapter` 的 6 类 viewType 映射表写进计划 |
| 书架1 顶栏玻璃重入崩溃 | 只允许「原生根 + ComposeView 内容 + 原生玻璃兄弟」；`setBackdropBlur` 传兄弟子树，改完对 `view_pager_bookshelf` 单独真机验 |
| 发现页 4564 行双模式改写失控 | 先搬「经典列表 + 瀑布流」两条渲染路径，现代发现已 Compose 的路径零改动；单批不碰 `DiscoverySuiteHomePage` |
| 无截图测试、回归只能靠人眼 | 每批外观对等清单 + 每批验收包真机验收（验收包由用户指派 harness 构建）+ 单批 `git revert` 兜底 |
| 台账与文档漂移（计划未入库导致「来源」死链） | 本 spec 与计划先入库，`check_work_ledger.py` 的 `来源` 入库校验会在 CI 拦下 |
