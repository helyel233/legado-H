# Phase 2 阅读细节 & Phase 3.1 Rhino 兼容实施计划

> **执行说明**：按任务顺序使用 `subagent-driven-development`（推荐）或 `executing-plans` 逐项实施，以复选框（`- [ ]`）跟踪进度。

**Goal:** 清掉 `docs/fork-porting-plan.md` 剩余的 5 项待办：书内链接/脚注多级跳转返回栈、引号/反引号断行分页防留白修复、同名副本阅读状态隔离、内置浏览器文件上传支持，以及评估切换 HtmlUnit Rhino 提升现代 JS 书源兼容性。

**Architecture:** 先为每个子项抽出无 Android 依赖的纯 Kotlin 策略类/函数（`ReadJumpHistoryStack`、`ZhLayout` 断行索引修复、`BookIdentityResolver`、Rhino ES 语法回归集），用快速 JVM 单测锁死行为，再接入 `ReadBook`、`EpubReadView`、`ReadBookActivity`、`BookInfoViewModel`、`WebViewActivity` 与 `modules/rhino`。5 个任务彼此独立，每完成一项单独提交。

**Tech Stack:** Kotlin 2.3.10, Android SDK (`minSdk 21`), Jetpack Compose / XML, Room 2.7.1, Mozilla/HtmlUnit Rhino, JUnit 4 (`./gradlew testAppDebugUnitTest`).

**Spec:** `docs/fork-porting-plan.md`（Phase 2.1 / 2.3 / 2.4 / 2.5 与 Phase 3.1；Phase 2.2 `<ruby>` 已降级观察、Phase 3.2 QuickJS 已明确放弃，均不在本计划范围内）

## Global Constraints

- `minSdk 21`（`app/build.gradle:67`）为硬红线：严禁引入 Android 8 以下无法编译的 API（如无 desugar 的 `VarHandle`、`java.nio.file` 直接引用）；Task 5 若 HtmlUnit Rhino 在 `minSdk 21` 下无法通过 D8/R8，直接回退 `1.8.1`，绝不提高全应用 `minSdk`。
- Task 1–4 零新增第三方依赖；Task 5 仅允许评估替换 `modules/rhino` 的 Rhino 依赖，不引入任何原生 `.so` 库。
- Task 1 跳转返回栈仅存内存、不改 Room Schema、切书/退出自动清空；**严格只收录书内链接 / 脚注 / 文内锚点**，保持 `ReadBook.lastBookProgress`（全文搜索/进度条恢复）原样不动；UI 采用**屏幕右下角轻量可关闭悬浮芯片「返回原位置」（点回退一级、点 `×` 隐藏）+ 阅读菜单兜底**，不劫持系统返回键。
- Task 2 禁止把不分左右的 ASCII 双引号 `"` 与反引号 `` ` `` 硬塞进中文 `prePanc`/`postPanc` 禁则表，仅修复 `ZhLayout` 偏移/长度 bug 与 `TextChapterLayout` 分页边界。
- Task 3 详情页按精确 `bookUrl` 判定是否已在书架（允许同名不同源作为独立副本加入书架且进度完全隔离），仅当外部入口未传 `bookUrl` 时才按 `name+author` 兜底。
- 每个任务完成后须全部通过：`./gradlew compileAppDebugKotlin`、`./gradlew testAppDebugUnitTest` 及 4 个仓库治理脚本（`tools/check_settings_mapping.py`、`tools/check_r58_resources.py`、`tools/check_ui_component_governance.py`、`tools/check_glass_governance.py`）。

## Review Focus

1. **多级跳转栈溢出与重复压栈（Task 1）**：连续点击 25 次书内链接/脚注时，栈深必须稳定封顶 20（淘汰最旧项而非崩溃）；原地重复点击指向当前页的锚点不得压入无意义的同位置记录；切书或退出阅读页时必须清空。
2. **`ZhLayout` 词索引与字符偏移混用（Task 2）**：当段落同时包含英文多字符单词、中西文引号（`“”‘’""`）与反引号（`` ` ``）并在段尾触发 `BREAK_ONE_CHAR` / `BREAK_MORE_CHAR` 时，`lineStart` 必须严格按字符长度递增，不得截断末行字符或引发整段下推留白。
3. **同名同作者双版本隔离与搜索识别平衡（Task 3）**：书架同时存在同名同作者的本地 EPUB 与在线源（不同 `bookUrl`）时，阅读进度、书签、缓存与 `saveBook()` / `addToBookshelf()` 必须严格按 `bookUrl` 隔离，绝不互相覆盖；仅当打开无 `bookUrl` 的外部/搜索项时才允许按 `name+author` 兜底提示。
4. **`WebViewActivity` 文件选择器取消与重建防卡死（Task 4）**：用户拉起文件选择器后按返回键取消、或连续两次触发 `onShowFileChooser`、或 Activity 销毁时，必须保证旧的 `ValueCallback<Array<Uri>>` 被回调 `onReceiveValue(null)` 且置空，防止 WebView 后续点击 `<input type="file">` 永久无响应。
5. **Rhino 替换的 `minSdk 21` 与沙箱回归（Task 5）**：切换 HtmlUnit Rhino 后，不仅要跑通 ES6+ 新语法单测，还必须验证 `RhinoClassShutter` 黑白名单安全拦截单测全通过且 Release/Debug 在 `minSdk 21` 下编译无 `VarHandle` 报错；若存在硬阻断，需记录评估结论并回退保持 `1.8.1`。

