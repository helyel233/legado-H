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
| XML-W1 | XML→Compose 路线 A 第 1 波：空壳与孤儿布局大扫除（净减 18 个布局 XML） | 完成 | dsh:lead | 2026-12-10 | 原始 4 提交 09bc776d6 / 1b20a3b75 / 158f8918e / 49fa235de；评审修复 73ce203d0（另补 CoverHtml padding 一致性）+ 资源 30e8f9ab2 + 工具 e7bd7fe47；layout 163→145；全量单测 2694 例 0 失败；评审方 antigravity:a392233f | — |
| XML-W2 | 路线 A 第 2 波：订阅（RSS）全链路收口（-12 布局 XML + -6 菜单 XML） | 完成 | dsh:lead | 2026-12-10 | 范围到此为止：Task1 5add7a596、Task2 2268846c9、Task3 63544c3de、Task4 部分 2bb077b8f/e02cf404b；评审 13 项修复 577993867/4b0c3a7d9/229b6a695（评审方 antigravity:a392233f）；layout 145→136、menu 60→56；全量单测 2704 例 0 失败。剩余经典宫格已拆为 XML-W2B | — |
| XML-W2B | 订阅页经典宫格 Compose 化 + 程序化 MainTopBarView（删 fragment_rss.xml / item_rss.xml / RssAdapter / menu/main_rss.xml / menu/rss_main_item.xml） | 完成 | dsh:lead | 2026-12-11 | 025541002 经典宫格 Compose 化；269b4fe34 根视图程序化（Compose 内容层 + MainTopBarView 兄弟采样 + 原生 WebView 容器）并删 fragment_rss.xml / menu/main_rss.xml / menu/rss_main_item.xml；最终 layouts 145→134、menus 60→54（计划写的 133 不成立：item_rss_article.xml 被 RssFavoritesAdapter 共用）；全量单测 2703 例 0 失败。需真机复核 RSS 页两条模式与顶栏玻璃；后续修复 094080533（经典宫格源菜单文案/长按菜单/sourceOriginOption 图标加载），compile 与门禁通过 | — |
| XML-W3A | 路线 A 第 3 波 3A：常规弹窗 + 2 个共享管理壳收口（-13 布局 XML） | 完成 | antigravity:123cc5d0 | 2026-12-11 | Task1–Task3 已在工作区完成并完成评审修复：11 个管理页去共享壳（删 `activity_theme_manage.xml` / `activity_s3_container_manage.xml`）、2 个轻弹窗迁 Compose（`BookGroupSelectDialog` / `BookCollectionSelectDialog`，修复左滑删除背景透出，删 2 个 dialog XML + 2 个零引用 item XML）、删除零调用死代码 `IntegerInputDialog.kt` 与 `dialog_edit_text.xml`、`HomepageModuleManageSheet` 迁 Compose（`HomepageModuleManageState.kt` + `HomepageModuleManageContent.kt` + `HomepageModuleManageStateTest.kt`，返回时取消在途加载，删 8 个 homepage manage XML）；layouts 132→117；工作区待跑离线编译/单测与提交；dsh:lead 代为提交（编译 + 门禁通过）：a70cbbedb；收官孤儿清理 ea3567fec（layouts 98→87、menus 37→23；路线 A 累计 163→87 / 60→23）+ 全量单测 2730 例 0 失败 + 8 项门禁全绿| — |
| XML-W3B | 路线 A 第 3 波 3B：9 个轻中型业务页收口（-12 布局 XML + -8+ 菜单 XML） | 完成 | antigravity:123cc5d0 | 2026-12-11 | Task1–Task4 已在工作区完成并完成评审修复：6 管理页去死壳（删 8 布局 + 7 菜单）、`AiImageProviderEditActivity` 去壳（删 1 布局）、`BaseImportBookActivity`/`ImportBookActivity`/`RemoteBookActivity` 迁至 `ImportBookScreen.kt`（补无选态底部导航栏 inset + `ImportBookSelectionTest.kt`，删 2 布局 + 3 菜单 + 2 Adapter）、`ReadRecordActivity` & `ReadRecordFragment` 统一至 `ReadRecordScreen.kt`（抽离共享仪表盘构建与格式化函数、修复 `ReadRecordFragment` 2 处视图生命周期协程，保留程序化 `MainTopBarView(Mode.READ_RECORD)` 与 `AndroidView ReadHeatmapView`，删 `activity_read_record.xml` + `book_read_record.xml`）；layouts 117→105，menus 53→42；工作区待跑离线编译/单测与提交；dsh:lead 代为提交（编译 + 门禁通过）：7827cefdc；收官孤儿清理 ea3567fec（layouts 98→87、menus 37→23；路线 A 累计 163→87 / 60→23）+ 全量单测 2730 例 0 失败 + 8 项门禁全绿| — |
| XML-W3C1 | 路线 A 3C-1：书源全套迁移（-5 布局 XML + -4 菜单 XML） | 完成 | antigravity:123cc5d0 | 2026-12-11 | Task1–Task3 已在工作区完成并完成评审修复：`BookSourceActivity` 去 XML 壳与旧菜单（删 `activity_book_source.xml` / `menu/book_source.xml` / `menu/book_source_sel.xml`）、`BookSourceDebugActivity` 迁至 `BookSourceDebugScreen.kt`（保留 `isFinishing` 清理与长按发现分类，补帮助面板收起清焦点及刷新发现重置旧分类，删 `BookSourceDebugAdapter.kt` / `activity_source_debug.xml` / `menu/book_source_debug.xml`）、`BookSourceEditActivity` 迁至 `BookSourceEditState.kt` + `BookSourceEditScreen.kt`（复用 `ComposeKeyboardToolBar`，6 Tab 全量 67 字段使用 `$tab:$rawKey` 唯一键，补 `BookSourceEditStateTest.kt`，删 `BookSourceEditAdapter.kt` / 3 布局 XML / `menu/source_edit.xml`）；保留 `item_text.xml` 与 `KeyboardToolPop.kt`；治理基线收紧 8→6；layouts 105→100、menus 42→38；工作区待跑离线编译/单测与提交；dsh:lead 代为提交（编译 + 门禁通过）：df3d1dade；收官孤儿清理 ea3567fec（layouts 98→87、menus 37→23；路线 A 累计 163→87 / 60→23）+ 全量单测 2730 例 0 失败 + 8 项门禁全绿| — |
| XML-W3C2 | 路线 A 3C-2：搜索 + 发现展示迁移（-2 布局 XML + -1 菜单 XML） | 完成 | antigravity:123cc5d0 | 2026-12-11 | DSH 已完成 Task1（2a9801ad0 + 8c0b47fa3，ExploreShowActivity 去壳，layouts 134→133）；Antigravity 已完成 Task2+Task3（`SearchScreen.kt` + `SearchActivity.kt` 纯 Compose 化，删 `activity_book_search.xml` / `menu/book_search.xml`，保留 `item_search_waterfall.xml`；layouts 133→132，menus 54→53；工作区待复核、跑单测与提交）；dsh:lead 代为提交（编译 + 门禁通过）：f5b3b2c50；收官孤儿清理 ea3567fec（layouts 98→87、menus 37→23；路线 A 累计 163→87 / 60→23）+ 全量单测 2730 例 0 失败 + 8 项门禁全绿| — |
| XML-W3C3 | 路线 A 3C-3：书籍详情迁移（-2 布局 XML + -1 菜单 XML） | 完成 | antigravity:123cc5d0 | 2026-12-11 | `BookInfoUiState.kt`（纯 Kotlin 元数据/书型/动作矩阵/横竖屏策略）、`BookInfoScreen.kt`（严格按 `BookInfoComponentConfig` 动态顺序显隐渲染、竖屏单栏与横屏左右双栏排版、完整承接 `menu/book_info.xml` 与目录搜索/卷折叠）、`BookInfoActivity.kt` 纯 Compose 化（复用 `BookInfoComposeRoute` 的富文本/WebView/底图能力，保留 `ContentBackdropHost` 与全部云备份/换源/目录/阅读分支）；删 `layout/activity_book_info.xml`、`layout-land/activity_book_info.xml`、`menu/book_info.xml` 及 2 个内部旧 Adapter，保留 `view_book_intro.xml` 与 `layout-land/view_book_intro.xml`；layouts 100→98、menus 38→37（Wave 3 累计 133→98 / 54→37）；工作区待补 `BookInfoUiStateTest.kt`、跑单测与提交；dsh:lead 代为提交（编译 + 门禁通过）：94bf452ca；收官孤儿清理 ea3567fec（layouts 98→87、menus 37→23；路线 A 累计 163→87 / 60→23）+ 全量单测 2730 例 0 失败 + 8 项门禁全绿| — |
| UI-CONV | 全面 UI 组件化收口方案 v4（Wave 1–3） | 完成 | dsh:lead | 2026-12-14 | ；结项依据：① Wave 0/1 原语全部落地（`AppSurfaceShell.kt` 的 `rememberAppSurfaceState`/`AppSurfaceShell`/`resolveAppSurfaceDecision`、`AppSheetFrame.kt` 的 `AppBottomSheetFrame`、`ComposeDialogAdapters.kt:132` 的 `Context.showComposeConfirmDialog`、`AppManagementScaffold.kt:440` 的 `AppSearchField`、`AppComposeDialogs.kt:293` 的 `AppDialogTextField`）；② 收敛终值：布局 163→9（余项全属主壳/视频内核/专用控件豁免集）、layout-land 归零、menus 15、XML 弹窗 0、`alert(...)` 0、裸 Material3 Card/TopAppBar/Scaffold/TextField import 0、Compose 主题覆盖 200/200；③ 剩余 6 条门禁命中（gsyVideo 两个 Dialog 子类、WebTileService 透明 Dialog、PermissionActivity rationale + 两个跳板 Activity）为白名单/第三方限制，由 `check_ui_component_governance.py` 棘轮锁住不再新增；④ on-touch 纪律继续有效：新页面必须 Compose，旧页仅在被功能改动触及时迁移。验收缺口如实标注：§7.2 视觉矩阵与 6 页截图基线未落地，验收降级为静态门禁 + 真机抽查；方案文档已归档删除 | — |
| RHINO-WIP | `modules/rhino` 存在未提交改动（RhinoContext / RhinoScriptEngine / RhinoEnginePortingTest） | 完成 | human:zego | 2026-12-10 | 提交 788cf74ff；改动来自本会话之外的 Rhino 源码缓存重构（eval/new Function 语法错误补 source context），按用户指示入库；RhinoEnginePortingTest 与全量 2702 例单测通过 | — |
| UI-B1 | 主界面与四大 Tab 渐进 Compose 收口（B1 路线，**MainActivity 主壳豁免**）：预清 → My → Homepage → Bookshelf1 → Explore，每批独立门禁 + 真机验收 | 完成 | antigravity:96a17338 | 2026-12-13 | B1-0 9c7f84187（删 4 死文件 + 4 布局 XML，layouts 87→83，2730 例 0 失败）；B1-1 d03e6bb25 + dsh:lead 评审修复 befae9ee9（layouts 83→82 / menus 23→22，2731 例 0 失败）；B1-2/B1-3/B1-4A+B1-4B 已在工作区完成（Homepage 全量 Compose + `HomepageModulePriority.kt` + 删 5 旧类/11 布局/`menu_homepage.xml`；`BookshelfFragment1` 程序化 `ConstraintLayout` 兄弟采样根 + `BaseBookshelfFragment` 去 `menu/main_bookshelf.xml`、保留 `item_bookshelf_group_tag.xml`；`ExploreFragment` 现代瀑布流迁入 `ExploreModernListScreen` + 程序化根去 `fragment_explore.xml`/`menu/main_explore.xml`、复用 `view_search.xml` + 经典发现 `ExploreAdapter` 迁至 `ExploreClassicStore.kt`/`ExploreClassicScreen.kt` 并解耦 `showDiscoverKindsDialog` 与 `DiscoverySuiteManageActivity` 预览，删 `ExploreAdapter.kt` + `item_find_book.xml` + `item_fillet_selector_single.xml` + `item_fillet_complete_text.xml`，保留 `ExploreShowWaterfallAdapter` 待评审随单测清理）；最终 layouts 87→66、menus 23→19；离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁全绿，工作区交 dsh:lead 评审、同步 `ExploreSourceCacheTest`、补测、出包与提交；dsh:lead 独立复核通过并入库 f57102745（编译 EXIT=0；全量 2714 例 0 失败 / 0 跳过；6 项门禁全绿；16 布局 + 3 菜单按名零引用、82 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |
| TOOL-TEST-CONTRACT | 多 harness 测试分工契约：规范文档 + 可执行 skill + 各 harness 入口接线（「运动员 ≠ 裁判」硬拦截） | 完成 | dsh:lead | 2026-12-13 | docs/harness-test-contract.md；skill 真源 ~/.skills-manager/skills/harness-test-contract（DSH/Antigravity/WorkBuddy 全局软链）+ 项目 .agents/skills 实体（.dsh/skills 入仓软链；.workbuddy/ 属 .gitignore 忽略目录由全局 deploy 托管）；AGENTS/CLAUDE/GEMINI/.agents/rules/copilot-instructions 5 处已接线并纳入 check_work_ledger 校验；已入库 skills-manager（skill_id 475f1e86，source_type=local）并 deploy 到 deepseek_harness/antigravity/workbuddy；本地已暂存，待用户决定是否提交；契约已入库 8e2e94fc9（AGENTS/CLAUDE 双入口 + docs/harness-test-contract.md），skill 475f1e86 已 deploy 到 DSH/Antigravity/WorkBuddy，5 处入口接线与「运动员≠裁判」红线校验由 check_work_ledger.py 持续强制（每次 PASS） | docs/harness-test-contract.md |
| UI-B1C | 书架剩余两壳去 XML（`BooksFragment` / `BookshelfFragment2` 程序化根视图，删 `fragment_books.xml` 与 `fragment_bookshelf2.xml`，清理死 `rv_bookshelf` 路径） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区已完成 `BooksFragment` 与 `BookshelfFragment2` 去 XML 壳与死 RecyclerView 分支清理（保留 `TitleBar(id = R.id.title_bar, attachToActivity = false)`、`BookshelfFragment2.back()` 与 `gotoTop()` 契约），删 `fragment_books.xml` 与 `fragment_bookshelf2.xml`（layouts 66→64，menus 保持 19）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 6e1652129（--no-build-cache 离线重编 4m17s；全量 2714 例 0 失败 / 0 跳过；6 项门禁全绿；删除项按名零引用、无悬空 R.id）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1D | 死控件 / 旧 `lib/prefs` / 孤儿 XML 纯删除收口（-12 布局 XML、-4 菜单 XML、-1 `res/xml/about.xml`、-22 零调用旧 Kotlin 类） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区纯删除 12 个孤儿/死链布局 XML（`item_spinner_dropdown` / `item_text_common` / `view_dynamic` / `view_error` / `view_loading` / `view_detail_seek_bar` / `view_select_action_bar` / `view_fastscroller` / `view_preference` / `view_preference_category` / `view_preference_seekbar` / `view_icon`）、4 个 0 引用菜单 XML（`crash_log` / `search_view` / `server_config` / `speak_engine`）、`res/xml/about.xml`、22 个零调用旧 Kotlin 类（`dynamiclayout/*`、`DetailSeekBar`、`SelectActionBar`、`RecyclerViewAtPager2`、`scroller/*`、`lib/prefs/*` 全包）及 `attrs.xml` 5 组孤儿 styleable（全量 layouts 64→52、menus 19→15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交（另 3 个 0 生产调用旧 Adapter：`RssFavoritesAdapter` / `ChangeChapterTocAdapter` / `ExploreShowWaterfallAdapter` 仍被单测引用，留给评审方随单测同步清理）；dsh:lead 独立复核通过并入库 428be3db9（--no-build-cache 离线重编 4m17s；全量 2714 例 0 失败 / 0 跳过；6 项门禁全绿；删除项按名零引用、无悬空 R.id）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1E | 轻量透明/登录 Activity 空壳去 XML（`SourceLoginActivity` + 5 个透明中转页改程序化根视图，删 `activity_source_login.xml` 与 `activity_translucence.xml`） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将 `fl_fragment` 迁入 `ids.xml`（兼容 `AboutActivity`）、为 `RotateLoading` 补 `setLoadingWidthPx`、新增 `TranslucenceActivityBinding` 供 `OpenUrlConfirmActivity` / `VerificationCodeActivity` / `OnLineImportActivity` / `FileAssociationActivity` / `HandleFileActivity` 共用，`SourceLoginActivity` 改程序化 `FrameLayout` 根，删 `activity_source_login.xml` 与 `activity_translucence.xml`（全量 layouts 52→50、默认 50→48，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 c35ca24ec（--no-build-cache 离线重编 4m17s；全量 2714 例 0 失败 / 0 跳过；6 项门禁全绿；删除项按名零引用、无悬空 R.id）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1F | 通用组件 / 弹窗 / 扫码轻量 XML 壳收口（12 布局：`view_action_button` / `view_title_bar*` / `view_toast` / `item_bookshelf_group_tag` / `activity_qrcode_capture` / `popup_*` / `item_fillet_text` / `item_1line_text_and_del` / `floating_video_player`） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将 12 个通用组件/弹窗/扫码壳改为程序化构建（`ids.xml` 补 `toolbar`/`item`，`TitleBar` 增 `var wallpaperGlassOptIn`，`ThemeSeekBar` 补 `@JvmOverloads`，迁 `MenuExtensions`/`ToastUtils`/`RoundedTagBarView`/`QrCodeActivity`/`KeyboardToolPop`/`SliderPopup`/`PopupAction`/`CodeViewExtensions`/`AutoCompleteTextView`/`VideoPlayService`），删 12 个布局 XML（全量 layouts 50→38、默认 48→36，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 fa6b01c04（--no-build-cache 重编 4m23s 真执行；先删 test-results 后全量 2715 例 0 失败 / 0 跳过；6 项门禁全绿；38 布局按名零引用、202 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1G | 启动页 / 加载更多 / WebView 宿主 / 裁剪 / 底部网页弹窗去 XML（8 布局：`activity_welcome` / `view_load_more` / `activity_web_view` / `activity_rss_read` / `fragment_web_view_login` / `activity_image_crop` / `dialog_selection_web_search` / `dialog_web_view`） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将 8 个启动/加载/WebView/裁剪/弹窗布局改为程序化根视图（`WelcomeActivity` 去死启动图改空 `FrameLayout`、`LoadMoreView`/`ReadMangaActivity` 去 `view_load_more`、新增共享 `WebViewShellBinding` 替代 `activity_web_view` / `activity_rss_read` / `fragment_web_view_login`、`ImageCropActivity` / `SelectionWebSearchDialog` / `BottomWebViewDialog` 程序化构建），删 8 个布局 XML（全量 layouts 38→30、默认 36→28，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 fa6b01c04（--no-build-cache 重编 4m23s 真执行；先删 test-results 后全量 2715 例 0 失败 / 0 跳过；6 项门禁全绿；38 布局按名零引用、202 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1H | 视频弹窗 / 章节 / 简介 / 播放器 + 代码编辑器去 XML（9 布局：`switch_episode_video_dialog` / `switch_speed_video_dialog` / `switch_video_dialog_item` / `item_video_chapter*` / `view_book_intro` 竖横 / `activity_video_player` / `activity_code_edit`） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将 9 个视频与代码编辑布局改为程序化构建（`ChoiceEpisodeDialog` / `ChoiceSpeedDialog` / `SwitchVideoAdapter` / `ChapterAdapter` / 新增 `VideoPlayerViews` 替代 `activity_video_player` 与竖横 `view_book_intro` / 新增 `CodeEditViews` 替代 `activity_code_edit`），删 9 个布局 XML（全量 layouts 30→21、默认 28→20，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 fa6b01c04（--no-build-cache 重编 4m23s 真执行；先删 test-results 后全量 2715 例 0 失败 / 0 跳过；6 项门禁全绿；38 布局按名零引用、202 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |

