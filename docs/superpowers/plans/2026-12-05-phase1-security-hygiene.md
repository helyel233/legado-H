# Phase 1 安全与卫生收口实施计划

**Goal:** 在 `legado-H` 中落地 Phase 1 全部 4 项安全与缓存卫生改动：统一日志脱敏、收口 Cronet/WebView/WebSocket 的 TLS 残留绕过、移出书架静默清离线缓存、拦截全空与无效书源导入。

**Architecture:** 先将核心判定逻辑抽成无 Android 依赖的纯 Kotlin 工具（`LogRedactor`、`WebViewSslHelper`、`BookRemoveCleanup`、`filterValidBookSources`），用快速 JVM 单测锁死行为，再接入 `AppLog`、`HttpHelper`、`CronetHelper`、`JsWebSocketManager`、WebView 与 ViewModel 入口。4 个任务相互独立，每完成一项单独提交。

**Tech Stack:** Kotlin 2.3.10, Android SDK (`minSdk 21`), OkHttp 5.3.2, Cronet, Room 2.7.1, JUnit 4 (`./gradlew testAppDebugUnitTest`).

**Spec:** `docs/fork-porting-plan.md`

## Global Constraints

- `minSdk 21`（`app/build.gradle:67`）：不得引入无 desugar 支持的 API 26+ 标准库调用。
- 零新增第三方依赖。
- 动手前工作区卫生：先核对并单独提交（或暂存）上一轮 `@ponytail-audit` 的未提交改动（含重叠文件 `WebViewActivity.kt`、`ReviewSnapshotCapture.kt`），不要混入 Phase 1 diff。
- `AppConfig.strictSourceTls` 默认 `false`（保持对老旧自签书源的开箱兼容）；`AI` / `SYNC` / `IMPORT` 无论是否开启 Cronet 均强制严格校验证书。
- `WebViewLoginFragment.kt:131` 已是 `handler?.cancel()`，保持严格校验不变。
- 移出书架对 `!book.isLocal` 静默清理离线缓存，不新增弹窗复选框。
- 每个任务完成后须全部通过：`./gradlew compileAppDebugKotlin`、`./gradlew testAppDebugUnitTest` 及 4 个仓库治理脚本（`tools/check_settings_mapping.py`、`tools/check_r58_resources.py`、`tools/check_ui_component_governance.py`、`tools/check_glass_governance.py`）。

## Review Focus

1. **多凭据混排与非敏感日志不误伤（Task 1）**：同一条日志同时包含鉴权头、Cookie、查询参数与 JSON 密钥字段时必须全部脱敏，且不得误伤中文书名、无凭据 URL 路径与堆栈行号；嵌套 `Throwable.cause` 消息也必须脱敏。
2. **`strictSourceTls` 运行时切换即时生效（Task 2）**：在 `NetworkConfigFragment` 切换开关后，下一次 `readingHttpClient` 与 `JsWebSocketManager.open(...)` 必须立即生效，不能卡在未按开关分键的缓存或单 `lazy` 客户端里。
3. **前台 WebView SSL 弹窗生命周期安全（Task 2）**：用户按返回键、点弹窗外关闭或 Activity 销毁时，必须恰好调用一次 `handler.cancel()`（不得遗漏回调，也不得重复调用 `proceed()`/`cancel()`）。
4. **本地书与网络书移出书架边界（Task 3）**：删除本地书必须仍走 `LocalBook.deleteBook(book, deleteOriginal)` 且不重复清缓存；删除当前正在 `ReadBook` 打开的网络书不得崩溃。
5. **混合书源数组导入边界（Task 4）**：导入首条合法、后续含空对象/空白 URL/无规则空壳的数组时，必须保留合法项、准确上报跳过条数，且全部无效时抛出明确错误。

## File Structure

