# TextFile 大文件分章性能优化（方案一）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 先用现有实现留一份可核对的目录快照和优化前耗时，再在不引入 Rust/NDK、不改动冻结文件的前提下，消除 `TextFile` 大 TXT 分章热循环中的重复编码/字符串分配，修掉长章拆分的 `bis.skip` 调用，最后用同一份输入复测。目录的输出语义以基线快照为准，不以源码长什么样为准。

**Architecture:** 新增零 Android 依赖的 `TxtByteCounter`：UTF-8 手算字节数，UTF-16LE/BE O(1)，其余字符集复用配置了替换策略的 `CharsetEncoder`/`CharsetDecoder` 和固定小缓冲。`TextFile.analyze` 的字节偏移改用它，去掉每章 `substring` + `toByteArray`；无规则分章不再为取字数建临时 `String`；首块最多解码一次；`bis.skip(fileStart)` 改用文件里已有的 `InputStream.skipFully`。

**Tech Stack:** Kotlin / Android，JUnit4；基线快照测试用 Robolectric（`Application::class`、`Config.NONE`），不触发 `appDb`/Room。

**Baseline:** `606822556`（H.3.10.11）。提交时**严禁 `git add -A` / `git add .`**，每条任务只暂存本条任务 `Files:` 列出的文件。

## 范围

做：`TxtByteCounter`、`TextFile` 内上述三处等价改写、目录快照测试、实际耗时探针、前后同机测量。

不做：Rust/NDK、新依赖、改分章规则/章节边界/字数格式/DB 缓存策略、改 `getContent` 缓存或 `getWordCount`、做 UI 进度提示、重构 `TextFile` 成新架构。编码检测、JS 目录规则和 Rhino 本身也不在优化范围。

## Global Constraints

- 编译：`./gradlew :app:compileAppDebugKotlin --offline`（flavor `app`）。
- 收尾门禁：`tools/check_settings_mapping.py`、`check_r58_resources.py`、`check_work_ledger.py`、`check_glass_governance.py`、`check_night_key_pairs.py`、`check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json`、`check_ui_component_governance.py`、`check_compose_theme_coverage.py`、`check_file_size.py`，以及全量 `:app:testAppDebugUnitTest --offline`（末轮必报 `tests / failures / errors / skipped` 原始数字）。
- **冻结红线**：严禁修改 `Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
- **行数**：`TextFile.kt` 当前 769 行、`UiPerfMetrics.kt` 279 行；新 `TxtByteCounter.kt` 控制在 120 行以内，不因此拆 `TextFile`。
- **纯 JVM**：`TxtByteCounter.kt` 不得 import `android.*`、`AppConfig` 或 `Context`。
- **定位纪律**：引用位置写「文件名 + 符号名」，行号只作实测附注；写计划或评审意见前用 `grep -n` 复核。
- **测试分工**：遵循 `docs/harness-test-contract.md`；开工前在 `docs/agent-work-ledger.md` 登记 `TXT-TOC-W1..W4`，收尾填实际 commit 并跑 `python3 tools/check_work_ledger.py`。不写测试作者给自己验收的「通过」。

## Review Focus

1. **结果等价，不是「看起来等价」**：先有基线实现产出的行为快照，后有优化。`TxtByteCounter` 的两个方法必须逐项等于 JDK/Kotlin 标准库结果，不能只用自己算另一遍当 expected。
2. **字符边界和编码状态**：UTF-8 的 Emoji、孤立代理对；GBK/GB18030 不可映射字符；UTF-16LE/BE；带 BOM 的 `UTF_16`；切片从多字节字符中间开始或结束；非法 UTF-8 字节；同一 counter 连续调用（先坏后好）后状态不串。旧代码对子串/切片单独编码或解码，counter 也必须独立对待每次调用。
3. **`TextFile.analyze` 的两种长度不能混**：`chapterContentLength` 是 UTF-16 char 数（`chapterStart - seekPos`），用于字数和 `seekPos`；`chapterLength` 是同一段的字节数，用于 `start/end`。序章简介仍受 600 字截断；卷标记仍由「两个标题之间是否全空白」决定；空标题 JS 分支的 `continue` 不能顺手改变 `seekPos`。
4. **无规则分章与长章拆分**：无规则 `charCount` 必须等于 `String(bytes, offset, length, charset).length`；长章递归 `analyze(fileStart, fileEnd)` 不得再用 `bis.skip(fileStart)`，改用现有 `skipFully`；普通 FileInputStream 往往一次跳满，所以另用「每次只跳 1 字节/偶尔跳 0」的流测 helper，不能把这个 bug 的验证交给大文件快照碰运气。
5. **首块只解码一次，但分支不丢**：`book.charset == null && book.tocUrl` 非空时仍要检查替换符并回调 `onCharsetSuspect`；`book.charset` 已有但 `tocUrl` 空时仍要选规则。首块复用写错会静默改掉自动选规则的结果。这个分支靠快照 + Read diff 看，不再用读源码字符串的假测试。
6. **实测裁决**：没有同机前后基线数据的「优化」不合入。允许先在本地完成 Task 1–3 代码与全量单测，到 Task 4 连真机时切优化前/后两个 commit 在同一台机连测 3 轮冷启对比；如果后测没有稳定的实际收益，只保留 `skipFully` 与快照测试，回退主要改写。不要拿 JVM 合成 benchmark 替代 Android 结果，也不要先写「预计快 3 倍」。

---

### Task 1: 先把行为和时间基线钉住

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/UiPerfMetrics.kt`
- Modify: `app/src/main/java/io/legado/app/model/localBook/TextFile.kt`
- Create: `app/src/test/java/io/legado/app/model/localBook/TextFileTocGoldenTest.kt`
- Create: `app/src/test/resources/txt-toc-golden/*`（只有基线生成的期望文本）
- Modify: `app/src/test/java/io/legado/app/help/UiPerfMetricsTest.kt`（只补新指标的可见性/记录验证）

