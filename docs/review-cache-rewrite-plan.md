# 评论缓存模块重写方案（v4 · 评审后修订）

> **状态**：v4 已落地（帮助方法见 `help/review/` 与本文件 §6 改动映射）；编译通过、review 包单测通过
> **代码基线**：`main @ 8bad9e16e`（3.6.2）
> **实测基准**：**单条快照约 100KB**，且当前快照**不含 CSS、不含图片**（`help/review/` 下无 `data:image`、无图片内联；`reviewAvatarCompressionMaxKb` / `reviewImageCompressionMaxKb` 只声明、全仓无读取方）。
> **本版定位**：保留 v3 的 4 处代码级修正；修掉 v3 引入的**两个"永远重抓"漏洞**（回写仍写 `web`、`data` 被误判旧版）、**一个会让用户点开更少内容的陷阱**（续载页无卡数门），并补 3 个落地缺口（样式目录、CSS 合并顺序与 `url()`、`fetchOnlineHtml` 可见性）。

## 0. 修订记录

### v3 → v4（本轮评审修订）

| # | v3 的问题 | v4 的修正 | 依据 |
| --- | --- | --- | --- |
| 1 | 只让抓取侧写 `"web_v3"`；回写侧仍硬编码 `downloadEngine = "web"` | **抽常量 `ReviewSnapshotStore.ENGINE_WEB_V3`，抓取与回写共用** | `BottomWebViewDialog.kt:1122` 回写写死 `"web"`；不改则每次在线刷新回写后快照被判旧 → 下次打开重抓，形成"每开必抓" |
| 2 | 迁移判据 `downloadEngine != "web_v3"` 即旧版 | **只作废旧 `"web"`**（clean-DOM 时代产物）；`"data"` 保持有效直到阶段 2 退役 data 引擎 | `ReviewSnapshotCapture.kt:278` 写 `engineName = if (useData) "data" else "web"`；按反向白名单会把 `idea_comment` 源永久判旧，阶段 1–2 之间每次打开都重抓 |
| 3 | 后台续载完成后直接弹 `reviewUpdateBanner` | **banner 与切换都要过 `shouldOverwriteSnapshot` 卡数门** | 续载走 `fetchOnlineHtml`/`BackstageWebView` 不跑 expandJs，拿回的是首屏；当前快照是全展开版，直接提示会让用户点开更少的评论 |
| 4 | 共享 CSS 落 `reviews/` 子目录 | **改用兄弟目录 `review_style/`** | `ReviewSnapshotStore.kt:68` 写明"不再向 `reviews/` 写任何文件"；`BookCacheZip.kt:366` 按导出开关整目录跳过，语义会打架 |
| 5 | 共享 CSS 只写"合并为一份样式文本" | **保留原 `<link>` 顺序合并**；采集时剥掉 `@font-face` 与 `url(...)` | 合并顺序决定层叠优先级；`offlineMode` 下 `url()` 全被拦，会裂图/字体回退导致布局跳动 |
| 6 | 写"复用 `BookImgClick.fetchOnlineHtml`"；删 `OFFLINE` 未说明语义 | **标明 `fetchOnlineHtml` 需提为 `internal`**；写明删 `OFFLINE` 是**有意放弃"未命中严格零联网"** | 该函数当前是 `private`（`BookImgClick.kt:536`）；`SNAPSHOT_FIRST` 未命中会联网，语义确实变小 |

### v2 → v3（保留：代码级硬矛盾修正）

| # | v2 的问题 | v3 的修正 | 依据 |
| --- | --- | --- | --- |
| 1 | 拟写 `version = 3` 存库，同时声称"零表结构迁移" | 复用现有 `downloadEngine` 列（旧值 `web`/`data`，新引擎写 `web_v3`），不新增列 | `ReviewCache.kt` 无 `version` 列；`ReviewSnapshotStore.kt` 的 `version = 2` 是写死常量 |
| 2 | 共享 CSS 备选"建 `review_style` 表" | 明确写单文件，按 `hostHash` 隔离 | 零 Room 迁移、零新表 |
| 3 | 写"2 秒切快照且在线请求不中止" | 超时后前台切快照（必然打断同 WebView 请求），另派 `BackstageWebView` 后台续载 | `BottomWebViewDialog.kt:1682` 对同一 `currentWebView` 调 `loadDataWithBaseURL` 会取消在途请求 |
| 4 | 读路径不删、过期全靠 `prune()`，未补触发入口 | 三处显式触发：写入后、进阅读页、改 TTL 后 | `maybePrune()` 目前只在 `put()` 写入时跑（`Store:370`，10 分钟节流） |
| 5 | 对"模板模式"留待确认 | 已核实 `isEpubCoreMode()` 即 `book.usesDirectReader`，涵盖 EPUB 与页面模板文本书 | `TextReadEnginePolicy.usesDirect(isEpub, isOrdinaryText, epubUsesCore…)` |
| 6 | 预算写"可配置"、留 B-2 离线头像开关 | 预算改内部常量；B-2 移出本次范围 | 不新增 `PreferKey`/UI |

