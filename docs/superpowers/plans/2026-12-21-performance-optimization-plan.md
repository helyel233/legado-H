# legado-H 全链路性能优化实施计划（方案 A：一次性 Wave 1–4）

> **关联设计文档**：`docs/superpowers/specs/2026-12-21-performance-optimization-design.md`  
> **执行策略**：一次连续完成 Wave 1 → Wave 4（每个 Wave 独立提交 commit，便于排查与回滚），最终必须实跑全部静态门禁、Debug 编译与本轮定向 JVM 单测（**不可跳过单测**）。  
> **硬红线**：
> - 严禁修改 6 个冻结文件：`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`
> - 严禁暂存/修改/还原 `.dsh/dsh-memory/`
> - E-Ink 模式下保持 `0ms` 动画与实底高对比边框红线
> - 未获用户显式授权不执行 `git push`

---

## Wave 1：Compose 渲染、`GlassPrefState` 聚合与 `AppConfig` 热缓存

### Task 1.1：`GlassPrefState` 进程级单点监听聚合
- **文件**：`app/src/main/java/io/legado/app/ui/glass/GlassPanel.kt`（可拆 `GlassPrefState.kt`）
- **改动**：
  1. 新建 `GlassPrefState` 单例，仅注册 **1 个** `defaultSharedPreferences` 监听器；
  2. 仅当 `key == null` 或 `key` 命中玻璃/背景图/日夜主题/墨水屏/圆角相关 `PreferKey` 白名单集合时，递增内部 `mutableIntStateOf` 版本号（无关写入如阅读进度、搜索历史零唤醒）；
  3. 改造 `rememberGlassAvailability` 与 `rememberGlassConfigSignature`，改为读取 `GlassPrefState.version` 作为 `remember` key，彻底移除每个列表行 `DisposableEffect` 中重复 `register/unregisterOnSharedPreferenceChangeListener`。
- **单测**：新增 `GlassPrefStateTest` 验证相关 key 与 `key == null` 触发版本递增、无关 key 零触发。

### Task 1.2：`AppConfig` 高频属性 `@Volatile` 热缓存（含 `key == null` 失效）
- **文件**：`app/src/main/java/io/legado/app/help/config/AppConfig.kt`
- **改动**：
  1. 为高频读取的标量属性引入 `@Volatile` 缓存（优先覆盖：`isEInkMode`、`isNightTheme`、`themeMode`、`bookshelfListItemStyle`、`loadCoverOnlyWifi`、`bookshelfMargin`、`useDefaultCover`、`searchGroup`、`importKeepName`、`importKeepGroup`、`importKeepEnable`、`importShowComment`）；
  2. 核查高频 JSON 列表属性（`aiProviderList`、`aiSkillList`、`aiModelConfigList`、`aiChatSessionList`、`aiImageProviderList`、`aiMcpServerList`），若每次 getter 重复反序列化 JSON，增加 `@Volatile` 缓存并返回不可变 `List` 快照（`toList()` / `Collections.unmodifiableList`），在对应 setter 与 `onSharedPreferenceChanged` 时更新/置空；
  3. 在 `onSharedPreferenceChanged` 显式处理 `key == null` 分支（如清空配置或恢复备份），一次性重置全部热缓存回读。
- **单测**：新增 `AppConfigCacheTest` 验证缓存命中、单键更新失效、`key == null` 全量失效及 JSON 列表快照不可变性。

### Task 1.3：`compose-stability.conf` + 15 处缺失 `key` 与高频 `contentType`
- **文件**：`app/compose-stability.conf`、`app/build.gradle`
  - 创建 `app/compose-stability.conf`，仅放行真正不可变的外部类/只读值类（如 `java.time.*`、`android.net.Uri`），**禁止**把含可变 `var` 的 Room Entity 标为稳定；
  - 在 `app/build.gradle` 新增 `composeCompiler { stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf")) }`。
- **补齐 15 处缺失 `key =` 的 `Lazy*` `items()`**：
  - `ui/widget/compose/AppComposeChoiceDialogs.kt`（3 处）
  - `ui/widget/compose/ComposeChoiceListDialog.kt`
  - `ui/widget/compose/ComposeKeyboardToolBar.kt`
  - `ui/rss/source/debug/RssSourceDebugScreen.kt`
  - `ui/book/character/compose/BookCharacterComposeScreens.kt`
  - `ui/book/source/debug/BookSourceDebugScreen.kt`
  - `ui/book/read/EffectiveReplacesDialog.kt`
  - `ui/book/read/ReadAloudPlayerPanel.kt`
  - `ui/book/searchContent/SearchContentActivity.kt`
  - `ui/main/ai/AiChatActivity.kt`
  - `ui/main/ai/compose/AiChatScreen.kt`
  - `ui/main/readrecord/YearlyReportActivity.kt`