**Interfaces:**
- `UiPerfMetrics.METRIC_TXT_TOC_PARSE = "txt_toc_parse_ms"`。
- `TextFile.getChapterList` 外层用 `SystemClock.elapsedRealtime()` 计时，在 `finally` 里调现成的 `UiPerfMetrics.record(METRIC_TXT_TOC_PARSE, elapsed, tag = "${charset.name()}|${fileSize / 1024}KB|${tocSize}ch")`，覆盖文件读取、规则选择、`analyze` 和 `getWordCount`；异常路径也记录耗时（此时 `tocSize = 0`）。进入函数时先用现有的 `LocalBook.getBookSize(book)` 取一次 `fileSize`（它只读文件元数据，已有异常兜底；失败为 0），后面 `analyze` 复用这个值，不再调用第二次。不得为打点新增一次文件内容读取。
- 日志格式沿用现有 `txt_toc_parse_ms=<ms> (<tag>)`。查看日志前须打开 `PreferKey.recordLog`；两轮测量都打开。

- [ ] **Step 1: 先接计时探针，不改算法**

  在 `UiPerfMetrics` 加常量（紧跟现有 `METRIC_*` 组），在 `TextFile.getChapterList` 最外层用 `try / finally` + `UiPerfMetrics.record(...)` 打点（不改 `UiPerfMetrics` 公开 API）。不要重复包内部 `analyze`，不要统计 `getContent`。在 `UiPerfMetricsTest` 补新常量及 `record` 保留 `tag` 的验证；不要断言源码包含某字符串。