### v1 → v2（保留：体积重算摘要）

- 以 100KB 实测基准重算体积，方案 B 从"逐条内联（3 章 139MB 爆盘）"改为"每书共享 CSS 注入（3 章 24.1MB）"，单书上限 32MB → 64MB，内存缓存口径对齐磁盘窗口。
- 沿用 `ReviewPrunePolicy`（URL 集合 + 两次连续前进），放弃 `chapterIndex` 减法与 3 秒计时器；读路径过期在线视未命中、离线仍可读；补事件链前置为阶段 0。

## 1. 现网根因诊断（已逐行核实）

### 1.1 四条断链

1. **时序脱节（根因）**：`ReviewWindowPrefetcher.kt:218` 调 `BookHelp.getContent`（纯本地读文件），章节未下载完拿到 `null` 直接静默返回；`BookHelp.saveContent()` 虽发 `EventBus.SAVE_CONTENT`，但全仓无订阅方唤醒评论预热。
2. **单通道死等 + 翻章中断**：`ReviewSnapshotCapture.kt` 用 `Semaphore(1)`，`onPageFinished` 后 `1500ms` + 3 轮 `800ms` 稳定检测；翻章后 `durChapterIndex != centerIndex` 中止整轮。
3. **直出 / 模板模式绕过**：`isEpubCoreMode()`（= `book.usesDirectReader`）在 `upContent()` / `upContentAwait()` 提前返回，`commitEpubCoreDisplayedChapter()` / `syncEpubCoreProgress()` 均未触发预热与清理；原生 `upContentAwait()` 也只补了 `preheatReviewSnapshots()`、漏了 `maybePruneOldReviewCache()`。
4. **内容/期限/模式/入口偏离**：`buildCleanDomJs` 删 `<script>/<noscript>/<iframe>/<link>`；`BottomWebViewDialog` 两处 `ReviewLiteTemplate.apply`；`ReviewDataCapture` 仅认 `idea_comment`；`prune()` 硬编码 `RETENTION_DAYS = 30`；`NETWORK_FALLBACK_LOAD_TIMEOUT_MS = 5_000L`；`OFFLINE` 模式仍在；阅读页菜单 4 项而 `CommentConfigFragment` 缺有效期项。

### 1.2 体积实测基准

- 单条 ≈ 100KB，纯 DOM；离线无头像是现网行为而非回归。
- 本次只做原始 DOM + 共享 CSS（B-1），离线头像移出范围。

## 2. 需求约束（R1–R6）

| 编号 | 硬性要求 | 落地边界 |
| --- | --- | --- |
| R1 | 正文提前缓存 N 章，评论同步 N 章 | 窗口 `[dur, dur + min(preDownloadNum, 10)]`；`+1..+N` 受内部条数/字节预算约束，当前章优先 |
| R2 | 快照保留原始网页 | 原始 DOM + 按 `(book, 评论页 hostHash)` 共享 CSS 文件，展示时注入 `<style>`；不走 `ReviewLiteTemplate`/`ReviewDataCapture` 模板；离线无头像 |
| R3 | 有效期 1/3/5/7/30 天到期删除 | 读路径在线过期视未命中、离线仍可读；真删由 `prune()` 在写入 / 进阅读页 / 改 TTL 时执行 |
| R4 | 超过 2 章后旧章节删除 | 沿用 `ReviewPrunePolicy.selectUrlsToDelete` + 两次连续前进；豁免 `__book_tab__`；同步失效内存与角标缓存 |
| R5 | 只保留「联网优先（2 秒切快照）」与「快照优先」 | 删 `OFFLINE`（**有意放弃未命中严格零联网**）；`SNAPSHOT_FIRST` 零刷新；`NETWORK_FIRST` 2 秒切快照 + 后台续载 + 卡数门后弹 banner；删 `:1085` 自动切换 |
| R6 | 阅读页只留总开关 | 其余 5 项收口到 `CommentConfigFragment` |

## 3. 体积与内存预算（内部常量，不暴露配置）

3 章窗口、每章 80 条（240 条）：