## File Structure

- **Task 1（书内链接/脚注跳转返回栈）**
  - Create: `app/src/main/java/io/legado/app/model/ReadJumpHistoryStack.kt` — 有界内存栈（上限 20，记录 `chapterIndex`、`chapterPos`、`sourceTag`）。
  - Modify: `app/src/main/java/io/legado/app/model/ReadBook.kt:160-170,380-390,520-540` — 持有 `jumpHistoryStack`，在切书/重置时清空，提供 `pushJumpAnchor()` / `popJumpAnchor()`。
  - Modify: `app/src/main/java/io/legado/app/ui/book/read/epub/EpubReadView.kt:175-210`、`app/src/main/java/io/legado/app/ui/book/read/ReadBookActivity.kt` — 在 `onLinkClicked` / `onFootnoteClicked` 及文内跳转前压栈，并提供轻量「返回原位置」回退入口。
  - Test: `app/src/test/java/io/legado/app/model/ReadJumpHistoryStackTest.kt`
- **Task 2（引号/反引号断行分页防留白修复）**
  - Modify: `app/src/main/java/io/legado/app/ui/book/read/page/provider/ZhLayout.kt:115-190` — 修复 `reCheck` 回溯起点混用字符偏移与词索引、以及段尾下移字符行用词数代替字符长度的问题；核对反引号/西文引号禁则集合。
  - Modify: `app/src/main/java/io/legado/app/ui/book/read/page/provider/TextChapterLayout.kt`（核对分页余量与反引号/引号分词逻辑，仅修确认的根因）。
  - Test: `app/src/test/java/io/legado/app/ui/book/read/page/provider/ZhLayoutQuoteWrapTest.kt`
