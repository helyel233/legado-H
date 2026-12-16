# legado-H 全仓真实风险清单（症状驱动 / 只读扫描）

- **扫描目标**：`/Users/zego/个人/github/legado-H`（`HEAD: 3848a5aa6`）
- **预期负载假设**：单用户 Android 阅读应用，但包含高频并发场景（数百个第三方书源/订阅源并发解析、大体积 EPUB/TXT 本地解析、WebDAV/S3 云端备份与恢复、后台 WebView 抓取、桌面小组件与后台服务）。
- **结论摘要**：共筛选出 **15 条** 经源码与调用链实证的真实风险，按**用户可感影响**从高到低排列（安全/数据损坏/崩溃 → 主流程错乱 → 并发收尾/卡顿/泄漏 → 静默降级隐患）。

---

## 真实风险清单

### 1. S3 多容器密钥本地明文落盘，且备份加密失败时静默明文导出
- **位置**：`app/src/main/java/io/legado/app/lib/cloud/S3ContainerManager.kt` 的 `S3ContainerManager.saveContainersLocked()` 与 `S3ContainerManager.encryptForBackup()`（备份导出调用方：`app/src/main/java/io/legado/app/help/storage/Backup.kt` 的 `Backup.backupLocked()`）
- **症状**：用户配置的 S3 `secretKey` 与 `sessionToken` 在本地普通 `SharedPreferences` 中以明文 JSON 存储；导出加密备份时若加密步骤抛异常，明文密钥会被静默写进备份包并上传至云端。
- **触发条件**：（1）用户添加 S3 容器或旧版配置经 `S3ContainerManager.legacyContainer()` 自动迁移到多容器列表时，`saveContainersLocked()` 直接明文写入 `PreferKey.s3Containers`（绕过了原本保护 `s3SecretKey` 的 `SecurePrefs`）；（2）备份导出调用 `toEncryptedBackupJson(aes)` 时若 `aes.encryptBase64(value)` 失败，`encryptForBackup()` 通过 `.getOrDefault(value)` 返回原明文。
- **影响面**：所有启用 S3 云存储/备份的用户；一旦备份包或本地 SP 被读取，云存储对象读写密钥直接泄露。
- **证据强度**：强（源码实证 + 与 `Backup.kt` 中 `SecurePrefs.migrateKeys` 和 `encryptAiSecretField()` 的失败跳过策略形成直接反差）
- **建议动作**：（1）`encryptForBackup()` 失败时改为清空该字段或跳过整个容器并记入 `AppLog`（对齐 `Backup.encryptAiSecretField()`），严禁回退原明文；（2）本地存储 `PreferKey.s3Containers` 改由 `SecurePrefs` 或 `AiSecretCipher` 加密敏感字段后再落盘。

### 2. S3 备份跨密码恢复解密失败时，把密文当明文写回导致永久鉴权失败
- **位置**：`app/src/main/java/io/legado/app/lib/cloud/S3ContainerManager.kt` 的 `S3ContainerManager.decryptFromBackup()`（调用方：`app/src/main/java/io/legado/app/help/storage/Restore.kt` 的 `Restore.restoreConfig()`）
- **症状**：换机或更换备份密码恢复后，S3 容器看似恢复成功，但所有上传/下载持续报 403 签名错误，且用户界面里密钥框显示一长串乱码密文。
- **触发条件**：恢复一个由不同备份密码加密的备份包时，`aes.decryptStr(value)` 抛异常，`decryptFromBackup()` 通过 `.getOrDefault(value)` 把未解密的密文原样写回 `PreferKey.s3Containers`。
- **影响面**：跨设备或忘记旧备份密码执行恢复的 S3 用户（对比 `Restore.kt` 对 `SecurePrefs.migrateKeys` 明确要求“解密失败跳过该键，绝不能把密文当明文写入”）。
- **证据强度**：强（源码实证 + `Restore.kt` 同文件内前后策略不一致）
- **建议动作**：`decryptFromBackup()` 解密失败时返回空字符串 `""`（并向 `warnings` 记一条提示需重填 S3 密钥），绝不把原始密文落盘。

