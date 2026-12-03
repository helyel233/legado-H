# 评论缓存红点、已读评论自动清理与常规底栏材质适配（v4 · 评审后修订）

> **状态**：D1 红点、D2 清理、D3 底栏前 3 个 PR 已落地（`6dc2c8a33` 红点、`51a10034b` 清理、`d1b47a161` + `d9eca8de6` + `7a965314f` 底栏）；本文件保留作设计与验收记录。
> **代码基线**：`main @ aa799fb57`（3.5.x），落地后推进到 `7a965314f`
> **本版定位**：保留 v3 的两处逻辑修正（`lastChapterIndex` 顺序前进判据、分片删除规避 SQLite 参数上限）；本版撤回 v3 对组件门禁的错误判断、把跳章余量从 1 章放宽到 2 章、补齐 `BookChapterDao` 的 url 投影实施细节与资源门禁。

## 交付拆分

| 交付 | 内容 | 风险 | 依赖 |
| --- | --- | --- | --- |
| **D1 红点** | 三层靶子 → 单一实心点 | 低（纯绘制） | 无 |
| **D2 清理** | 自动删除 2 章前的评论缓存 | 中（删数据） | 无（可与 D1 并行） |
| **D3 底栏** | 常规底栏接入四态材质与 `BOTTOM_BAR` 参数 | 高（共享玻璃原语） | 无，但必须拆 3 个 PR |

三份不共享代码路径，合并提交只会让回滚变难。

---

## 0. 修订记录（v1 → v2 → v3 → v4）

| # | 旧版做法 | 修正 | 依据 |
| --- | --- | --- | --- |
| 1 | v1：三件事写在一份方案里一起交付 | v2：拆成 D1/D2/D3 三份独立交付，D3 再拆 3 个 PR | 三者无共享代码路径；共享提交无法单点回滚 |
| 2 | v1：`topCornersOnly` 只把 outline 底边外扩 | v2：**同时拆「着色器半径」与「裁剪半径」两个字段**：topCornersOnly 时着色器半径 = 0、裁剪半径 = 顶圆角 | `StableLiquidGlassView` 的 `cornerRadius` 同时喂 shader 与 outline；只改 outline，底部两角依旧透明透壁纸 |
| 3 | v1：底栏只提去掉残留 elevation | v2：补 standard 态**整套 layout params**：`layout_marginEnd`（10dp）、锚点、`elevation`（12dp）、高度 | `activity_main.xml:43-51` 是悬浮态参数；standard 模式下 `search_button_container` 为 `GONE` |
| 4 | v1：清理按 `chapterIndex < keepFrom` 删除 | v2：改为**按当前目录的 `chapterUrl` 集合**判定 | `ReviewSnapshotStore` 主键是 `chapter.url + buttonSrc`，目录前插后 `chapterIndex` 不可信 |
| 5 | v1：清理挂在 `runPrefetchWindow` 里 | v2：与预取**解耦**，放到换章回调（见 §3.4） | `runPrefetchWindow` 受 `canRun` 门控，WiFi-only 移动数据或总闸关闭时清理会失效 |
| 6 | v2：`keepFrom = min(sessionMin, dur) - 2` | v3：改为每书记录 `lastChapterIndex`，仅顺序前进才触发 | `sessionMin` 单调不增，顺序连读 1→100 全程卡在 1，`keepFrom` 恒为 0、永不清理 |
| 7 | v2：`DELETE ... WHERE chapterUrl NOT IN (:keepUrls)` | v3：先反查 `chapterUrlsForBook`，Kotlin 求差集，再按 500 条分片 `IN` 删除 | 3,000 章长篇时 `keepUrls` 超 SQLite 绑定参数上限（旧库为 999）会抛 `SQLiteException` |
| 8 | v1：只写「囤书党可一键关」 | v2：明确写清**点击抓取与预取同表不可区分，都会被清理** | 否决方案 C 的 `source` 列后无区分手段 |
| 9 | v1：单边描边用 LayerDrawable ±1dp | v2/v3：改为底栏顶部 1dp 高 `View` 分割线；顶圆角弧段无描边作已知取舍 | 避免为可选圆角弧段手写自定义 `Drawable` |
| 10 | v1：§4 留两个视觉待定项 | v2：直接拍板**显示标签 + 不做胶囊**；**默认顶圆角 0dp** | 见 §4.6 |
| 11 | v3：`check_ui_component_governance.py` 尚未落地，注释掉 | **v4：撤回该判断——脚本已于 12-01 落地并接入 `verify.yml`，恢复为必跑** | `tools/check_ui_component_governance.py`（17,483 B / 12-01）、`tools/ui_component_baseline.json`（12-03）、`AGENTS.md:12`、`docs/development-playbook.md:105`、提交 `aa799fb57`（收敛该门禁基线） |
| 12 | v1：估 6–7 文件 / 行号与 TTL 偏差 | v2：修正为 13–15 文件、实测行号、默认 3 天 TTL 只重抓不删盘 | 逐文件实测 |
| 13 | v3：跳章后顺序读 1 章即开始清理 | **v4：要求两次连续顺序前进才清理**，跳章后余量 2 章 | 误触目录跳过去随手翻一页再跳回来，不该丢原进度缓存 |
| 14 | v3：写「用轻量投影取目录 url」，默认投影已存在 | **v4：明确 `BookChapterDao` 没有 url 投影（只有 `SELECT *`），需新增 `chapterUrlsFrom`** | `chapters` 表列名是 `url`；`getChapterList` 会加载完整实体（正是 §3.2 要避免的） |
| 15 | v3：§7.1 列四个门禁 | **v4：补 `check_r58_resources.py`**（D2 改 `strings.xml`） | `AGENTS.md`：编辑字符串资源后必跑 |
| 16 | v3：未写跳章清理的不可逆后果 | **v4：§3.6 增加「跳章后继续读两章 → 原进度缓存永久删除，只能重抓」** | 与「纯快照模式下会看到无快照」是同类用户可感知后果 |

