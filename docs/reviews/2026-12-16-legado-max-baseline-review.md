# legado-H × Legado_Max 基准审查报告（2026-12-16）

- 基准项目：`https://github.com/Suml-1/Legado_Max`，本地完整 fork 位于 `/Users/zego/个人/github/Legado_Max`，
  审查时 HEAD = `8d511ab8c`（2026-12-12，`fix(主题): 删除主题时清理残留的背景图与底栏图标文件`），工作区干净。
- 被审项目：`/Users/zego/个人/github/legado-H`，HEAD = `f658458ab`。
- 方法：以 Legado_Max 近两个月的缺陷修复提交为基准（该窗口恰好覆盖 legado-H 最近一次从 Max 移植之后的修复），
  逐条在 legado-H 中定位对应符号，核对「是否已移植 / 是否同样存在 / 功能是否不存在」。不做整仓 diff（两仓 UI 层已大幅分叉），
  只对可映射到具体代码符号的修复下结论。行号为 2026-12-16 实测，仅作附注，定位以「文件 + 符号名」为准。

## 结论速览

| # | 严重度 | 问题 | legado-H 位置 | Legado_Max 基准提交 |
|---|---|---|---|---|
| F1 | 高 | JS 对象条目上 `$.field` / `@js:` / `@Json:` / `&&` 规则取不到值（搜索/发现书名、目录章节名为空被丢弃） | `app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeRule.kt` `getStringList` / `getString`（L270 / L370） | `f1e9073e4` |
| F2 | 高 | data URL 图片被二次解密且无校验/回退，成品图片被打坏 | `app/src/main/java/io/legado/app/utils/ImageUtils.kt` `decode`（L20 / L38），调用方 `help/glide/LegadoDataUrlLoader.kt` L53 | `ce3a1f769` + `99817451c` |
| F3 | 中 | 详情页 `tocUrl` 已缓存时不刷新 bookInfo，简介/封面停留在 DB 快照 | `app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt` `upBook`（L191-215） | `bf23796fa` |
| F4 | 中 | 悬浮小窗 / 恢复全屏后正文顶行与小窗顶栏或状态栏重叠 | `app/src/main/java/io/legado/app/ui/book/read/page/PageView.kt` `upStatusBar`（L350-355）+ `base/BaseActivity.kt` `onMultiWindowModeChanged`（L309） | `112c6c089` |
| F5 | 中 | TXT 导出图片目录 / 导出文件名未清洗特殊字符，章节目录无序号前缀、同名章节相撞 | `app/src/main/java/io/legado/app/service/ExportBookService.kt` `exportTxt`（L249-270）；`app/src/main/java/io/legado/app/help/book/BookExtensions.kt` `Book.getExportFileName(suffix)`（L329） | `2879256d3` + `541f81789` |
| F6 | 中低 | 漫画坏图仍被写入共享图片缓存，成为永久坏图 | `app/src/main/java/io/legado/app/help/book/BookHelp.kt` `getImage`（L395-401） | `90946df50` |
| F7 | 中低 | 视频 MPD 临时文件 `file://` 地址被写进 `BookChapter.resourceUrl` 持久化 | `app/src/main/java/io/legado/app/model/VideoPlay.kt`（L408 等） | `0f52b157e` |
| F8 | 低 | 删除主题不清理残留背景图 / 底栏图标文件 | `app/src/main/java/io/legado/app/help/config/ThemeConfig.kt` `delConfig`（L393） | `8d511ab8c` |

## 修复状态（2026-12-16，dsh:lead）

F1–F8 已按 Legado_Max 基准提交在 legado-H 工作区修复，待评审：

