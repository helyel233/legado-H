# Legado 生态移植方案 v2（已定稿，面向 legado-H）

> **状态**：已通过 `@grill-me` 决策确认（2026-12-05）。**首轮实施范围锁定为 Phase 1（4 项安全与缓存卫生）**；Phase 2 与 Phase 3.1 保留在后续队列，按阶段逐项独立 PR 推进。
>
> 参考仓库：[HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3)、[joestar817/legado_NG](https://github.com/joestar817/legado_NG)、[Suml-1/Legado_Max](https://github.com/Suml-1/Legado_Max)、[Rimchars/legado](https://github.com/Rimchars/legado/releases)、[CCSSNE/legadoC](https://github.com/CCSSNE/legadoC)、[LegadoTeam/legado](https://github.com/LegadoTeam/legado)。

## 0. 已核对排除（legado-H 已有或不再投入）

- **OkHttp 层 TLS 分层**：`app/src/main/java/io/legado/app/help/http/HttpHelper.kt`（L44-53）已按 `DnsScope` 分层，仅 `DnsScope.READING` 放宽 TLS，`AI` / `SYNC` / `IMPORT` / `MEDIA` / `IMAGE` / `OTHER` 已走标准校验。
- **Rhino 白名单放行 `BookSource`**：`modules/rhino/src/main/java/com/script/rhino/RhinoClassShutter.kt`（L150-154）已通过 `legadoAllowedPackages` 放行 `io.legado.app.data.entities` 与 `io.legado.app.model.analyzeRule`。
- **定时任务管理、设置搜索、外观中心、Reeden `.red` 高亮、评论快照缓存重写、DoH、AI/MCP**：均为现有核心能力。
- **QuickJS 单文件 JS 书源（原 3.2）**：明确放弃 / 无限期延后（避免引入多 ABI 原生 `.so` 与双沙箱维护成本）。

---

## Phase 1：安全与卫生收口（首轮实施，全部已拍板）

### 1.1 日志与调试事件敏感信息脱敏
- **参考来源**：[joestar817/legado_NG](https://github.com/joestar817/legado_NG)
- **目标文件**：
  - 新增纯 Kotlin `LogRedactor`（无 Android 依赖）+ 对应 JVM 单测 `LogRedactorTest`
  - 接入 `app/src/main/java/io/legado/app/constant/AppLog.kt`（`put` / `putNotSave` / `emitToDebugCenter`）及日志导出/展示入口（`AppLogDialog.kt` 与调试日志导出路径）
- **脱敏规则**：
  - HTTP 头：`Authorization: Bearer/Basic ...`、`Cookie`、`Set-Cookie`、`x-api-key`
  - 参数与 JSON 字段：`api_key`、`apiKey`、`access_token`、`password`、`passwd`、`secret`
  - 常见密钥前缀：`sk-...`、`AIza...`
  - URL 内嵌凭据（如 WebDAV）：`https://user:pass@host` → `https://***:***@host`
- **验收**：`LogRedactorTest` 全通过；正常报错文本、堆栈行号与无凭据 URL 保持完整可读。

### 1.2 收口 `HttpHelper` 之外的 TLS 残留绕过
- **决策定稿**：
  1. **Cronet 去全局反射 + 敏感通道隔离**：
     - 移除 `app/src/main/java/io/legado/app/lib/cronet/CronetHelper.kt` 中的 `disableCertificateVerify()`（L27, L108-118，不再全局反射覆写 `X509Util.sDefaultTrustManager` / `sTestTrustManager`）。
     - 在 `app/src/main/java/io/legado/app/help/http/HttpHelper.kt` 中给 `DnsScope.AI` / `DnsScope.SYNC` / `DnsScope.IMPORT` 显式追加 `.withoutCronet()`，确保敏感通道只走严格校验的 OkHttp。
     - 书源抓取（`DnsScope.READING`）若遇自签/过期证书，自动回退到 OkHttp `readingHttpClient` 兜底。
  2. **书源默认宽松 + 严格开关**：
     - 在 `AppConfig` 新增「书源严格校验 TLS 证书」开关（默认 `false`，避免升级后把大批老旧书源弄挂），并联动：
       - `HttpHelper.kt` 中 `DnsScope.READING` 的 `unsafeSSLSocketFactory` / `unsafeHostnameVerifier`
       - `app/src/main/java/io/legado/app/help/JsWebSocketManager.kt` 的 `unsafeTrustManager`
       - 后台抓取 WebView：`app/src/main/java/io/legado/app/help/http/BackstageWebView.kt`（L256, L403）、`app/src/main/java/io/legado/app/help/review/ReviewSnapshotCapture.kt`（L594）
     - 注意：新增设置项需同步遵守 `tools/check_settings_mapping.py` 与设置搜索索引规范。
  3. **前台 WebView 默认严格校验 + 风险确认弹窗**：
     - `app/src/main/java/io/legado/app/ui/browser/WebViewActivity.kt`（L654）
     - `app/src/main/java/io/legado/app/ui/widget/dialog/BottomWebViewDialog.kt`（L2222）
     - `app/src/main/java/io/legado/app/ui/login/WebViewLoginFragment.kt`（L131）
     - `app/src/main/java/io/legado/app/ui/rss/read/ReadRssActivity.kt`（L919）
     - `app/src/main/java/io/legado/app/ui/book/read/epub/EpubDirectWebLayer.kt`（L7422，按需核对仅放行本地或直接 `cancel()`）
     - 前台遇到 SSL 错误时默认 `handler.cancel()`，必要时弹出一次性风险确认对话框由用户决定是否本次 `handler.proceed()`（不记忆永久放行），避免盲目放行登录页中间人攻击。
- **验收**：开启 Cronet 时 `AI`/`SYNC`/`IMPORT` 严格校验证书；默认配置下老旧自签书源仍可正常抓取；开启「书源严格校验 TLS 证书」后坏证书书源按预期报错。

### 1.3 移出书架静默同步清理离线缓存
- **参考来源**：[Suml-1/Legado_Max](https://github.com/Suml-1/Legado_Max)（`c2c19cc`）
- **决策定稿**：直接静默同步删除离线章节缓存，不增加额外弹窗复选框。
- **目标文件**：
  - 单本移出：`app/src/main/java/io/legado/app/ui/book/info/BookInfoViewModel.kt`（`delBook`，L759-771）
  - 批量移出：`app/src/main/java/io/legado/app/ui/book/manage/BookshelfManageViewModel.kt`（`deleteBook`，L55-68）
  - 同步排查其他调用 `book.delete()` / `bookDao.delete(...)` 的移出书架入口，对 `!book.isLocal` 统一调用 `BookHelp.clearCache(book)`。
- **验收**：网络书缓存章节后单本或批量移出书架，磁盘对应离线缓存目录即时清空；本地书原有 `deleteOriginal` 逻辑不受影响。

### 1.4 拦截全空 / 无效书源导入
- **参考来源**：[joestar817/legado_NG](https://github.com/joestar817/legado_NG)
- **现状问题**：`app/src/main/java/io/legado/app/ui/association/ImportBookSourceViewModel.kt`（L238-262, L283-290）目前仅检查数组首元素的 `bookSourceUrl.isEmpty()`，漏检后续元素、`isBlank()` 空白串以及无任何规则的空壳对象。
- **移植设计**：
  1. 抽取纯函数 `filterValidBookSources(items: List<BookSource>): Pair<List<BookSource>, Int>`（返回合法列表 + 被跳过条数），过滤：
     - `bookSourceUrl.isBlank()`
     - 仅有 URL 但名称与全部核心规则（搜索/发现/详情/目录/正文/登录）全空的空壳书源
  2. 接入 `importSource` 与 `importSourceUrl` 全部 JSON 数组/对象/文件/URL 分支；若过滤后为空抛出明确错误，若部分跳过则在界面提示「已跳过 N 条无效/空书源」。
- **验收**：新增纯 JVM 单测覆盖混合数组（合法 + 空对象 + 空白 URL + 空壳规则），合法书源导入与冲突检测逻辑保持不变。

---

## Phase 2：阅读细节体验（后续队列，Phase 1 完成后逐项开 PR）

已定稿保留 4 项、降级 1 项：

1. **2.1 书内链接 / 脚注跳转返回栈**（[HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3)）
   - 在 `ReadBook` 维护有界内存栈 `ArrayDeque<JumpAnchor>(max=20)`，支持 EPUB 链接/脚注/文内跳转多级返回，切书/退出清空，不落库。
2. **2.3 引号 / 反引号分页防大面积留白修复**（[Rimchars/legado](https://github.com/Rimchars/legado/releases) Archive v15）
   - 排查 `page/provider/` 下 `TextChapterLayout.kt`、`ZhLayout.kt`、`TypographyJustification.kt` 的标点避头尾与分页余量边界，补纯 JVM 回归单测。
3. **2.4 同名副本阅读状态隔离**（[HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3)）
   - 核对 `BookInfoViewModel.kt`（`resolveShelfBook`）与 `ReadBook` 中按 `name+author` 兜底归并的路径，确保阅读进度/书签/缓存严格以 `bookUrl` 隔离。
4. **2.5 内置浏览器文件上传（`onShowFileChooser`）**（[Suml-1/Legado_Max](https://github.com/Suml-1/Legado_Max)）
   - 在 `app/src/main/java/io/legado/app/ui/browser/WebViewActivity.kt` 的 `WebChromeClient` 补齐 `onShowFileChooser`，确保取消/销毁路径必须回调 `onReceiveValue(null)`。
5. **降级观察项 — 2.2 原生引擎 `<ruby>` 注音渲染**（[HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3) PR #2626）
   - 涉及排版测量与行高重构，仅当后续出现强需求（高频阅读含注音的轻小说/EPUB）时再单独立项。

---

## Phase 3：新书源兼容（后续队列，轻量单轨）

- **3.1 评估切换 HtmlUnit Rhino**（[joestar817/legado_NG](https://github.com/joestar817/legado_NG)）
  - 现状约束：`app/build.gradle`（L67）`minSdk 21`，`gradle/libs.versions.toml`（L66）因 `VarHandle.compareAndExchange` 限制锁在 `org.mozilla:rhino:1.8.1`。
  - 方案：独立分支评估将 `modules/rhino/build.gradle` 切换为 HtmlUnit 维护的兼容版本，跑全量 `RhinoClassShutter` / `RhinoScriptEngine` 单测与低版本编译校验，不引入原生 `.so`。

---

## 统一验证与门禁

每个子项完成后在本地执行：
- `./gradlew compileAppDebugKotlin`
- `./gradlew testAppDebugUnitTest`
- 4 个治理脚本：
  - `python3 tools/check_settings_mapping.py`
  - `python3 tools/check_r58_resources.py`
  - `python3 tools/check_ui_component_governance.py`
  - `python3 tools/check_glass_governance.py`