---

## 1. 诊断（保留 v1 结论，行号已复核）

### 1.1 红点「很丑」：两条链路都画三层同心靶子

- 书源原生气泡：`ImageColumn.drawReviewCacheMark`（`:110`）——halo 填充（`r + extra`）→ STROKE 环 → 内点（`0.62r`），半径 `side * 0.21`。
- 派生 `bubble://` SVG：`ParagraphBubbleRenderer.injectCachedMark`（`:104`）——外圈 `0.19`、内圈 `0.62`、halo 带 `stroke-width`。
- 两条链路都用主题强调色，14–18dp 小气泡上三层叠加 → 脏、抢眼。

### 1.2 自动清理：现状与三个必须规避的坑

- 现状：快照有**保鲜期**（`AppConfig.reviewSnapshotTtlDays`，默认 **3 天**，`AppConfig.kt:66`）+ 单书 32MB / 全局 128MB LRU（`ReviewSnapshotStore.kt:86`、`:89`）。注意 TTL 只决定「下次是否重抓」，**不删除文件**——2 章之前的老章节缓存会一直占空间，直到容量淘汰。`ReviewWindowPrefetcher.runPrefetchWindow` 只向前预取，从不清理。
- 坑 1：书评以 `chapterUrl = "__book_tab__"`、`chapterIndex = 0` 存在，按章号删除会先删书评。
- 坑 2：跳章 / 目录瞄一眼结尾就删，会把原进度前后的缓存团灭。
- 坑 3：用户手动点击抓取的快照与预取快照同表同构，删除不可区分。

### 1.3 常规底栏：五条根因（第 5 条表述已修正）

