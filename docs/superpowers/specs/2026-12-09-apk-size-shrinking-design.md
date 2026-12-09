# APK 无损瘦身设计（方案 B）

## 背景与意图
当前正式版单架构包（`legado_app_H.3.9.1_29862460.apk`，`arm64-v8a`）压缩后体积为 **26.37 MB**。其中包含约 4–5.5 MB 与核心功能无关的“纯水分”（未裁剪的 70+ 种官方库小语种、未使用的 600+ 张冷门字符转码表、协程调试元数据、大尺寸 JPG 背景图）。

目标是在**绝不砍功能、不降体验、不冒险动混淆规则**的前提下，一次性把这部分明确水分挤干。

## 目标 / 非目标 / 反目标
- **目标**：
  - 正式版 APK 从 26.37 MB 压缩至 **约 20.5–22 MB**（减少约 4.0–5.5 MB）。
  - 全部现有功能、8 种应用内语言、阅读背景、高亮/代码编辑器与书源 JS 兼容性 100% 保持不变。
- **非目标**：
  - 不调整 `proguard-rules.pro` 混淆保留规则，不开启 `android.enableR8.fullMode`。
  - 不裁剪内置 EPUB 模板（`assets/epub/templates/*.json`）与繁简转换词库（`tc/s2t.txt`）。
  - 不替换或移除任何第三方库（如 `hutool`、`sora-editor`、`gsyVideoPlayer`、`media3`）。
- **反目标（出现即视为失败）**：
  - 老用户升级后原有阅读背景（如 `羊皮纸2.jpg`）变空白或报错。
  - 高亮匹配或代码编辑器打开时因缺失编码表抛出 `NullPointerException` / `ExceptionInInitializerError`。
  - 8 种支持语言中的任意一种出现系统控件或文案回退成英文。

## 约束条件
- 保持 `minSdk 21`、`targetSdk 36`。
- `assets/bg/` 转换 WebP 必须肉眼无损画质（quality 85–90），且对旧配置/备份中残留的 `.jpg` 文件名提供运行时回退。
- 仅排除确认不被调用的 `tables/Transcoder_*.bin`，保留 UTF-8 正则所需的 `tables/CR_*.bin`（约 0.16 MB）。

## 方案对比与选型
1. **方案 A（纯打包配置无损瘦身）**：仅配置 `resourceConfigurations` 裁剪语言 + `packaging.resources.excludes` 剔除 `tables/Transcoder_*.bin` 与调试元数据；预计省 3.2–4.8 MB，零业务改动。
2. **方案 B（方案 A + 内置背景图无感转 WebP，已选定）**：在方案 A 基础上，将 `assets/bg/*.jpg`（当前 0.98 MB）批量转为高质量 WebP，并在 `ReadBookConfig` 增加旧 `.jpg` 文件名自动回退到 `.webp` 的兼容逻辑；预计共省 **4.0–5.5 MB**，兼顾最大收益与零风险。
3. **方案 C（方案 B + 深度审计代码/依赖）**：收紧 ProGuard 与替换重型库；可能误伤冷门书源反射调用，留待 Compose 统一收尾阶段再顺带评估。

## 具体设计
1. **多语言白名单裁剪（`app/build.gradle`）**
   - 在 `android.defaultConfig` 中显式配置 `resourceConfigurations`：
     `["en", "zh", "zh-rCN", "zh-rTW", "zh-rHK", "ja-rJP", "es-rES", "pt-rBR", "vi"]`
     （覆盖 `app/src/main/res/values*` 全部现有语言及中文回退，剔除 AndroidX/Material/Media3 自带的 70+ 种小语种）。
   - 预计从 `resources.arsc`（5.04 MB 未压缩）缩减 **2.0–3.5 MB**。

2. **无用打包资源排除（`app/build.gradle`）**
   - 在 `android.packaging.resources.excludes` 中补充：
     - `tables/Transcoder_*.bin`（剔除 `jcodings` 的 600+ 张冷门字符转码表，实测省 **1.09 MB**；保留 `tables/CR_*.bin` 供 `UTF8Encoding` 正则使用）
     - `DebugProbesKt.bin`（Kotlin 协程调试探针）
     - `META-INF/*.version`、`META-INF/CHANGES`、`META-INF/README*`

3. **内置阅读背景图转 WebP + 老配置兼容（`assets/bg/` + `ReadBookConfig.kt`）**
   - 将 `app/src/main/assets/bg/` 下的 14 张 `.jpg` 背景图（总计 ~1.0 MB，其中 `羊皮纸1~4.jpg`、`护眼漫绿.jpg`、`边彩画布.jpg` 占 ~0.9 MB）以高质量 WebP（lossy q=88）重新编码，仅在 WebP 体积确实更小时替换对应 `.jpg`（预计省 **0.4–0.7 MB**）。
   - 在 `ReadBookConfig.kt`（`curBgType() == 1` 分支，约第 1278 行）读取内置背景图时，若直接打开 `bg/$curBgStr` 返回空且文件名以 `.jpg` 结尾，自动回退尝试 `bg/${curBgStr.substringBeforeLast('.')}.webp`；保证老用户升级或恢复旧备份时背景图无缝显示。
   - `res/drawable/` 下的位图总计仅约 90 KB（其余 1.2 MB 为矢量 XML），收益极小且涉及资源引用名，本次不折腾。

## 留给实施与验证的事项
- 新增单元测试覆盖 `ReadBookConfig` 的 `.jpg -> .webp` 背景路径回退解析逻辑，以及 `HighlightMatcher`（`UTF8Encoding`）在排除 `Transcoder_*.bin` 后的正则匹配正常性。
- 实施完成后打一份 Release APK，用脚本对比瘦身前后的精确体积分布（`resources.arsc`、`tables/`、`assets/bg/`、总大小），并真机抽查：切换语言、选择内置背景与恢复旧 `.jpg` 背景配置、打开代码编辑器与高亮规则。