### 3. 后台 WebView 默认静默放行失效或伪造的 SSL 证书
- **位置**：`app/src/main/java/io/legado/app/help/http/WebViewSslHelper.kt` 的 `WebViewSslHelper.handleBackgroundSslError()`、`app/src/main/java/io/legado/app/help/config/AppConfig.kt` 的 `AppConfig.strictSourceTls`（调用方：`BackstageWebView.kt` 与 `ReviewSnapshotCapture.kt`）
- **症状**：后台 WebView 抓取书源网页或段评快照遇到证书过期、域名不匹配或中间人自签证书时，无任何提示直接继续加载并发送已保存的登录 Cookie/Header。
- **触发条件**：`AppConfig.strictSourceTls` 默认值为 `false`；用户在公共 Wi-Fi 或被劫持网络下触发后台 WebView 请求（书源 `webView: true` 规则、段评抓拍），`decideBackgroundAction(false)` 返回 `SslDecision.PROCEED` 并执行 `handler?.proceed()`。
- **影响面**：所有使用默认设置的阅读/段评用户，尤其是登录了付费或账号制书源的用户凭证安全。
- **证据强度**：强（源码实证 + `git log` 中 `cd94c06b3` 曾专项加固 TLS，但后台 WebView 默认值仍保持宽松放行）
- **建议动作**：将 `strictSourceTls` 默认值改为 `true`（仅允许用户针对旧书源主动开启兼容放行），或在后台放行时至少拒绝向证书异常域名发送登录 Cookie。

### 4. AI 凭据恢复解析异常时静默写回未解密密文
- **位置**：`app/src/main/java/io/legado/app/help/storage/Restore.kt` 的 `Restore.decodeAiSecretsFromBackup()`
- **症状**：恢复备份后，AI 供应商/生图/MCP 配置列表里仍保留 `enc:backup:v1:...` 密文串，UI 显示已配置密钥，但实际发起 AI 请求时持续鉴权失败。
- **触发条件**：备份中 `aiProviderList` / `aiImageProviderList` / `aiMcpServerList` 的 JSON 结构有部分字段异常导致 `GSON.fromJsonArray` 抛出异常，外层 `.getOrElse { ... rawJson }` 直接返回含备份密文前缀的原始 JSON 并被 `Restore.restoreConfig()` 写入 `SharedPreferences`。
- **影响面**：启用 AI 朗读/生图/MCP 并执行过跨版本备份恢复的用户。
- **证据强度**：中（单一源码链路实证，已核实调用方 `Restore.restoreConfig()` 直接将返回值写入 SP）
- **建议动作**：`decodeAiSecretsFromBackup()` 捕获解析异常时返回空串或跳过写入该键，并在恢复结果 `warnings` 中提示用户检查 AI 密钥配置，而不是把 `enc:backup:v1:` 密文写回本地配置。

### 5. 打开非 ZIP 或损坏 EPUB 时逐字节倒扫整个文件，导致加载线程长时间卡死
- **位置**：`modules/book/src/main/java/me/ag2s/epublib/util/zip/AndroidZipFile.java` 的 `AndroidZipFile.readEntries()`（调用方：`app/src/main/java/io/legado/app/model/localBook/EpubFile.kt` 的 `EpubFile.readEpub()`）
- **症状**：用户导入并打开一个损坏的 EPUB、截断文件或被误改 `.epub` 后缀的大文件（如几十 MB 的 PDF/图片/TXT）时，阅读页长期卡在“解析目录中”甚至拖死后台线程。
- **触发条件**：文件尾部不存在合法 ZIP EOCD 标记 `ENDSIG` 时，`readEntries()` 从 `length - 22` 开始逐字节 `seek(pfd, pos--)` + 4 字节读取，一直倒扫到文件偏移 `0`（无 65535 字节 ZIP 注释上限约束）；50 MB 文件将触发约 5000 万次 JNI `lseek` + `read` 系统调用。
- **影响面**：所有导入本地 EPUB 书籍的用户（`FIXME` 注释明确标出该缺陷且一直未修）。
- **证据强度**：强（源码实证 + `FIXME` 注释明确自述 + 真实调用链直达阅读页目录解析）
- **建议动作**：按 ZIP 规范限制 EOCD 搜索下界 `minPos = Math.max(0, length - ENDHDR - 0xFFFF)`，并将尾部最多 66 KB 一次性读入内存缓冲区扫描，彻底消除逐字节系统调用。