- [ ] **Step 2: 写目录快照测试（零 Room 依赖）+ 公开入口烟测**

  将 `TextFile.analyze(rr: List<String>, fileSize: Long, onProgress: ((Int) -> Unit)?)` 改为 `internal`（不改变实现与签名），在 `TextFileTocGoldenTest` 里用 `@RunWith(RobolectricTestRunner::class)`、`@Config(sdk = [28], application = Application::class, manifest = Config.NONE)`，并在 `@Before` 调 `RuntimeEnvironment.getApplication().injectAsAppCtx()`，`TextFile.clear()` 在用例前后都调。7 组 Golden 直接调 `TextFile(book).analyze(...)`（纯文件流，零 `appDb` / Room 依赖，避免 119 版本 Room 全局 `lazy` 单例在 Robolectric 下跨类污染）；另补 1 个轻量 Robolectric 烟测直接调 `TextFile.getChapterList`（传入显式 `book.tocUrl` 且 `@Before` 置 `AppConfig.tocCountWords = false` 以绕开 `appDb`，验证公开入口与 `UiPerfMetrics` 埋点）。不要反射私有方法，也不要复制算法到测试。

  每个用例固定文件字节（由测试代码确定性生成，写临时文件）、规则、`Book` 设置，快照以下公开结果；用统一序列化格式保存资源，字段顺序固定，标题里不放分隔符：

  - `book.intro`、`book.wordCount`；
  - `toc` 中每项的 `title / start / end / wordCount / isVolume`；
  - 额外对至少第一章和最后一章调 `TextFile.getContent(book, chapter)`，断言返回内容含预期标题/正文，不只比偏移数字。

  用例至少覆盖：

  | 用例 | 必须构造的东西 | 能抓的回归 |
  |---|---|---|
  | `regex-utf8` | 自定义标题规则；有前言（超过 600 字），章节含 CJK + Emoji、CRLF/LF；有一个正文全空白的卷标题，紧跟正常章 | 简介截断、空章/卷标记、char 与 byte 长度混用、代理对偏移 |
  | `regex-gbk` | GBK 编码的 CJK 长正文；同规则；含 GBK 不可映射字符（如 Emoji，按现有编码结果入文件） | 非 UTF-8 偏移、替换字节 |
  | `regex-gb18030` | GB18030 编码 CJK + 四字节字符 | 四字节序列、编码器循环 |
  | `regex-utf8-bom` | UTF-8 BOM 开头，后面有正常章节 | BOM 后 3 字节偏移与 `skipFully` |
  | `regex-long` | 单章正文超过 `maxLengthWithToc`(102400) 字节且 `book.getSplitLongChapter()` 为真；标题后留一个换行供无规则拆分命中 | 长章递归、续章标题/偏移、`bis.skip` 调用点 |
  | `ruleless` | 没有匹配规则，正文 > 2 × `maxLengthWithNoToc`(10240) 字节；中文无空格行尾测试 | 无规则 `String.length` 等价的 `charCount`、跨块拼接、结尾短章并入上一章 |
  | `ruleless-empty-tail` | 同上但最后剩余 <= 100 字节（走并入上一章分支） | 结尾字数累加、offset 不减 |

  BOM 用例覆盖 `regex` 路径；规则匹配使用现有语法，不引入 JS replacement 或 Rhino。JS replacement 不改其输入/输出，不做无谓的跨引擎测试。

- [ ] **Step 3: 由未优化实现生成快照并人工看一遍**

  先把当前实现的序列化结果打印出来，人工核对前言/卷/长章/无规则四类至少各一处 `start <= end`、能从文件对应字节解出正文，再把结果存入 `app/src/test/resources/txt-toc-golden/`。**第一步生成可以在优化前提交；之后优化任务只允许测试通过，不允许重写 golden 让它变绿。** 若确需改预期，单开变更说明为什么旧行为本身是 bug，由人确认，不能混在性能优化里。

- [ ] **Step 4: 加探针接线测试并跑基线单测**

  在公开入口烟测中先记录调用前的 `beforeCount = UiPerfMetrics.snapshot(UiPerfMetrics.METRIC_TXT_TOC_PARSE)?.count ?: 0L`（不新增 `UiPerfMetrics.clear()`），调一次 `getChapterList` 后断言 `snapshot.count == beforeCount + 1`、`lastTag` 包含编码名、`KB` 与 `ch`；执行时长只要求非负，不把毫秒数写死。

  跑：

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*TextFileTocGoldenTest' --tests '*UiPerfMetricsTest'
  ```

  全部通过后记录这次未优化代码的 commit（`TXT-TOC-W1`），写进台账。此时只加了可观察性，**先别宣称有收益**。

- [ ] **Step 5: 定义真机基线采样规格（软序，不阻塞 Task 2/3 开发）**

  真机实测可在本步直接采，也可先完成 Task 2/3 代码与全量单测，到 Task 4 连真机时切 `TXT-TOC-W1`（优化前）与 `TXT-TOC-W3`（优化后）两个 commit 在同一台机连跑对比。统一使用同一台真机、同一 APK 构建类型（同一 debug/release）、同一份文件、同样飞行模式与冷启动流程。文件由同一个脚本生成并记录实际字节数，固定三类压测样本（另可按需补 1 本真实长篇 TXT 小说做验收）：

  1. `toc-utf8`：约 30 MiB，UTF-8，约 3 万个可被一条自定义规则命中的短章（用于放大每章正则与编码开销）；
  2. `toc-gbk`：约 30 MiB，GBK，同样标题结构；
  3. `ruleless-utf8`：约 20 MiB，无标题规则命中，超过无规则块大小。

  清应用数据/每次重新导入同文件，打开书籍触发分章，打开 `PreferKey.recordLog` 后 `adb logcat -s UiPerfMetrics:*` 抓 `txt_toc_parse_ms=<n>ms (<charset>|<KB>|<ch>)`。每类冷启动重复 3 次，记录中位数、**保留 3 个原始样本和日志**、设备型号/系统、文件字节数、debug/release、基线 commit。不只记最好的一次；没有前后两组数字不合入优化提交。若换设备/系统负载明显变化，作废重采并写明。

---

### Task 2: 新增纯 JVM 字节/字数计算器 `TxtByteCounter`

**Files:**
- Create: `app/src/main/java/io/legado/app/model/localBook/TxtByteCounter.kt`
- Create: `app/src/test/java/io/legado/app/model/localBook/TxtByteCounterTest.kt`
- Create: `app/src/test/java/io/legado/app/model/localBook/TxtRangeBlankTest.kt`

**Interfaces:**
- Consumes: JDK `Charset`、`CharsetEncoder`、`CharsetDecoder`、`CharBuffer`、`ByteBuffer`、`CodingErrorAction`。
- Produces:

```kotlin
package io.legado.app.model.localBook

