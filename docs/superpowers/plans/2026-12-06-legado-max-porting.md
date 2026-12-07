# Legado_Max 精选修复与能力移植方案（2026-09 至 2026-12）

**目标**：把从 `https://github.com/Suml-1/Legado_Max`（本地参考仓库 `/tmp/Legado_Max`）筛选并已核实 `legado-H` 缺失的 9 项高价值修复与能力，按风险与耦合度拆为 3 个可独立验证、独立提交的批次移植入 `legado-H`。

**架构与约束**：
- **最小改动（Ponytail 原则）**：逐项做最小完整移植，不引入 YAGNI（不做全量 Compose 重写、不改 `minSdk 21`、不引入多余依赖）。
- **版本红线**：`minSdk 21` 不可妥协；所有新增/修改代码不得引入未做 `Build.VERSION.SDK_INT` 守卫的高版本 API。
- **验证红线**：每个批次必须先写/补 JVM 单测验证核心逻辑，跑通 `:app:testAppDebugUnitTest`（Batch 3 额外跑 `:modules:rhino:testDebugUnitTest` 与 Release R8 打包校验）后再提交。
- **参考仓库**：`/tmp/Legado_Max` 已拉取至 `2026-09-01`（历史提交在 `FETCH_HEAD` 上，可用 `git -C /tmp/Legado_Max show <commit>` 随时查看原始 diff，无需联网）。

---

## 批次总览

| 批次 | 内容 | 对应 `Legado_Max` 提交 | 风险 | 建议提交粒度 |
| :--- | :--- | :--- | :--- | :--- |
| **Batch 1** | 稳定性与性能快修（6 项） | `09da24f`, `27b1c85`/`108e1c3`, `12c883e`, `e1e0faf`, `3f1a44f`, `c91173a` | 低 | 1~2 个 commit |
| **Batch 2** | 书源体验与整书换源缓存迁移（2 项） | `1bbc32c`/`baed0fc`, `acad37a`/`e1eaadb` | 中低 | 2 个 commit |
| **Batch 3** | HtmlUnit Rhino（Android 21 离线版）+ JS 源码报错上下文（1 项） | `78fa650`, `46cb280`, `13d0c72`, `bebbe39` | 中高 | 独立 commit |

---

## Batch 1：稳定性与性能快修（6 项）

### Task 1.1：发现页分类 JS `infoMap` 持久化与存量自愈

- **参考提交**：`git -C /tmp/Legado_Max show 09da24f`
- **根因**：分类结果缓存在 `aCache`，进程重启后缓存命中不再执行写入 `infoMap` 的分类 JS，但 `infoMap` 从未落盘，导致筛选类书源重启后读到空 map（`JSON.parse(infoMap['_maps'])` 报 `Unexpected token: u`）。
- **目标文件**：
  - `app/src/main/java/io/legado/app/utils/InfoMap.kt`
  - `app/src/main/java/io/legado/app/help/source/BookSourceExtensions.kt`
- **改动要点**：
  1. `legado-H` 的 `InfoMap.kt` 已有 `saveNow()`，只需新增 `hasPersisted()`（判断对应持久化键是否存在，区分「从未持久化」与「已持久化为空」，避免不用 `infoMap` 的书源反复重跑）。
  2. 在 `BookSourceExtensions.kt` 执行分类 JS 后立即调用 `infoMap.saveNow()`；缓存命中但 `!infoMap.hasPersisted()` 时补跑一次分类 JS 并落盘自愈。
- **单测**：补 `InfoMap` 持久化与 `hasPersisted()` 区分空态/未落盘的单测。

### Task 1.2：书源变量 `variableMap` 并发写入防丢失与 CME

