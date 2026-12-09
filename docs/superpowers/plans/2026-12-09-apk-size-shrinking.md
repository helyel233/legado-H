# APK 无损瘦身（方案 B）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在零功能削减、零画质降级、不修改 ProGuard 规则的前提下，将 `arm64-v8a` 正式版 APK 从 26.37 MB 压缩至约 20.5–22 MB。

**Architecture:** 通过三步独立可验证的改动挤干纯水分：（1）在 `app/build.gradle` 配置 8 语言白名单与无用打包资源排除规则，裁剪 `resources.arsc`（5.04 MB）与 `tables/Transcoder_*.bin`（1.09 MB）；（2）在 `ReadBookConfig.kt` 为 `assets/bg/` 增加 `.jpg -> .webp` 自动回退解析并补齐单测；（3）将 `assets/bg/*.jpg` 按高质量（q=88）无感转换为 `.webp`（仅替换确实变小的文件），最后用脚本核验 Release APK 体积分布。

**Tech Stack:** Android Gradle Plugin, Kotlin, JUnit 4, WebP (`cwebp` / Pillow / `ffmpeg`), Python 3 (`zipfile`).

**Spec:** `docs/superpowers/specs/2026-12-09-apk-size-shrinking-design.md`

## Global Constraints

- 保持 `minSdk 21`、`targetSdk 36`。
- 禁止修改 `app/proguard-rules.pro` 混淆保留规则，禁止将 `android.enableR8.fullMode` 改为 `true`。
- 禁止裁剪内置 EPUB 模板（`assets/epub/templates/*.json`）与繁简转换词库（`tc/s2t.txt`）。
- 禁止移除或替换任何第三方库依赖。
- 必须保留 `tables/CR_*.bin`（UTF-8 正则依赖），仅排除 `tables/Transcoder_*.bin`。
- `assets/bg/` 转换 WebP 质量不低于 `q=88`，且仅在 `.webp` 体积严格小于原 `.jpg` 时替换。
- Gradle 构建使用 `JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home`。

## Review Focus

- 老用户阅读配置或云备份中保存了大写后缀或 `.jpeg` 的内置背景名（如 `羊皮纸2.JPG`）：回退解析必须忽略大小写并尝试 `.webp`。
- 配置中保存的内置背景名已经是 `.webp` 或不含后缀、或为空白字符串：回退解析不得重复生成路径或抛出异常。
- 排除 `tables/Transcoder_*.bin` 后，高亮匹配（`HighlightMatcher` 使用 `UTF8Encoding`）与中文/Unicode 正则不得抛出 `ExceptionInInitializerError` 或 `NullPointerException`。
- 裁剪 `resourceConfigurations` 后，应用内 8 种语言（`en`、`zh`、`zh-rCN`、`zh-rTW`、`zh-rHK`、`ja-rJP`、`es-rES`、`pt-rBR`、`vi`）对应的资源表条目仍完整保留。
- 小尺寸 JPG（如 6–10 KB）转 WebP 后若体积反增：转换脚本必须保留原 `.jpg`，避免负优化。

---

### Task 1: 配置 `app/build.gradle` 语言白名单与无用打包资源排除

**Files:**
- Modify: `app/build.gradle:65-95` (`defaultConfig` 增加 `resourceConfigurations`)
- Modify: `app/build.gradle:163-169` (`packaging.resources.excludes` 补充排除规则)
- Test: `app/src/test/java/io/legado/app/help/book/highlight/HighlightMatcherTest.kt`

**Interfaces:**
- Consumes: `app/src/main/res/values-*` 现有语言集合
- Produces: Gradle 打包配置（裁剪 `resources.arsc` 小语种并剔除 `tables/Transcoder_*.bin`、`DebugProbesKt.bin`、`META-INF/*.version`、`META-INF/CHANGES`、`META-INF/README*`）

- [ ] **Step 1: 在 `app/build.gradle` 的 `android.defaultConfig` 内添加 `resourceConfigurations`**

在 `defaultConfig` 块中（`testInstrumentationRunner` 附近）加入：
```groovy
resourceConfigurations += ["en", "zh", "zh-rCN", "zh-rTW", "zh-rHK", "ja-rJP", "es-rES", "pt-rBR", "vi"]
```

- [ ] **Step 2: 在 `app/build.gradle` 的 `android.packaging` 块中补充无用资源排除规则**