| 内容策略 | 单条 | 3 章合计 | 对 64MB/书 |
| --- | ---: | ---: | --- |
| 现状（纯 DOM） | 100KB | 24.0MB | 38% |
| **本方案（纯 DOM + 共享 CSS）** | **100KB + ~0.1MB/书** | **24.1MB** | **38%，余 ~40MB** |
| 逐条内联 CSS（否决） | 180KB | 43.2MB | 吃 2/3 |
| 逐条内联头像（否决） | 580KB | 139.2MB | 超限 2.2 倍 |

内部常量：

- 单书磁盘上限 `64MB`（约 654 条），全局 `128MB` 不变（LRU 至 90% 水位）。
- 前瞻章预算：`+1..+N` 每章最多 `80` 条或 `10MB`（先到为准）；当前章不限条数，仅受字节上限约束。
- 单书条数上限 `600` 条。
- 内存 LRU：`snapshotCache` 从 `12M` 字符改为按字节 `28MB` 或 `260` 条（覆盖 3 章窗口，避免频繁回读 SQLite）。

## 4. 共同底座设计

### 4.1 事件驱动预缓存（阶段 0）

- **双触发**：① `ReadBookActivity` 原生与直出/模板模式的章节就绪/切章回调统一触发 `preheatReviewSnapshots()` 与 `maybePruneOldReviewCache()`；② `BookHelp.saveContent()` 落盘后通知 `ReviewPrefetchScheduler.onChapterSaved()`。
- **窗口与优先级**：`[dur, dur+cap]`，按 `(chapterIndex - dur, paragraphOrder)` 升序；翻章只取消滑出窗口（`< dur`）的任务，保留在途任务并追加新入窗章节。
- **低速受控**：后台独立信号量（默认 1）；前台弹窗期间暂停派发；**批次之间/跨书源** 400–800ms 抖动（不要每条气泡都抖）；429/403/连续超时按书源退避。

### 4.2 TTL 真删除与 2 章清理

1. **TTL**：`prune()` 的 `RETENTION_DAYS` 改读 `AppConfig.reviewSnapshotTtlDays.coerceIn(1, 30)`（历史 `0` → `3`）。三处触发：`put()` 后、进阅读页、改 TTL 后（强制跳过节流）；共用 `PRUNE_INTERVAL_MS`（10 分钟）。
2. **读路径**：在线且过期 → 未命中（联网并回写）；离线且过期 → 仍展示旧快照；不在读路径删库。
3. **2 章清理**：沿用 `pruneOldChaptersIfSequential()` + `ReviewPrunePolicy`（两次连续前进 + URL 集合差集 + `chunked(500)`），豁免 `BOOK_TAB_CHAPTER_URL`，清理后 `invalidateBookCache`。

### 4.3 两种打开模式与 2 秒竞态

- **枚举收敛**：只留 `NETWORK` / `SNAPSHOT_FIRST`；历史 `OFFLINE` 归一为 `SNAPSHOT_FIRST`。
  > **语义取舍（写明）**：删除 `OFFLINE` 等于放弃"未命中严格零联网 + 提示"这一体验——`SNAPSHOT_FIRST` 未命中会直接联网。这是按 `3B` 有意收敛，不是顺手删。
- **快照优先**：查本地未过期快照（离线允许过期）→ 命中即内存直传、`networkRefresher = null`、零网络；未命中走联网，成功后静默回写。
- **联网优先（2 秒竞态 + 后台续载）**：
  1. `NETWORK_FALLBACK_LOAD_TIMEOUT_MS` 5_000 → 2_000。
  2. 2 秒内首帧可见（`onPageCommitVisible`）→ 取消计时器，正常展示并静默回写。
  3. 超时 → 前台 `currentWebView` 切本地快照（`offlineMode = true` 停挂起请求）；同时在 IO 协程派发一次后台续载（`BackstageWebView`，需先把 `BookImgClick.fetchOnlineHtml` 从 `private` 提为 `internal`）。
  4. 续载返回后**先过卡数门**：

     ```text
     val cards = countCards(html); val replies = countReplyItems(html)
     val ok = ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
         existingHtml = 当前展示的快照 html,
         refreshedCardCount = cards,
         refreshedReplyItemCount = replies,
         cacheReplies = AppConfig.cacheReviewReplies,
     )
     ok → pendingNetworkRefresh = url to html; showUpdateBanner()
     !ok → 记 debug 日志，不弹 banner、不写 pending
     ```

     点击切换前**再跑一次同一函数**（防止期间变化）。