import java.nio.charset.Charset

internal class TxtByteCounter(private val charset: Charset) {
    /** 等于 source.subSequence(start, end).toString().toByteArray(charset).size */
    fun byteLength(source: CharSequence, start: Int = 0, end: Int = source.length): Long
    /** 等于 String(bytes, offset, length, charset).length */
    fun charCount(bytes: ByteArray, offset: Int, length: Int): Int
}

/** 等于 source.subSequence(start, end).isBlank()，但不建 substring */
internal fun CharSequence.isRangeBlank(start: Int, end: Int): Boolean
```

- [ ] **Step 1: 先写会红的测试**

  `TxtByteCounterTest` 的 expected 一律从标准库现算，不手填可能跟着实现一起错的数字：

  ```kotlin
  @Test
  fun `byteLength equals toByteArray for every supported charset and every slice`() {
      val text = ("第一章 凡人修仙传\r\n" +
          "　　韩立抬头望天。1234567890\n" +
          "Latin éàü 🚀📚🔥 " +
          "孤立高代理\uD83D尾随孤立低代理\uDE00测试\n").repeat(300)
      val charsets = listOf(
          Charsets.UTF_8, Charset.forName("GBK"), Charset.forName("GB18030"),
          Charsets.UTF_16LE, Charsets.UTF_16BE, Charsets.UTF_16
      )
      for (cs in charsets) {
          val counter = TxtByteCounter(cs)
          val cuts = listOf(0 to 0, 0 to text.length, 13 to 29, 1 to text.length - 2)
          for ((start, end) in cuts) {
              val expected = text.substring(start, end).toByteArray(cs).size.toLong()
              assertEquals("${cs.name()} [$start,$end)", expected, counter.byteLength(text, start, end))
          }
      }
  }

  @Test
  fun `charCount equals String decoding for malformed bytes and odd slices`() {
      val text = "第一卷 青牛镇\n　　山村少年走出大山。\n".repeat(400)
      for (cs in listOf(Charsets.UTF_8, Charset.forName("GBK"), Charsets.UTF_16LE, Charsets.UTF_16)) {
          val bytes = text.toByteArray(cs)
          val counter = TxtByteCounter(cs)
          val cuts = listOf(0 to bytes.size, 1 to bytes.size - 1, 16 to bytes.size - 32, 2 to 3)
          for ((offset, length) in cuts) {
              assertEquals(
                  "${cs.name()} [$offset,$length)",
                  String(bytes, offset, length, cs).length,
                  counter.charCount(bytes, offset, length)
              )
          }
      }
      val bad = byteArrayOf(0x41, 0xFF.toByte(), 0xFE.toByte(), 0x42, 0xE4.toByte(), 0xB8.toByte())
      val utf8 = TxtByteCounter(Charsets.UTF_8)
      assertEquals(String(bad, Charsets.UTF_8).length, utf8.charCount(bad, 0, bad.size))
  }

  @Test
  fun `reusing one counter after bad input and long input does not leak decoder or encoder state`() {
      for (cs in listOf(Charsets.UTF_8, Charset.forName("GB18030"), Charsets.UTF_16)) {
          val counter = TxtByteCounter(cs)
          val bad = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xD8.toByte())
          counter.charCount(bad, 0, bad.size)
          val badText = "坏的孤立代理\uD83D，后面还有正文"
          assertEquals(badText.toByteArray(cs).size.toLong(), counter.byteLength(badText))
          val good = "正常中文，abc 🚀".repeat(80)
          val bytes = good.toByteArray(cs)
          assertEquals(good.toByteArray(cs).size.toLong(), counter.byteLength(good))
          assertEquals(String(bytes, cs).length, counter.charCount(bytes, 0, bytes.size))
      }
  }
  ```

  另外用 `repeat(70000)` 的真实字符/字节覆盖缓冲循环，长度应大于 4 KiB；`UTF_16` 整串 expected 要包含标准库输出，别为了过测试跳过 BOM。`TxtRangeBlankTest` 用 `substring(start,end).isBlank()` 当 expected，覆盖空区间、`\t\r\n\u3000`、NBSP/`\u202F` 等 `Char.isWhitespace` 边界、CJK 非空白、孤立代理；不要手写布尔真值表。

- [ ] **Step 2: 跑测试确认失败**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*TxtByteCounterTest' --tests '*TxtRangeBlankTest'
  ```

  未建实现时应因找不到 `TxtByteCounter`/`isRangeBlank` 失败。保留失败输出摘要；不要先写空实现再假报红。