- **Task 1（日志脱敏）**：Create `app/src/main/java/io/legado/app/utils/LogRedactor.kt`、Test `app/src/test/java/io/legado/app/utils/LogRedactorTest.kt`；Modify `app/src/main/java/io/legado/app/constant/AppLog.kt:19-83`、`app/src/main/java/io/legado/app/ui/about/AppLogDialog.kt`。
- **Task 2（TLS 残留绕过收口）**：Create `app/src/main/java/io/legado/app/help/http/WebViewSslHelper.kt`、Test `app/src/test/java/io/legado/app/help/http/WebViewSslPolicyTest.kt`；Modify `PreferKey.kt`、`AppConfig.kt`、`NetworkConfigFragment.kt`、`strings.xml`、`CronetHelper.kt:25-30,108-118`、`HttpHelper.kt:34-54`、`JsWebSocketManager.kt:30-75`、`WebViewActivity.kt:653-661`、`BottomWebViewDialog.kt:2221-2230`、`ReadRssActivity.kt:918-928`、`EpubDirectWebLayer.kt:7422-7435`、`BackstageWebView.kt:255-263,402-410`、`ReviewSnapshotCapture.kt:593-601`。
- **Task 3（移出书架静默清离线缓存）**：Create `app/src/main/java/io/legado/app/help/book/BookRemoveCleanup.kt`、Test `app/src/test/java/io/legado/app/help/book/BookRemoveCleanupTest.kt`；Modify `BookInfoViewModel.kt:759-771`、`BookshelfManageViewModel.kt:55-68`。
- **Task 4（拦截全空与无效书源导入）**：Modify `ImportBookSourceViewModel.kt:95-115,220-295`、`ImportBookSourceDialog.kt`、`strings.xml`；Test `app/src/test/java/io/legado/app/ui/association/ImportBookSourceFilterTest.kt`。

### Task 1: 统一日志与调试事件脱敏（`LogRedactor`）

**Files:**
- Create: `app/src/main/java/io/legado/app/utils/LogRedactor.kt`
- Modify: `app/src/main/java/io/legado/app/constant/AppLog.kt:19-83`
- Modify: `app/src/main/java/io/legado/app/ui/about/AppLogDialog.kt`
- Test: `app/src/test/java/io/legado/app/utils/LogRedactorTest.kt`

**Interfaces:**
- Consumes: 无。
- Produces: `object LogRedactor`（`fun redact(input: String): String`、`fun redactThrowable(throwable: Throwable?): String?`）。

- [ ] **Step 1: 编写 `LogRedactorTest.kt` 失败单测** — 覆盖 3 个场景：① 多凭据混排（鉴权头、Cookie/Set-Cookie、API Key 头、URL 内嵌账号密码、查询参数与 JSON 敏感字段、常见密钥前缀）全部替换为 `***` 且保留主机与路径；② 中文书名 + 普通 URL + 堆栈行号原样保留；③ 嵌套 `Throwable.cause` 经 `redactThrowable` 后敏感值全部清除且保留异常类名。
- [ ] **Step 2: 运行单测确认失败** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.utils.LogRedactorTest"`，预期 FAIL（未定义 `LogRedactor`）。
- [ ] **Step 3: 实现 `LogRedactor.kt`** — 使用预编译正则覆盖 HTTP 鉴权头与 Cookie 头、查询参数与 JSON 敏感键、常见开放平台 API Key 前缀及 URL userinfo 段；`redactThrowable` 对 `stackTraceToString()` 调 `redact`。
- [ ] **Step 4: 接入 `AppLog.kt` 与 `AppLogDialog.kt`** — 在 `AppLog.put` / `putNotSave` / `emitToDebugCenter` 统一先脱敏再写入 `LogUtils`、`mLogs`、`Log.e`、`toastOnUi` 与 `DebugEventCenter`；在 `AppLogDialog.kt` 及日志导出/复制出口同样做兜底脱敏。
- [ ] **Step 5: 运行单测与编译验证** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.utils.LogRedactorTest" && ./gradlew compileAppDebugKotlin`，预期 PASS。
- [ ] **Step 6: 提交** — 提交信息：`security(log): redact credentials and tokens in AppLog and exports`。

