# LegadoH 用户体验优化方案（修订 v2）

> 状态：方案草案（未改业务代码）
> 基线：3.3.2，`main @ 86d5af37d`（2026-11-29）。本文行号均按该提交实测，动工前若目标文件有新提交需重新定位。
> 原则：优先改**用户感知最直接、改动最小、零新架构层**的体验断点；复用仓内已有基础设施（`UiErrorMapper`、现有字符串资源、Compose 状态），不造新框架。

---

## 0. 本版相对 v1 改了什么

| # | 修订 | 原因 |
|---|---|---|
| 1 | `SearchActivity` 四处行号重钉（207→284、437-440→603-625、480-484→709-715、193-198→709-715） | v1 的行号整体偏移 80~210 行，按原文施工会改到无关代码 |
| 2 | 清单从"主题分阶段"改为**按严重度 P0–P4 排序** | WebView 拦截无超时是唯一会导致页面永不返回的项，v1 把它排在第 3 |
| 3 | 验收命令从全量 `testAppDebugUnitTest` 改为**过滤用例 / 基线比对** | 本仓全量单测有 ~48 例既有基线失败（Robolectric / `appCtx`），当门禁必然报红 |
| 4 | 新增单测从"测 `UiErrorMapper` 映射"收窄为**只测纯函数 `classify`** | `messageFor().text` 走 `appCtx.getString`，plain JVM 直接 `ClassNotFoundException: ActivityThread` |
| 5 | 补 WebView 超时项的真机验证步骤 | v1 的验证清单漏了全清单里唯一有 ANR/永久白屏后果的改动 |
| 6 | 统计数字改为可复现的 grep 口径（原 238 处 → 实测 225） | 原文数字无法复现，不能当"实测基线"引用 |
| 7 | 冷启动改为"查完再起"，不再无条件先起 `MainActivity` | 少一次中间态，与 v1 目标一致但更省 |

---

## 1. 现状基线（已逐条核对）

| 维度 | 实测情况 | 位置 |
|---|---|---|
| 搜索页加载态 | `isLoading = viewModel.isSearchLiveData.value == true` 在 `setContent` lambda 里直接读 LiveData，变更不触发重组 | `ui/book/search/SearchActivity.kt:284` |
| 分组搜索空结果弹窗 | 非精准搜索分支的 `yesButton` 只有 `viewModel.searchScope.update("")`，不重新搜索；`searchScope.stateLiveData` 的观察者只更新标签 | `SearchActivity.kt:603-625`、`:361-364` |
| 搜索页返回键 | `finish()` 在 `searchView.hasFocus()` 时只 `clearFocus()` 并 return，退出需按两次 | `SearchActivity.kt:709-715` |
| 报错文案体系 | `UiErrorMapper` 已建好（8 类错误、`classify` 为纯函数），`messageFor()` 调用点 28 处；仍有 219 处 `toastOnUi(...localizedMessage...)` + 6 处 `upMsg(...localizedMessage...)` 直接展示异常原文 | `ui/common/UserFacingError.kt:60-104`；读数口径：`grep -rn 'toastOnUi(.*localizedMessage' app/src/main/java \| wc -l` |
| 备份恢复重启 | toast「恢复成功」→ `delay(1500)` → `appCtx.restart()` 整进程重启，无"即将重启"预期提示 | `help/storage/Restore.kt:550`（toast）、`:564`（delay）、`:575`（restart） |
| 冷启动进阅读 | 无条件先 `startActivity<MainActivity>()`，IO 查完 `lastReadBook` 再叠开 `ReadBookActivity`，必然闪一下书架 | `ui/welcome/WelcomeActivity.kt:67-76` |
| WebView 主框架拦截 | `runBlocking { getModifiedContentWithJs(...) }` 无超时上限，只兜 `CancellationException`；对照 `ReadRssActivity` 有 15s 上限且注释写明是防 ANR | `ui/widget/dialog/BottomWebViewDialog.kt:2279-2292`；对照 `ui/rss/read/ReadRssActivity.kt:761-763`、常量 `:959`（`15_000L`） |
| 无障碍图标标注 | 46 处 `contentDescription = null`，其中部分位于可点击图标（如管理页返回箭头） | `grep -rn 'contentDescription = null' app/src/main/java \| wc -l` = 46 |

---

## 2. 改动清单（按严重度排序）

### P0 · WebView 主框架拦截加超时