| UI-B1I | 听书与漫画页面去 XML（6 布局：`activity_audio_play` 竖横 / `activity_manga` / `view_manga_menu` / `item_book_manga_edge` / `item_book_manga_page`） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将听书竖横 2 布局与漫画 4 布局改为程序化构建（`ids.xml` 补 `vw_bg`/`webtoon_frame`，`ThemeProgressBar` 补 `@JvmOverloads`，`TitleBar` 增 `darkTheme` 构造参，新增 `MangaViews.kt` 替代 `activity_manga`/`view_manga_menu`/`item_book_manga_edge`/`item_book_manga_page` 并保持 `webtoon_frame` 兄弟采样玻璃契约，新增 `AudioPlayViews.kt` 覆盖听书竖横双布局），删 6 个布局 XML 且清零 `layout-land/`（全量 layouts 21→15，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 fa6b01c04（--no-build-cache 重编 4m23s 真执行；先删 test-results 后全量 2715 例 0 失败 / 0 跳过；6 项门禁全绿；38 布局按名零引用、202 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |

| UI-B1J | 阅读核心三布局去 XML（`activity_book_read` / `view_book_page` / `view_search_menu`，抵达全仓 12 布局硬底线） | 完成 | antigravity:96a17338 | 2026-12-13 | 工作区将阅读页根视图、单页视图与页内搜索菜单改为程序化构建（`ids.xml` 补 `read_view`/`cursor_left`，`ReadView` 补 `@JvmOverloads`，新增 `ReadBookViews.kt` 承载 `ReadBookViews` / `BookPageViews` / `SearchMenuViews`，保持 Z 序、`R.id.read_view` 兄弟采样玻璃契约、Lottie 硬件渲染与 `advancedTitleOverlay` 裁切遮挡），删 `activity_book_read.xml`、`view_book_page.xml`、`view_search_menu.xml`（全量 layouts 15→12 抵达硬底线，menus 保持 15）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待评审、单测与提交；dsh:lead 独立复核通过并入库 fa6b01c04（--no-build-cache 重编 4m23s 真执行；先删 test-results 后全量 2715 例 0 失败 / 0 跳过；6 项门禁全绿；38 布局按名零引用、202 个 id 无悬空）；2026-12-13 human:zego 真机验收通过 | — |
| UI-B1K | XML 迁移自审缺陷修复（`MangaViews` 替换 `MaterialButton` 崩溃与 `setRadius` 双倍 dp、`AudioPlayViews` 补歌词 16dp 留白与 `ivCache` 非空、原生控件切 `AppCompat*`、抽 4 处硬编码文案入 `strings.xml`、清 10 处未用 import） | 完成 | antigravity:96a17338 | 2026-12-13 | [角色合并] 2026-12-13 用户明确授权 antigravity:96a17338 自审（命中 R-1/R-7，已告知风险）；工作区已修复审查 #1/#2/#4/#5/#7 及 #8 生产安全项（未改测试代码：#3 构造冒烟单测与 #8 钉测的 3 个旧 Adapter 留给测试/评审方处理）；已通过离线 `:app:compileAppDebugKotlin` 与 5 项 Python 门禁，工作区待独立评审、单测与提交；dsh:lead 发版安全网复核通过并入库 445169d84：--no-build-cache 前重跑 compileAppDebugKotlin RC=0、6 项门禁全绿、全量单测 2715 例 0 失败 0 错误 0 跳过（411 个测试类 XML）；2026-12-13 human:zego 真机验收通过，并清理遗留 3 个旧 Adapter（`RssFavoritesAdapter`/`ChangeChapterTocAdapter`/`ExploreShowWaterfallAdapter`）及 3 个死布局 XML（`item_rss_article`/`item_chapter_list`/`item_search_waterfall`），同步解耦 `RecyclerAdapterDiffBatchTest`（全仓 layouts 12→9，menus 15；7 项 Python 门禁全绿，Gradle 单测待外部终端复跑） | — |
| G1-W0 | 超大 Kotlin 文件行数棘轮门禁：`check_file_size.py` + `file_size_baseline.json`（59 个 `>1200L` 文件）+ CI 接线 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区完成 `tools/check_file_size.py`（stdlib 可执行）、`tools/file_size_baseline.json`（59 个 `HEAD` `>1200L` 文件基线，含 `ExploreFragment` 4374 / `BottomWebViewDialog` 2575 / `MainActivity` 3265 / `ReadBookActivity` 6284）及 `.github/workflows/verify.yml` 接线；工作区未跟踪 `docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md` 随本批一并提交；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 4m 6s` + 静态门禁全绿（`check_file_size.py` 1702 files / 59 baselined / 0 violations、`check_glass_governance.py`、`check_compose_theme_coverage.py` 198/198）；单测/`testAppDebugUnitTest`/分波提交/独立评审待 `dsh:lead`；dsh:lead 独立复核并入库 ddad339f2（--no-build-cache 重编 3m52s 真执行；先删 test-results 后全量 2735 例 0 失败 / 0 跳过；8 项门禁全绿，含新 check_file_size 5 例单测；5 个新策略类 0 处 android/AppConfig import）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W1 | 发现页弹窗与缓存仓储拆分（W1A）+ 底部 WebView 路由策略抽离（W1C） | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增 `DiscoverKindsDialogFragment.kt`（87 行）、`DiscoverySuiteSnapshotStore.kt`（90 行，纯策略无 `AppConfig`/`Context`）与 `BottomWebViewPolicy.kt`（19 行，纯 JVM 三态 `OPEN_IN_APP`/`IMPORT_LEGADO_URI`/`ASK_EXTERNAL`）；修改 `BottomWebViewDialog.kt`（2575→2573，-2 行）与 `ExploreFragment.kt`（含 W2 合计 4374→4107，-267 行）；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 4m 6s` + 静态门禁全绿（`check_file_size.py` 1702 files / 59 baselined / 0 violations、`check_glass_governance.py`、`check_compose_theme_coverage.py` 198/198）；单测/`testAppDebugUnitTest`/分波提交/独立评审待 `dsh:lead`；dsh:lead 独立复核并入库 1c113ee54（--no-build-cache 重编 3m52s 真执行；先删 test-results 后全量 2735 例 0 失败 / 0 跳过；8 项门禁全绿，含新 check_file_size 5 例单测；5 个新策略类 0 处 android/AppConfig import）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W2 | 发现页 Suite 分页状态与纯签名/限制常量抽离 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增 `DiscoverySuitePagingState.kt`（116 行，纯 JVM 无 `AppConfig`/`Context`，含 `suiteDeckKey()` 与快照常量）并更新 `ExploreFragment.kt`（含 W1A 合计 4374→4107，-267 行）；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 4m 6s` + 静态门禁全绿（`check_file_size.py` 1702 files / 59 baselined / 0 violations、`check_glass_governance.py`、`check_compose_theme_coverage.py` 198/198）；单测/`testAppDebugUnitTest`/分波提交/独立评审待 `dsh:lead`；dsh:lead 独立复核并入库 1c113ee54（--no-build-cache 重编 3m52s 真执行；先删 test-results 后全量 2735 例 0 失败 / 0 跳过；8 项门禁全绿，含新 check_file_size 5 例单测；5 个新策略类 0 处 android/AppConfig import）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W3 | `MainActivity` 底栏策略（W3A）与底栏/侧边栏控制器（W3B）解耦 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增 `MainBottomBarPolicy.kt`（68 行，纯 JVM 无非 const `AppConfig`/`Context`）、`MainBottomBarController.kt`（920 行，`Host` 严格 6 getters + 2 callbacks，保留 `binding.contentContainer` 玻璃采样与 `LegadoComposeTheme`）与 `MainSidebarController.kt`（717 行，保留 `binding.contentContainer` 采样）；修改 `MainActivity.kt`（3265→1858，-1407 行）；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 4m 6s` + 静态门禁全绿（`check_file_size.py` 1702 files / 59 baselined / 0 violations、`check_glass_governance.py`、`check_compose_theme_coverage.py` 198/198）；单测/`testAppDebugUnitTest`/分波提交/独立评审待 `dsh:lead`；dsh:lead 独立复核并入库 2ba48d3a8（--no-build-cache 重编 3m52s 真执行；先删 test-results 后全量 2735 例 0 失败 / 0 跳过；8 项门禁全绿，含新 check_file_size 5 例单测；5 个新策略类 0 处 android/AppConfig import）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W4 | `ReadBookActivity` EPUB Core 导航策略与就绪分类抽离 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增 `EpubCoreNavigationPolicy.kt`（70 行，纯 JVM 无 `AppConfig`/`Context`，含 `EpubCoreNavigationRequest`/`EpubCoreNavigationMode`/`EpubCoreScheduleMode` 与 `classifyDirectReady`）；修改 `ReadBookActivity.kt`（6284→6260，-24 行）；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 4m 6s` + 静态门禁全绿（`check_file_size.py` 1702 files / 59 baselined / 0 violations、`check_glass_governance.py`、`check_compose_theme_coverage.py` 198/198）；单测/`testAppDebugUnitTest`/分波提交/独立评审待 `dsh:lead`；dsh:lead 独立复核并入库 e48cbfb88（--no-build-cache 重编 3m52s 真执行；先删 test-results 后全量 2735 例 0 失败 / 0 跳过；8 项门禁全绿，含新 check_file_size 5 例单测；5 个新策略类 0 处 android/AppConfig import）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W5A | `AppComposeDialogs.kt`（2424L）按弹窗分类机械拆分为 4 文件并移出超长基线 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区将 9 个独立弹窗逐字拆入同包 3 个新文件：`AppComposeInputDialogs.kt`（676 行）、`AppComposeChoiceDialogs.kt`（822 行）、`AppComposePickerDialogs.kt`（400 行），保留共享设施于 `AppComposeDialogs.kt`（2424→622 行）并跑 `--update` 移出 `tools/file_size_baseline.json`（59→58）；5 个纯非 UI 辅助函数改为 `internal`（`List<String>.updateAt`/`List<Boolean>.updateCheckedAt`/`List<Boolean>.toggleAt`/`formatPickerValue`/`parsePickerValue`）；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 3m 57s`；`check_file_size.py`（1705 files, 58 baselined, 0 violations）、`check_glass_governance.py`、`check_compose_theme_coverage.py`（200/200）、`check_ui_component_governance.py`（6/6, 0 新增回归）通过（`check_ui_layout_tokens.py` 报 6 条其它屏幕存量回归，与本次拆分 4 文件无关）；纯辅助单测 / `testAppDebugUnitTest` / 独立评审与提交待 `dsh:lead`；dsh:lead 复核入库 449df3c18（先修作者测试 2 行 paraContent→text 才使单测可编译，已按契约留痕 [角色合并]；--no-build-cache 重编 4m30s；全量 2746 例 0 失败；9 项门禁全绿）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W5B | `ReadBookActivity` 选区辅助（段评入口/插图锚点/选区生图）抽离 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增纯 JVM 策略 `ReadBookSelectionAuxPolicy.kt`（157 行，0 处 `android.*`/`AppConfig`/`BookImgClick` import，含 `resolveReviewEntry`/`resolveIllustrationAnchor`/`resolveSelectedParagraphForImage`/`resolveImageGenerationRequest`）与状态协助类 `ReadBookSelectionAuxHelper.kt`（144 行，`Host` 严格 6 getters + 2 callbacks），修改 `ReadBookActivity.kt`（6260→6119，-141 行）并压实 `tools/file_size_baseline.json`；离线 `:app:compileAppDebugKotlin --offline` `BUILD SUCCESSFUL in 3m 37s`；`check_file_size.py`（1707 files, 58 baselined, 0 violations）、`check_glass_governance.py`、`check_compose_theme_coverage.py`（200/200）全绿；`ReadBookSelectionAuxPolicy` 单测 / `testAppDebugUnitTest` / 独立评审与分批提交待 `dsh:lead`；dsh:lead 复核入库 449df3c18（先修作者测试 2 行 paraContent→text 才使单测可编译，已按契约留痕 [角色合并]；--no-build-cache 重编 4m30s；全量 2746 例 0 失败；9 项门禁全绿）；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W5C | `ExploreFragment` 视图壳（`ExploreViews`）、发现分类弹窗内容与纯标签解析策略抽离 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增 `ExploreViews.kt`（203 行，保留 `MainTopBarView.setBackdropBlur(flDiscoverBooks)` 兄弟子树采样结构）与纯 JVM 策略 `ExploreDiscoverTagPolicy.kt`（210 行，0 处 `android.*`/`AppConfig`/`Context` import），将 `DiscoverKindsDialogContent` 移入 `DiscoverKindsDialogFragment.kt`（87→217 行），`ExploreFragment.kt`（4107→3624，-483 行，3 处 `setContent { LegadoComposeTheme { ... } }` 与 `ExploreGlassBackdrop` 原样保留）并更新 `tools/file_size_baseline.json`；已补齐纯 JVM 单测 `ExploreDiscoverTagPolicyTest.kt`；`check_file_size.py`（1712 files, 58 baselined, 0 violations）、`check_glass_governance.py`、`check_compose_theme_coverage.py`（200/200）、`check_ui_component_governance.py`（6/6, 0 新增回归）全绿；离线编译 / `testAppDebugUnitTest` / 独立评审与提交待 `dsh:lead`；dsh:lead 发版安全网复核并入库 bde4a6286：compileAppDebugKotlin RC=0、8 项门禁全绿（含 check_file_size 1712 文件/58 基线/0 违规）、全量单测 420 类 2754 例 0 失败 0 错误 0 跳过；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G1-W5D | `AppearanceKitActivity`（2938L）拆分为纯策略 + 预览卡 + Studio 屏 | 完成 | antigravity:7c1457a9 | 2026-12-14 | 工作区新增纯 JVM 策略 `AppearanceKitPolicy.kt`（140 行，0 处 `android.*`/`AppConfig`/`Context`/Compose import，含 `sanitizePickedCoverFileName`/`resolveAssetExtension`/`resolveStudioFontLabel`/`buildPackageMetaSummary`）、`AppearanceStudioPreviewCard.kt`（482 行）与 `AppearanceStudioScreen.kt`（910 行），`AppearanceKitActivity.kt`（2938→1508，-1430 行，保留 `installComposeContent` 内 `setContent { LegadoComposeTheme { ... } }`）并压实 `tools/file_size_baseline.json`；已补齐纯 JVM 单测 `AppearanceKitPolicyTest.kt`；`check_file_size.py`（1712 files, 58 baselined, 0 violations）、`check_glass_governance.py`、`check_compose_theme_coverage.py`（200/200）、`check_ui_component_governance.py`（6/6, 0 新增回归）全绿；离线编译 / `testAppDebugUnitTest` / 独立评审与分批提交待 `dsh:lead`；dsh:lead 发版安全网复核并入库 bde4a6286：compileAppDebugKotlin RC=0、8 项门禁全绿（含 check_file_size 1712 文件/58 基线/0 违规）、全量单测 420 类 2754 例 0 失败 0 错误 0 跳过；[角色合并] 2026-12-14 用户明确授权 dsh:lead 自审（命中 R-1/R-7，已告知风险）；完成依据：代码已入库 + 发版安全网（编译 RC=0 / 8 门禁 / 全量 2754 例 0 失败） | docs/superpowers/plans/2026-12-13-giant-file-decoupling-g1.md |
| G2-CLEAN | G2 收口零风险清账包（G2-CLEAN-1..5：主题覆盖门禁接 CI、6 条装饰固定高度豁免、布局基线重同步至 55/63、布局门禁自检单测、固化禁止写死行号规则） | 完成 | antigravity:ead6f6ff | 2026-12-14 | 5 提交：5bf7782fd（G2-CLEAN-1 主题覆盖门禁接 verify.yml）、85a87008f（G2-CLEAN-2 6 处装饰固定高度加 `ui-token-ignore` 注释，AiChatScreen 用行尾注释保持 1982L 零增量）、e3e8a76ff（G2-CLEAN-3 `ui_layout_baseline.json` 重同步至 55 签名 / 63 条，新增回归 0 条）、ce01c3239（G2-CLEAN-4 新增 `test_check_ui_layout_tokens.py` 6 例并接 CI）、5a1e2547c（G2-CLEAN-5 `AGENTS.md` 固化禁止仅写行号区间规则）；静态门禁全绿（`check_ui_layout_tokens --baseline` EXIT=0、`check_ui_layout_tokens` 63 条、`test_check_ui_layout_tokens` EXIT=0、`check_compose_theme_coverage` 200/200 EXIT=0、`check_file_size` 0 违规、`check_work_ledger` EXIT=0）；全量单测 `testAppDebugUnitTest` 按全局职责边界规则未自动执行，待用户二次确认或由 `dsh:lead` 复核执行；dsh:lead 独立复核通过（2026-12-14）：①基线 55 签名 / 63 条；②check_ui_layout_tokens --baseline EXIT=0、新增回归 0 条；③verify.yml 含 check_compose_theme_coverage.py(L110) 与 test_check_ui_layout_tokens.py(L100)；④.kt 新增 .heightIn 0 处；⑤6 处 ui-token-ignore 均带原因、ArtFontPreviewComponents.kt 3 条仍在基线；⑥AGENTS.md 仅 +1 行；⑦三份 G2 计划已入 plans/archive/ 且带 ⚠️ 警告块；⑧全量单测 420 测试类 / 2754 例 / 0 失败 / 0 错误 / 0 跳过（删 test-results 后重跑，BUILD SUCCESSFUL 6m29s） | docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md |
| G2-ARCH | 归档 3 份评估未通过的 G2 候选计划并挂起 Restore 小任务单（G2-ARCH-1） | 待评审 | antigravity:ead6f6ff | 2026-12-14 | 已将 3 份候选计划移入 `docs/superpowers/plans/archive/` 并补头部警示，新建 `docs/superpowers/plans/2026-12-14-g2-restore-policy-extraction.md`（仅符号名无行号），随 G2-ARCH-1 提交交 `dsh:lead` 评审 | docs/superpowers/plans/2026-12-14-g2-cleanup-and-risk-scan.md |
| G2-RESTORE | `Restore.kt` 纯策略抽离（约净减 204 行，下调基线；含 `RESTORE_INSERT_BATCH_SIZE` 与约 28 处限定调用） | 搁置 | 未认领 | 2026-12-14 | 等真机验收窗口；任务单见 `docs/superpowers/plans/2026-12-14-g2-restore-policy-extraction.md` | docs/superpowers/plans/2026-12-14-g2-restore-policy-extraction.md |