- F1 `AnalyzeRule.kt`：新增 `getObjectItemResult`，`NativeObject` 与 `LinkedTreeMap` 统一按 `Mode.Js` / `Mode.Json` / 字面量分派（`getStringList` 与 `getString`）。
- F2 `ImageUtils.kt`：新增 `isImageBytes` 文件头识别，data URL 已是图片时跳过解密，解密结果非图片而原字节是图片时回退；`ImageUtilsTest`。
- F3 `BookInfoViewModel.kt`：`upBook` else 分支并行 `refreshBookInfoParallel(book)`（`canReName=false`，成功 `bookData.postValue` + 在架写库，失败静默）。
- F4 `PageView.kt` / `ReadView.kt` / `ReadBookActivity.kt`：常显 `vwRoot` 统一监听 insets，新增 `resolveTopSystemBarHeight` / `resolveCutoutTopPadding`；`upStatusBar(isInMultiWindow)` 支持显式传值；`onMultiWindowModeChanged`（API 21+ 单参 + API 26+ 双参）、`onConfigurationChanged`、`onWindowFocusChanged`、`onResume` 同步占位并 `postUpStatusBar`；`PageViewTopInsetsTest`。
- F5 `StringExtensions.kt` `toSafeFileName` + `BookExtensions.kt` 两个 `getExportFileName` 重载 + `ExportBookService.kt` 书名目录 / `toImageChapterDir(章节序号 1 起)`；`ExportFileNameTest`。
- F6 `BookHelp.kt` `saveImage`：坏图仅漫画书（`book.isImage`）拒绝落盘，文本模式仍写盘。
- F7 `VideoPlay.kt`：仅 `playUrl.isAbsUrl()` 时回写 `chapter.resourceUrl` 与 DB。
- F8 `ThemeConfig.kt`：`delConfig` 与 `removePersistedConfig` 删除后调用 `deleteOrphanBgImage`（只清理受管 `bgImage`/`bgImageN` 目录拷贝及无引用的 URL 缓存）。H 的底栏图标是 `NavigationBarIconConfig` 独立包、主题配置无 `dayBottomBarId` 关联字段，Max 的「删主题连带删底栏图标目录」在 H 不适用；主题包内背景图随 `ThemePackageManager.deleteLocal` 递归删目录已清理。

验证：`./gradlew :app:compileAppDebugKotlin --offline` 通过；`./gradlew :app:testAppDebugUnitTest --offline --tests ImageUtilsTest --tests ExportFileNameTest --tests PageViewTopInsetsTest` 通过。作者自测，按 Test Role Contract 仍为「待评审」，需独立评审/真机验证（F4 小窗、F7 MPD 播放、F8 删主题残留）。

---

## F1（高）对象型条目规则未按 mode 分派

- 基准：`f1e9073e4` `fix(书源解析): 修复 JS 对象条目上 $.name 等字段规则取不到值`。
- legado-H：`AnalyzeRule.getStringList`（L270）与 `AnalyzeRule.getString`（L370）仍只有
  `if (result is NativeObject) { … item[sourceRule.rule] … }`，没有 `LinkedTreeMap` 分支，也没有基准里的
  `private fun getObjectItemResult(item: Map<*, *>, sourceRule: SourceRule, asList: Boolean)`。
- 影响：JS 返回对象数组（Rhino `NativeObject`）或 Gson 解析出的 `LinkedTreeMap` 条目，遇到 `$.name`、`@js:`、`@Json:`、
  `$.a && $.b` 时把整条规则当字面量键取，结果为空 → 搜索/发现丢弃书名为空的条目（表现为无结果）、目录章节名为空。
- 修法：按基准改成 `if (result is NativeObject || result is LinkedTreeMap<*, *>)`，统一走 helper：Js→`evalJS`，
  Json→`getAnalyzeByJSonPath`，其余保留字面量键语义（`getParamSize() > 1` 时取 `sourceRule.rule`）。
- 关联测试：基准带 `RhinoClassShutterTest` 之外的解析用例建议同步补一个对象条目规则单测。

## F2（高）data URL 图片二次解密

- 基准：`ce3a1f769`（跳过 data URL 二次解密）+ `99817451c`（按文件头识别图片、解密结果校验与回退）。
- legado-H：`ImageUtils.decode(src, bytes, …)` 与 `ImageUtils.decode(src, inputStream, …)` 都没有
  `if (src.startsWith("data:", ignoreCase = true)) …` 短路；`help/glide/LegadoDataUrlLoader.kt` L53 仍对 data URL 调 `ImageUtils.decode`。
- 影响：书源规则自己在 JS 里下载并解密后 base64 成 data URL 的图片，会被 `imageDecode` 再解密一次
  （如异或两次），正文图片全部解不出来；解密 JS 失败时直接返回 null，而原始字节其实已是合法图片（无回退）。
- 修法：移植基准的 `isImageBytes` + 跳过/校验/回退逻辑（注意：H 的 InputStream 版本需要先把流整段读出）。