- **参考提交**：`git -C /tmp/Legado_Max show 27b1c85 108e1c3`
- **根因**：`RuleDataInterface.kt` 中 `val variableMap: HashMap<String, String>` 非线程安全；渐进式目录加载与预下载正文 JS 并发写入时会触发 `ConcurrentModificationException` 或静默丢变量。
- **目标文件**：
  - `app/src/main/java/io/legado/app/model/analyzeRule/RuleDataInterface.kt`
  - `app/src/main/java/io/legado/app/model/analyzeRule/RuleData.kt`
  - `app/src/main/java/io/legado/app/data/entities/BaseBook.kt`、`Book.kt`、`BookChapter.kt`、`SearchBook.kt`、`BaseRssArticle.kt`、`RssArticle.kt`、`RssStar.kt`
  - 新增单测：`app/src/test/java/io/legado/app/model/analyzeRule/RuleDataVariableConcurrencyTest.kt`
- **改动要点**：
  1. 将 `RuleDataInterface.variableMap` 类型改为 `ConcurrentHashMap<String, String>`（或 `MutableMap<String, String>` 且所有实现类底层改为 `ConcurrentHashMap`）。
  2. 对 `BaseBook` / `BookChapter` / `BaseRssArticle` 的 `putVariable` 加同步锁，保证 `variableMap` 变更与 `variable` JSON 序列化原子完成，避免并发回写覆盖。
  3. 移植 `RuleDataVariableConcurrencyTest`（并发读写不抛 CME、不丢键、序列化一致）。

### Task 1.3：修复 `ToastUtils` 静态引用持有已销毁 `Activity` 导致内存泄漏

- **参考提交**：`git -C /tmp/Legado_Max show 12c883e`
- **根因**：`ToastUtils.kt` 顶级 `private var toast: Toast? = null` 直接执行 `Toast(this)` 并用 `Activity` 的 `layoutInflater` 膨胀 `ViewToastBinding`，每次弹窗都会强引用最后一个 `Activity` 直到下次弹窗或进程退出。
- **目标文件**：
  - `app/src/main/java/io/legado/app/utils/ToastUtils.kt`
- **改动要点**：
  1. 保留现有 `DebugEventCenter` 打点逻辑不变。
  2. 创建自定义 `Toast` 与膨胀 `ViewToastBinding` 统一改用 `applicationContext`（`LayoutInflater.from(appCtx)` / `Toast(appCtx)`），不再持有 `Activity`/`Fragment` 上下文。
  3. 抽出统一 helper，增加按显示时长兜底清理静态引用（处理 view 未 attach 时 detach 回调不触发的场景），避免 `toast` / `toastLegacy` 长驻内存。

### Task 1.4：内置浏览器 `onShowFileChooser` 扩展名 `accept` 转 MIME

- **参考提交**：`git -C /tmp/Legado_Max show e1e0faf`
- **根因**：`WebViewActivity.kt:585` 的 `onShowFileChooser` 直接调用 `fileChooserParams?.createIntent()`；当网页写 `<input type="file" accept=".json,.epub">` 时，`createIntent()` 会把 `.json` 当作非法 MIME 塞进 Intent，导致 `fileChooserLauncher.launch` 抛 `ActivityNotFoundException` 并被 `runCatching` 静默取消，用户无法上传。
- **目标文件**：
  - `app/src/main/java/io/legado/app/ui/browser/WebViewActivity.kt`（可抽纯函数 `resolveMimeTypes` 供单测）
  - 新增单测：`app/src/test/java/io/legado/app/ui/browser/WebFileChooserMimeTest.kt`
- **改动要点**：
  1. 新增 `resolveMimeTypes(acceptTypes: Array<String>?)`：扩展名（如 `.json`、`.jpg`）通过 `MimeTypeMap.getSingleton().getMimeTypeFromExtension(...)` 转成标准 MIME；已是合法 `type/subtype` 或 `*/*` 原样保留；过滤无效项后若为空则回退 `*/*`。
  2. 构造 Intent 时用 `Intent.ACTION_GET_CONTENT` + `CATEGORY_OPENABLE` + `type` / `EXTRA_MIME_TYPES`（多类型时）+ `EXTRA_ALLOW_MULTIPLE`（当 `mode == MODE_OPEN_MULTIPLE`）。
  3. 启动失败兜底记录 `AppLog` 并取消回调，确保网页 `input` 不卡死。