1. **玻璃管线被旁路**：`MainActivity.isLiquidOrFrostedGlassActive()`（`:799-801`）对 `isStandardBottomMode()` 直接返回 false；`setupLiquidGlassInternal()` 的 standard 分支把 `bottomNavigationGlassView` 置 `GONE`。
2. **实底沿用旧图标包半透明口径**：`createStandardBottomShellDrawable()`（`:2143`）取 `NavigationBarIconConfig.currentEntry(...).config.opacity`（默认 72%–76%），`cornerRadiusPx = 0f`。
3. **四边描边 + 悬浮态阴影**：`GlassMaterialPreset.createSolidShellDrawable` 用 `GradientDrawable.setStroke` → 四边 1dp；`bottom_navigation_glass` 在 XML 里带 `elevation = 12dp`、`layout_marginEnd = 10dp`。
4. **选中指示器割裂**：780ms 后淡出（`:2506`），且 `labelVisibilityMode` 两分支都写死 `UNLABELED`（`:1074-1078`）。
5. **圆角能力受限（表述修正）**：`StableLiquidGlassView` 的 `cornerRadius` 是**单一值**，同时驱动着色器（`Config.Overrides.cornerRadius`）与 outline 裁剪；`LiquidGlassSpec` 本身不含半径字段。所以「贴底只圆顶角」不是改一个 outline 就能实现，见 §4.1。

---

## 2. D1：红点改为纯实心点（先做）

**2.1 颜色**：新增 `resolveCachedMarkColorInt()` 保持单一入口——常规 `0xFFFF3B30`；`AppConfig.isEInkMode` 时 `0xFF000000`（不透明纯黑）。暗色下不再做第二轮亮度微调，一个红色常量走到底。

**2.2 SVG 路径**：`injectCachedMark` 删掉三层，只留一个 `<circle>`：`r = min(width, height) * 0.14f`，`cx = minX + width - r * 1.05f`，`cy = minY + r * 1.05f`，`fill` 为红点色、无 `stroke`。

**2.3 原生路径**：`drawReviewCacheMark` 与 SVG 同几何——`radius = (side * 0.14f).coerceAtLeast(2.2f.dpToPx())`，`cx = rectF.right - radius * 1.05f`、`cy = rectF.top + radius * 1.05f`，一次 `Paint.Style.FILL` 的 `drawCircle`。删除 `contrastHaloColorInt` / `contrastHaloHex`（改前先 grep 调用方，目前只在两处绘制里用）。

**2.4 缓存键**：`cacheKey`（`:44`）里的 `#cached:` 后缀（`:64`）改为 `#cached_dot:`，保证升级后旧靶子位图立即淘汰。

**2.5 验收**：单测覆盖「eInk 返回纯黑 / 常规返回红」「SVG 只含 1 个 circle 且无 stroke」；真机看亮/暗/墨水屏下 14dp 气泡的点是否仍可辨（必要时把 `0.14` 调到 `0.16`，不要回到描边方案）。

---

## 3. D2：自动清理

### 3.1 开关

- `PreferKey.autoPruneOldReviewCache`；`AppConfig.autoPruneOldReviewCache`（默认 `true`）。
- `CommentConfigFragment` 在 `syncCacheReview` 行（`:68`）下方加一行，仅在 `cacheEnabled == true` 时显示；文案：「自动清理当前阅读 2 章之前的评论缓存（保留书评）」。
- 新增设置项后必须跑 `check_settings_mapping.py`，并确认 `SettingsSearchIndex`／备份同步项是否需要登记。

### 3.2 判定键与分片删除：按当前目录 url 反查，规避 SQLite 参数上限

`ReviewSnapshotStore` 的主键是 `chapterUrl + buttonSrc`，`chapterIndex` 只是兼容/展示字段——目录前插一章后，行的 `chapterIndex` 会与当前目录错位，按它删会**误删当前章的缓存**。

同时**不能**直接写 `DELETE ... WHERE chapterUrl NOT IN (:keepUrls)`：3,000 章长篇小说读到第 10 章时，`keepUrls` 近 3,000 条，超过旧版 SQLite 的绑定参数上限（999）会直接抛 `SQLiteException`。

**安全做法（反查已缓存集合 + 500 条分片）**：