## F3（中）详情页 tocUrl 已缓存时不刷新简介

- 基准：`bf23796fa` `fix(详情页): tocUrl 已缓存时并行刷新 bookInfo`，新增 `refreshBookInfoParallel(book)`：
  `WebBook.getBookInfo(viewModelScope, bookSource, book, canReName = false).onSuccess(IO) { bookData.postValue(it); if (inBookshelf) runCatching { it.save() } }`。
- legado-H：`BookInfoViewModel.upBook` 的 `else` 分支（tocUrl 非空）只读 DB 目录或 `loadChapter`，**从不**重拉 bookInfo。
- 影响：从搜索/发现进入详情或书架重进时，简介、封面、最新章节停在 DB 快照，刷新书源后也不更新。
- 修法：在 `else` 分支开头调用等价的并行刷新（失败静默、`canReName = false`、保留目录快路径）。

## F4（中）多窗口 / 悬浮小窗顶部安全区

- 基准：`112c6c089` `fix(阅读): 修复悬浮小窗及恢复全屏后正文顶行重叠的问题`（改 `PageView` / `ReadView` / `ReadBookActivity`，
  加 `PageViewTopInsetsTest`）。
- legado-H：`PageView.upStatusBar` 仍是
  `isGone = ReadBook.book?.isEpub == true || ReadBookConfig.hideStatusBar || readBookActivity?.isInMultiWindow == true`，
  即多窗口时直接隐藏顶部占位，和基准修复前的旧行为一致；`ReadBookActivity` 未重写 `onMultiWindowModeChanged`，
  `BaseActivity.onMultiWindowModeChanged` 只通知 `TitleBar` 与 `setupSystemBar()`，不刷新 `readView.upStatusBar()`/insets；
  `upStatusBar` 只在 `onConfigurationChanged` 等处调用。
- 影响：小窗模式正文第一行与小窗顶栏重叠；从小窗恢复全屏后顶部占位可能保持隐藏或高度为 0，与状态栏重叠。
- 修法：参照基准，在阅读根视图统一监听并缓存已分发的顶部安全区，多窗口/配置/焦点/恢复时同步并重发请求。

## F5（中）TXT 导出目录/文件名未清洗

- 基准：`2879256d3`（导出文件名特殊字符清洗，`toSafeFileName` / `toImageChapterDir`）+ `541f81789`（图片章节目录序号 1 起）。
- legado-H：
  - `ExportBookService.exportTxt`（L249-270）：`subDirs = arrayOf("${book.name}_${book.author}", "images", it.chapterTitle)`，
    直接拼原始书名/作者/章节名；文件名 `${it.index}-${md5}.jpg`。
  - `BookExtensions.kt` 的单参 `Book.getExportFileName(suffix)`（L329）默认返回 `"$name 作者：${getRealAuthor()}.$suffix"`，
    未像另一重载那样 `normalizeFileName()`；JS 规则返回值也未清洗。
- 影响：章节名/书名含 `/`、`*`、`|`、`:` 等字符时导出会多出层级或直接创建失败；同名章节目录相撞；BookChapter.index 从 0 起，
  图片文件名与用户数章口径不一致。
- 修法：移植 `toSafeFileName` 与 `toImageChapterDir`（1 起编号 + `%05d_标题`），`getExportFileName(suffix)` 返回值补齐清洗。

## F6（中低）漫画坏图写入缓存

- 基准：`90946df50` `fix(漫画): 坏图只对漫画书拒绝落盘，文本模式保留原策略`。
- legado-H：`BookHelp.getImage`（L395-401）在 `checkImage(it)` 失败后仅 `AppLog.put`，仍执行 `writeImage(book, src, it)`；
  没有 `else if (!book.isImage)` 分支。
- 影响：漫画图片的错误页/拦截页会写进共享缓存，阅读页直接解码 → 永久坏图（文本模式继续写盘的旧策略本身合理）。
- 修法：`if (checkImage(decoded)) writeImage(...) else if (!book.isImage) writeImage(...)`。

## F7（中低）视频 MPD 临时文件 URL 被持久化

- 基准：`0f52b157e`（视频 MPD 本地临时文件写回章节 URL 问题）。
- legado-H：`VideoPlay.kt` 的内容以 `<` 开头时写本地 `.mpd` 临时文件并取 `Uri.fromFile`，随后
  `chapter.resourceUrl = playUrl`（L408）且回写 DB，缺 `playUrl.isAbsUrl()` 守卫（预加载路径 L446-455 同）。