### Task 1.5：订阅源导入改用 GSON 流式解析，消除 `JsonPath` 全量 DOM

- **参考提交**：`git -C /tmp/Legado_Max show 3f1a44f`
- **根因**：`ImportRssSourceViewModel.kt`（第 130/189/194 行）仍用 `JsonPath.parse` 将整份订阅源 JSON 解析成全量 DOM，大源文件内存峰值极高（1.6MB 分配 ~85MB）。
- **目标文件**：
  - `app/src/main/java/io/legado/app/ui/association/ImportRssSourceViewModel.kt`
- **改动要点**：
  1. `importSourceUrl` 改为 `GSON.fromJsonArray<RssSource>` 直解响应流（与书源导入一致），同时兼容单对象与数组两种 JSON 形态（参考 `21f0f47`）。
  2. `isUri` 分支改为 `uri.inputStream` 流式读取，不再整文件 `readText()` 成超大字符串。
  3. 保留原有异常提示与去重/分组行为，移除不再使用的 `JsonPath` 依赖。

### Task 1.6：修复 `.aac` 音频无时长、进度不走与拖动归零

- **参考提交**：`git -C /tmp/Legado_Max show c91173a`
- **现状核实**：`legado-H` 的 `ExoPlayerHelper.createHttpExoPlayer` 已开启 `setConstantBitrateSeekingEnabled(true)`，但 `getMediaSource`（多段 JSON 数组拼接，第 230 行）与 `createVideoMediaSource`（第 446 行）仍未开启；且 `AudioPlayService` / `AudioPlayActivity` 需补 `C.TIME_UNSET` 守卫。
- **目标文件**：
  - `app/src/main/java/io/legado/app/help/exoplayer/ExoPlayerHelper.kt`
  - `app/src/main/java/io/legado/app/model/AudioPlay.kt`
  - `app/src/main/java/io/legado/app/service/AudioPlayService.kt`
  - `app/src/main/java/io/legado/app/ui/book/audio/AudioPlayActivity.kt`
- **改动要点**：
  1. 在 `ExoPlayerHelper` 抽出共享的 `DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)`，接入 `getMediaSource` 中每段 `ProgressiveMediaSource.Factory` 及 `createVideoMediaSource` 的 `DefaultMediaSourceFactory`。
  2. `AudioPlayService` 在时长未知（`C.TIME_UNSET` 或 `<= 0`）时不上报非法进度、不写入章节时长，并收敛片尾跳过与媒体元数据更新。
  3. 时长未知或当前媒体不可 seek 时忽略拖动操作，防止把已保存进度重置为 0。

---

## Batch 2：书源体验与整书换源缓存迁移（2 项）

### Task 2.1：`SharedJsScope.prefetch` 后台预热 `jsLib` + `<useweb>` 简介移出主线程

- **参考提交**：`git -C /tmp/Legado_Max show 1bbc32c baed0fc`
- **根因**：`SharedJsScope.kt` 无后台预下载，首次进入含 `<useweb>` 简介的详情页/视频页时在主线程触发 `runBlocking` 等待网络拉取 `jsLib` 导致掉帧/卡死。
- **目标文件**：
  - `app/src/main/java/io/legado/app/model/SharedJsScope.kt`
  - `app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt`
  - `app/src/main/java/io/legado/app/ui/book/info/BookInfoActivity.kt`
  - `app/src/main/java/io/legado/app/ui/book/explore/ExploreShowViewModel.kt`
  - `app/src/main/java/io/legado/app/ui/video/VideoPlayerActivity.kt`（按 `legado-H` 实际是否有 `<useweb>` 分支决定）
