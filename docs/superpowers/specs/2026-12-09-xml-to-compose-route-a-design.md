# XML → Compose 完整收敛设计（路线 A：三波全量路线）

## 背景与意图
当前项目还剩 **163 个布局 XML** 与 **60 个菜单 XML**。其中：
- 一批核心/原生容器不适合盲目重写（阅读器正文、漫画、视频、听书、扫码、WebView、Sora 代码编辑器、图片裁剪、2 个桌面小组件、书架/发现/首页主框架）。
- 其余 **全部可安全替换的业务页面、空壳、孤儿 XML、常规弹窗以及「订阅」全链路**，统一按 **路线 A（分 3 波由浅入深）** 收敛到项目现有 Compose 体系，彻底消除维护割裂与历史包袱。

## 目标 / 非目标 / 反目标
- **目标**：
  - 按 3 个独立可编译、可验收的波次，完成全部 18 个空壳/孤儿清理 + 订阅全链路 + 4 个常规弹窗 + 17 个剩余业务页的 Compose 收敛，同步清理背后不再被引用的 `item_*.xml`、`menu/*.xml` 与旧 Adapter。
  - 全部复用仓库既有 Compose 组件基座（`LegadoComposeTheme`、`AppManagementScaffold`、`AppComposeTopBar`、`AppDialogTextField`、`AppSearchField`、`ComposeDialogFragment`、`LegadoMiuixSwitch` 等），不新造平替组件库。
- **非目标**：
  - 不重写原生/性能敏感容器：`activity_book_read`、`activity_manga`、`activity_video_player`（及 video/switch/floating 控件）、`activity_audio_play`、`activity_qrcode_capture`、`activity_web_view`、`activity_rss_read`（WebView 网页正文）、`activity_code_edit`、`activity_image_crop`、`widget_read_goal`、`widget_read_rank`。
  - 不在本路线中动 `activity_main` 及书架/发现/首页三大主 Tab（另行评估）。
- **反目标（出现即视为失败）**：
  - 提前删掉仍被其他页面引用的共享 XML（如 `activity_ai_provider_manage.xml`、`activity_theme_manage.xml`、`activity_s3_container_manage.xml`、`fragment_rss.xml`、`activity_read_record.xml`）导致编译失败。
  - 迁移后丢失原有 Intent 传参、ActivityResult 回调、长按菜单、拖拽排序、批量多选、搜索过滤、或横屏适配。
  - 顶栏/底栏在全面屏设备上出现状态栏或导航栏遮挡。

## 全局约束
- 保持 `minSdk 21`、`targetSdk 36`。
- 无 XML Compose Activity 统一采用仓库既有模式：`BaseActivity<ViewBinding>` / `VMBaseActivity<ViewBinding, VM>` + `ViewBinding { composeView }`（参考 `CacheActivity.kt`），不新增基类。
- 任何 XML / `menu/*.xml` / Adapter 删除前，必须全仓 `grep` 确认零引用。
- 每完成一个小批即运行 `:app:compileAppDebugKotlin` 及相关单测，确保随时可回滚。

## 方案对比与选型
- **路线 A（已选定）**：第 1 波清 18 空壳/孤儿 → 第 2 波收口订阅全链路 → 第 3 波分 3 小批收尾常规弹窗与剩余业务页。风险从低到高，每波独立闭环。
- **路线 B（未选）**：先做订阅与弹窗，再清 18 空壳。放弃原因：起步即碰 6 形态订阅文章卡片，且旧空壳持续干扰基线排查。

## 三波完整架构与范围

### 第 1 波：空壳与孤儿大扫除（零业务改动，-18 个 Activity XML）
1. **直接删除 3 个 0 引用孤儿 XML**：`activity_config.xml`、`activity_cover_collection_manage.xml`、`activity_smart_group_rule.xml`。
2. **清理 8 个纯 `<ComposeView>` 单标签空壳 XML（9 个 Activity）**：
   - `activity_ai_chat.xml` → `AiChatActivity`
   - `activity_ai_provider_manage.xml` → `AiProviderManageActivity` + `AiImageProviderManageActivity`（两处均迁完后再删）
   - `activity_ai_world_book_manage.xml` → `AiWorldBookManageActivity`
   - `activity_auto_task.xml` / `activity_auto_task_debug.xml` / `activity_auto_task_edit.xml` → `AutoTask*Activity`
   - `activity_bookshelf_tag_manage.xml` → `BookshelfTagManageActivity`
   - `activity_chapter_list.xml` → `TocActivity`
3. **清理 7 个 `LinearLayout + TitleBar + ComposeView` 壳 XML（7 个 Activity）**：
   - 将 `BookCacheExportActivity`、`CacheManageActivity`、`CoverHtmlActivity`、`LibrarySearchActivity`、`RegexTestActivity`、`SourceRecycleBinActivity`、`YearlyReportActivity` 的 XML `TitleBar` 换为 `AppComposeTopBar`（完整保留搜索、返回与右上角菜单动作），删除对应 7 个 XML 及专属 `menu/*.xml`。