- **位置**：`BottomWebViewDialog.kt:2279-2292`（`shouldInterceptRequest` 的 `request.isForMainFrame` 分支）
- **问题**：`getModifiedContentWithJs` 在 WebView 网络线程上 `runBlocking` 等待，无上限。源站慢或 preloadJs 挂起 → 该请求永不返回，页面白屏；仓库自己在 `ReadRssActivity.kt:761-763` 的同一处写了「阻塞 WebView 网络线程改写主文档，加超时上限防止慢网络/JS 卡死拖 ANR」。
- **改法**：参照 `ReadRssActivity` 加 `withTimeoutOrNull(PRELOAD_INTERCEPT_TIMEOUT_MS)`（15s，与对照处同值）：

  ```kotlin
  return runBlocking(lease.scope.coroutineContext + IO) {
      withTimeoutOrNull(PRELOAD_INTERCEPT_TIMEOUT_MS) {
          getModifiedContentWithJs(url, request)
      } ?: super.shouldInterceptRequest(view, request)
  }
  ```

- **边界（必须遵守）**：
  - 超时后**回退 `super.shouldInterceptRequest`**，不要返回 `cancelledResponse()`——后者会让页面白屏，等于把"慢"换成"空"。
  - 现有 `catch (CancellationException) → cancelledResponse()` 分支是"用户取消"语义，保持不变；两者不要合并。
  - 对照处的常量是 `private const`（`ReadRssActivity.kt:959`），不要在 `BottomWebViewDialog` 里跨类引用；本处自建同值常量，或提到共享常量文件（二选一，别两处各写一个字面量 `15_000L`）。
- **验证**：见 §5.2 第 1 条。

### P1 · 搜索「切换到全部书源」补重搜

- **位置**：`SearchActivity.kt:603-625`（`searchFinishLiveData` 观察者里的空结果弹窗）
- **问题**：非精准搜索分支点「切换到全部书源」只改 `searchScope`，用户必须再手动点一次搜索。精准搜索分支（`R.string.ui_book_no_results_group_disable_precise`）已经是"改偏好 + 重搜"，两分支行为不一致。
- **改法**：非精准分支的 `yesButton` 里 `searchScope.update("")` 之后补两行：

  ```kotlin
  viewModel.searchKey = ""
  viewModel.search(searchView.query.toString())
  ```

- **边界**：`searchScope.update` 会触发 `:361` 的观察者，但它只更新标签与键盘栏，不会二次搜索，补搜不会重复；只改非精准分支。

### P1 · 阅读 / 缓存 / 文件 / 模板失败文案接入 `UiErrorMapper`

- **位置**（全部实测行）：
  - `ui/book/read/ReadBookViewModel.kt:212`（初始化失败）、`:340`（详情页拉取失败）、`:379`（本地目录解析失败，同步消除硬编码 `LoadTocError:` 前缀）、`:665`（换源失败）、`:720`（回退原书源失败）
  - `model/CacheBook.kt:413`、`:460`、`:554`
  - `ui/file/FilePickerViewModel.kt:57`、`:72`
  - `ui/file/FileManageViewModel.kt:34`、`:44`
  - `ui/config/TopBarManageActivity.kt:296`、`:536`、`:560`、`:576`
  - `ui/config/ShareNoteTemplateManageActivity.kt:67`、`:90`、`:291`
- **改法**：`it.localizedMessage` → `UiErrorMapper.messageFor(it).text`；`AppLog.put(..., error)` 一行不动（原始异常只进日志）。
  - ⚠️ 实测更正：以上 20 处里 **9 处原本没有 `AppLog.put`**（`ShareNoteTemplateManageActivity` 3、`TopBarManageActivity` 4、`FileManageViewModel` 2、`FilePickerViewModel` 2），只换文案会让原始异常彻底消失（`CacheBook` 3 处走 `onPostError`/行内日志、`ReadBookViewModel` 6 处本来就有）。这 9 处已在后续补丁 `fix(error): 补齐 P1 链路漏记的原始异常` 中补齐，校验方法是对着 `eeb7fdb81` 的 20 个落点逐个 grep `AppLog.put`。
  - ⚠️ 取消也要判掉：这些 `onError` / `runCatching{}.onFailure` 块在协程被取消（用户中途退出）时同样会执行，日志前要先 `if (it is CancellationException) throw it`（`Result` 链）或 `if (it is CancellationException) return@onError`（`Coroutine` 回调），否则日志里会出现「删除文件失败」这类假失败——非挂起体其实已经成功。
- **边界**：
  - 这些位置多数把错误塞进 `R.string.misc_failed_load_content_n*`、`ui_book_detail_page_error` 等带 `%1$s` 的资源——替换后占位符个数不变即可。
  - `?: getString(R.string.wrong_format)` 之类兜底可保留（`messageFor` 文案不为空，兜底不会触发）。
  - `BookSourceDebugActivity` 保持原样，书源作者仍能看到原始报错。
  - 本轮**只收口以上 5 条链路**，不动其余 200 余处。

### P2 · 搜索页返回键