- 影响：临时 `file://…/xxx.mpd` 被持久化进 `BookChapter.resourceUrl`，下次播放或缓存清理后指向不存在的文件。
- 修法：仅在 `playUrl.isAbsUrl()` 时回写 `resourceUrl` / 更新 DB。

## F8（低）删主题不清理孤儿文件

- 基准：`8d511ab8c`（`ThemeConfig` 新增孤儿背景图删除、`ApplicationThemeManager.deleteWithComponents` 清理底栏图标）。
- legado-H：`ThemeConfig.delConfig(index)`（L393）仅 `commitConfigList(candidate)`，无孤儿背景图/图标清理。
- 影响：删除主题后残留背景图与底栏图标文件，长期占用存储。
- 修法：仅在引用计数为 0 且属于受管目录（PreferKey.bgImage / bgImageN 等）时删除。

---

## 已核对：H 已对齐，不构成问题

- `ec464b0c6` RSS 分类搜索返回：`RssSortViewModel` `sortUrl = intent.getStringExtra("sortUrl") ?: sortUrl` 已有。
- `c91173a77` AAC 恒定码率 seek：`ExoPlayerHelper.constantBitrateExtractorsFactory()` 已启用。
- `284a28a5e` 大文本编辑回传：`CodeEditActivity.save()` 已用 `cacheKey` + 100_000 字节阈值，`CodeEditViewModel` 已读 `cacheKey`。
- `72d3363aa` 软件气泡开关：`AppConfig.forceSoftwareParagraphBubble` 已在 `BubbleManageActivity` 等可用。
- `3f1a44f2b` 订阅源流式导入：`ImportRssSourceViewModel` 已用 `GSON.fromJsonArray` / `fromJsonArrayOrObject`。
- `09da24f57` infoMap 持久化：`BookSourceExtensions.exploreKinds()` 已用 `hasPersisted()` + `saveNow()`。
- `c2c19cc54` 移出书架删缓存：已由 `BookRemoveCleanup.cleanupRemovedBook` + `BookHelp.clearCache` 覆盖。
- `5183d9b2f` 通知权限：H `BaseService.checkPermission()` 的 `onGranted` 已无条件 `startForegroundNotification()`（无 `!isForeground` 误守卫）。
- `e34d821b6` 离线缓存页本地书：`ui/book/cache/CacheManageViewModel` 已有 `isLocal` 处理。
- `46cb280ef` R8/JS：`modules/rhino/consumer-rules.pro` 已保留 `org.htmlunit.corejs.javascript.**`。
- `35d74183f` 备份 REPLACE：`Restore.restoreBooks` 已有 has→update / else insert，H 备份不含章节快照。
- `baed0fc71` useWeb 预取：`BookInfoViewModel` / `ExploreShowViewModel` 已 `SharedJsScope.prefetch(jsLib…)`。

## 功能不存在于 legado-H（N/A，不作缺陷）

`a51d6bc06` 保留空行（H `HtmlFormatter` 无 `keepBlankLine`）、`4489ce3cb`/`e4e5918c3` 九宫格高亮气泡
（H 无 `nineSliceSideWidth`/bgBleed）、`c517e74d6` 发现筛选项刷新（H 无 Compose `ExploreKindsController`）、
`85fee911f` 内部缓存统计（H 无 `StorageCalculator`）、`164ddc757`/`85607b8e9` 主界面恢复态拦截（H `MainActivity` 无该机制，无法确认同缺陷）、
`72d8e83ee` 换源、`37fd46240` 退出应用、`318c07ce7` 搜索历史（H 无对应实现）、`d92d32fbd`/`0f2fd6375`/`472de1457`/`6bd8d4db0` 数据管理（H 无视频缓存目录）、
`90946df50` 之外的漫画预取重构（H 无 `MangaImagePrefetcher`）、`f8e482823`/`13d0c72e8`/`9dac55074` Rhino 沙箱与 `TaskCookieStore`（H 无 `JsSourceSandbox`/`TaskCookieStore`）、
`f721626c9` 源编辑 30 行截断（H 为 Compose 编辑页，无旧 Adapter）、`1c0586d76` `InputNumberDialog`（H 无此类）。