- **改动要点**：
  1. `SharedJsScope` 新增 `prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)` 与 `prefetch(jsLib: String?, dnsScope: DnsScope = DnsScope.READING)`：解析 URL 映射后仅对未命中 `aCache` 的条目后台静默下载，保留现有 `2MB` 体积上限保护与 `keyLocks` 防并发重复下载，并增加进程级失败 URL 集合（同一 URL 本次进程下载失败后不再反复触发预热），失败仅记 `AppLog`。
  2. `BookInfoViewModel.upBook` 与 `ExploreShowViewModel` 拿到 `bookSource` 后均触发 `SharedJsScope.prefetch(bookSource.jsLib)`。
  3. `BookInfoActivity`（及视频页如有）中 `<useweb>` 简介的 HTML 拼装与 JS 执行切到 `Dispatchers.IO`，完成后切回主线程装配 `WebView`（注意校验 `isDestroyed`/`isFinishing`）。

### Task 2.2：整书换源迁移已缓存章节（三选一确认框）

- **参考提交**：`git -C /tmp/Legado_Max show acad37a e1eaadb`
- **目标体验**：整书换源且当前书为「有本地缓存的在线文本书」时，选中目标书源后弹出三选一确认框：**不迁移（默认） / 按章节序号迁移 / 按章节标题迁移**，并持久化 `changeSourceMigrateMode` 供下次默认选中与书架批量换源复用；漫画/音视频/本地书及无缓存书直接换源，单章换源不弹窗。
- **目标文件**：
  - `app/src/main/java/io/legado/app/constant/PreferKey.kt`、`app/src/main/java/io/legado/app/help/config/AppConfig.kt`
  - 新增：`app/src/main/java/io/legado/app/help/book/ChapterTitleMatcher.kt`
  - 新增：`app/src/main/java/io/legado/app/help/book/SourceChangeCacheMigrator.kt`
  - `app/src/main/java/io/legado/app/help/book/BookHelp.kt`（抽共用标题归一化逻辑）
  - `app/src/main/java/io/legado/app/ui/book/changesource/ChangeBookSourceDialog.kt`（**明确复用 `legado-H` 现有 Compose 弹窗组件，不新增 XML 布局**）
  - 多语言字符串：`values/strings.xml`、`values-zh/strings.xml`（及如有 `zh-rTW`/`zh-rHK`）
  - 新增单测：`app/src/test/java/io/legado/app/help/book/SourceChangeCacheMigratorTest.kt`
- **改动要点**：
  1. `ChapterTitleMatcher` 提供统一的章节标题归一化与匹配算法（去空白/标点/全角半角/卷章前缀等）。
  2. `SourceChangeCacheMigrator` 支持 `NONE` / `BY_INDEX` / `BY_TITLE` 三种模式：按规则将旧书源已缓存的正文文件与图片缓存迁移到新书源缓存目录，并同步刷新缓存索引/章节状态；迁移失败或单章未命中不破坏新书结构。
  3. **严格执行顺序**：先迁移到新目录 -> 验证新目录写入成功 -> 再按现有策略清理旧书源缓存目录（选择不迁移或迁移失败时维持原有行为，绝不提前删除旧缓存）。
  4. 移植并跑通 `SourceChangeCacheMigratorTest`（覆盖不迁移、按序号迁移、按标题匹配迁移、图片缓存随迁、无缓存跳过）。

---

## Batch 3：HtmlUnit Rhino（Android 21 离线版）+ JS 源码报错上下文

> **重要**：本批次**正式取代**旧计划 `docs/superpowers/plans/2026-12-05-phase2-3-reading-and-rhino.md` 中的 Phase 3.1。改动面较大（涉及 `modules/rhino` 与 R8 混淆规则），单独作为一个 commit，并必须在 **Release R8 包** 上验证 JS 书源与加密脚本正常运行，避免重蹈 `46cb280` 覆辙。

### Task 3.1：切换 `org.htmlunit:htmlunit-core-js:5.3.0-legado.4-android21.1` 并内置 `CryptoJS`