- **位置**：`SearchActivity.kt:709-715`
- **目标行为**：
  - 当前显示着搜索结果、且输入框有焦点（用户在编辑筛选）→ 第一次返回清焦点回到结果；
  - 空结果态 / 输入帮助态 → 按返回直接退出。
- **边界**：输入法未收起时直接退出可能让"先收键盘再看历史"的用户意外退出，必须真机确认（见 §5.2 第 4 条）。

### P2 · 冷启动「默认进阅读」去闪屏

- **位置**：`WelcomeActivity.kt:67-76`
- **改法**：
  1. 先判断 `if (!getPrefBoolean(PreferKey.defaultToRead))` → 立即 `startActivity<MainActivity>()` + `finish()`，不触碰数据库，避免拖慢未开启用户的冷启动；
  2. 仅在已开启 `defaultToRead` 时，在启动任何 Activity 之前先于 IO 线程查 `appDb.bookDao.lastReadBook`（Welcome 已把窗口背景设为中性色，等待期不会露出旧闪屏）；
  3. 查到为空 → 只 `startActivity<MainActivity>()` + `finish()`；查到非空 → `startActivities(arrayOf(mainIntent, readIntent))` 一次入栈，保留"返回键回书架"的回退栈。
- **边界**：
  - `MainActivity` 与 `ReadBookActivity` 都是 `singleTask`（`AndroidManifest.xml:159`、`:168`），冷启动栈行为正常；已存在实例时按 `onNewIntent` 处理。
  - `startActivities` 在本仓**无先例**（`grep -rn startActivities app/src/main/java` 为 0），属新 API 用法，必须走 §5.2 第 7 条的真机矩阵。
  - 多出的等待时间应控制在一次 DB 查询量级；不要在这里加超时兜底逻辑（保持简单）。

### P3 · 搜索加载圈响应式

- **位置**：`SearchActivity.kt:284`（读取点）、`:96`（现有 Compose 状态）、`:576`（`startSearch`）、`:587`（`searchFinally`）
- **改法**：新增一个 Compose state，紧挨着 `searchFinished` 在 `startSearch()` / `searchFinally()` 中同步赋值，`isLoading = isSearching.value`：

  ```kotlin
  private val isSearching = mutableStateOf(false)
  // startSearch(): isSearching.value = true
  // searchFinally(): isSearching.value = false
  ```

- **边界（必须写注释，否则会被后人合并掉）**：`isSearching` 与现有 `searchFinished` **不等价**——加载更多（`scrollToBottom()` → `viewModel.search("")`）同样会把 `isSearchLiveData` 置 true，而此时 `searchFinished` 仍为 true。合并两者会破坏 `ui/book/search/SearchResultScreen.kt:67` 的 `shouldLoadMore` 去重。
- **不要**改成 `isLoading = !searchFinished.value`。

### P3 · 备份恢复「即将重启」文案

- **位置**：`res/values/strings.xml:171`、`res/values-zh/strings.xml:170`（代码 `Restore.kt:551` 已按资源 id 取文案，**不需要改代码**）
- **改法**：中文「恢复成功，即将自动重启应用」/ 英文「Restore succeeded, restarting app...」；保留 1.5 秒缓冲，不新增确认弹窗。
- **边界**：`restore_success` 不在 `tools/r58_baseline.json` 的 609 个冻结键内（已核对），改它不会触发「中文值逐字节一致」校验；若执行时顺手改到基线内的键，`check_r58_resources.py` 必红。

### P4 · 无障碍图标标注（可选，可整体延后）

- **判据**（不要按"是不是图标"判断）：**点击区域里没有可见文字**的点击目标必须给 `contentDescription`；有可见文字的、纯装饰的、封面占位保持 `null`（否则会给 TalkBack 加朗读噪音）。
- **入口文件**（逐个按判据判断，不是清单）：
  - `ui/widget/compose/AppManagementScaffold.kt:269`（返回箭头，实测可点击且无文案）、`:452`、`:487`
  - `ui/widget/compose/AppSettingComponents.kt:631`、`:787`
  - `ui/book/toc/TocComposeScreen.kt:669`（该文件另有 `:733`、`:996`、`:1009`、`:1067`、`:1105`，需逐个判）
  - `ui/config/BubbleManageScreen.kt:245`
- **改法**：直接用 `stringResource(...)`；缺文案时新增字符串，走 §P3 同一条资源门禁规则。
- **说明**：这不是用户提出的需求，属自生成范围；建议独立提交，可整体丢弃而不影响 P0–P3。

---

## 3. 明确不纳入

- **不重做设置页信息架构**：15 个 `ConfigTag` 子页已有顶栏面包屑（`ConfigActivity.kt:169`）与设置搜索映射门禁（`tools/check_settings_mapping.py`），重排收益低且破坏老用户肌肉记忆。
- **不移除 `AppDatabase.onOpen` 的超大字段截断**：3.3.2 已确认需保留以防旧备份/异常书源触发 `SQLiteBlobTooBigException`。
- **不一次性替换全仓 200+ 处裸 `localizedMessage`**：按 P1 的 5 条高频链路分批收口。
- **不在本轮做 BookSourceDebugActivity 的文案脱敏**：书源调试需要原始报错。