### 6. 发现页并发解析多书源分类时无锁读写普通 `HashMap`，且协程取消会永久污染分类缓存
- **位置**：`app/src/main/java/io/legado/app/help/source/BookSourceExtensions.kt` 的 `mutexMap` 与 `BookSource.exploreKinds()`（并发调用方：`HomepageModuleBuilder.kt`、`ExploreFragment.kt`）
- **症状**：（1）首页或发现页同时加载多个书源分类时偶发 `ConcurrentModificationException`、丢锁重复执行 JS 或数据错乱；（2）快速切换页面/取消加载后，部分书源的发现分类栏持续显示 `ERROR:Job was cancelled`，重启 App 或手动清缓存前无法恢复。
- **触发条件**：（1）`mutexMap` 是普通非线程安全 `hashMapOf<String, Mutex>()`，在 `Dispatchers.IO` 多协程并发读写 `mutexMap[bookSourceUrl]` 并写入新 `Mutex`；（2）`exploreKinds()` 内 `kotlin.runCatching { ... }.onFailure` 未放行 `CancellationException`，把取消异常当成规则错误拼成 `ExploreKind("ERROR:...")` 并由第 177 行 `exploreKindsMap[finalKey] = kinds` 写入进程级内存缓存。
- **影响面**：所有在发现页/首页启用多个动态 JS 发现书源的用户。
- **证据强度**：强（源码实证 + `BookSourceExtensions.kt` 为近期 5 次提交/3 次修复的高频返工热点）
- **建议动作**：将 `mutexMap` 改为 `ConcurrentHashMap<String, Mutex>()` 并用 `computeIfAbsent` 获取锁；在 `onFailure` 中先判断 `if (it is CancellationException) throw it`，且含 `ERROR:` 的失败结果不写入 `exploreKindsMap`。

### 7. 订阅源分类 JS 返回 `null`/`undefined` 或被取消时污染磁盘缓存，导致分类持续丢失
- **位置**：`app/src/main/java/io/legado/app/help/source/RssSourceExtensions.kt` 的 `RssSource.sortUrls()`（调用方：`app/src/main/java/io/legado/app/ui/main/rss/RssFragment.kt`）
- **症状**：使用 JS 动态生成分类的订阅源，一旦某次加载时未登录或网络抖动导致脚本返回 `null`/`undefined`/空串，此后每次打开该订阅源都只剩空白/默认分类，重启 App 也不恢复，直到手动清缓存。
- **触发条件**：`sortUrls()` 执行 `evalJS(jsStr).toString()` 后未校验结果合法性（对比 `BookSourceExtensions.isValidExploreKindsRule()`），直接把 `"null"`、`"undefined"` 或空字符串写入磁盘 `aCache.put(sortUrlsKey, str)`；同时 `kotlin.runCatching` 吞掉 `CancellationException`，在快速切换订阅源时将取消误判为加载失败并回退为默认源地址。
- **影响面**：所有使用动态 JS `sortUrl` 的 RSS 订阅源用户。
- **证据强度**：强（源码实证 + `RssFragment.kt` 为近期 7 次提交的高频返工热点）
- **建议动作**：写入 `aCache` 前校验返回值非空且非 `"null"`/`"undefined"`；在 `onFailure` 中重新抛出 `CancellationException`。