在现有 `resources.excludes.add(...)` 下方追加：
```groovy
resources.excludes.add('tables/Transcoder_*.bin')
resources.excludes.add('DebugProbesKt.bin')
resources.excludes.add('META-INF/*.version')
resources.excludes.add('META-INF/CHANGES')
resources.excludes.add('META-INF/README*')
```

- [ ] **Step 3: 运行现有高亮正则单测验证 `UTF8Encoding` 正常**

Run:
```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.book.highlight.HighlightMatcherTest" --offline
```
Expected: `BUILD SUCCESSFUL`，全部用例 PASS。

- [ ] **Step 4: Commit**

```bash
git add app/build.gradle
git commit -m "build: 裁剪未支持语言资源并排除无用转码表与调试元数据"
```

---

### Task 2: 为 `ReadBookConfig` 内置背景图增加 `.jpg -> .webp` 兼容回退

**Files:**
- Modify: `app/src/main/java/io/legado/app/help/config/ReadBookConfig.kt:1272-1284`
- Create: `app/src/test/java/io/legado/app/help/config/ReadBookConfigBgFallbackTest.kt`

**Interfaces:**
- Consumes: `BitmapUtils.decodeAssetsBitmap(context, path, width, height)`
- Produces: `internal fun resolveAssetBgCandidates(fileName: String): List<String>`（位于 `io.legado.app.help.config` 包内）

- [ ] **Step 1: 编写失败的单元测试 `ReadBookConfigBgFallbackTest.kt`**

创建 `app/src/test/java/io/legado/app/help/config/ReadBookConfigBgFallbackTest.kt`，覆盖：
```kotlin
package io.legado.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ReadBookConfigBgFallbackTest {

    @Test
    fun jpgFileNameFallsBackToWebp() {
        assertEquals(
            listOf("bg${File.separator}羊皮纸2.jpg", "bg${File.separator}羊皮纸2.webp"),
            resolveAssetBgCandidates("羊皮纸2.jpg")
        )
    }

    @Test
    fun uppercaseJpgAndJpegFallBackToWebp() {
        assertEquals(
            listOf("bg${File.separator}paper.JPG", "bg${File.separator}paper.webp"),
            resolveAssetBgCandidates("paper.JPG")
        )
        assertEquals(
            listOf("bg${File.separator}paper.jpeg", "bg${File.separator}paper.webp"),
            resolveAssetBgCandidates("paper.jpeg")
        )
    }

    @Test
    fun webpAndNonJpgDoNotDuplicateCandidates() {
        assertEquals(
            listOf("bg${File.separator}羊皮纸2.webp"),
            resolveAssetBgCandidates("羊皮纸2.webp")
        )
        assertEquals(
            listOf("bg${File.separator}custom_bg"),
            resolveAssetBgCandidates("custom_bg")
        )
    }

    @Test
    fun blankFileNameReturnsEmptyList() {
        assertEquals(emptyList<String>(), resolveAssetBgCandidates("   "))
    }
}
```

- [ ] **Step 2: 运行单测确认修复前编译/测试失败**

Run:
```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.ReadBookConfigBgFallbackTest" --offline
```
Expected: FAIL（`Unresolved reference: resolveAssetBgCandidates`）。

- [ ] **Step 3: 在 `ReadBookConfig.kt` 实现 `resolveAssetBgCandidates` 并接入 `curBgType() == 1` 分支**

1. 在 `ReadBookConfig.kt` 顶层（包 `io.legado.app.help.config`）新增：
   `internal fun resolveAssetBgCandidates(fileName: String): List<String>`
   - 若 `fileName.isBlank()` 返回 `emptyList()`。
   - 首选 `"bg${File.separator}$fileName"`；若 `fileName` 忽略大小写以 `.jpg` 或 `.jpeg` 结尾，追加 `"bg${File.separator}${fileName.substringBeforeLast('.')}.webp"`。
2. 修改 `ReadBookConfig.kt` 第 1277–1281 行 `curBgType() == 1` 分支：遍历 `resolveAssetBgCandidates(curBgStr)`，取首个非空的 `BitmapUtils.decodeAssetsBitmap(appCtx, path, width, height)` 再调用 `resizeAndRecycle(width, height)?.toDrawable(resources)`。

- [ ] **Step 4: 运行单测确认全部通过**