1. 先调现有 `ReviewCacheDao.chapterUrlsForBook(bookUrl)`（`:41`，只返回真正有评论缓存的章，通常仅几章到几十章）；为空直接返回 `0`。
2. 取当前目录 `index >= keepFrom` 的 `chapterUrl` 集合 `keepUrlSet`。**`BookChapterDao` 目前没有 url 投影**（只有 `SELECT *` 两条），需新增：

   ```kotlin
   @Query("SELECT url FROM chapters WHERE bookUrl = :bookUrl AND `index` >= :start ORDER BY `index`")
   fun chapterUrlsFrom(bookUrl: String, start: Int): List<String>
   ```

   直接用 `getChapterList(...)` 会把几千个 `BookChapter` 实体加载进内存，正是要避免的。`keepUrlSet` 为空时跳过。
3. 在 Kotlin 中算差集：`toDelete = cachedUrls.filter { it != BOOK_TAB_CHAPTER_URL && it !in keepUrlSet }`；为空直接返回 `0`。
4. 非空时按 `chunked(500)` 分片调用单条新 DAO 方法删除：

   ```kotlin
   @Query("DELETE FROM review_cache WHERE bookUrl = :bookUrl AND chapterUrl IN (:chapterUrls)")
   fun deleteByChapterUrls(bookUrl: String, chapterUrls: List<String>): Int
   ```

   500 已远低于任何版本的绑定参数上限，无需按 API 版本分支。

### 3.3 内存缓存失效

删库且 `removed > 0` 后调用现有 `ReviewSnapshotStore.invalidateBookCache(bookUrl)`（`:509`，内部含 `invalidateBadgeCacheForBook`），并清理 `lastAccessAtCache` 中该书键。不要逐条删 `snapshotCache`——整书失效更简单且不会漏。副作用是当前章的进程内快照也会被清掉、下次打开回读一次数据库，可接受。

### 3.4 触发点：与预取解耦

**不要**放在 `runPrefetchWindow` 里：它首行 `if (!canRun(book)) return`，而 `canRun` 在「仅 WiFi 预热 + 移动数据」「`syncCacheReview` 关闭」「视频书」三种情况下返回 false，清理会永远不跑。

放在 `ReadBookActivity` 章节内容加载完成（现有 `preheatReviewSnapshots()` 调用点附近，`relativePosition == 0` 分支），先判开关、再判是否需要清理，`withContext(IO)` 执行。

### 3.5 判据：两次连续顺序前进才清理

每书在**进程内**记录最近两次加载的章节序号（放在 `ReviewSnapshotStore` 的伴随对象或独立 `ReviewPruneTracker` 里，**不要**放 Activity 字段——旋屏重建会重置）：

```text
prev      = lastIndex[bookUrl]        // 上一次加载的章
prevPrev  = secondLastIndex[bookUrl]  // 上上一次

secondLastIndex[bookUrl] = prev
lastIndex[bookUrl]       = durChapterIndex

forwardOnce  = prev != null && (durChapterIndex - prev) in 1..2
forwardTwice = forwardOnce && prevPrev != null && (prev - prevPrev) in 1..2

if (forwardTwice && durChapterIndex > 2) keepFrom = durChapterIndex - 2 else 跳过本次清理
```

推演：

- **冷启动首章**（`prev == null`）：只记录，不删。
- **顺序连读 1→2→3→4…**：第 2 章只记录；第 3 章 `forwardTwice` 成立 → 删 `< 1`；第 4 章 → 删 `< 2`，此后滚动清理。
- **目录跳过去瞄一眼再回来**（5→50→5）：5→50 差值 +45 不删；50→5 差值 −45 不删；回到 5 后 `prevPrev` 是 50，还要再顺序读两章才会重新开始清理，余量比 v3 的 1 章更宽。
- **真的跳到远处并继续读**（5→50→51→52）：50、51 不删；读到 52 时两次顺序前进成立 → 删 `< 50`，即 5..49 被删。这是「已切换进度」的语义，但**不可逆**，见 §3.6。

零计时器、零持久化；`shouldPrune(prevPrev, prev, cur)` 与 `keepFrom(cur)` 都做成纯函数即可免 Robolectric 单测。

### 3.6 边界与必须写进文案的事实