- **同批删除的旧分支**：
  - `BottomWebViewDialog:1084/:1091` 的自动切换分支，以及 `isUserBusyInWebView` 的 300ms busy 判定（仅服务自动切换）。
  - `ReviewSnapshotRefreshPolicy.decideRefreshUiAction` 与 `RefreshUiAction` 枚举（删除后无消费方）。
  - `SNAPSHOT_FIRST` 的 `buildNetworkRefresher` 与 SWR 测试。
  - `evaluateRefreshDetail` 若重写后无消费方则一并删（保留需在 PR 说明用途）。
  - **保留**：`shouldOverwriteSnapshot`（卡数门）、`sanitizeForSnapshot`（回写前净化）、`contentFingerprint`（单测用）。

### 4.4 UI 收口

- 阅读页菜单只留 `menu_sync_cache_review`（`ReadMenuComposeComponents.kt:936`），移除 `:945/:957/:971` 与 `ReadBookActivity` 的 `showReviewOpenModeDialog` / `showReviewSnapshotTtlDialog` / `togglePreheatWifiOnly`。
- `CommentConfigFragment` 收口 6 项：总开关、打开模式（2 选 1）、有效期（5 选 1，改后立即异步清理）、仅 Wi-Fi 预热、2 章自动清理（默认开）、清空全部（显示真实占用）。

## 5. 架构决策与实现细节

| 维度 | A：MHTML（否决） | B：共享 CSS 单文件 HTML（采用） | C：资源录制（否决） |
| --- | --- | --- | --- |
| 还原度 | 高（含字体/图） | 原始 DOM + 原始生效 CSS（无头像，与现状一致） | 最高（含 JS 交互） |
| 数据库迁移 | 需路径列 | **零 Room 迁移** | 需资源表 + GC |
| 3 章 240 条 | 72–240MB | **24.1MB** | ~27MB |
| 主要风险 | ROM 对 MHTML 的暗坑 | ~150 行冻结/采集逻辑 | POST/签名回放白屏 |

### 5.1 抓取与渲染

1. **DOM 稳定检测**：`MutationObserver` 静默 350ms 触发完成（最长 3000ms 截断），替换 `1500ms + 800ms×3`。
2. **共享 CSS 采集**：
   - 收集生效 `<style>` 文本与 `<link rel="stylesheet">` 的绝对 URL；外链用 OkHttp 按 URL 拉取（带书源 UA/Cookie，内存按 URL 去重，整书只拉一次）。
   - **按原出现顺序拼接**（层叠顺序不能乱）；拼接前剥掉 `@font-face` 与 `url(...)`（`offlineMode` 下这些请求会被拦，保留只会裂图/字体回退导致布局跳动）。
   - `hostHash = MD5(评论页 host).take(12)`——取 `ReviewPage.url` 的 host（不是书源 host）；写 `<book cache>/review_style/style_<hostHash>.css`（**新目录，不碰 `reviews/`**）。
   - 换源导致 host 变化时旧文件成孤儿：**接受**（每个 ~100KB，`clearCache(book)` 会随书删除），不做引用扫描。
3. **引擎标识与迁移**：
   - 常量 `ReviewSnapshotStore.ENGINE_WEB_V3 = "web_v3"`；**抓取侧（`ReviewSnapshotCapture.kt:291`）与回写侧（`BottomWebViewDialog.kt:1122`）都写它**。
   - 迁移判据集中在 `ReviewSnapshotStore.isLegacyEngine(engine)`：**只把 `"web"`（含空串）判为旧版**；`"data"` 在阶段 2 退役 data 引擎前保持有效——否则 `idea_comment` 源会永远判旧、每次打开重抓。
   - 旧版处理：在线视为未命中并重抓替换；离线降级展示（可用性优先）。
4. **快照 HTML**：仅剥离 `<script>/<noscript>/外链 <link>`，保留 DOM 与 class，在 `<head>` 末写占位 `<!--legado-review-style:<hostHash>-->`；展示时用它替换成 `<style>` 后 `loadDataWithBaseURL`，不再 `ReviewLiteTemplate.apply()`。
5. **样式缺失兜底**：文件缺失或解析失败 → 无样式展示 + 标记下次在线重抓，不阻断阅读。

## 6. 改动映射