### Task 2: 收口 Cronet / WebView / `JsWebSocketManager` 的 TLS 残留绕过

**Files:**
- Create: `app/src/main/java/io/legado/app/help/http/WebViewSslHelper.kt`
- Modify: `PreferKey.kt`、`AppConfig.kt`、`NetworkConfigFragment.kt`、`strings.xml`、`CronetHelper.kt:25-30,108-118`、`HttpHelper.kt:34-54`、`JsWebSocketManager.kt:30-75`、`WebViewActivity.kt:653-661`、`BottomWebViewDialog.kt:2221-2230`、`ReadRssActivity.kt:918-928`、`EpubDirectWebLayer.kt:7422-7435`、`BackstageWebView.kt:255-263,402-410`、`ReviewSnapshotCapture.kt:593-601`
- Test: `app/src/test/java/io/legado/app/help/http/WebViewSslPolicyTest.kt`

**Interfaces:**
- Consumes: `AppConfig.strictSourceTls`（本任务新增）、`showComposeConfirmDialog`。
- Produces: `PreferKey.strictSourceTls`、`AppConfig.strictSourceTls: Boolean`（默认 `false`）、`WebViewSslHelper`（`SslDecision`、`decideBackgroundAction(strictSourceTls: Boolean)`、`OneShotSslHandler(onProceed, onCancel)`、`handleBackgroundSslError(handler, strictSourceTls)`、`handleForegroundSslError(activity, handler, error)`）。

- [ ] **Step 1: 编写 `WebViewSslPolicyTest.kt` 失败单测** — 断言：① `decideBackgroundAction(false) == PROCEED` 且 `decideBackgroundAction(true) == CANCEL`；② `OneShotSslHandler` 连续调用 `cancel()` / `proceed()` / `cancel()` 后仅第一次决策生效（`cancels == 1, proceeds == 0`）。
- [ ] **Step 2: 运行单测确认失败** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.http.WebViewSslPolicyTest"`，预期 FAIL。
- [ ] **Step 3: 新增 `PreferKey.strictSourceTls`、`AppConfig.strictSourceTls` 与网络设置开关** — 在 `NetworkConfigFragment.kt`（L169 `PreferKey.cronet` 旁）新增开关，标题「书源严格校验 TLS 证书」，副标题「关闭时兼容自签或过期证书书源；AI、云同步与导入始终严格校验」。
- [ ] **Step 4: 移除 Cronet 全局反射并隔离敏感通道** — 删除 `CronetHelper.kt` 的 `disableCertificateVerify()`（L27, L108-118）；`HttpHelper.kt` 为 `AI`/`SYNC`/`IMPORT` 追加 `.withoutCronet()`，且 `scopedClients` 改按 `ScopedClientKey(scope, strictSourceTls)` 缓存，仅 `READING && !strictSourceTls` 挂载宽松 TLS；`JsWebSocketManager.kt` 拆分 `strictClient` / `relaxedClient` 在 `open()` 按 `AppConfig.strictSourceTls` 动态选择。
- [ ] **Step 5: 实现 `WebViewSslHelper.kt` 并接入全部 WebView** — 后台抓取（`BackstageWebView.kt:256,403`、`ReviewSnapshotCapture.kt:594`）调 `handleBackgroundSslError(handler)`；前台浏览（`WebViewActivity.kt:654`、`BottomWebViewDialog.kt:2222`、`ReadRssActivity.kt:919`）调 `handleForegroundSslError(activity, handler, error)`（使用 `OneShotSslHandler` 保证取消/返回/销毁只调一次 `cancel()`）；核对 `EpubDirectWebLayer.kt:7422` 保持或改为 `handler?.cancel()`；`WebViewLoginFragment.kt:131` 维持 `handler?.cancel()`。
- [ ] **Step 6: 运行单测、编译与 4 个治理脚本** — 全部 PASS（`exit_code: 0`）。
- [ ] **Step 7: 提交** — 提交信息：`security(tls): remove global Cronet TLS bypass and harden WebView/WebSocket SSL handling`。