- [ ] **Step 3: 最小实现**

  - 构造时保留一个 encoder/decoder，**每次 `byteLength`/`charCount` 入口都 `reset()`**；`onMalformedInput(CodingErrorAction.REPLACE)` 和 `onUnmappableCharacter(CodingErrorAction.REPLACE)` 显式设置，并与 `String.toByteArray`/`String(...)` 的替换行为比对（有差异以标准库结果为准，不用自造的 `?` 常量）。
  - `byteLength` 的 UTF-16LE/BE 走 `(end-start).toLong()*2`；UTF-8 手扫：`code < 0x80` 计 1、`code < 0x800` 计 2、正常 `high surrogate + low surrogate` 计 4 并跳 2、其余 BMP 字符计 3；遇到孤立代理对整个区间回退到标准 encoder 路径。GBK、GB18030、`UTF_16` 及其它字符集走 encoder。不要给未知字符集设白名单。
  - encoder 循环每次写满固定 4 KiB `ByteBuffer` 就要读掉，不能假定一次 `encode` 吃掉全部输入；循环到 `underflow` 后 `flush()`，同样排空到 `underflow`。返回累计字节数。
  - `charCount` 用固定 `CharBuffer` 消化 decoder 输出，只累加 `.remaining()` 并清空，不 `toString()`；处理 `over/underflow` 直到 `flush()` 完成。UTF-16 奇数长度、BOM、非法字节结果都必须等于 `String(bytes, offset, length, charset)`。
  - `isRangeBlank` 用 `for (i in start until end)` 调 `this[i].isWhitespace()`（Kotlin 的这个判断才与 `String.isBlank()` 一致）；空区间返回 true。
  - 不缓存上次前缀、不把 encoder 状态跨调用留到下一次；不提供线程安全承诺（`TextFile` 串行持有），KDoc 写「同一实例不线程安全」即可。不新增依赖。