- **Task 3（同名副本阅读状态隔离）**
  - Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt:95-160,615-640,715-750` — 仅按精确 `bookUrl` 读写进度与同步 `ReadBook.book` / `AudioPlay.book`，不再把另一本同名不同 `bookUrl` 的进度覆盖过来。
  - Test: `app/src/test/java/io/legado/app/ui/book/info/BookIdentityIsolationTest.kt`
- **Task 4（内置浏览器文件上传）**
  - Modify: `app/src/main/java/io/legado/app/ui/browser/WebViewActivity.kt:95-120,460-475,540-595` — 注册 `ActivityResultContracts.StartActivityForResult`、维护 `filePathCallback`、重写 `CustomWebChromeClient.onShowFileChooser` 并在 `onDestroy` 兜底置空。
  - Test: `app/src/test/java/io/legado/app/ui/browser/WebViewFileChooserCallbackTest.kt`（验证一次性回调/重入取消防卡死纯逻辑）。
- **Task 5（评估切换 HtmlUnit Rhino）**
  - Modify: `gradle/libs.versions.toml:64-67,193`、`modules/rhino/build.gradle:38`（仅当编译与单测全绿时保留；否则保留原版本并在 `docs/fork-porting-plan.md` 写入评估结论）。
  - Test: `modules/rhino/src/test/java/com/script/rhino/RhinoCompatAndSecurityTest.kt`（验证 ES6+ 语法与 `RhinoClassShutter` 拦截）。

---

### Task 1: 书内链接 / 脚注多级跳转返回栈

**Files:**
- Create: `app/src/main/java/io/legado/app/model/ReadJumpHistoryStack.kt`
- Modify: `app/src/main/java/io/legado/app/model/ReadBook.kt:160-170,380-390,520-540`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/epub/EpubReadView.kt:175-210`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadBookActivity.kt`
- Test: `app/src/test/java/io/legado/app/model/ReadJumpHistoryStackTest.kt`

**Interfaces:**
- Consumes: `ReadBook.durChapterIndex`、`ReadBook.durChapterPos`、`ReadBook.skipToChapter(...)` / `moveTo(...)`。
- Produces:
  - `data class ReadJumpAnchor(val chapterIndex: Int, val chapterPos: Int, val label: String = "")`
  - `class ReadJumpHistoryStack(private val maxSize: Int = 20)`：`fun push(anchor: ReadJumpAnchor)`、`fun pop(): ReadJumpAnchor?`、`fun peek(): ReadJumpAnchor?`、`fun clear()`、`val size: Int`、`val isEmpty: Boolean`

- [ ] **Step 1: 编写 `ReadJumpHistoryStackTest.kt` 失败单测**

覆盖：① 连续 `push` 2 次后按 LIFO 顺序 `pop` 返回原位置；② 栈顶与新锚点 `(chapterIndex, chapterPos)` 相同时忽略重复压栈；③ 连续 `push` 25 次后 `size == 20` 且最旧的 5 条被淘汰；④ `clear()` 后为空。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.model.ReadJumpHistoryStackTest"`
Expected: FAIL（找不到 `ReadJumpHistoryStack`）。

- [ ] **Step 3: 实现 `ReadJumpHistoryStack.kt` 并接入 `ReadBook` / `EpubReadView` / `ReadBookActivity`**

- 在 `ReadBook.kt` 持有 `val jumpHistory = ReadJumpHistoryStack()`，在 `resetData()` / 切书时调用 `jumpHistory.clear()`；提供 `recordJumpOrigin(label: String)` 与 `returnToPreviousJump(): Boolean`。
- 在 `EpubReadView.kt`（`onLinkClicked` / `onFootnoteClicked`）及阅读页文内锚点跳转前调用 `ReadBook.recordJumpOrigin(...)`。
- 在 `ReadBookActivity.kt` 阅读菜单或轻量浮条提供「返回原位置」动作（仅在 `!ReadBook.jumpHistory.isEmpty` 时可见，支持连续多级返回；与现有 `lastBookProgress` 全文搜索/进度条恢复互不冲突）。

- [ ] **Step 4: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.model.ReadJumpHistoryStackTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 5: 提交**

提交信息：`feat(read): add bounded jump-history return stack for in-book links and footnotes`。

---

### Task 2: 引号 / 反引号断行与分页防大面积留白修复

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/read/page/provider/ZhLayout.kt:20-35,115-190`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/page/provider/TextChapterLayout.kt`（仅在核对后存在分页联动缺陷时修改）
- Test: `app/src/test/java/io/legado/app/ui/book/read/page/provider/ZhLayoutQuoteWrapTest.kt`

**Interfaces:**
- Consumes: `ZhLayout` 现有构造签名（保持不变）。
- Produces: 抽取可纯 JVM 单测的 `internal fun computeZhLineBreaks(words: List<String>, widths: List<Float>, width: Int, cnCharWidth: Float, indentSize: Int): ZhLineBreakResult`（含 `lineStart: IntArray`、`lineWidth: FloatArray`、`lineCount: Int`），由 `ZhLayout.init` 直接调用。

- [ ] **Step 1: 编写 `ZhLayoutQuoteWrapTest.kt` 失败单测**

构造 3 个回归场景：① 含英文多字符词 + 中文引号 `“...”` 在行尾触发 `reCheck` 回溯（验证不再把字符偏移当作词下标导致死循环或提前整段换页）；② 段尾最后一个词为多字符英文词或反引号片段且触发 `BREAK_ONE_CHAR` / `BREAK_MORE_CHAR`（断言最终 `lineStart[lineCount]` 精确等于整段字符总长度，不丢字不截断）；③ 连续中西文引号与反引号混排，断言无空行且所有行宽 `<= width`（压缩标点容差内）。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.read.page.provider.ZhLayoutQuoteWrapTest"`
Expected: FAIL。