- 书评（`__book_tab__`）永不删。
- 点击抓取的快照同样会被清理，且与预取快照不可区分——这是本方案接受的取舍（方案 C 的 `source` 列被否决）。
- **跳章后继续读两章 → 原进度（跳章前读过的章）缓存被永久删除**，只能下次联网重新抓；纯快照模式下会看到「无本地快照」。这一条与「点击抓取也会被删」一起写进设置项说明。
- 清理是缓存清理，不是归档；删除不做回收站。
- 开关关闭后立即停止清理，不做「关掉前先补一次」。

### 3.7 单测

- `shouldPrune`：首章、第 2 章、第 3 章、单次前进、两次连续前进、跳章（+45 / −45）、`durChapterIndex < 2`。
- `keepFrom`：0/1/2 边界。
- 删除集合：书评豁免、`cachedUrls` 为空、`keepUrlSet` 为空、目录前插后不误删当前章。
- 开关关闭时不调用 DAO。

> 纯函数放在 `ReviewPrunePolicy`（`shouldPrune` / `keepFrom`），`AppConfig` 只在调用侧读，不要进纯函数。

---

## 4. D3：常规底栏

### 4.1 半径拆字段（核心，先做，单独 PR）

现状：`StableLiquidGlassView` 的 `cornerRadius`（`:45`，默认 40dp）同时决定 shader 圆角（`overrides()` → `.cornerRadius(shaderCornerRadius)`，`:285`；夹紧在 `:296-299`）与 outline（`:57`），且 `applyRoundedOutline()` 在 `cornerRadius <= 0` 时直接关掉裁剪（`:188-193`）。

后果：只把 outline 底边外扩，**shader 仍在四角画圆角**，底部两角像素透明、壁纸从缺口透出——正是要修掉的观感。

改法：

```kotlin
private var clipCornerRadius = 40f.dpToPx()     // outline 裁剪
private var shaderCornerRadius = 40f.dpToPx()   // 着色器；topCornersOnly 时置 0
private var topCornersOnly = false

fun setTopCornersOnly(enabled: Boolean) {
    topCornersOnly = enabled
    shaderCornerRadius = if (enabled) 0f else clipCornerRadius
    applyRoundedOutline(); applyConfig()
}
```

- `roundedOutlineProvider`：`val extra = if (topCornersOnly) clipCornerRadius else 0f`，`setRoundRect(0, 0, w, h + extra, clipCornerRadius)`；
- `applyRoundedOutline()` 的早退条件改为按 `clipCornerRadius` 判断（否则 shader 半径置 0 会连带关掉裁剪）；
- `effectiveShaderCornerRadius()` 读 `shaderCornerRadius`；
- 外部 `cornerRadius` setter（`:111`）的 `coerceIn(0, h/2)` 行为保留，并同步写入 `clipCornerRadius` / `shaderCornerRadius`（未 topCornersOnly 时两者相等）。

**验证**：API 33+ 真机截图，玻璃态常规底栏底部两角必须是实心（无透壁纸缺口）、顶部两角圆滑；悬浮底栏 `topCornersOnly = false` 行为逐值不变。

### 4.2 standard 态 layout params

`bottom_navigation_glass`（`activity_main.xml:43-51`）是悬浮态参数：`layout_marginEnd = main_bottom_bar_gap`（10dp）、`elevation = main_bottom_bar_elevation`（12dp）、`constraintTop/Bottom` 锚在 `search_button_container`——而 standard 模式下 `search_button_container` 被置 `GONE`（`MainActivity:1063`）。

进 standard 态时必须同时改写：`layout_marginEnd = 0`、`elevation = 0`、底部贴合 parent、宽度全屏、高度用 `main_bottom_standard_height`（66dp）。否则会出现「玻璃层宽度少 10dp、位置跟着 GONE 的锚点漂移、还带 12dp 阴影」。

### 4.3 四态渲染

放开 `isLiquidOrFrostedGlassActive()` 里的 `isStandardBottomMode()` 阻断（**保留** `isEInkMode` 与 `isSidebarMode` 阻断），然后按 `effectMode`（`BOTTOM_BAR` Scope 覆写优先，否则 `resolvedExploreGlassMode()`）分四态：