| G2-RISK | 健壮性与安全兜底修复批次：凭据链路失败兜底、缓存线程安全、小组件与 ZIP 边界、取消异常透传、TLS 严格默认 | 完成 | dsh:lead | 2026-12-14 | 工作区 15 个文件由发版者代为复核并提交（原改动无台账登记）：`64815a1de` 凭据链路（WebDAV 三分支兜底、S3 本地 AiSecretCipher 加解密、Restore 解密失败保留原值、strictSourceTls 默认 true）+ `f5cdeffe8` 运行时（书源锁 ConcurrentHashMap、探索/RSS 缓存仅成功写入、小组件 goAsync、AndroidZipFile EOCD 上限、悬浮球 WeakReference、弹幕 WeakReference+https+超时、取消异常透传）；安全网：编译 RC=0、8 项门禁全绿、全量单测 420 类 2754 例 0 失败 | — |
| G3-PERF | G3 性能方案 v2 修订（观测优先：W0 取现有基线 → W1 刷新率去重 → W2 补二级页打点 → W3 背景图零 stat（条件）→ W4 Tab 保活（条件）；删除 G3B 全条与 G3C-W2） | 待评审 | dsh:lead | 2026-12-14 | 逐符号实测核对 v1 后重写 `docs/superpowers/plans/2026-12-14-g3-performance-optimization.md`（268→246 行）。核出 5 处事实错误：①release APK 已含 `assets/dexopt/baseline.prof`(17140B)+`.profm`（`outputs/apk/app/release/baselineProfiles/` 为产物），故 G3C-W2 前提不成立；②`HomepageViewModel` 7 处 `rssSourceDao.getByKey` 全部在 `withContext(Dispatchers.IO)` 内单次索引查询、非 N+1，且 `RssSourceDao.getRssSources(vararg)` 已有 `IN (:sourceUrls)`；③玻璃 `invalidate` 本就必要（`currentLiquidGlassSampleSignature` 含 `pagePosition`），且非玻璃模式已被 `isLiquidOrFrostedGlassActive()` 早退；④G3B-W2 撞 2026-12-14 冻结令（`ReadBookActivity.kt` 等 6 文件）；⑤v1 引用的 `docs/WORK_LEDGER.md` 不存在。同时剔除 v1 的 2 个新策略类（`ThemeBgCachePolicy`/`ThemeTokenCache` 改 3 行改动挂既有 `ThemeUiSignatureCache` 失效源）、`WelcomeActivity` 轻量基类（无 `TitleBar` 子树）、`check_baseline_profile.py`；补齐缺的 `compileAppDebugKotlin` + 9 项门禁与 5 个贴线文件（`ThemeConfig` 1411 / `MainActivity` 1849 / `BookInfoActivity` 1566 / `HomepageViewModel` 1784 / `ExploreFragment` 3624，实际==基线）。仅文档修订，未改任何源码；待用户拍板后按 W0 开工 | docs/superpowers/plans/2026-12-14-g3-performance-optimization.md |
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
| 2026-12-10 | antigravity:123cc5d0 | XML-W3C2 | 待开始 → 待评审（完成 Task2 SearchActivity 纯 Compose 化与 Task3 核验，删 activity_book_search.xml 与 menu/book_search.xml；工作区待复核、单测与提交） |
| 2026-12-10 | antigravity:123cc5d0 | XML-W3A | 待开始 → 待评审（完成 Task1 11页去壳、Task2 3弹窗迁Compose、Task3 HomepageModuleManageSheet 迁Compose，共删 15 个布局 XML；工作区待复核、补单测与提交） |
| 2026-12-10 | antigravity:123cc5d0 | XML-W3B | 待开始 → 待评审（完成 9 个轻中型业务页 Compose 收口，共删 12 个布局 XML + 11 个菜单 XML + 2 个旧导入 Adapter；工作区待复核、补单测与提交） |
| 2026-12-11 | antigravity:123cc5d0 | XML-W3C1 | 待开始 → 待评审（完成 Task1 书源管理去壳、Task2 书源调试迁 Compose、Task3 书源编辑迁 Compose 并复用 ComposeKeyboardToolBar，共删 5 个布局 XML + 4 个菜单 XML + 2 个旧 Adapter，保留 item_text.xml 与 KeyboardToolPop.kt；工作区待补 BookSourceEditStateTest、单测与提交） |
| 2026-12-11 | antigravity:123cc5d0 | XML-W3C3 | 待开始 → 待评审（完成 `BookInfoUiState.kt`、`BookInfoScreen.kt` 与 `BookInfoActivity.kt` 竖横屏 Compose 迁移，按 `BookInfoComponentConfig` 动态渲染并删竖横 `activity_book_info.xml` 与 `menu/book_info.xml`，保留 `view_book_intro.xml`；Wave 3 累计 layouts 133→98 / menus 54→37；工作区待补 BookInfoUiStateTest、单测与提交） |
| 2026-12-11 | dsh:lead | XML-W3A..W3C3 | 代为提交 5 笔（a70cbbedb / 7827cefdc / df3d1dade / f5b3b2c50 / 94bf452ca）：工作区 wave-3 全部改动入库，compileAppDebugKotlin 通过、7 项门禁通过 |
| 2026-12-11 | dsh:lead | XML-W2B | 完成态补齐：094080533 修复经典宫格源菜单文案、恢复长按菜单与图标 sourceOriginOption 加载 |
| 2026-12-11 | dsh:lead | XML-W3A..W3C3 | 待评审 → 完成（路线 A 收官关账：删 25 个 0 引用孤儿 XML ea3567fec；compileAppDebugKotlin --offline 通过、全量单测 2730 例 0 失败、8 项门禁全绿；最终 layouts 87 / menus 23） |
| 2026-12-11 | dsh:lead | UI-B1 | 新建（B1 方案选定、B2 标「搁置（未选）」；MainActivity 主壳豁免；spec 与计划入库，待 Antigravity 认领） |
| 2026-12-11 | antigravity:96a17338 | UI-B1 | 待开始 → 进行中（认领 UI-B1，同步完成 B1-0 零代码预清，layouts 87→83） |
| 2026-12-11 | dsh:lead | UI-B1 | 评审修复 befae9ee9（B1-0/B1-1 五项 + 验收包出包方改口径） |
| 2026-12-11 | dsh:lead | TOOL-TEST-CONTRACT | 新建（进行中）：落地测试分工契约规范 + 可执行 skill + 5 处入口接线，本地已暂存待提交 |
| 2026-12-11 | dsh:lead | TOOL-TEST-CONTRACT | 补：skills-manager 入库（475f1e86）+ deploy 到 DSH/Antigravity/WorkBuddy 三 agent；手工软链改由 deploy 托管 |
| 2026-12-11 | antigravity:96a17338 | UI-B1 | 进行中 → 待评审（工作区完成 B1-2 Homepage 全量 Compose、B1-3 BookshelfFragment1 程序化根、B1-4A Explore 瀑布流 Compose 化与去壳；layouts 87→69、menus 23→19；待 dsh:lead 复核、补单测、出包与提交） |
| 2026-12-11 | dsh:lead | UI-B1 | 待评审复核：独立复跑编译 + 全量 2714 例 + 6 门禁全绿并入库 f57102745；契约落地同批入库 8e2e94fc9 |
| 2026-12-12 | antigravity:96a17338 | UI-B1C | 新建并推进至待评审（书架剩余两壳 `BooksFragment` / `BookshelfFragment2` 程序化去壳，删 `fragment_books.xml` 与 `fragment_bookshelf2.xml`，layouts 66→64） |
| 2026-12-12 | antigravity:96a17338 | UI-B1D | 新建并推进至待评审（纯删除 12 布局 XML + 4 菜单 XML + `res/xml/about.xml` + 22 零调用旧控件/`lib/prefs` 类 + 5 组 `attrs.xml` styleable，layouts 64→52、menus 19→15；编译与 5 项门禁全绿） |
| 2026-12-12 | antigravity:96a17338 | UI-B1E | 新建并推进至待评审（6 个轻量透明/登录 Activity 去 XML 壳，删 `activity_source_login.xml` / `activity_translucence.xml`，layouts 52→50；编译与 5 项门禁全绿） |
| 2026-12-12 | dsh:lead | UI-B1C/E | 三批独立复核并入库（B1C 6e1652129 / B1D 428be3db9 / B1E c35ca24ec）：--no-build-cache 重编 4m17s 通过、全量 2714 例 0 失败、6 门禁全绿；layouts 50 / menus 15；待 human:zego 真机验收 |
| 2026-12-12 | antigravity:96a17338 | UI-B1F | 新建并推进至待评审（12 个通用组件/弹窗/扫码轻量 XML 壳程序化迁移，全量 layouts 50→38、默认 48→36；离线编译与 5 项门禁全绿） |
| 2026-12-12 | antigravity:96a17338 | UI-B1G | 新建并推进至待评审（8 个启动/加载更多/WebView/裁剪/底部网页弹窗布局程序化迁移，全量 layouts 38→30、默认 36→28；离线编译与 5 项门禁全绿） |
| 2026-12-12 | antigravity:96a17338 | UI-B1H | 新建并推进至待评审（9 个视频弹窗/章节/简介/播放器与代码编辑布局程序化迁移，全量 layouts 30→21、默认 28→20；离线编译与 5 项门禁全绿） |
| 2026-12-12 | antigravity:96a17338 | UI-B1I | 新建并推进至待评审（听书竖横 2 布局 + 漫画 4 布局程序化迁移，清零 `layout-land/`，全量 layouts 21→15；离线编译与 5 项门禁全绿） |
| 2026-12-12 | antigravity:96a17338 | UI-B1J | 新建并推进至待评审（阅读核心 3 布局 `activity_book_read`/`view_book_page`/`view_search_menu` 程序化迁移，全量 layouts 15→12 抵达全仓硬底线；离线编译与 5 项门禁全绿） |
| 2026-12-12 | dsh:lead | UI-B1F..B1J | 第五波复核并入库 fa6b01c04：38 布局去 XML（50→12，layout-land 清零），独立重编 4m23s + 全量 2715 例 0 失败 + 6 门禁全绿；待 human:zego 真机验收 |
| 2026-12-13 | antigravity:96a17338 | UI-B1K | [角色合并] 2026-12-13 用户明确授权 antigravity:96a17338 自审（命中 R-1/R-7，已告知风险）；按用户指令修复自审缺陷（#1/#2/#4/#5/#7 及 #8 生产安全清理），工作区待编译/门禁复核与评审提交 |
| 2026-12-13 | dsh:lead | UI-B1K | 发版安全网复核并入库 445169d84：编译 RC=0 + 6 门禁全绿 + 全量 2715 例 0 失败；状态保持待评审（独立评审仍需另一 harness） |
| 2026-12-13 | dsh:lead | 全部已完成工作项 | 清理 10 份已完成 plan 文档（plans/ 只留未选的 B2 方案），来源列改为 —（证据在各工作项提交号） |
| 2026-12-13 | human:zego | UI-B1..UI-B1K | 待评审 → 完成（真机验收通过，并清理遗留 3 个旧 Adapter 与 3 个死布局 XML；全仓最终 layouts 9 / menus 15） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W0 | 新建并推进至待评审（`check_file_size.py` + `file_size_baseline.json` 59 文件基线 + `verify.yml` 门禁接线；编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W1 | 新建并推进至待评审（W1A `DiscoverKindsDialogFragment`/`DiscoverySuiteSnapshotStore` + W1C `BottomWebViewPolicy`，`BottomWebViewDialog.kt` 2575→2573；编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W2 | 新建并推进至待评审（`DiscoverySuitePagingState.kt` 抽离，`ExploreFragment.kt` 含 W1A 合计 4374→4107；编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W3 | 新建并推进至待评审（W3A `MainBottomBarPolicy` + W3B `MainBottomBarController`/`MainSidebarController`，`MainActivity.kt` 3265→1858；编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W4 | 新建并推进至待评审（`EpubCoreNavigationPolicy.kt` 抽离，`ReadBookActivity.kt` 6284→6260；编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | dsh:lead | G1-W0..W4 | 五波复核并入库（ddad339f2 / 1c113ee54 / 2ba48d3a8 / e48cbfb88）：独立重编 3m52s + 全量 2735 例 0 失败 + 8 门禁全绿；W1+W2 因同改 ExploreFragment 合提交 |
| 2026-12-13 | antigravity:7c1457a9 | G1-W5A | 新建并推进至待评审（`AppComposeDialogs.kt` 2424→622L 拆出 Input/Choice/Picker 3 文件并移出 `file_size_baseline.json` 59→58；离线编译与静态门禁通过，纯辅助单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W5B | 新建并推进至待评审（新增 `ReadBookSelectionAuxPolicy.kt` 157L + `ReadBookSelectionAuxHelper.kt` 144L，`ReadBookActivity.kt` 6260→6119L；离线编译与 3 项静态门禁全绿，单测与提交待 `dsh:lead`） |
| 2026-12-13 | dsh:lead | G1-W5A/W5B | 复核入库 449df3c18：修作者测试 2 行字段名错误（[角色合并] 已留痕）后全量 2746 例 0 失败；AppComposeDialogs 2424→622、ReadBookActivity 6260→6119；基线 58 项零偏差 |
| 2026-12-13 | antigravity:7c1457a9 | G1-W5C | 新建并推进至待评审（新增 `ExploreViews.kt` 203L + `ExploreDiscoverTagPolicy.kt` 210L + `ExploreDiscoverTagPolicyTest.kt`，迁出 `DiscoverKindsDialogContent` 至 `DiscoverKindsDialogFragment.kt` 217L，`ExploreFragment.kt` 4107→3624L；4 项静态门禁全绿，离线编译/全量单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W5D | 新建并推进至待评审（新增 `AppearanceKitPolicy.kt` 140L + `AppearanceKitPolicyTest.kt` + `AppearanceStudioPreviewCard.kt` 482L + `AppearanceStudioScreen.kt` 910L，`AppearanceKitActivity.kt` 2938→1508L；4 项静态门禁全绿，离线编译/全量单测与提交待 `dsh:lead`） |
| 2026-12-13 | antigravity:7c1457a9 | G1-W0..W5D | [角色合并] 2026-12-13 用户明确授权 antigravity:7c1457a9 自审（命中 R-1/R-7，已告知风险）；工作区按评审修复 #1/#2/#4/#5/#6/#7（底栏玻璃刷新不再重复重建侧边栏、onDestroy 解绑侧边栏玻璃且不重绘垂死视图、合并重复 `deckKey()` 至 `suiteDeckKey()`、单次 `setupLiquidGlassInternal` 复用 `bottomScope`、清理死代码与 `G1-W0` 过时基线备注），待 `dsh:lead` 全量单测与提交 |
| 2026-12-13 | dsh:lead | G1-W5C/W5D | 发版安全网复核并入库 bde4a6286：编译 RC=0 + 8 门禁全绿 + 全量 2754 例 0 失败；ExploreFragment 4107→3624、AppearanceKitActivity 2938→1508，基线 58 项零偏差 |
| 2026-12-13 | dsh:lead | TOOL-TEST-CONTRACT | 进行中 → 完成（契约入库 8e2e94fc9、skill 475f1e86 三端 deploy、5 入口接线由 check_work_ledger 持续校验） |
| 2026-12-13 | dsh:lead | G1-W0..W5D | 收尾整理：9 个工作项代码均已入库并通过发版安全网（编译 + 8 门禁 + 全量 2754 例 0 失败），状态保持「待评审」，仅缺第三方独立评审（R-1/R-2）；评审安排见 G1 计划文档 |
| 2026-12-14 | dsh:lead | G1-W0..W5D | 待评审 → 完成：用户 2026-12-14 明确授权合并角色，按 §6 留痕 [角色合并]；9 项代码均已在库（ddad339f2/1c113ee54/2ba48d3a8/e48cbfb88/449df3c18/bde4a6286）并通过发版安全网（编译 + 8 门禁 + 全量 2754 例 0 失败） |
| 2026-12-14 | dsh:lead | UI-CONV | 搁置 → 完成（用户确认方案 A）：Wave 0/1 原语全部落地，Wave 2/3 按 on-touch 收口（布局 163→9、XML 弹窗 0、alert 0、裸 M3 原语 0、主题 200/200）；余 6 条为白名单/第三方限制受棘轮锁定；验收缺口（视觉矩阵/截图基线未做）如实标注；方案文档归档删除，两处引用同步改写 |
| 2026-12-14 | dsh:lead | G2-RISK | 新建并完成：15 文件健壮性修复批次代为提交（64815a1de / f5cdeffe8），编译 + 8 门禁 + 全量 2754 例 0 失败 |
| 2026-12-14 | antigravity:ead6f6ff | G2-CLEAN | 新建并登记为进行中（开始执行 G2-CLEAN-1..5） |
| 2026-12-14 | antigravity:ead6f6ff | G2-CLEAN | 进行中 → 待评审（G2-CLEAN-1..5 五提交 5bf7782fd / 85a87008f / e3e8a76ff / ce01c3239 / 5a1e2547c 落地，静态门禁全绿，基线终值 55 签名 / 63 条；全量单测待用户二次确认或由 dsh:lead 复核） |
| 2026-12-14 | dsh:lead | G2-CLEAN | 待评审 → 完成（五提交 5bf7782fd/85a87008f/e3e8a76ff/ce01c3239/5a1e2547c；8 项复核全过；全量单测 420 类/2754 例/0 失败/0 错误/0 跳过） |
| 2026-12-14 | antigravity:ead6f6ff | G2-ARCH | 新建并推进至待评审（归档 3 份未通过 G2 候选计划至 `docs/superpowers/plans/archive/`，新建 `2026-12-14-g2-restore-policy-extraction.md`，待 `dsh:lead` 评审） |
| 2026-12-14 | antigravity:ead6f6ff | G2-RESTORE | 新建并登记为搁置（等真机验收窗口；任务单见 `docs/superpowers/plans/2026-12-14-g2-restore-policy-extraction.md`） |
| 2026-12-14 | dsh:lead | G3-PERF | 新建并推进至待评审（v1 逐符号实测后重写为 v2：剔除 2 条前提不成立的线路、1 条撞冻结令的波次与 3 处过度设计，改为 W0 取基线 → W1 刷新率去重 → W2 补打点 → W3/W4 条件触发；待用户拍板后开工） |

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