- [ ] **Step 3: 抽取 `computeZhLineBreaks` 并修复 `ZhLayout.kt` 索引与段尾字符长度计算**

- 单独跟踪当前行起始词下标 `lineStartWordIndex`（不再用字符偏移 `getLineStart(line)` 当词下标）。
- 段尾 `breakLine && breakCharCnt > 0` 分支使用精确字符长度（`length + s.length`）写入 `lineStart[line + 1]`，不再用词数 `breakCharCnt` 冒充字符数。
- 核对 `TextChapterLayout.kt` 中反引号 `` ` `` 与西文引号 `"` 在分词与分页高度累加时是否存在异常提前翻页，若有则一并修复并加测。

- [ ] **Step 4: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.read.page.provider.ZhLayoutQuoteWrapTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 5: 提交**

提交信息：`fix(read): fix ZhLayout word-index offset mismatch and quote/backtick wrap gaps`。

---

### Task 3: 同名副本阅读状态隔离

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt:95-165,615-645,715-755`
- Test: `app/src/test/java/io/legado/app/ui/book/info/BookIdentityIsolationTest.kt`

**Interfaces:**
- Consumes: `Book` 实体（主键 `bookUrl`）。
- Produces:
  - `internal fun isSameBookIdentity(a: Book?, b: Book?): Boolean`（严格比较 `bookUrl.isNotBlank() && a.bookUrl == b.bookUrl`）
  - `internal fun shouldCopyExistingProgress(target: Book, existingByUrl: Book?): Boolean`（仅当同 `bookUrl` 命中时才复用进度，绝不跨不同 `bookUrl` 复制）

- [ ] **Step 1: 编写 `BookIdentityIsolationTest.kt` 失败单测**

断言：① 两本同名同作者但 `bookUrl` 不同的书（本地 EPUB vs 在线源），`isSameBookIdentity` 为 `false`，`shouldCopyExistingProgress` 为 `false`；② 同 `bookUrl` 的书返回 `true`。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.info.BookIdentityIsolationTest"`
Expected: FAIL。

- [ ] **Step 3: 修正 `BookInfoViewModel.kt` 的同名串写路径**

- 在 `saveBook()`（L623）与 `addToBookshelf()`（L725）：将 `appDb.bookDao.getBook(book.name, book.author)` 改为按 `appDb.bookDao.getBook(book.bookUrl)` 查同 `bookUrl` 记录，不再把另一本同名不同源的章节进度覆盖到当前副本；同步 `ReadBook.book` / `ReadManga.book` / `AudioPlay.book` / `VideoPlay.book` 时用 `isSameBookIdentity`（按 `bookUrl`）替代 `isSameNameAuthor`。
- 在 `resolveShelfBook()`（L148-156）：当 `candidate.bookUrl` 非空且明确属于本地书或不同源时，优先精确匹配 `bookUrl`，避免打开同名副本详情页时被静默重定向到另一本书。

- [ ] **Step 4: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.book.info.BookIdentityIsolationTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 5: 提交**

提交信息：`fix(book): isolate reading progress and state by bookUrl for duplicate-title books`。

---

### Task 4: 内置浏览器补齐文件上传（`onShowFileChooser`）

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/browser/WebViewActivity.kt:95-120,460-475,540-595`
- Test: `app/src/test/java/io/legado/app/ui/browser/WebViewFileChooserCallbackTest.kt`

**Interfaces:**
- Consumes: `ActivityResultContracts.StartActivityForResult`、`WebChromeClient.FileChooserParams`。
- Produces:
  - `internal class PendingFileChooserCallback<T>`：`fun replace(callback: (T?) -> Unit)`（若已有挂起回调，先对其回调 `null` 再替换）、`fun deliver(value: T?)`（投递一次并置空）、`fun cancel()`（回调 `null` 并置空）。

- [ ] **Step 1: 编写 `WebViewFileChooserCallbackTest.kt` 失败单测**

覆盖：① `deliver(value)` 只触发一次回调，二次 `deliver` 或 `cancel` 为空操作；② 在未 `deliver` 前调用 `replace(newCb)` 会先自动给旧回调传 `null`；③ `cancel()` 触发 `null` 并清空。

- [ ] **Step 2: 运行单测确认失败**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.browser.WebViewFileChooserCallbackTest"`
Expected: FAIL。