- [ ] **Step 4: 跑绿并做一次自对照**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline --tests '*TxtByteCounterTest' --tests '*TxtRangeBlankTest'
  ```

  须全绿。如果 `String(bytes, offset, length, charset).length` 在某个 charset 上与 decoder 计法不同，修 counter，不改 expected；无法在不增加大量代码的情况下等价，就在 Task 3 不接这个字符集并写清原因，**不能接上了再靠 golden 忽略**。

---

### Task 3: 把 `TextFile` 热路径换成等价写法

**Files:**
- Modify: `app/src/main/java/io/legado/app/model/localBook/TextFile.kt`
- Create: `app/src/test/java/io/legado/app/model/localBook/TextFileSkipFullyTest.kt`

**Interfaces:**
- Consumes: Task 2 的 `TxtByteCounter`、`isRangeBlank`；`TextFile.kt` 末尾已有 `private fun InputStream.skipFully(count: Long)`（`getContent` 已在用）。
- Produces: 公开的 `TextFile.getChapterList` 输出不变；无新 public API。

- [ ] **Step 1: 复用首块解码结果**

  在 `getChapterList` 的 `LocalBook.getBookInputStream(book).use` 里，编码检测成功后只建一次 `blockContent = String(buffer, 0, length, charset)`。替换符检查的 `sample` 与选规则的 `getTocRule(blockContent)` 都用这一份。明确保留两个容易漏的路径：

  - `book.charset == null`（或文件变化）且 `book.tocUrl` **非空**：仍要解码一次做 `onCharsetSuspect` 检查，只是不选规则；
  - `book.charset` 已设置且 `book.tocUrl` **空白**：仍要解码一次选规则。

  不改 `EncodingDetect.getEncode` 的输入（仍是同一份前 512000 字节），不改检测成功后写 `book.charset` 的先后。

- [ ] **Step 2: 正则目录只算、不整段建 `chapterContent`**

  在正则 `analyze(rr, fileSize, onProgress)` 里建一次 `val byteCounter = TxtByteCounter(charset)`。对每个匹配：

  - `chapterContentLength = chapterStart - seekPos`（char 数，直接相减；不为了 `.length` 创建子串）；
  - `chapterLength = byteCounter.byteLength(blockContent, seekPos, chapterStart)`（字节数）；
  - `titleLength = byteCounter.byteLength(blockContent, matcher.start(), matcher.end())`（直接按区间算，不额外分配 `matcher.group()`，也不改变 `title` / `replacement` 的实参）；
  - 所有 `chapterContent.isBlank()` 改成 `blockContent.isRangeBlank(seekPos, chapterStart)`；
  - 只有序章分支里**确实非空白**、要把内容写进 `book.intro` 时才 `val intro = blockContent.substring(seekPos, chapterStart)`，保持 600 字/非空 title 的原判断。正常章节不再建整段正文 String；
  - 每个 `continue` 保持原位；循环末尾推进 `seekPos += chapterContentLength + (matcher.end() - matcher.start())`，不要顺手挪到 `continue` 前面。`matcher.group()`、`replacement(...)` 的入参和 `lastVolumeTitle` 行为不动。

- [ ] **Step 3: 无规则分章只算字数，并修补长章跳过**

  - 在无规则 `analyze(fileStart, fileEnd, fileSize, onProgress)` 里同样建一次 `byteCounter`；
  - 每块 `String(buffer, chapterOffset, end - chapterOffset, charset)` 只用于取 `.length` 的，改为 `byteCounter.charCount(buffer, chapterOffset, end - chapterOffset)`；循环末尾 `String(buffer, 0, bufferStart, charset)` 只用于字数，也改 `charCount(buffer, 0, bufferStart)`；章节 `title` 的 `StringUtils.wordCountFormat(...)` 入参保持 Int；
  - `bis.skip(fileStart)` 改为项目已有的 `bis.skipFully(fileStart)`（`TextFile.kt` 末尾同文件 helper），不要复制第二份实现。EOF 时 `skipFully` 的既有语义保持不变。

- [ ] **Step 4: 补 `skipFully` 的失败流测试并改可见性**

  把现有 `private fun InputStream.skipFully` 改为 `internal`（只为测试，不换实现），新建 `TextFileSkipFullyTest`，喂一个 `InputStream`：`skip(n)` 每次最多返回 1（并且每隔几次返回 0），`read()` 逐字节推进；断言跳 N 字节后下一次 `read()` 返回的是第 N 个字节，且跳过超过 EOF 不抛异常/不越界。这个测试在改调用点前后都应绿，它证明 helper 可信；调用点是否替换由 diff 和 `regex-long` 快照一起核对。

  将「`skipFully` 可见性 + helper 单测 + 长章调用点替换」单独提交，不带入 Step 1–3 的目录解析改写。这样 Task 4 决定回退性能改写时，可以只回退优化提交，留下这个独立的偏移修复。

- [ ] **Step 5: 跑行为测试与编译**

  ```bash
  ./gradlew :app:testAppDebugUnitTest --offline \
    --tests '*TxtByteCounterTest' --tests '*TxtRangeBlankTest' \
    --tests '*TextFileTocGoldenTest' --tests '*TextFileSkipFullyTest'
  ./gradlew :app:compileAppDebugKotlin --offline
  ```

  golden 必须一个字段都不变（只有确认为 bug 且有单独说明/批准才可改 expected）。同时检查 `TextFile` 里不再有 `bis.skip(fileStart)`、`chapterContent = blockContent.substring(` 的整章创建（序章 `intro` 保留）、以及无规则 `String(...)` 仅用于要输出的标题/正文之外不再存在。**这些是人工 diff 检查，不再写成读取源文件字符串的单元测试。**

---

### Task 4: 同机复测、裁决是否合入、收尾

**Files:**
- No production edits（除非测试暴露回归，回到对应 task 修）。
- Modify: `docs/agent-work-ledger.md`

- [ ] **Step 1: 同机连采基线与后测（按 Task 1 Step 5 规格）**

  若 Task 1 Step 5 尚未采集基线，先在 `TXT-TOC-W1` commit 编包采集 3 类样本各 3 次冷启，再切到 Task 3 最终 commit 同机编包连采后测（另可补 1 本真实长篇 TXT 验收），保留原始样本、中位数和日志。设备、构建类型、文件和采样步骤前后完全一致；若设备/系统负载明显变化，同流程重采，不做跨设备比较。

- [ ] **Step 2: 再做全套测试和静态门禁**

  ```bash
  ./gradlew :app:compileAppDebugKotlin --offline
  ./gradlew :app:testAppDebugUnitTest --offline
  python3 tools/check_settings_mapping.py
  python3 tools/check_r58_resources.py
  python3 tools/check_work_ledger.py
  python3 tools/check_glass_governance.py
  python3 tools/check_night_key_pairs.py
  python3 tools/check_ui_layout_tokens.py --baseline tools/ui_layout_baseline.json
  python3 tools/check_ui_component_governance.py
  python3 tools/check_compose_theme_coverage.py
  python3 tools/check_file_size.py
  ```

  末轮全量单测报原始 `tests/failures/errors/skipped`；改动的任何静态门禁红了先修，不能跳过。

- [ ] **Step 3: 按实测裁决，不按口号合并**

  - **行为**：golden 全部通过且 expected 未为优化改过；counter/blank/skip 单测、编译和门禁通过。
  - **性能**：把 Task 1 前基线与 Task 3 后测的三类中位数并排列出，并写清设备、文件大小、次数、构建/commit。只有中位数**稳定下降且日志中的收益不是一次偶然**，才把主要改写合入。没有稳定收益（波动范围内）时，回退 Task 2 的计数器/空白判断和 Task 3 Step 1–3 的优化提交，不留下没人用的 counter；保留 Task 1 的快照/计时代码，以及 Task 3 Step 4 单独提交的 `skipFully` 修复。不追着加微优化。收益明显与否以实测数字为准，不设先验的「必须快 30%」门槛。
  - **不测项**：没有 ANR/卡顿日志采样就写「未采」，不把 JVM 单测耗时冒充真机分章耗时；本轮不做基准以外设备的宣称。

- [ ] **Step 4: 更新台账与提交**

  在 `docs/agent-work-ledger.md` 建/更新 `TXT-TOC-W1..W4`：Task 1 产物写快照测试+基线 commit，Task 2 写 counter 单测 commit，Task 3 写目录解析优化 commit 和独立的 `skipFully` 修复 commit，Task 4 填实测表、最终状态和 commit。每个代码 commit 只暂存对应 task `Files:`（或上述独立修复）中实际改动，提交后跑 `python3 tools/check_work_ledger.py`。验证者和实现者按 `docs/harness-test-contract.md` 分工；没有独立评审就标「待评审」，不要自签「完成」。

---

## 交付清单

- [ ] `TxtByteCounter` + `isRangeBlank` 有标准库对照测试（含坏输入/复用/长缓冲/全部计划支持的编码）。
- [ ] `TextFileTocGoldenTest` 先于优化存在，覆盖前言、卷、GBK/GB18030、BOM、长章递归、无规则多块与短尾；golden 未被重录。
- [ ] 正则分章不再为每章建整段 String/`toByteArray`；无规则分章不再为字数建临时 String；首块复用解码结果；长章走 `skipFully`。
- [ ] `txt_toc_parse_ms` 真机前后数据和三类工作负载样本入台账；无稳定收益时按 Task 4 回退策略处理。
- [ ] 编译、全量单测、相关门禁、台账校验全绿；冻结文件未动。