Run:
```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.ReadBookConfigBgFallbackTest" --offline
```
Expected: `BUILD SUCCESSFUL`，4 个用例全部 PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/help/config/ReadBookConfig.kt app/src/test/java/io/legado/app/help/config/ReadBookConfigBgFallbackTest.kt
git commit -m "feat(read): 内置背景图支持旧版 jpg 配置自动回退至 webp"
```

---

### Task 3: 将 `app/src/main/assets/bg/*.jpg` 无感转换为高质量 WebP

**Files:**
- Modify / Replace: `app/src/main/assets/bg/*.jpg` → 同名 `.webp`（仅当 `.webp` 严格小于原 `.jpg` 时替换）

**Interfaces:**
- Consumes: Task 2 的 `resolveAssetBgCandidates`（保障旧 `.jpg` 配置无缝回退）以及 `BgTextConfigDialog.kt:196` 的 `assets.list("bg")` 动态枚举
- Produces: 压缩后的 `app/src/main/assets/bg/` 资源文件

- [ ] **Step 1: 检查本机可用的 WebP 编码器并批量以 q=88 转换**

优先使用 `cwebp -q 88 -m 6`；若未安装，依次回退 `ffmpeg -i <in> -c:v libwebp -quality 88` 或 Python Pillow (`Image.open(...).save(..., "WEBP", quality=88, method=6)`)。对每张 `app/src/main/assets/bg/*.jpg`：
- 先输出到临时 `.webp` 文件；
- 仅当 `webp_bytes < jpg_bytes` 时保留 `.webp` 并删除原 `.jpg`；否则删除临时 `.webp` 保留原 `.jpg`。

- [ ] **Step 2: 核查转换前后目录体积与文件列表**

Run:
```bash
ls -lh app/src/main/assets/bg/ && du -sh app/src/main/assets/bg/
```
Expected: 14 张背景图全部存在（无漏图、无 0 字节文件），`app/src/main/assets/bg/` 总大小较原 `1.0M` 明显下降（预计降至 ~0.3–0.6 MB）。

- [ ] **Step 3: Commit**

```bash
git add app/src/main/assets/bg/
git commit -m "perf(assets): 将内置阅读背景大图转为高质量 WebP"
```

---

### Task 4: 全量单测与 Release APK 体积对比验证

**Files:**
- Verify only（无代码改动）

**Interfaces:**
- Consumes: Task 1–3 全部产物

- [ ] **Step 1: 运行单元测试与 Release APK 构建**

Run:
```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.ReadBookConfigBgFallbackTest" --tests "io.legado.app.help.book.highlight.HighlightMatcherTest" --offline
./gradlew :app:assembleAppRelease -Pabi=arm64-v8a --offline
```
Expected: `BUILD SUCCESSFUL`，生成新的 `app/build/outputs/apk/app/release/*.apk`。

- [ ] **Step 2: 运行 Python 拆包脚本对比体积分布**

Run:
```bash
python3 -c '
import glob, zipfile, collections
apk = sorted(glob.glob("app/build/outputs/apk/app/release/*.apk"))[-1]
z = zipfile.ZipFile(apk)
cats = collections.Counter()
trans = cr = 0
for i in z.infolist():
    c, n = i.compress_size, i.filename
    if n.startswith("tables/Transcoder_"): trans += c
    elif n.startswith("tables/"): cr += c
    if n.endswith(".dex"): cats["classes*.dex"] += c
    elif n == "resources.arsc": cats["resources.arsc"] += c
    elif n.startswith("assets/bg/"): cats["assets/bg/"] += c
    elif n.startswith("assets/"): cats["assets/(other)"] += c
    elif n.startswith("lib/"): cats["lib/"] += c
    elif n.startswith("res/"): cats["res/"] += c
    else: cats["other"] += c
total = sum(cats.values())
print(f"APK: {apk}\nTOTAL: {total/1024/1024:.2f} MB (baseline: 26.37 MB)")
for k, v in cats.most_common():
    print(f"  {v/1024/1024:6.2f} MB  {k}")
print(f"tables/Transcoder_*: {trans/1024:.1f} KB (expected 0.0 KB)")
print(f"tables/other (CR_*): {cr/1024:.1f} KB (expected > 0 KB)")
'
```
Expected:
- `TOTAL` 较基线 `26.37 MB` 明显下降（目标约 `20.5–22.5 MB`）
- `tables/Transcoder_*` 为 `0.0 KB`，`tables/other (CR_*)` > `0 KB`
- `resources.arsc` 显著小于原 `5.04 MB`
- `assets/bg/` 显著小于原 `0.98 MB`