| 档位 | 做法 |
| --- | --- |
| 液态 / 磨砂（`GLASS`/`FROSTED`） | 启用 `bottomNavigationGlassView`（`setTopCornersOnly(true)`、`cornerRadius = standardTopRadius`、`pixelSafePill = false`），叠加同源壳层（顶圆角 + 仅顶边分割线） |
| 透明无玻璃（`CLEAR`） | 不绑玻璃，铺 `GlassMaterialPreset.clearSurfaceColor(bottomBackground)` + 顶圆角 + 顶分割线 |
| 实底（`solid`） | 不绑玻璃，消费 `bottomScope` 的不透明度（未覆写时**完全不透明**），不再读 `NavigationBarIconConfig.config.opacity` |
| 墨水屏（eInk） | 纯不透明底色 + 1dp 顶部分割线，零玻璃零阴影（现有分支保留，只需把 `createStandardBottomShellDrawable` 的 opacity 口径换掉） |

### 4.4 描边与阴影

- 四边描边（`setStroke`）改为**底栏顶部一个 1dp 高的 View** 当分割线，颜色取 `bottomBarBorderColor()`；左右底三边不再有任何线。
- **已知取舍**：默认 `panelRadiusDp = 0dp` 时顶边直线完整；用户显式调大顶圆角时，直线 View 会在左右顶圆角处被外层 outline 裁切（仅平直顶边有线、弧段无描边），本轮不为此手写自定义 `Drawable`。
- `bottom_navigation_glass` 进 standard 态后 `elevation = 0f`（见 §4.2）。

### 4.5 壁纸

用户设了 `bottomBarBgImage` / `bottomBarBgImageN` 或导航栏包壁纸时：`bottomNavigationWallpaper` 按与底栏相同的顶圆角裁剪（它是 ComposeView，形状要加在外层容器上）；`solid`/`CLEAR` 档正常叠加；`GLASS`/`FROSTED` 档优先保留用户壁纸，不要被玻璃盖死。

### 4.6 已拍板的视觉细节

1. **标签 + 无胶囊**：`LABEL_VISIBILITY_LABELED`，隐藏 `bottomNavigationIndicatorContainer`；选中态只做图标与文字的高亮（不用 780ms 淡出的胶囊）。
   - 理由：五个图标不标文字只能靠猜；半透明胶囊叠在玻璃/壁纸上需要单独的对比度处理，而现在的 780ms 淡出正是「色块闪一下」的来源。胶囊等玻璃管线验证完再单独评估。
   - 尺寸：`main_bottom_standard_height = 66dp`、`main_bottom_standard_icon_size = 24dp`——图标 + 10sp 标签在 66dp 内放得下，**先不改高度**；真机若文字被裁再 +8dp。亮壁纸下文字对比度单独测。
2. **默认顶圆角 0dp**：只有 `BOTTOM_BAR` 参数包显式调大时才有顶圆角。理由：贴底直角是 Android 常态；0 默认把 §4.1 的圆角风险从「所有用户」缩小到「显式开启了圆角的用户」。

### 4.7 API 分段

`LIQUID_GLASS_MIN_SDK = 33`（`LiquidGlassSpec.kt:23`），低于 33 只有磨砂/实底。验证矩阵要分「API 33+」与「API < 33」两段，否则「液态玻璃没效果」会被误判成回归。

### 4.8 PR 拆分

1. `StableLiquidGlassView` 半径拆字段 + `topCornersOnly`（只改原语，不改 MainActivity）；
2. MainActivity standard 态：layout params + 四态渲染 + 分割线 + 壁纸；
3. 标签与指示器。

---

## 5. 不纳入 / 延后

- `ReviewCache` 升表加 `source` 列（区分预取/点击）——否决，代价是 Room 迁移 + 缓存包导入导出兼容。
- 常驻淡色胶囊指示器——延后到 D3-②验证之后。
- 常规底栏用 Compose + `GlassPanel` 整体重写——否决，短期新代码量与回归面远大于收益。
- 侧边栏模式适配——本轮不动（`isSidebarMode()` 阻断保留）。