### 8. 首次在“关于”页打开调试悬浮球开关时，悬浮球完全不显示
- **位置**：`app/src/main/java/io/legado/app/ui/debuglog/DebugFloatingBallManager.kt` 的 `DebugFloatingBallManager.updateFloatingBallState()` 与 `onActivityResumed()`（调用方：`app/src/main/java/io/legado/app/ui/about/AboutFragment.kt`）
- **症状**：用户在“关于 → 调试日志”打开调试悬浮球开关后，界面无任何变化，悬浮球不会出现，必须离开当前页面再进入其他 Activity 才会显示。
- **触发条件**：开关默认为关闭；进入关于页触发 `onActivityResumed(activity)` 时，因 `AppConfig.debugLogFloatingBall` 尚为 `false`，未调用 `show(activity)` 导致 `currentActivity` 保持 `null`；随后用户打开开关调用 `updateFloatingBallState(true)`，`currentActivity?.let` 直接短路为空。
- **影响面**：所有尝试开启调试悬浮球排查问题的用户与测试人员。
- **证据强度**：强（源码与调用方 `AboutFragment.kt` 完整闭环实证 + `lint` 亦曾标记该类的静态 Activity 字段管理）
- **建议动作**：在 `onActivityResumed` 中无论开关是否开启都用 `WeakReference<Activity>` 记录当前前台 Activity（`onActivityDestroyed` 清理），或让 `updateFloatingBallState(activity, enabled)` 直接接收调用方传入的当前 `Activity`。

### 9. 桌面阅读小组件在广播中异步查库却未调用 `goAsync()`，后台易中断且异常直接崩进程
- **位置**：`app/src/main/java/io/legado/app/receiver/ReadGoalWidgetProvider.kt` 的 `ReadGoalWidgetProvider.updateWidgets()`、`app/src/main/java/io/legado/app/receiver/ReadRankWidgetProvider.kt` 的 `ReadRankWidgetProvider.updateWidgets()`
- **症状**：桌面上的阅读目标/阅读排行小组件在后台刷新时偶发卡在空白/旧数据不更新；一旦读取 Room 或解析用户头像文件异常，直接导致应用后台静默崩溃。
- **触发条件**：系统触发 `onUpdate`/`onReceive` 时，`updateWidgets()` 直接向无 `CoroutineExceptionHandler` 的全局 `CoroutineScope(SupervisorJob() + Dispatchers.IO)` 投递 `scope.launch`，随即 `onReceive` 立即返回，未调用 `goAsync()` 延长广播生命周期，且协程体无 `try/catch`。
- **影响面**：所有在桌面添加阅读目标或阅读排行小组件的用户（Android 12+ 后台进程冻结机制下尤甚）。
- **证据强度**：强（源码实证，两个 `AppWidgetProvider` 完全复现同一缺陷）
- **建议动作**：在 `onUpdate`/`onReceive` 路径使用 `val pendingResult = goAsync()` 并在 `try { ... } catch (e: Throwable) { AppLog.put(...) } finally { pendingResult.finish() }` 中完成刷新；`updateAll()` 主动调用路径也补上异常捕获。

### 10. 退出视频播放页后，单例协程未取消仍操作已销毁播放器导致泄漏与后台幽灵出声
- **位置**：`app/src/main/java/io/legado/app/model/VideoPlay.kt` 的 `VideoPlay.loadScope` 与 `VideoPlay.startPlay()`
- **症状**：解析慢速视频源时用户按返回键退出播放页，几秒后应用突然在后台开始播放视频声音，或因操作已销毁 Activity 关联的 `StandardGSYVideoPlayer` 引发异常与内存泄漏。
- **触发条件**：`startPlay(player)` 将 Activity 持有的 `player` View 捕获到永不取消的单例 `loadScope` 异步任务中；在 `AnalyzeUrl` 解析耗时期间用户退出页面，解析完成后仍切回 `Main` 线程执行 `player.setUp(...)` 与 `player.startPlayLogic()`。
- **影响面**：使用视频书源/单链接视频播放的用户。
- **证据强度**：中（源码实证，已确认 `VideoPlay.kt` 中无对 `loadScope` 或该次播放任务的取消调用）
- **建议动作**：在 `VideoPlay` 保存当前 `startPlayJob: Job?`，新播放或退出/释放播放页时先 `cancel()`，并在 `withContext(Main)` 前检查 `player.isAttachedToWindow`（或由播放页生命周期 scope 承载）。