### Task 3: 移出书架静默同步清理离线缓存

**Files:**
- Create: `app/src/main/java/io/legado/app/help/book/BookRemoveCleanup.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt:759-771`
- Modify: `app/src/main/java/io/legado/app/ui/book/manage/BookshelfManageViewModel.kt:55-68`
- Test: `app/src/test/java/io/legado/app/help/book/BookRemoveCleanupTest.kt`

**Interfaces:**
- Consumes: `BookHelp.clearCache(book)`、`LocalBook.deleteBook(book, deleteOriginal)`。
- Produces: `object BookRemoveCleanup`（`fun cleanupRemovedBook(book: Book, deleteOriginal: Boolean, onLocalDelete: (Book, Boolean) -> Unit, onOnlineClearCache: (Book) -> Unit)` 及默认重载）。

- [ ] **Step 1: 编写 `BookRemoveCleanupTest.kt` 失败单测** — 断言：① 网络书调用 `onOnlineClearCache` 1 次、不调用 `onLocalDelete`；② 本地书（`origin = BookType.localTag`）调用 `onLocalDelete(book, true)` 1 次、不重复调用 `onOnlineClearCache`（因 `LocalBook.kt:503` 已清缓存）。
- [ ] **Step 2: 运行单测确认失败** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.book.BookRemoveCleanupTest"`，预期 FAIL。
- [ ] **Step 3: 实现 `BookRemoveCleanup.kt` 并接入移出书架路径** — 接入 `BookInfoViewModel.delBook()` 与 `BookshelfManageViewModel.deleteBook()`，并排查其他用户主动移出书架入口（不动 `notShelf` 临时清理或换源 `replace`）。
- [ ] **Step 4: 运行单测与编译验证** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.help.book.BookRemoveCleanupTest" && ./gradlew compileAppDebugKotlin`，预期 PASS。
- [ ] **Step 5: 提交** — 提交信息：`fix(cache): clear offline chapter cache when removing online books from shelf`。

### Task 4: 拦截全空与无效书源导入

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceViewModel.kt:95-115,220-295`
- Modify: `app/src/main/java/io/legado/app/ui/association/ImportBookSourceDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/io/legado/app/ui/association/ImportBookSourceFilterTest.kt`

**Interfaces:**
- Consumes: `BookSource` 实体。
- Produces: `internal data class BookSourceFilterResult(val valid: List<BookSource>, val skippedCount: Int)`、`internal fun filterValidBookSources(items: List<BookSource>): BookSourceFilterResult`、`ImportBookSourceViewModel.skippedInvalidCountLiveData: MutableLiveData<Int>`。

- [ ] **Step 1: 编写 `ImportBookSourceFilterTest.kt` 失败单测** — 断言：① 混合数组 `[合法书源, 空白URL, 仅URL无名称无规则空壳, 空对象]` 仅保留合法书源且 `skippedCount == 3`；② 仅有 URL + 名称 + `exploreUrl` 的发现源正常保留（`skippedCount == 0`）。
- [ ] **Step 2: 运行单测确认失败** — `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.association.ImportBookSourceFilterTest"`，预期 FAIL。
- [ ] **Step 3: 实现 `filterValidBookSources` 并统一接入全部导入分支** — 在 `ImportBookSourceViewModel.kt` 抽取 `appendFilteredSources(items)` 覆盖全部 4 条解析分支；解析结束后若 `allSources.isEmpty()` 抛 `NoStackTraceException("不是书源")`，若 `skippedInvalidCount > 0` 则发布到 `skippedInvalidCountLiveData`；在 `ImportBookSourceDialog.kt` 弹出「已跳过 %d 条无效/空书源」提示。
- [ ] **Step 4: 运行全量单测、编译与 4 个治理脚本** — `./gradlew testAppDebugUnitTest`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`，全部 PASS。
- [ ] **Step 5: 提交** — 提交信息：`fix(source): filter empty and invalid book sources during import`。