- **参考提交**：`git -C /tmp/Legado_Max show 78fa650 46cb280 13d0c72`
- **离线制品来源**：直接从 `/tmp/Legado_Max/third_party/maven/org/htmlunit/htmlunit-core-js/5.3.0-legado.4-android21.1/` 拷贝 `.jar`、`.pom`、`SOURCE.md` 及许可证文档到 `legado-H/third_party/maven/...`（并核对 `ANDROID21-PATCH.md` 确认 Android 21 兼容性补丁完整）。
- **目标文件**：
  - `settings.gradle`（注册本地 `third_party/maven` 仓库）
  - `gradle/libs.versions.toml`（新增 `htmlunit-core-js = "5.3.0-legado.4-android21.1"`）
  - `modules/rhino/build.gradle`（`api libs.mozilla.rhino` -> `api libs.htmlunit.core.js`）
  - `modules/rhino/consumer-rules.pro` & `app/proguard-rules.pro`（**强制**：将 `org.mozilla.javascript.**` keep 规则切换/补全为 `org.htmlunit.corejs.javascript.**`，同步检查 `13d0c72` 的 Release 混淆修复）
  - `modules/rhino/src/main/java/...`（对齐 `78fa650` 的 `VarScope` / `NestedScriptScope` / `ConcurrentNativeObject` / `xmlimpl` 等适配；**安全红线：必须保留 `legado-H` 现有的 `RhinoClassShutter.kt` 与 `ClassNameMatcher.kt` 白黑名单规则，只做包名导入适配，绝不可直接用 `Legado_Max` 版本覆盖**）
  - `app/src/main/assets/scripts/cryptojs.min.js`、`app/src/main/java/io/legado/app/model/SharedJsScope.kt`、`JsLibraryBundle.kt`、`AnalyzeRule.kt`、`AnalyzeUrl.kt` 等调用点（注意保留 Batch 2 新增的 `SharedJsScope.prefetch`、失败 URL 进程退避与 2MB 体积上限保护）

### Task 3.2：移植 Rhino JS 源码报错上下文渲染机制

- **参考提交**：`git -C /tmp/Legado_Max show bebbe39`
- **目标文件**：
  - `modules/rhino/src/main/java/com/script/rhino/RhinoScriptEngine.kt`
  - `modules/rhino/src/main/java/com/script/rhino/RhinoCompiledScript.kt`
- **改动要点**：
  1. 在 `RhinoScriptEngine` 中新增 `sourceCache` / `sourceId` 与 `registerSource` / `createScriptException` / `buildEnhancedErrorMessage`。
  2. `eval` / `evalSuspend` / `invoke` / `compile` 四条异常路径统一通过 `createScriptException` 输出带行号与出错代码片段的增强错误信息。
  3. 补 JVM 单测验证语法错误、运行时错误、多行脚本定位准确性，以及 `CryptoJS`（AES/MD5/SHA256）在 HtmlUnit Rhino 下的基本可用性。

---

## 全局验证清单（Antigravity 执行完毕前必跑）

1. **Batch 1 完成后**：
   - `./gradlew :app:testAppDebugUnitTest` 全绿（含 `RuleDataVariableConcurrencyTest`、`WebFileChooserMimeTest`、`InfoMap` 单测）。
2. **Batch 2 完成后**：
   - `./gradlew :app:testAppDebugUnitTest` 全绿（含 `SourceChangeCacheMigratorTest`）。
3. **Batch 3 完成后**：
   - `./gradlew :modules:rhino:testDebugUnitTest :app:testAppDebugUnitTest` 全绿。
   - `./gradlew :app:assembleAppRelease`（或项目对应 Release 任务）编译与 R8 混淆无报错；检查 mapping / `consumer-rules.pro` 确认 `org.htmlunit.corejs.javascript.**` 未被裁切。
   - 核查 `minSdk` 仍为 `21`，且无新增未守卫的高版本 API。