---

## 4. 风险与对策

| 改动点 | 潜在风险 | 对策 |
|---|---|---|
| WebView 拦截加超时 | 超时后若回退成空响应，用户看到白屏 | 超时必须 `super.shouldInterceptRequest` 回退原始页；真机验证见 §5.2-1 |
| `WelcomeActivity` 改用 `startActivities` | 国产 ROM 冷启动连续入栈可能返回键直退桌面 / 重复建 `MainActivity` | 依赖两者 `singleTask`；真机矩阵：冷启动进阅读 → 返回书架 → 再返回退出 |
| `SearchActivity` 返回键行为 | 输入法未收起时退出，习惯"先收键盘"的用户不适应 | 仅在无结果/输入帮助态一步退出；有结果时第一次返回只清焦点 |
| 阅读页错误接入 `UiErrorMapper` | 书源作者需要具体报错 | 原始异常继续进 `AppLog`；调试页保持原样 |
| 修改 `restore_success` | `check_r58_resources.py` 基线校验 | 该键不在 609 冻结键内（已核对）；改到基线内键才会红 |
| `isSearching` 新状态 | 后人"清理重复布尔"时会与 `searchFinished` 合并，破坏加载更多去重 | 字段上写一行注释说明两者不等价 |

---

## 5. 验收

### 5.1 自动化

```bash
./gradlew :app:compileAppDebugKotlin
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.common.*"
python3 tools/check_r58_resources.py
```

- **不要**把全量 `:app:testAppDebugUnitTest` 当门禁：本仓有约 48 例既有基线失败（Robolectric / `appCtx` 未初始化，集中在 19 个类），任务必然 `BUILD FAILED`。若必须跑，只比对「失败类集合」与基线是否一致。
- `check_settings_mapping.py` 与本轮无关（无设置项变更），不必跑。
- **新增单测**：`UiErrorMapperTest` 只测纯函数 `classify`：
  - `SocketTimeoutException` → `TIMEOUT`（超时优先于网络）
  - `FileNotFoundException` → `FILE_IO`（不得被 `IOException` 抢先）
  - `IOException` → `NETWORK`
  - `NoStackTraceException("不是书源...")` / 消息含 `ERROR:` → `SOURCE_INVALID`
  - 其它 → `UNKNOWN`
- **不要测** `messageFor(t).text`：`message()` 内部是 `appCtx.getString(...)`，plain JVM 会 `ClassNotFoundException: android.app.ActivityThread`；要测文案只能走 Robolectric 或改为注入字符串源。

### 5.2 真机手工验证

1. **WebView 超时（新增，必做）**：找带 `preloadJs` 的慢源（或临时把超时压到 1s），确认超时后**回退原始页且正常加载**，不是白屏、不是空响应；同时确认正常源不受影响。
2. **搜索加载圈**：弱网/慢源首次搜索，加载圈立即可见；加载更多时不会重复触发（列表不出现重复项）。
3. **切全部书源重搜**：某分组搜不存在的词 → 弹窗点「切换到全部书源」→ 立即自动重搜。
4. **返回键**：有结果时第一次返回到结果列表、第二次退出；空结果态一次退出。
5. **错误文案**：断网打开未缓存章节，正文区显示中文提示而非 `SocketTimeoutException` / `null`，日志页保留原始异常。
6. **恢复重启**：本地恢复 → 出现「即将自动重启」→ 约 1.5s 后正常重启。
7. **冷启动进阅读**：开启「启动后继续上次阅读」→ 冷启动无书架闪屏 → 阅读页返回键回书架 → 再返回退出。
8. **无障碍**：TalkBack 扫管理页顶栏、目录页、设置项图标，确认无「未加标签的按钮」，且带文字的行没有多余朗读。

---

## 6. 提交粒度

按 P0 → P4 顺序 **7 个独立提交**，每个可单独 revert：

1. P0 WebView 超时
2. P1 错误文案（5 条链路，一个提交）
3. P1 补丁 · 补齐 9 处漏记的原始异常 `AppLog.put` + 取消不记失败 + `UiErrorMapperTest`（P1 的验收兜底，必须单独可 revert）
4. P1–P3 搜索页交互收口（`SearchActivity` 切全部书源重搜 + 返回键 + 加载圈，合并为 1 个 `fix(search)` 提交）
5. P2 冷启动
6. P3 恢复文案
7. P4 无障碍（可整体丢弃）

P0 单独先合，便于观察是否引入新的白屏/加载异常。