### 11. WebDAV 主线程首次初始化竞态与网络抖动清空凭证
- **位置**：`app/src/main/java/io/legado/app/help/AppWebDav.kt` 的 `AppWebDav.init` 与 `AppWebDav.upConfig()`（调用方：`app/src/main/java/io/legado/app/ui/book/read/ReadBookActivity.kt` 等通过 `AppWebDav.isOk` 判定）
- **症状**：冷启动进入阅读页后，首次进度同步/云备份偶发误判“未配置 WebDAV”而静默跳过；或配置刷新期间遇到短暂断网/取消后，已配置的 WebDAV 凭证在本次进程内持续失效直到重启或重新保存。
- **触发条件**：（1）主线程首次触达 `AppWebDav` 时，`init` 仅异步启动一个无人等待的 `CoroutineScope(Dispatchers.IO).launch { upConfig() }`，紧接着读取 `AppWebDav.isOk`（`authorization != null`）大概率拿到 `false`；（2）`upConfig()` 开头先无条件置空 `authorization = null`，随后 `checkAuthorization` / `makeAsDir()` 若遇网络异常被 `runCatching` 吞掉，凭证不会被恢复。
- **影响面**：依赖 WebDAV 自动同步阅读进度与云备份的用户。
- **证据强度**：中（源码实证，已核实 `ReadBookActivity.kt` 直接读取 `AppWebDav.isOk`）
- **建议动作**：先在局部变量构造并校验 `mAuthorization`，校验成功后再原子替换 `authorization`（仅在明确账号/密码为空或 401 时清空），并在 `runCatching` 中放行 `CancellationException`。

### 12. 搜索/订阅请求被取消时误执行 `loginCheckJs`，可能吞掉协程取消信号
- **位置**：`app/src/main/java/io/legado/app/model/webBook/WebBook.kt` 的 `WebBook.searchBookAwait()` 及 `app/src/main/java/io/legado/app/model/rss/Rss.kt` 的 `Rss.getArticlesAwait()`
- **症状**：用户在搜索页快速修改关键词、取消搜索或退出订阅页后，后台仍继续执行书源的 `loginCheckJs` 脚本，消耗 CPU/Rhino 引擎资源；若脚本对错误响应返回非 500 状态码，协程取消被彻底吞掉并继续解析整页书单。
- **触发条件**：书源配置了 `loginCheckJs`；网络请求 `analyzeUrl.getStrResponseAwait()` 被取消抛出 `CancellationException`，被 `kotlin.runCatching` 捕获后进入 `getOrElse`，未区分取消异常即调用 `analyzeUrl.evalJS(checkJs, errResponse)`。
- **影响面**：搜索页聚合多书源搜索、订阅页快速切换源时的取消响应速度与后台能耗。
- **证据强度**：中（源码实证，两处核心网络拉取模板完全一致）
- **建议动作**：在 `getOrElse { throwable -> ... }` 首行立即加入 `if (throwable is CancellationException) throw throwable`。

### 13. 图片验证码弹窗强解包 `Bitmap.config!!` 并直接拷贝，硬件位图或空 config 下直接崩溃
- **位置**：`app/src/main/java/io/legado/app/ui/association/VerificationCodeDialog.kt` 的 `VerificationCodeDialog.loadImageInto()`
- **症状**：书源弹出图片验证码对话框时，验证码加载完成瞬间应用直接闪退（`NullPointerException` 或 `IllegalArgumentException: Hardware bitmaps are always immutable`）。
- **触发条件**：Glide `onResourceReady` 回调传入 `resource` 时，直接执行 `resource.copy(resource.config!!, true)`；当系统/解码器返回 `Bitmap.Config.HARDWARE` 或 `config == null` 的位图时，`copy(..., true)` 直接抛出运行时异常。
- **影响面**：触发图片验证码验证的书源用户（Android 8.0+ 硬件位图启用机型）。
- **证据强度**：中（源码实证；调用方为 Glide 异步回调，无外层容错）
- **建议动作**：改为 `val targetConfig = resource.config?.takeIf { Build.VERSION.SDK_INT < Build.VERSION_CODES.O || it != Bitmap.Config.HARDWARE } ?: Bitmap.Config.ARGB_8888`，并在 `copy` 失败时安全跳过缓存写入。