---

## 6. 风险

| 风险 | 防线 |
| --- | --- |
| 改 `StableLiquidGlassView` 影响所有玻璃面（顶栏/发现页/弹窗） | 只动 `topCornersOnly == true` 的分支，默认 false 逐值不变；API 33+ 真机对比截图（常规/悬浮底栏各一张） |
| standard 态玻璃层被 GONE 的锚点带走 | §4.2 的 layout params 随状态切换同步改写，切换浮/底栏后复查 |
| 清理按错键删掉当前章 | 只按 url 集合删；纯函数单测覆盖目录前插场景 |
| 清理在 WiFi-only 场景失效 | 触发点与 `canRun` 解耦（§3.4） |
| 跳章误删 | 两次连续顺序前进判据（§3.5），余量 2 章 |
| 长篇小说 SQLite 参数上限崩溃 | 反查 `chapterUrlsForBook` + 500 条分片 `IN` 删除（§3.2） |
| 清理轨迹状态放错位置 | `lastIndex` / `secondLastIndex` 放进程级持有者，不放 Activity 字段（旋屏会重置） |
| 点击抓取的快照被删 | 已知取舍，写进设置项文案（§3.6） |

---

## 7. 验收与门禁

**7.1 静态门禁**

```bash
./gradlew compileAppDebugKotlin
python3 tools/check_glass_governance.py             # D3：改 ui/glass / StableLiquidGlassView 相关
python3 tools/check_settings_mapping.py             # D2：新增 autoPruneOldReviewCache 设置项
python3 tools/check_r58_resources.py                # D2：改 values/ 与 values-zh/ 的 strings.xml
python3 tools/check_night_key_pairs.py              # 夜间/eInk 键对（D3 涉及 eInk 分支）
python3 tools/check_ui_component_governance.py      # D1/D3 改 Compose 组件与 MainActivity（AGENTS.md 强制）
```

> `check_ui_component_governance.py` 已于 12-01 落地、基线在 12-03 收敛，并接入 `verify.yml`——不要注释掉。改到已存在的命中行时，要么把该行迁移掉，要么在同 PR 显式更新 `tools/ui_component_baseline.json`。

**7.2 单测**：D1 颜色与 SVG 结构；D2 `shouldPrune` / `keepFrom` 与删除集合；D3 无纯逻辑可测，靠真机截图。

**7.3 真机矩阵**

- 红点：原生 + `bubble://` 气泡 × 亮/暗/墨水屏，14dp 下可辨、无重影。
- 清理：顺序读 3 章后回头，旧章红点消失、书评仍在；目录跳到尾章再返回，前面的缓存**仍在**（还要再顺序读两章才开始清理）；关掉开关后不再删。
- 底栏：四态材质 × 亮/暗 × 系统导航条 有/无 × API 33+/< 33；确认底部两角无缺口、无三边黑线、无阴影；切换浮/侧栏无残留；带底栏壁纸时不被玻璃盖死。
- 底栏标签：66dp 高度下图标+文字不被裁；亮壁纸下文字可读。

---

## 8. 落地顺序与文件量

| 步骤 | 内容 | 预估文件 |
| --- | --- | --- |
| 1 | D1 红点 | `ParagraphBubbleRenderer`、`ImageColumn`、相关测试 = 2–3 |
| 2 | D2 清理 | `PreferKey`、`AppConfig`、`CommentConfigFragment`、strings(2)、`ReviewCacheDao`、`BookChapterDao`（新增 url 投影）、`ReviewSnapshotStore`、`ReadBookActivity`、`ReviewPrunePolicy` + 测试 = 9–10 |
| 3 | D3-① 半径拆字段 | `StableLiquidGlassView`（+1 测试可选）= 1–2 |
| 4 | D3-② standard 态渲染 | `MainActivity`、`activity_main.xml`、dimens(可选) = 2–3 |
| 5 | D3-③ 标签与指示器 | `MainActivity` = 1 |

合计 14–16 个文件。每步一个提交，D3-① 必须独立提交，便于单点回滚共享原语的改动。