- [ ] **Step 3: 在 `WebViewActivity.kt` 接入 `PendingFileChooserCallback` 与 `onShowFileChooser`**

- 注册 `registerForActivityResult(ActivityResultContracts.StartActivityForResult())`：解析 `WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)` 并调 `pendingFileChooser.deliver(uris)`。
- 在 `CustomWebChromeClient` 重写 `onShowFileChooser(webView, filePathCallback, fileChooserParams)`：调用 `pendingFileChooser.replace { filePathCallback?.onReceiveValue(it) }`，使用 `fileChooserParams?.createIntent()` 启动选择器（若 `ActivityNotFoundException` 或异常则立即 `pendingFileChooser.cancel()` 并返回 `false`）。
- 在 `onDestroy()` 中调用 `pendingFileChooser.cancel()`。

- [ ] **Step 4: 运行单测与编译验证**

Run: `./gradlew testAppDebugUnitTest --tests "io.legado.app.ui.browser.WebViewFileChooserCallbackTest" && ./gradlew compileAppDebugKotlin`
Expected: PASS。

- [ ] **Step 5: 提交**

提交信息：`feat(browser): support file upload via onShowFileChooser in WebViewActivity`。

---

### Task 5: 评估切换 HtmlUnit Rhino（Phase 3.1）

**Files:**
- Modify: `gradle/libs.versions.toml:64-67,193`、`modules/rhino/build.gradle:38`（评估通过才保留）
- Test: `modules/rhino/src/test/java/com/script/rhino/RhinoCompatAndSecurityTest.kt`

**Interfaces:**
- Consumes: `com.script.rhino.RhinoScriptEngine`、`com.script.rhino.RhinoClassShutter`。
- Produces: 现代 ES 语法兼容 + 沙箱拦截 JVM 回归单测集（无论是否替换依赖，该单测集均保留）。

- [ ] **Step 1: 先编写 `RhinoCompatAndSecurityTest.kt` 基线回归单测**

覆盖：① 现代 JS 语法（可选链 `?.`、空值合并 `??`、`let`/`const`、箭头函数、模板字符串、`Array.prototype.flat` / `Object.fromEntries`）；② `RhinoClassShutter` 拦截 `java.lang.Runtime`、`java.io.File`、`io.legado.app.help.config.AppConfig`，同时放行 `io.legado.app.data.entities.BookSource` 与 `java.io.ByteArrayOutputStream`。

- [ ] **Step 2: 运行基线单测记录 `rhino 1.8.1` 现状**

Run: `./gradlew :modules:rhino:testDebugUnitTest`
Expected: 记录当前 `1.8.1` 的通过/失败语法项作为对照。

- [ ] **Step 3: 评估替换 HtmlUnit Rhino 并在 `minSdk 21` 下验证构建**

- 将 `libs.versions.toml` 的 `mozilla-rhino` 替换为 HtmlUnit 维护的最新 Android 兼容版（如 `org.htmlunit:htmlunit-rhino` 或 `org.mozilla:rhino` 兼容构建，确认 Maven Central 可解析且无 `VarHandle` D8/R8 报错）。
- 执行 `./gradlew :modules:rhino:testDebugUnitTest`、`./gradlew compileAppDebugKotlin`、`./gradlew testAppDebugUnitTest` 与 `assembleAppDebug`（检查 D8 desugaring 是否在 `minSdk 21` 下报 `VarHandle.compareAndExchange`）。
- **门禁决策**：若全部通过则保留替换；若 `minSdk 21` 仍有字节码/R8 阻断，立即回退 `libs.versions.toml` 保持 `1.8.1`，把实测报错与结论写入 `docs/fork-porting-plan.md` Phase 3.1，仅保留 Step 1 的安全+语法单测。

- [ ] **Step 4: 运行全量单测与 4 个治理脚本并提交**

Run: `./gradlew testAppDebugUnitTest`、`./gradlew compileAppDebugKotlin` 及 4 个 `python3 tools/check_*.py`。
Expected: 全部 PASS。提交信息：`chore(rhino): evaluate HtmlUnit Rhino upgrade and add syntax/sandbox regression tests`（或 `feat(rhino): switch to HtmlUnit Rhino for modern JS book-source compatibility`）。