### 14. 图文弹幕加载硬编码明文 HTTP 且无超时，弱网阻塞 IO 线程并泄漏弹幕视图
- **位置**：`app/src/main/java/io/legado/app/help/gsyVideo/DanmakuAdapter.kt` 的 `DanmakuAdapter.prepareDrawing()` 与 `DanmakuAdapter.loadScope`
- **症状**：（1）播放带图文弹幕的视频时，所有图文弹幕都会向硬编码的 `http://www.bilibili.com/favicon.ico` 发起无超时连接，弱网或被拦截时永久占用 `Dispatchers.IO` 线程且 `loadingUrls` 永不释放；（2）下载完成后在 IO 线程直接修改 `mDrawable`/`danmaku.text` 并调用 `mDanmakuView?.invalidateDanmaku()`，且退出播放页后 `loadScope` 仍持有 `DanmakuAdapter` 与 `IDanmakuView`。
- **触发条件**：视频播放出现 `Spanned` 类型弹幕并触发 `prepareDrawing()`。
- **影响面**：视频播放开启弹幕功能的用户。
- **证据强度**：强（源码实证，连接无超时、明文 HTTP、跨线程改 UI 状态及无生命周期绑定四者并存）
- **建议动作**：为 `HttpURLConnection` 显式设置 `connectTimeout`/`readTimeout`（如 5 秒），改用 HTTPS 或接入项目现有 `okHttpClient`，并用 `WeakReference<IDanmakuView>` 避免页面退出后泄漏。

### 15. S3 对象探测 `exists()` 吞掉网络与鉴权异常静默返回 `false`，且列表分页超 200 页静默截断
- **位置**：`app/src/main/java/io/legado/app/lib/cloud/S3CloudStorageBackend.kt` 的 `S3CloudStorageBackend.exists()` 与 `S3CloudStorageBackend.paginate()`
- **症状**：（1）S3 网络超时、403 鉴权失败或 500 故障时，`exists()` 静默返回 `false`，调用方无法区分“对象不存在”与“服务异常”；（2）对象数量超过 200 页（S3 默认每页 1000 条即 20 万对象，或小分页下更早）时，`paginate()` 到达 `MAX_LIST_PAGES` 后静默截断，导致用量统计 `refreshUsage()` 偏小或远端列表缺失。
- **触发条件**：S3 弱网/凭据过期时调用 `exists()`，或超大 S3 桶触发全量列举。
- **影响面**：使用 S3 作为云备份/云书库/资源包存储的用户。
- **证据强度**：中（源码实证；`exists()` 吞错与 `WebDav.kt` 类似，`paginate()` 截断无日志无告警）
- **建议动作**：`exists()` 仅在 HTTP `404` 时返回 `false`，网络/403/5xx 向上抛错（并放行 `CancellationException`）；`paginate()` 命中 `MAX_LIST_PAGES` 且仍有 `nextToken` 时至少记录 `AppLog` 告警或向上标记结果不完整。

---

## 扫描源审计汇总