- **补齐高频多类型列表 `contentType =`**：书架（`BookshelfComposeList.kt`）、目录（`TocComposeScreen.kt`）、搜索（`SearchScreen.kt`）、发现（`ExploreClassicScreen.kt`、`ExploreModernListScreen.kt`）、AI 对话（`AiChatScreen.kt`）。
- **Wave 1 验证 & Commit**：
  - `./gradlew :app:compileAppDebugKotlin`
  - 跑 `GlassPrefStateTest`、`AppConfigCacheTest`
  - 提交 commit：`perf(ui): aggregate GlassPrefState listener, cache hot AppConfig keys, and harden LazyList keys`

---

## Wave 2：主线程同步查库清理 + 静态性能门禁

### Task 2.1：迁移 5 处 Compose `remember { appDb.* }` 至异步 IO
- **完整清单（5 文件）**：
  1. `app/src/main/java/io/legado/app/ui/rss/favorites/RssFavoritesActivity.kt`
  2. `app/src/main/java/io/legado/app/ui/rss/article/RssSortScreen.kt`
  3. `app/src/main/java/io/legado/app/ui/book/manage/SourcePickerDialog.kt`
  4. `app/src/main/java/io/legado/app/ui/book/group/GroupSelectDialog.kt`
  5. `app/src/main/java/io/legado/app/ui/book/group/GroupManageDialog.kt`
- **原则**：改为 `produceState` / `LaunchedEffect` + `withContext(Dispatchers.IO)` 或订阅 `Flow` + `collectAsState`，首帧渲染零同步 SQLite 阻塞。

### Task 2.2：新增静态性能门禁 `tools/check_ui_perf_hotspots.py` + 单测
- **文件**：`tools/check_ui_perf_hotspots.py`、`tools/test_check_ui_perf_hotspots.py`
- **检测规则**（支持 `--strict` 与 `// perf-token-ignore: <reason>` 行内豁免）：
  1. `REMEMBER_APP_DB`：扫描 `app/src/main/java/io/legado/app/ui/` 下 `remember(...) { ... appDb.* }` 同步查库；
  2. `RAW_SIMPLE_DATE_FORMAT`：扫描全仓 `app/src/main/java/io/legado/app/` 下直接 `SimpleDateFormat(` 实例化（内建豁免 `DateFormatPool.kt` 及 6 个冻结文件）。
- **Wave 2 验证 & Commit**：
  - `python3 -m unittest tools/test_check_ui_perf_hotspots.py`
  - `./gradlew :app:compileAppDebugKotlin`
  - 提交 commit：`perf(db): move Compose remember appDb reads off main thread and add perf hotspot gate`

---

## Wave 3：正则热路径预编译/缓存 + `DateFormatPool` 全仓收口

### Task 3.1：新增线程安全 `DateFormatPool.kt` 并收口全仓 38 个非冻结文件
- **新建 `app/src/main/java/io/legado/app/utils/DateFormatPool.kt`**：
  - 基于 `ThreadLocal<HashMap<String, SimpleDateFormat>>` 按 `"pattern|localeTag|timeZoneId"` 缓存复用；
  - 提供 `format(pattern: String, timeMillis: Long, locale: Locale = Locale.getDefault()): String`、`format(pattern: String, date: Date, ...)`、`parse(pattern: String, text: String, ...): Date?`、`get(pattern: String, locale: Locale = Locale.getDefault()): SimpleDateFormat`。
- **完整替换清单（38 个非冻结文件，0 个冻结文件）**：
  - `ui/`（17 文件）：`config/AdvancedTipManageScreen.kt`、`config/AdvancedTitleManageScreen.kt`、`config/BubbleManageScreen.kt`、`config/ShareNoteTemplateManageScreen.kt`、`source/recycle/SourceRecycleBinScreen.kt`、`rss/source/manage/RssSourceViewModel.kt`、`about/ReadRecordActivity.kt`、`book/bookmark/AllBookmarkViewModel.kt`、`book/source/manage/BookSourceViewModel.kt`、`book/read/ReadAiFloatingPanel.kt`、`book/read/config/AiReadAloudUsageRecordActivity.kt`、`book/info/BookInfoActivity.kt`、`main/ai/AiChatActivity.kt`、`main/ai/compose/AiChatScreen.kt`、`main/readrecord/ReadRecordFragment.kt`、`autoTask/AutoTaskDebugViewModel.kt`、`autoTask/AutoTaskScreen.kt`
  - `utils/` & `receiver/` & `data/`（5 文件）：`utils/FileUtils.kt`、`utils/LogUtils.kt`、`utils/StringUtils.kt`、`receiver/SharedReceiverActivity.kt`、`data/repository/debug/DebugEventCenter.kt`
  - `model/`（4 文件）：`model/AutoTask.kt`、`model/AutoTaskProtocol.kt`、`model/Debug.kt`、`model/debug/DebugLogUtils.kt`
  - `help/`（12 文件）：`help/CrashHandler.kt`、`help/JsExtensions.kt`、`help/config/AdvancedTipConfig.kt`、`help/storage/Backup.kt`、`help/http/ObsoleteUrlFactory.kt`、`help/ai/AiBookshelfTool.kt`、`help/ai/AiLibraryTool.kt`、`help/ai/AiUsageTracker.kt`、`help/ai/AiWorkspaceTool.kt`、`help/review/ReviewDataCapture.kt`、`help/book/TextBookImporter.kt`、`help/export/BookmarkMarkdownExporter.kt`