| 文件 | 改动 |
| --- | --- |
| `help/review/ReviewPrefetchScheduler.kt`（新） | 事件驱动队列、窗口保留、批次抖动、前台让路、退避 |
| `help/book/BookHelp.kt` | `saveContent()` 后通知 `onChapterSaved` |
| `ui/book/read/ReadBookActivity.kt` | 原生与直出/模板路径补预热/清理/进页 `prune()`；删 3 个弹窗方法 |
| `help/review/ReviewSnapshotCapture.kt` | `MutationObserver`；替换 `buildCleanDomJs`；采集并落 `review_style/style_<hostHash>.css`；写 `ENGINE_WEB_V3` |
| `help/review/ReviewSnapshotStore.kt` | 常量（`ENGINE_WEB_V3`、`STYLE_DIR_NAME`、预算）；`prune()` 真 TTL；`isLegacyEngine`；样式文件读写接口；单书 64MB/600 条；内存口径 |
| `help/review/ReviewPrunePolicy.kt` | 逻辑不变，补预算相关纯函数与测试 |
| `help/book/BookImgClick.kt` | `NETWORK_FALLBACK_LOAD_TIMEOUT_MS = 2_000L`；`fetchOnlineHtml` 提为 `internal`；`SNAPSHOT_FIRST` 去 `networkRefresher`；删 `OFFLINE` 分支 |
| `ui/widget/dialog/BottomWebViewDialog.kt` | 注入样式；停用 `ReviewLiteTemplate`；2 秒切快照 + 后台续载 + 卡数门；**回写写 `ENGINE_WEB_V3`**；删自动切换与 busy 判定 |
| `ui/book/read/ReadMenuComposeComponents.kt` | 只留总开关 |
| `ui/config/CommentConfigFragment.kt` | 6 项收口（补有效期） |
| `AppConfig.kt` / `PreferKey.kt` / `strings.xml` | 移除 `OFFLINE`；TTL 预设 1/3/5/7/30；中英同步 |

## 7. 分阶段实施

| 阶段 | 内容 | 风险 | 验收 |
| --- | --- | --- | --- |
| **0** | 补事件链（`saveContent` 入队 + 直出/模板补触发） | 低 | 读第 N 章后日志确认 `N/N+1/N+2` 依次落库 |
| **1** | 存储与清理：TTL 真删除（三入口）、64MB/600 条、内存口径、`ENGINE_WEB_V3` 与 `isLegacyEngine` | 低 | 单测：TTL 1/3/5/7/30、离线可读旧快照、`__book_tab__` 豁免、目录前插不误删、预算截断；**`data` 快照不被判旧**、**回写后再次打开不重抓** |
| **2** | 抓取与渲染：共享 CSS（保序、剥 `url()`）+ 稳定检测；停用 `ReviewLiteTemplate`；data 引擎验证后再删 | 高 | 断网打开排版与在线一致；单条 ≤120KB；每书样式 ≤300KB |
| **3** | 打开模式：2 秒竞态 + 后台续载 + 卡数门；删自动切换与 `OFFLINE` | 中 | 弱网 2 秒切快照不白屏；恢复后弹条且不自动跳页；**续载卡数少于快照时不弹条**；`SNAPSHOT_FIRST` 零请求 |
| **4** | UI 收口 + 门禁 | 低 | 阅读页仅 1 开关；「我的」6 项可用；门禁全绿 |

**门禁（改到即必跑）**

```bash
./gradlew compileAppDebugKotlin
python3 tools/check_settings_mapping.py          # TTL 预设/设置项调整
python3 tools/check_r58_resources.py             # 字符串增删
python3 tools/check_ui_component_governance.py   # ReadMenu/CommentConfig 等 Compose 组件
```

## 8. 风险与防线

| 风险 | 防线 |
| --- | --- |
| 引擎标识判旧导致"永远重抓" | 抓取与回写共用 `ENGINE_WEB_V3` 常量；`isLegacyEngine` 只作废 `web`；单测覆盖"回写后再次读取不触发重抓" |
| 续载页比快照少（未展开楼中楼） | banner 与切换都过 `shouldOverwriteSnapshot` 卡数门；不通过不弹条 |
| 共享 CSS 缺失或与 DOM 不匹配 | 注入前校验文件存在；缺失降级无样式并标记重抓，不阻断 |
| 多份 CSS 合并破坏层叠 | 按原 `<link>` 顺序拼接；`url()`/`@font-face` 剥离后不会因拦截失效产生布局跳动 |
| 单章段评过多拖垮窗口 | 当前章不限条数，`+1..+N` 80 条/10MB；单书 64MB/600 条 LRU |
| 换源后样式文件孤儿 | 接受（每 host ~100KB），`clearCache(book)` 随书清理 |
| 2 秒超时后台续载多一次请求 | 仅在真正超时切快照时派发一次；2 秒内出首帧零额外开销 |
| `ReviewDataCapture` 早删影响 `idea_comment` 源 | 阶段 2 先并存，真机验证后整块删 |