| 扫描源 | 扫描范围 | 初筛命中数 | 最终采信数 | 筛选与核实说明 |
|---|---|---:|---:|---|
| 1. `shortcut:` / `TODO` / `FIXME` / `HACK` 注释 | `app/src/main`、`modules/` 全部 `.kt`/`.java` | 113（`todo`:78, `xxx`:23, `shortcut:`:8, `fixme`:2, `hack`:1, `ponytail:`:1） | **1**（#5） | 绝大多数 `todo`/`xxx` 来自第三方源码（`icu4j`、`rhino`）或注释示例字符串；8 条 `shortcut:`（`Restore.kt`、`RestoreSnapshot.kt`、`AppSurfaceShell.kt`、`FontSelectDialog.kt`、`BookCollectionActivity.kt` 等）均写明了已知边界且未越过当前预期负载，按规则不计为风险。实证采信 `AndroidZipFile.java` 的 `FIXME`（#5）。 |
| 2. 失败/跳过测试与弱断言 | `app/src/test`、`modules/book/src/test` 及 `app/build/test-results/` | 测试结果 0 失败/0 跳过（2754 例）；源码命中 `Assume`:14、弱断言初筛:2、注释含 assert 词:2 | **0** | 逐一核实：`AutoTaskExecutionTest.kt` 的 `assertTrue(true)` 前已有 `throw AssertionError`；`EpubRuntimeLinkageTest.kt` 为类加载链接测试；`Assume` 仅用于 Robolectric 不支持玻璃 drawable、文件系统不支持符号链接或需显式报告路径的 `DnsBenchmarkLiveTest`；2 处注释为普通英文说明而非被注掉的断言。故无真风险采信。 |
| 3. `git log -p` 高频返工段落 | 近 150 次提交中 `app/src/main` 生产代码热点（Top 25 文件） | Top 10 热点文件共 51 次提交（含 18 次 fix 提交） | **3**（#3、#6、#7） | 重点核查了 `ExploreFragment`、`RssFragment`、`WebViewActivity`、`BottomWebViewDialog`、`BookSourceExtensions`、`BookInfoViewModel`、`ReviewSnapshotCapture`、`SelectionWebSearchDialog`、`ImportBookSourceViewModel`、`AudioPlayActivity`。其中 `BottomWebViewDialog`、`ReviewSnapshotCapture` 近期重构已补齐超时/取消/销毁清理，但 `BookSourceExtensions`、`RssSourceExtensions` 及 `WebViewSslHelper` 仍残留真实未闭环缺陷。 |
| 4. 已存在的 lint 报告 | `app/build/reports/lint-results-appDebug.xml`、`app/lint-baseline.xml` | `lint-results-appDebug.xml` 2097 条（0 Error / 2045 Warning / 52 Hint）；`lint-baseline.xml` 含 9 条高危类 ID | **1**（交叉印证 #8） | **部分过期/高噪声**：`lint-results-appDebug.xml` 生成于 `2026-12-09`，`lint-baseline.xml` 生成于 `2026-12-07`，均早于 `HEAD`（`2026-12-14`，期间历经数十次大规模重构）。其中 `UnusedResources`/`UseKtx`/`PluralsCandidate` 占比 >80%；`AutoTaskService`（`MissingPermission`）、`CrashLogsDialog`（`StaticFieldLeak`）、`HighlightRuleEditActivity`（`InlinedApi`）、`RelaySettingsActivity`（`InlinedApi`）、`VerificationCodeDialog`（`CheckResult`）经核实源码均已有保护或为静态分析误报；仅 `DebugFloatingBallManager` 的静态 Activity 持有线索经源码追踪进一步定位出真实状态 Bug（#8）。 |
| 5. 并发收尾 / 异常被吞 / 静默 fallback | `app/src/main/java` 全量 `.kt` 模式扫描 + 调用链人工复核 | 未 cancel `CoroutineScope`:15、裸 `Thread`:14、`suspend` 内 `runCatching`:38、空/微弱 `catch`:29、关键 IO 静默回退:65、广播无 `goAsync`:5、SSL `proceed`:4 | **14**（#1–#4、#6–#15） | 淘汰了大量合理的容错型 `runCatching`（如枚举解析回退默认排序、JSON 可选字段解析、`RelaySecretStore` 有意重置防跨机复用、`Backup.kt` 原子替换回滚、`EpubDirectDiskResourceCache` 守护线程等待排空、`ReadRssActivity` 带超时拦截等），仅保留有明确故障症状和真实触发链路的 14 项。 |

### 未采信/不可靠数据源说明
1. **`app/build/reports/lint-results-appDebug.xml`（2026-12-09）与 `app/lint-baseline.xml`（2026-12-07）**：时间戳落后 `HEAD`（2026-12-14）5–7 天，且其间发生了大规模 Compose 迁移与 G1 解耦，部分行号与上下文已漂移，同时存在大量误报（如 `AutoTaskService` 已做 `canScheduleExactAlarms()` 判断、`HighlightRuleEditActivity` 已做 API 26 判断、`CrashViewModel` 持有的是 `Application` 而非 `Activity`）。因此仅作为初筛线索，未直接采信任何未经最新源码核实的 lint 条目。
2. **第三方嵌入库注释（`app/src/main/java/io/legado/app/lib/icu4j/`、`modules/rhino/`）**：共占 `TODO`/`XXX` 初筛命中的 80% 以上，均属上游开源库历史备忘，不代表当前应用的真实故障风险，全部剔除。
3. **`app/build/test-results/`（2026-12-13 23:01）**：2754 例全绿（0 失败 / 0 跳过），但本轮全程只读未重新运行 Gradle，无法覆盖此后未跑测的潜在运行期回归；仅将其作为历史基线参考。

DONE
