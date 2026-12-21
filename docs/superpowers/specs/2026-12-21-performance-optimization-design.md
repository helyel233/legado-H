# legado-H 全链路性能优化设计方案（已拍板：方案 A 四线一轮收口）

> **日期**：2026-12-21  
> **状态**：已确认（Q1–Q6 决策已锁死，一次性连续推进 Wave 1 → Wave 4）  
> **基线**：`main` @ `50175f25a`（3.11.6，Kotlin `2.3.10`、Compose BOM `2025.10.00`、Room `2.7.1` / DB `v119`）  
> **红线**：严禁触碰 6 个冻结文件（`Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`）；严禁触碰 `.dsh/dsh-memory/`；保持 E-Ink `0ms` 动画与实底高对比边框红线；未获显式授权不执行 `git push`。

---

## 1. 性能目标与实测瓶颈

冷启动链路（`App.kt`）已具备后台 DB 预热、2s/4s 错峰维护、StrictMode 与 FreezeMonitor，本次聚焦全仓实测的 **4 类高收益瓶颈**：

| 维度 | 源码实测瓶颈 | 预期收益 |
|---|---|---|
| **线 1：Compose 渲染、玻璃监听聚合与 `AppConfig` 热缓存** | ① `GlassPanel` 在 15 个列表/行项文件中为每行单独注册/注销 `SharedPreferences.OnSharedPreferenceChangeListener`；② 15 处 `Lazy*` `items()` 缺失 `key =`，197 处仅 22 处填 `contentType =`；③ `app/build.gradle` 未配置 `composeCompiler` 稳定性白名单；④ `AppConfig.kt` 285 个 `getPref*` 几乎无内存缓存，UI 层 201 文件调用 1,392 次 | 降低列表滑动重组与监听抖动，减少偏好查表与 JSON 重复反序列化 |
| **线 2：主线程同步查库减负** | `AppDatabase.kt:123` 全局开着 `.allowMainThreadQueries()`，5 个 Compose 页面直接在 `remember { appDb.* }` 内同步查库 | 消除页面首次组合/弹窗打开时的主线程 SQLite 阻塞掉帧 |
| **线 3：解析热路径 CPU 与 GC 瘦身** | ① `EpubFile.kt`(22)、`ContentHelp.kt`(18)、`EpubCss.kt`(9)、`ParagraphRuleProcessor.kt`(9) 存在大量函数内动态 `Regex(` / `.toRegex(`；② `SimpleDateFormat(` 在全仓 38 个非冻结文件 46 处反复 `new`（非线程安全） | 降低 EPUB 打开、章节清洗、段落规则与日期格式化的 CPU/GC 开销 |
| **线 4：SQLite 精准二级索引补齐** | 逐表核对 DAO 真实 SQL 后，4 张高频表存在全表扫描：`RssArticle`、`ReadRecord`、`RssStar`、`ReadRecentBook`（`ReadRecordDaily` 已由主键 `date` 覆盖，跳过避免写放大） | 消除大书库/大订阅库查询、排序与清理时的全表扫描 |

---

## 2. 已拍板决策清单（Q1–Q6）

| 编号 | 决策项 | 拍板结论 |
|---|---|---|
| **Q1** | `AppConfig` 缓存失效与不可变兜底 | `onSharedPreferenceChanged` 收到 `key == null`（清空配置/恢复备份）时全部缓存立刻失效回读；JSON 列表缓存只返回不可变 `List` 快照，杜绝原地修改污染缓存 |
| **Q2** | `GlassPrefState` 监听触发粒度 | 单点进程级监听，**仅在玻璃/背景图/日夜主题/墨水屏/圆角相关 key（及 `key == null`）变化时才递增 State 版本**，忽略阅读进度、搜索历史等无关偏好写入 |
| **Q3** | `compose-stability.conf` 边界 | 仅放行真正不可变的外部类/只读值类（如 `java.time.*`、`android.net.Uri`），绝不强行将含可变 `var` 的 Room Entity 标为稳定，本轮不做全仓 Entity→UIModel 大重构 |
| **Q4** | Room `v119 → v120` 索引克制原则 | 仅按 DAO 真实 `WHERE`/`ORDER BY` 建索引：`RssArticle(origin, sort, order)`、`ReadRecord(bookName)`、`RssStar(group, starTime)` + `RssStar(starTime)`、`ReadRecentBook(lastRead)`；跳过已被主键覆盖的 `ReadRecordDaily`；迁移一律幂等 `CREATE INDEX IF NOT EXISTS` |
| **Q5** | `DateFormatPool` 与性能门禁范围 | 全仓 38 个非冻结文件统一收口至线程安全 `DateFormatPool`（仅豁免 `DateFormatPool.kt` 自身与 6 个冻结文件）；新门禁 `tools/check_ui_perf_hotspots.py --strict` 全仓拦截 `RAW_SIMPLE_DATE_FORMAT`，`ui/` 内拦截 `REMEMBER_APP_DB` |
| **Q6** | 验收单测底线 | **必须实跑本轮触及模块的定向 JVM 单测**（`AppConfig` 缓存失效、`GlassPrefState`、`DateFormatPool`、正则解析、`MIGRATION_119_120`、`test_check_ui_perf_hotspots.py`）+ 全部静态门禁 + Debug 编译，不再跳过单测 |

---

## 3. 四波一次性连续实施蓝图

| Wave | 核心内容 | 独立 Commit 目标 |
|---|---|---|
| **Wave 1** | `GlassPrefState` 精准 key 过滤聚合 + `AppConfig` 热键/JSON 列表 `@Volatile` 缓存（含 `key == null` 失效）+ `compose-stability.conf` + 15 处缺失 `key` 与高频 `contentType` 补齐 | 滑屏与重组热路径优化 + 定向单测通过 |
| **Wave 2** | 迁移 5 处 Compose `remember { appDb.* }` 至异步 IO + 新增 `tools/check_ui_perf_hotspots.py` 及 `tools/test_check_ui_perf_hotspots.py` | 主线程同步查库热路径清零 + 门禁单测通过 |
| **Wave 3** | 新增线程安全 `utils/DateFormatPool.kt` 收口全仓 38 文件 `SimpleDateFormat(` + 4 个解析热路径文件正则预编译/有界 LRU 缓存 | CPU/GC 热点清零 + `RAW_SIMPLE_DATE_FORMAT` 0 违规 + 单测通过 |
| **Wave 4** | Room `v119 → v120` 精准补齐 4 张表二级索引 + `MIGRATION_119_120` 幂等迁移与单测 + 全量门禁/编译/定向单测验收 | 全部门禁、编译与定向单测全绿 |

---

## 4. 最终验收标准

1. `python3 tools/check_ui_perf_hotspots.py --strict` → 0 违规
2. 既有 UI 门禁全部 0 回归：`check_visual_tokens.py --strict`、`check_ui_layout_tokens.py --strict`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`
3. Python 门禁单测：`python3 -m unittest tools/test_check_ui_perf_hotspots.py tools/test_check_ui_layout_tokens.py tools/test_check_visual_tokens.py` → PASS
4. Debug 编译：`./gradlew :app:assembleAppDebug` → PASS
5. 本轮定向 JVM 单测全绿（`./gradlew :app:testAppDebugUnitTest --tests ...` 覆盖 `AppConfig`、`GlassPrefState`、`DateFormatPool`、正则解析、`MIGRATION_119_120`）
6. `git diff --name-only 50175f25a..HEAD` 确认未触碰 6 个冻结文件与 `.dsh/dsh-memory/`。