### 第 2 波：订阅（RSS）全链路收口（-5 个主布局 + 7 个 item XML）
保留 `activity_rss_read.xml`（原生 WebView 正文容器），将其余订阅交互链路全部迁至 Compose：
1. **订阅主 Tab（`RssFragment`）**：替换 `fragment_rss.xml` + `item_rss.xml`，保留网格/分组切换、长按操作、顶栏搜索与添加订阅源入口。
2. **订阅文章列表（`RssArticlesFragment`）**：替换 `fragment_rss_articles.xml` + `item_rss_article.xml` / `item_rss_article_1~4.xml`（含 `layout-land/item_rss_article_3.xml` 横屏适配），统一收口为 Compose 多样式卡片组件，保留分页加载、下拉刷新、已读态与点击进 `ReadRssActivity`。
3. **订阅源管理 / 编辑 / 调试**：替换 `RssSourceActivity`（`activity_rss_source.xml`）、`RssSourceEditActivity`（`activity_rss_source_edit.xml`）、`RssSourceDebugActivity`（`activity_rss_source_debug.xml`）及专属 item/menu XML。

### 第 3 波：常规弹窗与剩余业务页（按风险拆成 3A / 3B / 3C）
- **Batch 3A｜4 个常规弹窗 + 2 个共享管理壳（15 个宿主）**
  - 4 个弹窗迁至 `ComposeDialogFragment`：`BookCollectionSelectDialog`（`dialog_book_collection_select`）、`BookGroupSelectDialog`（`dialog_book_group_select`）、`IntegerInputDialog`（`dialog_edit_text`）、`HomepageModuleManageSheet`（`dialog_homepage_manage` 及对应 `item_homepage_manage_*.xml`）。
  - 清理 9 页共用的 `activity_theme_manage.xml`（`ShareNoteTemplateManage`、`AdvancedTitleManage`、`AppearanceKit`、`BubbleManage`、`EpubLoadingTemplateManage`、`BookInfoManage`、`ReadingDecorCenter`、`AdvancedTipManage`、`DiscoverySuiteManage`）和 2 页共用的 `activity_s3_container_manage.xml`（`S3ContainerManage`、`LibraryContainerManage`）。
- **Batch 3B｜轻中型列表、管理与编辑页（9 个模块）**
  - `AllBookmarkActivity`、`ReadRecordActivity` + `ReadRecordFragment`（共用 `activity_read_record.xml`）、`ReplaceRuleActivity`、`DictRuleActivity`、`TxtTocRuleActivity`、`RuleSubActivity`、`BaseImportBookActivity`、`FileManageActivity`、`AiImageProviderEditActivity`，同步清理专属 `item_*.xml` 与 `menu/*.xml`。
- **Batch 3C｜重型核心业务页（6 个模块，拆为 3 个独立子批依次执行）**
  - **3C-1（书源全套）**：`BookSourceActivity`、`BookSourceEditActivity`、`BookSourceDebugActivity`。
  - **3C-2（搜索与发现展示）**：`SearchActivity`、`ExploreShowActivity`。
  - **3C-3（书籍详情）**：`BookInfoActivity`（含横屏 `layout-land/activity_book_info.xml` 与 `view_book_intro.xml`）。

## 已锁定的细节决策（Q1–Q6）
- **Q1（第 2 波订阅卡片形态）**：`RssArticlesFragment` 严格保留全部 5 种 `articleStyle` 排版样式与横屏适配，统一收口到同一个 Compose 卡片组件文件中，不做样式合并。
- **Q2（第 3 波 3C 拆分）**：3C 完整保留全部 6 个重型业务页，按独立子批 **3C-1（书源全套）→ 3C-2（搜索 + 发现展示）→ 3C-3（书籍详情）** 依次迁移与验收。
- **Q3（计划与交接粒度）**：严格按 **1 波 = 1 份独立实施计划 + 1 份独立 DeepSeek Harness 交接文档** 执行；每波跑通编译与验收后再出下一波计划，避免单次上下文过长失控。
- **Q4（交互与视觉边界）**：严格等价迁移，直接复用仓库既有 Compose 组件基座（`AppManagementScaffold`、`AppComposeTopBar`、`AppSearchField`、`ComposeDialogFragment`、`LegadoMiuixSwitch` 等），不借机重做交互或视觉改版。
- **Q5（第 1 波 7 个 TitleBar 页面搜索栏）**：将原 `appcompat.widget.SearchView` 统一替换为仓库既有 Compose `AppSearchField`（不包 `AndroidView(SearchView)`），并同步清理专属 `menu/*.xml`。
- **Q6（旧文档清理）**：已删除过期的 `docs/superpowers/plans/2026-12-08-xml-to-compose-convergence.md` 与 `docs/superpowers/specs/2026-12-09-xml-wave1-shell-cleanup-design.md`，以本文档作为唯一权威路线规格。

## 留给实施与验证的事项
- 按 **第 1 波 → 第 2 波 → 第 3 波（3A / 3B / 3C-1 / 3C-2 / 3C-3）** 逐波产出独立实施计划与 DeepSeek Harness 交接文档，每波验证通过后再推进下一波。
- 每波结束后核对：`:app:compileAppDebugKotlin`（`JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home`、`--offline`）通过、相关单测全绿、`res/layout*` 与 `res/menu` 净减数量符合预期、无悬空 Binding 或资源引用。