- **单测**：新增 `DateFormatPoolTest` 验证多线程并发格式化一致性、不同 Locale/TimeZone 隔离与非法输入安全处理。

### Task 3.2：4 个核心解析文件正则预编译与有界 LRU 缓存
- **文件**：
  1. `app/src/main/java/io/legado/app/model/localBook/EpubFile.kt`（22 处）
  2. `app/src/main/java/io/legado/app/help/book/ContentHelp.kt`（18 处）
  3. `app/src/main/java/io/legado/app/model/localBook/EpubCss.kt`（9 处）
  4. `app/src/main/java/io/legado/app/help/book/ParagraphRuleProcessor.kt`（9 处）
- **原则**：
  - 固定字面量正则全部提升为顶层 / `companion object` `private val`；
  - 运行期动态模式接入有界线程安全 LRU 缓存（容量 128），保持原有 `RegexOption` 语义 1:1 不变。
- **Wave 3 验证 & Commit**：
  - `python3 tools/check_ui_perf_hotspots.py --strict` → **0 违规**
  - 跑 `DateFormatPoolTest` 及 `ContentHelp` / `ParagraphRuleProcessor` / `Epub` 相关单测
  - 提交 commit：`perf(core): pool SimpleDateFormat via DateFormatPool and precompile/cache hot regexes`

---

## Wave 4：Room `v119 → v120` 精准二级索引补齐与全量验收

### Task 4.1：按 DAO 真实查询为 4 张高频表补齐 `@Entity(indices = ...)`
- **明确跳过 `ReadRecordDaily`**（查询条件 `WHERE date = :date` 已被主键 `date` 覆盖，不建冗余索引）。
- **4 张表精准索引清单**：
  1. `data/entities/RssArticle.kt`：`Index(value = ["origin", "sort", "order"])`（服务 `WHERE origin = ? AND sort = ? AND order < ?` 清理与排序）
  2. `data/entities/ReadRecord.kt`：`Index(value = ["bookName"])`（服务 `WHERE bookName = ?` 聚合与删除；原主键 `(deviceId, bookName)` 无法命中）
  3. `data/entities/RssStar.kt`：`Index(value = ["group", "starTime"])`、`Index(value = ["starTime"])`（服务按分组/全局 `ORDER BY starTime DESC`）
  4. `data/entities/ReadRecentBook.kt`：`Index(value = ["lastRead"])`（服务 `SELECT MAX(lastRead)`）

### Task 4.2：Room `v119 → v120` 幂等迁移 + 单测
- **文件**：`app/src/main/java/io/legado/app/data/AppDatabase.kt`、`app/src/main/java/io/legado/app/data/DatabaseMigrations.kt`（按仓内既有 Migration 文件组织方式接入）
- **改动**：
  - `AppDatabase` 版本 `119 → 120`；
  - 新增 `MIGRATION_119_120`，执行 5 条幂等 `CREATE INDEX IF NOT EXISTS`（索引名与 Room 自动生成的 `index_<table>_<cols>` 严格一致，避免 schema 校验失败）；
  - 若仓内维护 Room schema JSON，同步导出/检查 `120.json`；
  - 补充 `MIGRATION_119_120` 单元测试，验证老库（v119）升级到 v120 数据完整且 `sqlite_master` 存在全部 5 个新索引。
- **Wave 4 Commit**：`perf(db): add verified secondary indexes for RssArticle/ReadRecord/RssStar/ReadRecentBook (v120)`

---

## 最终全量验收清单（全部必须实跑 PASS，不可跳过单测）

```bash
# 1. 静态门禁全绿
python3 tools/check_ui_perf_hotspots.py --strict
python3 tools/check_visual_tokens.py --strict
python3 tools/check_ui_layout_tokens.py --strict
python3 tools/check_ui_component_governance.py
python3 tools/check_compose_theme_coverage.py

# 2. 门禁单测全绿
python3 -m unittest tools/test_check_ui_perf_hotspots.py tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py

# 3. Debug 编译通过
./gradlew :app:assembleAppDebug

# 4. 本轮定向 JVM 单测全部实跑通过（不可跳过）
./gradlew :app:testAppDebugUnitTest \
  --tests "*GlassPrefStateTest*" \
  --tests "*AppConfigCacheTest*" \
  --tests "*DateFormatPoolTest*" \
  --tests "*ContentHelp*" \
  --tests "*ParagraphRule*" \
  --tests "*Migration*"

# 5. 红线核验（不含 6 个冻结文件与 .dsh/dsh-memory/）
git status --short
git diff --name-only 50175f25a..HEAD
```
