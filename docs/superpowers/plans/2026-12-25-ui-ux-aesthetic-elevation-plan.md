# legado-H 全方位 UI/UX 美学升级实施方案（5 方向全景蓝图 · 已评估定稿）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
> **状态**：已完成 `/grill-me` 逆向源码压测与 6 项核心决策拍板（Q1–Q6 已锁死），待用户通读最终定稿后开工。

**Goal:** 在严格遵守 legado-H 既有 Token 体系、E-Ink 红线与零冻结文件改动的前提下，按「光学通透 + 丝滑灵动优先」次序落地 5 大前沿 UI/UX 美学升级（光学级液态玻璃、全域弹簧物理与语义触觉、实体书质感与杂志风书架、无界氛围详情/悬浮阅读胶囊/封面流光听书、Bento 阅读仪表盘与出版物级书摘模板库）。

**Architecture:** 采用「底座先行、伴生解耦、分波交付」架构。Wave 1 在 `ui/glass/` 与 `ui/widget/compose/` 注入光学高光边、边缘渐隐、暗黑明度高光、弹簧物理、触感微形变、语义触觉与呼吸骨架屏，让全仓 750+ 页面自动获得代际质感跃迁；Wave 2–4 在书架、详情、阅读浮层、听书与阅读记录/书摘中新建独立伴生 Compose 文件与纯 JVM 策略类，对贴线文件（`ReadMenu.kt`、`BookInfoScreen.kt`、`ReadAloudPlayerUi.kt`、`AppConfig.kt`）通过抽离 Helper 或新建伴生文件保持净行数 ≤ 基线。

**Tech Stack:** Kotlin, Jetpack Compose (Material3 + LegadoMiuix 原语), Android 13+ AGSL Liquid Glass (`ui/glass/` & `StableLiquidGlassView`), Palette 封面取色 (`loadCoverThemeColor`), HTML→PNG 书摘渲染管线 (`ShareNoteImageRenderer`), JUnit4 纯 JVM 策略单测, Python 静态门禁套件。

**Spec:** 本方案直接承接 2026-12-25 头脑风暴定稿与 `/grill-me` Q1–Q6 拍板结论，并与 [docs/visual-design-system.md](../../visual-design-system.md) 保持单一真源对齐。

---

## 已锁定决策清单（Q1–Q6）

| 编号 | 决策项 | 拍板结论 |
|---|---|---|
| **Q1** | 开关治理与挂载位置 | 精简为 **3 个高语义开关**按各自归属挂载：全局「触觉反馈」（`UiLayoutConfigFragment.kt`）、书架「在读焦点 Hero」（`BookshelfConfigDialog.kt`）、阅读「悬浮分离胶囊菜单」（`MoreConfigDialog.kt`）。光学玻璃边、弹簧动效、暗黑微高光、书脊微工艺**零开关直出**，自动服从 E-Ink 与系统减弱动画。 |
| **Q2** | 阅读器悬浮胶囊架构 | 从贴线的 `ReadMenu.kt`（1302/1302）抽离 `ReadMenuGlassHelper.kt` 腾出行数，协同改造 `topGlass`/`bottomGlass`（`StableLiquidGlassView`）几何矩形与圆角，实现真正的悬浮分离光学玻璃胶囊（可选开关）+ `ReadStyleDialog` 调参实时透视收拢条。 |
| **Q3** | 书架在读 Hero 边界 | 默认开启（书架配置可关闭）；多分组模式（Style 1）仅在「全部」分组顶置，Style 2 仅在根书架顶置；下方宫格/列表保留原书不隐藏，确保排序与批量管理心智一致。 |
| **Q4** | 书籍详情无界头图边界 | **竖屏且 `BookInfoComponentType.HEADER` 排在首个可见区块**时启用全宽无界封面氛围头图 + 随 `portraitScrollState.value` 折叠吸顶玻璃顶栏；若用户重排把 `HEADER` 挪至非首位或横屏双栏，自动退回清爽无框氛围卡 + 常驻顶栏。 |
| **Q5** | Bento 阅读仪表盘指标 | **零 DB 改动**（不新建小时明细表）；升级 `ReadRecordComponentType.OVERVIEW` 为 2 列非对称 Bento（左大卡：今日/本月总览 + 近 7 日每日微柱趋势；右双小卡：连续阅读 Streak 天数 + 近 7 日日均/累计书数），与既有独立组件 `GOAL_CARD` 零重复。 |
| **Q6** | 封面氛围光作用域 | 书架宫格/列表封面采用**零解码实书工艺**（书脊折痕 + 1px 内高光 + 2dp 进度微轨 + 统一柔和阴影），保证 120Hz 零掉帧零闪色；**封面主色氛围洗色/弥散光晕**精准聚焦于单本主角场景（书架 Hero / 详情无界头图 / 听书流光）。 |

---

## Global Constraints

1. **零触碰 6 个冻结文件**：严禁修改 `Restore.kt`、`BottomWebViewDialog.kt`、`ReadBook.kt`、`ReadBookActivity.kt`、`EpubDirectWebLayer.kt`、`TextChapterLayout.kt`。
2. **文件行数棘轮红线（`tools/file_size_baseline.json`）**：严禁净增超限——`AppConfig.kt`（1968/1968，0 改动）、`BookInfoScreen.kt`（1331/1331，外迁头图后净减）、`ReadAloudPlayerUi.kt`（2842/2842，外迁配色/焦距后净增 ≤ 0）、`ReadMenu.kt`（1302/1302，抽离 `ReadMenuGlassHelper.kt` 后净减）、`LegadoMiuixComponents.kt`（当前 1365 / 基线 1391，增量 ≤ +15 行）。
3. **E-Ink 墨水屏硬兜底**：当 `ResolvedThemeTokens.env.isEInk == true` 时，强制 `0ms` 瞬时状态切换（`snap()`）、零弹簧回弹、零骨架屏呼吸闪烁、零半透明玻璃高光边、零封面氛围光晕、零触觉反馈、实底高对比描边（`>= AppStrokeTokens.Standard`）。
4. **视觉与布局静态门禁 0 违规**：
   - 禁止手写业务 `Color(0x...)` / `0xXXXXXXXX.toInt()`（全部从 `LocalLegadoTokens.current`、`MaterialTheme.colorScheme`、`Color.White`/`Color.Black` 衍生，或经封面取色动态传入）。
   - 禁止 `RoundedCornerShape(N.dp)`（`N >= 6`），一律走 `MaterialTheme.shapes.small/medium`、`CircleShape` 或主题 `cornerRadius` 参数（`<= 4.dp` 封面/进度条微圆角豁免）。
   - 禁止 `fontSize = N.sp`，一律走 `MaterialTheme.typography.*`；禁止手写非零描边 dp，一律走 `AppStrokeTokens`；含文字控件使用 `heightIn(min = ...)` / `defaultMinSize(minHeight = ...)`。
   - 禁止 `remember { appDb.* }` 与裸 `SimpleDateFormat`（过 `check_ui_perf_hotspots.py --strict`）；禁止带 alpha 常量 `shl 24`（过 `check_glass_governance.py`）。
5. **国际化双语规范**：默认 `app/src/main/res/values/strings.xml` 必须为英文，`app/src/main/res/values-zh/strings.xml` 必须为中文，新增偏好键同步过 `check_settings_mapping.py` 与 `check_r58_resources.py`。
6. **跨 harness 协作与提交边界**：开工前登记 `docs/agent-work-ledger.md`；代码实现与独立测试/评审角色分离（遵循 `docs/harness-test-contract.md`）；功能改动与 `CHANGELOG.md` 分提交。

---

## Review Focus

以下 5 类边界条件最容易在真实设备上击穿视觉与稳定性，每条均已绑定至对应 Task 的纯 JVM 策略单测：

1. **E-Ink 与系统减弱动画降级一致性**：无论 3 项开关如何设置，切入 E-Ink 后光学高光边、弹簧动画、按压缩放、骨架屏呼吸、封面氛围光晕、阅读悬浮胶囊与触觉反馈全部无条件降级；仅关闭系统动画时关闭弹簧/微形变但保留静态光学与触觉（钉测：Task 1 `UiAestheticPolicyTest`、Task 3 `AppSpringMotionTest`）。
2. **极端/缺失封面颜色对比度失守**：封面缺失、URL 失效或纯白/纯黑/高饱和荧光封面传入取色管道时，书架 Hero 氛围洗色、详情无界头图与听书流光必须经亮度/饱和度钳位回退至安全色值，确保前景可读且无白底白字（钉测：Task 5 `BookCoverCraftPolicyTest`、Task 7 `BookInfoEditorialPolicyTest`、Task 9 `ReadAloudAtmospherePolicyTest`）。
3. **API 26–32（无 AGSL）与非壁纸域降级 + 阅读玻璃几何外推边界**：旧版系统不支持 `StableLiquidGlassView` 或无壁纸宿主时，光学高光边安全回退不产黑框；阅读悬浮胶囊的顶/底玻璃几何在异形屏/多窗口下安全夹紧不越界（钉测：Task 2 `OpticalGlassPolicyTest`、Task 8 `ReadFloatingChromePolicyTest`）。
4. **1.5x 系统大字号 / 窄屏 / 详情重排与横屏双栏**：书架 Hero、详情元数据带（含 `HEADER` 非首位与横屏）、阅读悬浮胶囊与 Bento 2 列卡片在 `fontScale = 1.5f` 或窄屏下不得裁切文案或按钮重叠（钉测：Task 6 `BookshelfHeroPolicyTest`、Task 7 `BookInfoEditorialPolicyTest`、Task 10 `ReadRecordBentoPolicyTest` + `check_ui_layout_tokens.py --strict`）。
5. **自定义书摘模板与新增内置模板 ID 冲突**：外部目录 `shareNoteTemplates/` 命名碰撞或旧偏好指向已删模板时，多内置模板注册表必须优先隔离 `builtin_*` 前缀并安全回退 `builtin_default`（钉测：Task 11 `ShareNoteTemplateRegistryTest`）。

---

## Wave Roadmap & File Ownership Map

| Wave | 优先级 | 覆盖方向 | 核心交付 | 新增核心文件 | 轻接线既有文件 |
|---|---|---|---|---|---|
| **Wave 1** | **P0** | 方向一 + 二（光学通透 + 丝滑灵动底座） | 3 开关真源与 E-Ink/减弱动画降级策略、光学高光玻璃边、暗黑明度微高光、边缘渐隐、弹簧物理、触感按压微形变、4 档语义触觉、呼吸骨架屏 | `UiAestheticPrefs.kt`、`OpticalGlassModifiers.kt`、`AppSpringMotion.kt`、`AppSkeletonComponents.kt` | `PreferKey.kt`、`UiLayoutConfigFragment.kt`、`GlassSurfaceCard.kt`、`AppSurfaceShell.kt`、`AppBottomActionBar.kt`、`Haptics.kt`、`LegadoMiuixComponents.kt`、`AppChipComponents.kt`、`AppSegmentedTabBar.kt`、`HomepageStateViews.kt`、`SearchResultScreen.kt` |
| **Wave 2** | **P1** | 方向三（实书质感 + 杂志风书架） | 零解码实体书脊折痕与内高光、2dp 封面进度微轨、书架顶部「在读焦点 Hero」杂志卡（仅全部/根书架） | `BookCoverCraft.kt`、`BookshelfHeroPolicy.kt`、`BookshelfHeroSpotlight.kt` | `BookshelfConfigDialog.kt`、`BookshelfComposeItems.kt`、`BookshelfComposeList.kt`、`BooksFragment.kt`、`BookshelfFragment2.kt` |
| **Wave 3** | **P1** | 方向四（沉浸旗舰门面，0 触碰冻结文件） | 详情无界氛围头图+折叠玻璃顶栏（兼容重排/横屏）、抽离 `ReadMenuGlassHelper` 实现真悬浮玻璃胶囊+调参实时透视条、听书封面流光+歌词焦距+刻度触觉 | `BookInfoEditorialHeader.kt`、`ReadMenuGlassHelper.kt`、`ReadMenuFloatingCapsule.kt`、`ReadStyleLivePeek.kt`、`ReadAloudCoverAtmosphere.kt` | `BookInfoScreen.kt`、`ReadMenu.kt`、`ReadMenuComposeComponents.kt`、`MoreConfigDialog.kt`、`ReadStyleDialog.kt`、`ReadAloudPlayerUi.kt` |
| **Wave 4** | **P2** | 方向五（Bento 阅读馆 + 出版物书摘） | 零 DB 改动 Bento 2 列阅读仪表盘（不重复 `GOAL_CARD`）、3 套离线 HTML 出版物书摘模板、设计规范与台账收口 | `ReadRecordBentoPolicy.kt`、`ReadRecordBentoDashboard.kt`、3 套 `share_note_templates/*/template.html` | `ReadRecordScreen.kt`、`ShareNoteTemplateManager.kt`、`ShareNoteTemplateManageScreen.kt`、`docs/visual-design-system.md`、`docs/agent-work-ledger.md` |

---

## Wave 1：光学通透 + 丝滑灵动底座（P0 优先，全仓收益）

### Task 1：3 项高语义美学偏好真源与 E-Ink / 系统减弱动画降级策略

**Files:**
- Create: `app/src/main/java/io/legado/app/help/config/UiAestheticPrefs.kt`
- Modify: `app/src/main/java/io/legado/app/constant/PreferKey.kt`
- Modify: `app/src/main/java/io/legado/app/ui/config/UiLayoutConfigFragment.kt`（挂载全局「触觉反馈」开关，自动纳入 `SettingsSearchIndex`）
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-zh/strings.xml`
- Test: `app/src/test/java/io/legado/app/help/config/UiAestheticPolicyTest.kt`

**Interfaces:**
- Consumes: `PreferKey`、`appCtx.getPrefBoolean` / `appCtx.putPrefBoolean`、`ResolvedThemeTokens.env.isEInk`
- Produces:
  - `data class UiAestheticUserPrefs(val tactileHaptics: Boolean = true, val bookshelfHeroSpotlight: Boolean = true, val readerFloatingCapsule: Boolean = false)`
  - `data class EffectiveUiAesthetics(val opticalGlassRim: Boolean, val tactileMotion: Boolean, val tactileHaptics: Boolean, val bookCoverCraft: Boolean, val bookshelfHeroSpotlight: Boolean, val readerFloatingCapsule: Boolean)`
  - `object UiAestheticPolicy { fun resolveEffective(prefs: UiAestheticUserPrefs, isEInk: Boolean, reducedMotion: Boolean): EffectiveUiAesthetics }`
  - `object UiAestheticPrefs { var tactileHaptics: Boolean; var bookshelfHeroSpotlight: Boolean; var readerFloatingCapsule: Boolean; fun currentPrefs(): UiAestheticUserPrefs }`

- [ ] **Step 1: Write failing unit test `UiAestheticPolicyTest`**

```kotlin
class UiAestheticPolicyTest {
    @Test fun eInk_forces_optical_motion_haptics_coverCraft_and_floatingCapsule_off() {
        val prefs = UiAestheticUserPrefs(
            tactileHaptics = true,
            bookshelfHeroSpotlight = true,
            readerFloatingCapsule = true
        )
        val effective = UiAestheticPolicy.resolveEffective(prefs, isEInk = true, reducedMotion = false)
        assertFalse(effective.opticalGlassRim)
        assertFalse(effective.tactileMotion)
        assertFalse(effective.tactileHaptics)
        assertFalse(effective.bookCoverCraft)
        assertTrue(effective.bookshelfHeroSpotlight) // E-Ink 下退化为实底线框续读卡
        assertFalse(effective.readerFloatingCapsule)
    }

    @Test fun reducedMotion_disables_tactileMotion_only() {
        val prefs = UiAestheticUserPrefs(tactileHaptics = true, bookshelfHeroSpotlight = true, readerFloatingCapsule = false)
        val effective = UiAestheticPolicy.resolveEffective(prefs, isEInk = false, reducedMotion = true)
        assertTrue(effective.opticalGlassRim)
        assertFalse(effective.tactileMotion)
        assertTrue(effective.tactileHaptics)
        assertTrue(effective.bookCoverCraft)
    }
}
```

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.UiAestheticPolicyTest"`
Expected: FAIL (`Unresolved reference: UiAestheticUserPrefs`).

- [ ] **Step 3: Add 3 preference keys in `PreferKey.kt`, implement `UiAestheticPrefs.kt`, and mount haptics toggle in `UiLayoutConfigFragment.kt`**

1. 在 `PreferKey.kt` 追加 3 个常量：`uiTactileHaptics`、`uiBookshelfHeroSpotlight`、`uiReaderFloatingCapsule`（严禁修改贴线的 `AppConfig.kt`）。
2. 新建 `UiAestheticPrefs.kt`：实现纯 JVM `UiAestheticUserPrefs`、`EffectiveUiAesthetics`、`UiAestheticPolicy.resolveEffective(...)`（光学玻璃边、弹簧动效、书脊微工艺零开关默认开启，自动服从 `isEInk` 与 `reducedMotion`），以及偏好读写对象 `UiAestheticPrefs`。
3. 在 `UiLayoutConfigFragment.kt` 中挂入 `PreferKey.uiTactileHaptics` 开关（另两项分别于 Task 6 `BookshelfConfigDialog.kt` 与 Task 8 `MoreConfigDialog.kt` 归位挂载），并在 `values/strings.xml`（英文）与 `values-zh/strings.xml`（中文）成对补齐 3 组标题与摘要文案。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.UiAestheticPolicyTest"`
- `python3 tools/check_r58_resources.py && python3 tools/check_settings_mapping.py && python3 tools/check_file_size.py`
Expected: PASS（0 违规）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/constant/PreferKey.kt \
  app/src/main/java/io/legado/app/help/config/UiAestheticPrefs.kt \
  app/src/main/java/io/legado/app/ui/config/UiLayoutConfigFragment.kt \
  app/src/main/res/values/strings.xml app/src/main/res/values-zh/strings.xml \
  app/src/test/java/io/legado/app/help/config/UiAestheticPolicyTest.kt
git commit -m "feat(ui): add 3 semantic aesthetic toggles and E-Ink/reduced-motion downgrade policy"
```

---

### Task 2：光学级液态玻璃精雕（定向高光边 + 暗黑明度微高光 + 边缘渐隐遮罩）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/glass/OpticalGlassModifiers.kt`
- Modify: `app/src/main/java/io/legado/app/ui/glass/GlassSurfaceCard.kt`（符号：`GlassSurfaceCard`，实测 L38-L98）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt`（符号：`AppSurfaceShell` / `ShellBodyContainer`，实测 L230-L348）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppBottomActionBar.kt`（底栏玻璃态光学微光顶边）
- Test: `app/src/test/java/io/legado/app/ui/glass/OpticalGlassPolicyTest.kt`

**Interfaces:**
- Consumes: `UiAestheticPolicy`、`AppStrokeTokens`、`ResolvedThemeTokens`
- Produces:
  - `data class OpticalRimSpec(val enabled: Boolean, val topLeftAlpha: Float, val midAlpha: Float, val bottomRightAlpha: Float)`
  - `object OpticalGlassPolicy { fun resolveRimSpec(glassActive: Boolean, isDark: Boolean, isEInk: Boolean): OpticalRimSpec; fun resolveTonalSheenAlpha(isDark: Boolean, glassActive: Boolean, isEInk: Boolean): Float }`
  - `fun Modifier.opticalGlassRim(shape: Shape, tintColor: Color, spec: OpticalRimSpec, strokeWidth: Dp): Modifier`
  - `fun Modifier.tonalSurfaceSheen(shape: Shape, sheenAlpha: Float): Modifier`
  - `fun Modifier.progressiveEdgeFade(orientation: Orientation, startFadeDp: Dp = 0.dp, endFadeDp: Dp = 16.dp, enabled: Boolean = true): Modifier`

- [ ] **Step 1: Write failing unit test `OpticalGlassPolicyTest`**

验证：
1. `isEInk = true` 时 `resolveRimSpec(...).enabled == false` 且 `resolveTonalSheenAlpha(...) == 0f`。
2. `glassActive = true, isDark = false` 时 `topLeftAlpha = 0.62f > midAlpha = 0.18f > bottomRightAlpha = 0.08f`；`isDark = true` 时 `topLeftAlpha = 0.28f`（克制防刺眼）。
3. `glassActive = false, isDark = true, isEInk = false` 时 `resolveTonalSheenAlpha == 0.09f`（暗黑实底卡片顶部微高光）；浅色实底返回 `0f`。
4. API < 33 软件霜化态（`glassActive = true`）同样返回合法 `OpticalRimSpec`，不依赖 `RenderEffect`。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.glass.OpticalGlassPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `OpticalGlassModifiers.kt` and wire into `GlassSurfaceCard` / `AppSurfaceShell` / `AppBottomActionBar`**

1. `Modifier.opticalGlassRim(...)`：用 `drawWithContent` 绘制 45° `Brush.linearGradient`（`Color.White.copy(alpha = topLeftAlpha)` → `tintColor.copy(alpha = midAlpha)` → `tintColor.copy(alpha = bottomRightAlpha)`），描边宽由调用方传入 `AppStrokeTokens.current(AppStrokeTokens.Standard)`，零硬编码色值。
2. `Modifier.tonalSurfaceSheen(...)`：暗黑非玻璃态在容器顶边绘制 1px 横向居中微高光渐变（`Transparent` → `Color.White.copy(alpha = sheenAlpha)` → `Transparent`）。
3. `Modifier.progressiveEdgeFade(...)`：使用 `graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)` + `BlendMode.DstIn` 在滚动轨两端做柔和渐隐（E-Ink 跳过）。
4. 接入 `GlassSurfaceCard`（玻璃态叠 `opticalGlassRim` 且保持 `LegadoMiuixCard(outline = false)` 防双描边；暗黑实底叠 `tonalSurfaceSheen`）、`AppSurfaceShell`（`ShellBodyContainer`）与 `AppBottomActionBar`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.glass.OpticalGlassPolicyTest"`
- `python3 tools/check_glass_governance.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/glass/OpticalGlassModifiers.kt \
  app/src/main/java/io/legado/app/ui/glass/GlassSurfaceCard.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppSurfaceShell.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppBottomActionBar.kt \
  app/src/test/java/io/legado/app/ui/glass/OpticalGlassPolicyTest.kt
git commit -m "feat(glass): add optical rim lighting, dark tonal sheen, and progressive edge fade"
```

---

### Task 3：全域弹簧物理 Token + 触感按压微形变

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/widget/compose/AppSpringMotion.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt`（符号：`LegadoMiuixCard` L202、`LegadoMiuixActionButton` L238；控制增量 ≤ +15 行以守住 1391 基线）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppChipComponents.kt`（符号：`AppChoiceChip` L42）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppSegmentedTabBar.kt`（符号：`AppSegmentedTabBar` L43）
- Test: `app/src/test/java/io/legado/app/ui/widget/compose/AppSpringMotionTest.kt`

**Interfaces:**
- Consumes: `UiAestheticPolicy`、`LocalLegadoTokens`、`OpticalGlassModifiers`
- Produces:
  - `enum class AppSpringTier { Snappy, Expressive, Gentle }`
  - `data class SpringParams(val dampingRatio: Float, val stiffness: Float)`
  - `object AppSpringTokens { fun resolveParams(tier: AppSpringTier, disabled: Boolean): SpringParams?; fun <T> spec(tier: AppSpringTier, disabled: Boolean = false): FiniteAnimationSpec<T>; @Composable fun <T> current(tier: AppSpringTier, disabled: Boolean = false): FiniteAnimationSpec<T> }`
  - `fun Modifier.tactilePressScale(interactionSource: InteractionSource, pressedScale: Float = 0.97f, enabled: Boolean = true): Modifier`

- [ ] **Step 1: Write failing unit test `AppSpringMotionTest`**

断言三档参数（对齐 M3 Expressive 物理曲线）：
- `Snappy`: `dampingRatio = 0.85f, stiffness = 900f`
- `Expressive`: `dampingRatio = 0.68f, stiffness = 520f`
- `Gentle`: `dampingRatio = 0.90f, stiffness = 320f`
- `disabled = true`（E-Ink 或系统减弱动画）时 `resolveParams` 返回 `null`，`spec(...)` 返回 `snap()`。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.widget.compose.AppSpringMotionTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `AppSpringMotion.kt` and wire into shared Compose primitives**

1. 在 `AppSpringMotion.kt` 实现 `AppSpringTokens` 与 `Modifier.tactilePressScale(...)`（读取 `LocalLegadoTokens.current?.env?.isEInk` 与系统 `ANIMATOR_DURATION_SCALE == 0f`；禁用时直接短路返回 `this`）。
2. 在 `LegadoMiuixActionButton`、`AppChoiceChip` 接入 `tactilePressScale(interactionSource, pressedScale = 0.965f)`；在 `AppSegmentedTabBar` 接入 `AppSpringTokens.current(AppSpringTier.Expressive)` 与 `progressiveEdgeFade`；在 `LegadoMiuixCard` 非玻璃暗黑态叠加 `tonalSurfaceSheen`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.widget.compose.AppSpringMotionTest"`
- `python3 tools/check_file_size.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS（且 `LegadoMiuixComponents.kt` ≤ 1391 行）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/widget/compose/AppSpringMotion.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppChipComponents.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppSegmentedTabBar.kt \
  app/src/test/java/io/legado/app/ui/widget/compose/AppSpringMotionTest.kt
git commit -m "feat(ui): add spring motion tokens and tactile press morph across shared controls"
```

---

### Task 4：4 档语义触觉引擎 + 结构化呼吸骨架屏

**Files:**
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/Haptics.kt`（实测 22 行，向后兼容现有函数）
- Create: `app/src/main/java/io/legado/app/ui/widget/compose/AppSkeletonComponents.kt`
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt`（在 `LegadoMiuixSwitch` L350、`AppThemedStepperSlider` L456 接入触觉，总行数 ≤ 1391）
- Modify: `app/src/main/java/io/legado/app/ui/widget/compose/AppSegmentedTabBar.kt`（Tab 切换接入 `Tick`）
- Modify: `app/src/main/java/io/legado/app/ui/main/homepage/HomepageStateViews.kt`（模块加载态骨架屏）
- Modify: `app/src/main/java/io/legado/app/ui/book/search/SearchResultScreen.kt`（首次搜书骨架屏）
- Test: `app/src/test/java/io/legado/app/ui/widget/compose/AppHapticAndSkeletonPolicyTest.kt`

**Interfaces:**
- Consumes: `UiAestheticPolicy`、`UiAestheticPrefs.tactileHaptics`、`AppLayoutTokens`、`AppStrokeTokens`
- Produces:
  - `enum class AppHapticType { Tick, Tap, Confirm, Threshold }`
  - `object AppHapticPolicy { fun resolveConstant(type: AppHapticType, sdkInt: Int): Int; fun shouldTrigger(isEInk: Boolean, enabledByPref: Boolean): Boolean }`
  - `fun View.performSemanticHaptic(type: AppHapticType, enabled: Boolean = true)`
  - `@Composable fun rememberSemanticHaptic(): (AppHapticType) -> Unit`
  - `@Composable fun AppSkeletonBox(modifier: Modifier, shape: Shape = MaterialTheme.shapes.small)`
  - `@Composable fun AppBookRowSkeletonList(count: Int = 4, modifier: Modifier = Modifier)`
  - `@Composable fun AppBookGridSkeletonRow(columns: Int = 3, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing unit test `AppHapticAndSkeletonPolicyTest`**

验证：
1. `AppHapticPolicy.shouldTrigger(isEInk = true, enabledByPref = true) == false`。
2. `resolveConstant` 按 API 分层：API 30+ `Confirm → CONFIRM`、`Tick → CLOCK_TICK`、`Threshold → LONG_PRESS`、`Tap → KEYBOARD_TAP`；API < 30 `Confirm` 安全降级 `VIRTUAL_KEY`。
3. 骨架屏呼吸透明度范围纯策略：非 E-Ink 在 `[0.38f, 0.72f]` 周期 `1400ms`；E-Ink 固定静帧 `0.18f` 且零动画。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.widget.compose.AppHapticAndSkeletonPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `Haptics.kt` v2 + `AppSkeletonComponents.kt` and wire call sites**

1. 扩展 `Haptics.kt` 并提供 `rememberSemanticHaptic()`。
2. 新建 `AppSkeletonComponents.kt`（单实例 `rememberInfiniteTransition` 驱动整组骨架；E-Ink 静态线框零动画）。
3. 接入 `LegadoMiuixSwitch`（`Tap`）、`AppThemedStepperSlider`（跨步进 `Tick`）、`AppSegmentedTabBar`（切 Tab `Tick`）、`HomepageStateViews` 与 `SearchResultScreen`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.widget.compose.AppHapticAndSkeletonPolicyTest"`
- `./gradlew :app:compileAppDebugKotlin`
- `python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_file_size.py`
Expected: Wave 1 全绿，全仓光学玻璃 + 弹簧动效 + 触觉 + 骨架屏已可独立交付验收。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/widget/compose/Haptics.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppSkeletonComponents.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/LegadoMiuixComponents.kt \
  app/src/main/java/io/legado/app/ui/widget/compose/AppSegmentedTabBar.kt \
  app/src/main/java/io/legado/app/ui/main/homepage/HomepageStateViews.kt \
  app/src/main/java/io/legado/app/ui/book/search/SearchResultScreen.kt \
  app/src/test/java/io/legado/app/ui/widget/compose/AppHapticAndSkeletonPolicyTest.kt
git commit -m "feat(ui): upgrade semantic haptics and add calm structured skeleton placeholders"
```

---

## Wave 2：实体书质感 & 杂志编辑风书架（方向三，P1 核心入口）

### Task 5：零解码实体书封面微工艺（书脊折痕 + 1px 内高光 + 2dp 进度微轨 + 单本主角取色钳位工具）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookCoverCraft.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfComposeItems.kt`（符号：`BookshelfGridItem` L218）
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfComposeList.kt`（符号：`BookshelfListCover` L382）
- Test: `app/src/test/java/io/legado/app/ui/main/bookshelf/compose/BookCoverCraftPolicyTest.kt`

**Interfaces:**
- Consumes: `UiAestheticPolicy`、`AppSpringTokens`、`tactilePressScale`、`rememberSemanticHaptic`
- Produces:
  - `object BookCoverCraftPolicy { fun computeReadProgressFraction(durChapterIndex: Int, totalChapterNum: Int): Float?; fun sanitizeAmbientGlowArgb(extractedArgb: Int?, fallbackAccentArgb: Int, isDark: Boolean): Int }`
  - `fun Modifier.bookSpineRealismOverlay(enabled: Boolean, cornerRadius: Dp): Modifier`
  - `@Composable fun BookCoverProgressMicroBar(progress: Float, accentColor: Color, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing unit test `BookCoverCraftPolicyTest`**

验证：
1. `computeReadProgressFraction(0, 0) == null`；`(0, 100) == 0.01f`；`(99, 100) == 1f`；越界钳位 `[0f, 1f]`。
2. `sanitizeAmbientGlowArgb` 接收纯白 `0xFFFFFFFF`、纯黑 `0xFF000000` 或 `null` 时钳位亮度/饱和度或回退至 `fallbackAccentArgb`，绝不返回死黑或过曝纯白（供 Task 6 书架 Hero、Task 7 详情头图与 Task 9 听书流光共用）。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.bookshelf.compose.BookCoverCraftPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `BookCoverCraft.kt` and wire into `BookshelfGridItem` & `BookshelfListCover`**

1. `Modifier.bookSpineRealismOverlay(...)`：零位图解码纯 `drawWithContent` 绘制左侧 6% 纵向书脊折痕渐变（`Color.Black.copy(alpha = 0.14f)` → `Color.White.copy(alpha = 0.22f)` → `Transparent`）与全周 1px 内侧高光边；E-Ink 跳过（Q6：书架网格不做逐本封面取色，守住 120Hz 零掉帧零闪色）。
2. `BookCoverProgressMicroBar(...)`：封面底边内嵌 `2.dp` 圆角进度微轨，当 `showBookName == 2`（封面内叠书名）时自动隐藏避免遮字。
3. 接入 `BookshelfGridItem` 与 `BookshelfListCover`：叠加 `tactilePressScale`、`bookSpineRealismOverlay`、网格底边进度微轨，长按触发 `AppHapticType.Threshold`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.bookshelf.compose.BookCoverCraftPolicyTest"`
- `python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookCoverCraft.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfComposeItems.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfComposeList.kt \
  app/src/test/java/io/legado/app/ui/main/bookshelf/compose/BookCoverCraftPolicyTest.kt
git commit -m "feat(bookshelf): add zero-decode book spine realism overlay and cover progress micro-bar"
```

---

### Task 6：书架顶部「在读焦点 Hero」杂志卡（Style 1 全部 tab & Style 2 根书架）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroPolicy.kt`
- Create: `app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroSpotlight.kt`
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfConfigDialog.kt`（符号：`BookshelfConfigValues` L86、`BookshelfConfigContent` L319；挂载「书架在读 Hero」开关）
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/style1/books/BooksFragment.kt`（符号：`BookshelfGridContent` L324、`BookshelfListContent` L419）
- Modify: `app/src/main/java/io/legado/app/ui/main/bookshelf/style2/BookshelfFragment2.kt`（符号：`BookshelfGridContent` L294、`BookshelfListContent` L390）
- Test: `app/src/test/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroPolicyTest.kt`

**Interfaces:**
- Consumes: `BookshelfBookItemUi`、`BookCoverCraft`、`OpticalGlassModifiers`、`loadCoverThemeColor`、`UiAestheticPrefs.bookshelfHeroSpotlight`
- Produces:
  - `data class BookshelfHeroUi(val item: BookshelfBookItemUi, val progressFraction: Float, val progressPercentText: String, val remainingChapters: Int)`
  - `object BookshelfHeroPolicy { fun shouldDisplayOnGroup(isAllOrRootGroup: Boolean, enabledByPref: Boolean): Boolean; fun pickHeroBook(items: List<BookshelfItemUi>, isAllOrRootGroup: Boolean, enabledByPref: Boolean): BookshelfHeroUi? }`
  - `@Composable fun BookshelfHeroSpotlightCard(hero: BookshelfHeroUi, glassSignature: String, onResumeClick: (BookshelfBookItemUi) -> Unit, onLongClick: (BookshelfBookItemUi) -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing unit test `BookshelfHeroPolicyTest`**

验证（严格覆盖 Q3）：
1. `isAllOrRootGroup = false`（自定义分组/合集内）或 `enabledByPref = false` 或无书籍项时返回 `null`。
2. 选出 `durChapterTime` 最大的 `BookshelfBookItemUi`（全部未读则回退取第一本），且不修改原列表（下方列表保留原书不隐藏）。
3. `remainingChapters = (totalChapterNum - durChapterIndex - 1).coerceAtLeast(0)`，`progressPercentText` 格式化为 `"0%".."100%"`。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.bookshelf.compose.BookshelfHeroPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `BookshelfHeroPolicy.kt` + `BookshelfHeroSpotlight.kt`, wire config toggle and bookshelf screens**

1. `BookshelfHeroSpotlightCard`：非对称杂志卡——左侧 `76.dp × 104.dp` 实书工艺封面，底面叠加 `loadCoverThemeColor` + `BookCoverCraftPolicy.sanitizeAmbientGlowArgb` 柔和横向封面氛围洗色（单本焦点场景，Q6；E-Ink 退回实底高对比线框）；右侧 `AppStatusBadge`（「继续阅读」）+ `titleLarge` 书名（`maxLines = 1`）+ 当前章与进度微条 + `LegadoMiuixActionButton` 一键续读（`heightIn(min = AppLayoutTokens.ControlHeightCompact)` 防 1.5x 裁切）。
2. 在 `BookshelfConfigDialog.kt` 挂载 `PreferKey.uiBookshelfHeroSpotlight` 开关（默认开）。
3. 在 `BooksFragment`（仅 `groupId == AppConst.bookGroupAllId`）与 `BookshelfFragment2`（仅根层级）的 `LazyVerticalGrid`（`GridItemSpan(maxLineSpan)`）与 `LazyColumn` 首项挂载，下方书籍列表保持原样不去重。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.main.bookshelf.compose.BookshelfHeroPolicyTest"`
- `./gradlew :app:compileAppDebugKotlin`
- `python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_ui_perf_hotspots.py --strict`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroPolicy.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroSpotlight.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/BookshelfConfigDialog.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/style1/books/BooksFragment.kt \
  app/src/main/java/io/legado/app/ui/main/bookshelf/style2/BookshelfFragment2.kt \
  app/src/test/java/io/legado/app/ui/main/bookshelf/compose/BookshelfHeroPolicyTest.kt
git commit -m "feat(bookshelf): add editorial currently-reading hero spotlight card with config toggle"
```

---

## Wave 3：沉浸式内容驱动色彩与旗舰门面（方向四，P1 视觉高潮，0 触碰冻结文件）

### Task 7：书籍详情「无界氛围头图」与折叠吸顶玻璃顶栏（兼容动态排序与横屏双栏）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/info/BookInfoEditorialHeader.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/info/BookInfoScreen.kt`（符号：`BookInfoScreen` L156、`portraitScrollState` L174、`BookInfoTopBar` L417、`BookInfoHeaderCard` L569；外迁头图后 `BookInfoScreen.kt` 净减 ≥ 80 行，严格低于 1331 基线）
- Test: `app/src/test/java/io/legado/app/ui/book/info/BookInfoEditorialPolicyTest.kt`

**Interfaces:**
- Consumes: `BookInfoUiState`、`BookInfoComposeStyle`、`BookInfoScreenActions`、`BookCoverCraft`、`OpticalGlassModifiers`、`loadCoverThemeColor`
- Produces:
  - `object BookInfoEditorialPolicy { fun shouldUseBorderlessCollapsingHero(isLandscape: Boolean, visibleOrderedTypes: List<BookInfoComponentType>): Boolean; fun computeTopBarCollapseFraction(scrollValuePx: Int, collapseDistancePx: Float, enabled: Boolean): Float; fun buildEditorialMetaSegments(wordCount: String?, status: String?, readTime: String?, originName: String?): List<String> }`
  - `@Composable fun BookInfoEditorialHeader(state: BookInfoUiState, style: BookInfoComposeStyle, coverColor: Int?, borderlessHero: Boolean, actions: BookInfoScreenActions)`

- [ ] **Step 1: Write failing unit test `BookInfoEditorialPolicyTest`**

验证（严格覆盖 Q4）：
1. `shouldUseBorderlessCollapsingHero(isLandscape = false, listOf(HEADER, META, DETAIL)) == true`；`HEADER` 排第二位或横屏 `isLandscape = true` 时返回 `false`。
2. `computeTopBarCollapseFraction(scrollValuePx = 0, 240f, enabled = true) == 0f`；`120 → 0.5f`；`300 → 1f`；`enabled = false` 时恒返回 `1f`（顶栏常驻清晰）。
3. `buildEditorialMetaSegments` 过滤空串与空白项，最多返回 4 段元数据。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.info.BookInfoEditorialPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `BookInfoEditorialHeader.kt` and simplify `BookInfoScreen.kt`**

1. `BookInfoEditorialHeader`：
   - `borderlessHero == true`（竖屏且 `HEADER` 在首位）：无方框外边，全宽多层径向封面氛围洗色自然融入画布底色，悬浮 `108.dp × 146.dp` 实书工艺封面 + `headlineSmall` 编辑风书名 + `·` 细分隔元数据带 + 横向 `progressiveEdgeFade` 分类胶囊。
   - `borderlessHero == false`（重排至非首位或横屏双栏）：退回清爽无框氛围卡片，与其它区块间距和谐。
   - E-Ink 统一退回实线底边分割。
2. `BookInfoTopBar` 读取 `portraitScrollState.value` 算出的 `collapseFraction`：未折叠时透明通透；上滑后平滑浮现玻璃/实底顶栏与居中书名（E-Ink 瞬切）。删除 `BookInfoScreen.kt` 中已迁出的旧 `BookInfoHeaderCard`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.info.BookInfoEditorialPolicyTest"`
- `python3 tools/check_file_size.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS（`BookInfoScreen.kt` 远低于 1331 基线）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/book/info/BookInfoEditorialHeader.kt \
  app/src/main/java/io/legado/app/ui/book/info/BookInfoScreen.kt \
  app/src/test/java/io/legado/app/ui/book/info/BookInfoEditorialPolicyTest.kt
git commit -m "feat(book-info): add borderless ambient editorial hero and scroll-collapsing top bar"
```

---

### Task 8：阅读器「真悬浮分离光学玻璃胶囊菜单」+ 调参「实时透视收拢条」

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/read/ReadMenuGlassHelper.kt`（从 `ReadMenu.kt` 抽离玻璃几何与刷新辅助逻辑，使 `ReadMenu.kt` 净减 ≥ 100 行，彻底解除 1302 贴线压力）
- Create: `app/src/main/java/io/legado/app/ui/book/read/ReadMenuFloatingCapsule.kt`
- Create: `app/src/main/java/io/legado/app/ui/book/read/config/ReadStyleLivePeek.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadMenu.kt`（符号：`refreshMenuGlass` L497、`hideMenuGlass` L544、`updateBottomGlassGeometry` L571、`updateTopGlassGeometry` L627；委托 `ReadMenuGlassHelper` 并支持悬浮胶囊几何外扩/缩进）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadMenuComposeComponents.kt`（符号：`ReadMenuTitleBar` L137、`ReadMenuActionBar` L332）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt`（挂载 `PreferKey.uiReaderFloatingCapsule` 开关）
- Modify: `app/src/main/java/io/legado/app/ui/book/read/config/ReadStyleDialog.kt`（符号：`ReadStyleContent` L109、`MetricSliderTile` L401）
- Test: `app/src/test/java/io/legado/app/ui/book/read/ReadFloatingChromePolicyTest.kt`

**Interfaces:**
- Consumes: `UiAestheticPrefs.readerFloatingCapsule`、`OpticalGlassModifiers`、`AppSpringTokens`、`AppHapticType` / `rememberSemanticHaptic`、`GlassPanelRect`
- Produces:
  - `data class ReadCapsuleLayoutSpec(val floating: Boolean, val horizontalInsetDp: Float, val verticalLiftDp: Float, val cornerRadiusDp: Float)`
  - `object ReadFloatingChromePolicy { fun resolveCapsuleSpec(floatingEnabled: Boolean, isEInk: Boolean, compactWidthDp: Float, defaultPanelRadiusDp: Float): ReadCapsuleLayoutSpec; fun resolveCapsuleGlassRect(hostWidthPx: Int, hostHeightPx: Int, leftPx: Int, topPx: Int, rightPx: Int, bottomPx: Int, insetPx: Int): GlassPanelRect; fun resolveLivePeekAlpha(activeMetricKey: String?, tileKey: String, isEInk: Boolean): Float }`
  - `internal class ReadMenuGlassHelper`（承接 `ReadMenu.kt` 顶/底 `StableLiquidGlassView` 几何对齐与悬浮胶囊圆角/缩进同步）
  - `@Composable fun ReadMenuFloatingCapsuleContainer(...)`
  - `@Composable fun ReadStyleLivePeekBanner(label: String, valueText: String, accentColor: Color, surfaceColor: Color, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing unit test `ReadFloatingChromePolicyTest`**

验证（严格覆盖 Q2）：
1. `isEInk = true` 或 `floatingEnabled = false` 时 `floating = false, horizontalInsetDp = 0f, verticalLiftDp = 0f`。
2. `floatingEnabled = true, isEInk = false` 时：常规屏 `horizontalInsetDp = 12f, verticalLiftDp = 8f`；窄屏 `< 340f` 收窄为 `8f`；`cornerRadiusDp = defaultPanelRadiusDp.coerceAtLeast(18f)`。
3. `resolveCapsuleGlassRect` 将采样矩形按 `insetPx` 内收并安全夹紧于 `[0, hostWidthPx] × [0, hostHeightPx]`，绝不产出负宽/负高或越界矩形。
4. `resolveLivePeekAlpha`：无拖动全 `1f`；拖动某滑块时非当前块淡至 `0.08f`；E-Ink 恒为 `1f`。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.read.ReadFloatingChromePolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Extract `ReadMenuGlassHelper.kt`, implement `ReadMenuFloatingCapsule.kt` + `ReadStyleLivePeek.kt`, and wire call sites**

1. 将 `ReadMenu.kt` 内 `refreshMenuGlass`/`hideMenuGlass`/`updateBottomGlassGeometry`/`updateTopGlassGeometry` 的几何与同步逻辑抽离至 `ReadMenuGlassHelper.kt`（`ReadMenu.kt` 净减 ≥ 100 行，且零触碰冻结的 `ReadBookActivity.kt`），当 `spec.floating == true` 时同步把 `topGlass`/`bottomGlass` 的 `cornerRadius`、左右缩进与底栏浮起高度和 Compose 内容区 1:1 对齐，彻底杜绝双层套娃。
2. 在 `ReadMenuComposeComponents.kt` 接入 `ReadMenuFloatingCapsuleContainer`（叠加 `opticalGlassRim` + 按钮 `tactilePressScale`），并在 `MoreConfigDialog.kt` 挂入 `PreferKey.uiReaderFloatingCapsule` 开关（默认关）。
3. 在 `ReadStyleDialog.kt` 接入 `ReadStyleLivePeek`：拖动字号/字距/行距/段距/字重滑块时，弹窗其余分区淡至 `0.08f` 并浮出顶部实时参数胶囊 `ReadStyleLivePeekBanner`，松手后 `AppSpringTokens.current(AppSpringTier.Snappy)` 弹回。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.read.ReadFloatingChromePolicyTest"`
- `python3 tools/check_file_size.py && python3 tools/check_glass_governance.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS（`ReadMenu.kt` 远低于 1302 基线，`ReadBookActivity.kt` 0 行改动）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/book/read/ReadMenuGlassHelper.kt \
  app/src/main/java/io/legado/app/ui/book/read/ReadMenuFloatingCapsule.kt \
  app/src/main/java/io/legado/app/ui/book/read/config/ReadStyleLivePeek.kt \
  app/src/main/java/io/legado/app/ui/book/read/ReadMenu.kt \
  app/src/main/java/io/legado/app/ui/book/read/ReadMenuComposeComponents.kt \
  app/src/main/java/io/legado/app/ui/book/read/config/MoreConfigDialog.kt \
  app/src/main/java/io/legado/app/ui/book/read/config/ReadStyleDialog.kt \
  app/src/test/java/io/legado/app/ui/book/read/ReadFloatingChromePolicyTest.kt
git commit -m "feat(reader): add coordinated floating glass capsule menu and live-peek typography slider"
```

---

### Task 9：听书播放器「封面流光引擎 + 歌词焦距层次 + 章节刻度触觉」

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/book/read/ReadAloudCoverAtmosphere.kt`
- Modify: `app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt`（符号：`rememberPlayerColors` L459、`FluidBackdropLayer` L832、`LyricCueLine` L2013、`MinimalProgress` L2078；外迁配色与焦距逻辑后确保 `ReadAloudPlayerUi.kt` 净行数 ≤ 2842 基线）
- Test: `app/src/test/java/io/legado/app/ui/book/read/ReadAloudAtmospherePolicyTest.kt`

**Interfaces:**
- Consumes: `loadCoverThemeColor`、`BookCoverCraftPolicy.sanitizeAmbientGlowArgb`、`AppSpringTokens`、`AppHapticType` / `rememberSemanticHaptic`
- Produces:
  - `data class ReadAloudFluidPalette(val fluidAArgb: Int, val fluidBArgb: Int, val fluidCArgb: Int)`
  - `data class LyricFocusVisual(val alpha: Float, val scale: Float)`
  - `object ReadAloudAtmospherePolicy { fun deriveFluidPalette(coverArgb: Int?, accentArgb: Int, primaryArgb: Int, isDark: Boolean): ReadAloudFluidPalette; fun lyricFocusForDistance(distanceFromCurrent: Int, isEInk: Boolean): LyricFocusVisual; fun shouldTickOnParagraphChange(previousParagraph: Int, nextParagraph: Int): Boolean }`

- [ ] **Step 1: Write failing unit test `ReadAloudAtmospherePolicyTest`**

验证：
1. `deriveFluidPalette(coverArgb = 0xFF2B6CB0.toInt(), ...)` 生成三组基于封面主色 HSL 微移的和谐色（与无封面回退值不同）；`coverArgb = null` 回退基于 `accentArgb`/`primaryArgb` 的安全调色板。
2. `lyricFocusForDistance(0, false)` → `alpha = 1f, scale = 1.03f`；距离 `1` → `alpha = 0.52f, scale = 0.98f`；距离 `>= 2` → `alpha = 0.30f, scale = 0.96f`；`isEInk = true` 时距离 `> 0` 保持高可读 `alpha = 0.72f, scale = 1f`。
3. `shouldTickOnParagraphChange(3, 4) == true`；`(3, 3) == false`；`(-1, 0) == false`（首次初始化不乱震）。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.read.ReadAloudAtmospherePolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `ReadAloudCoverAtmosphere.kt` and wire into `ReadAloudPlayerUi.kt`**

1. 在 `ReadAloudCoverAtmosphere.kt` 实现 `ReadAloudAtmospherePolicy`（HSL 色相微移算法，零硬编码色值）与 `@Composable fun rememberReadAloudCoverArgb(coverPath: String?): Int?`。
2. 在 `ReadAloudPlayerUi.kt`：用 `ReadAloudAtmospherePolicy.deriveFluidPalette(...)` + `animateColorAsState(AppSpringTokens.current(AppSpringTier.Gentle))` 替换 `rememberPlayerColors` 内旧硬编码混色；在 `LyricCueLine` 接入 `lyricFocusForDistance(...)`；在 `MinimalProgress` 拖动跨段触发 `AppHapticType.Tick`；确认 `ReadAloudPlayerUi.kt` 行数净增 ≤ 0（≤ 2842）。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.book.read.ReadAloudAtmospherePolicyTest"`
- `./gradlew :app:compileAppDebugKotlin`
- `python3 tools/check_file_size.py && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/book/read/ReadAloudCoverAtmosphere.kt \
  app/src/main/java/io/legado/app/ui/book/read/ReadAloudPlayerUi.kt \
  app/src/test/java/io/legado/app/ui/book/read/ReadAloudAtmospherePolicyTest.kt
git commit -m "feat(read-aloud): drive fluid backdrop from cover palette with lyric focus hierarchy and haptic ticks"
```

---

## Wave 4：Bento 阅读馆 & 出版物级书摘分享引擎（方向五，P2 情绪价值）

### Task 10：Bento 非对称阅读仪表盘（零 DB 改动，不重复 `GOAL_CARD`）

**Files:**
- Create: `app/src/main/java/io/legado/app/ui/about/ReadRecordBentoPolicy.kt`
- Create: `app/src/main/java/io/legado/app/ui/about/ReadRecordBentoDashboard.kt`
- Modify: `app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt`（符号：`ReadRecordScreen` L87，`ReadRecordComponentType.OVERVIEW` 分支 L194）
- Modify: `app/src/main/res/values/strings.xml` & `app/src/main/res/values-zh/strings.xml`
- Test: `app/src/test/java/io/legado/app/ui/about/ReadRecordBentoPolicyTest.kt`

**Interfaces:**
- Consumes: `ReadRecordDashboard`（`ReadRecordScreen.kt` L483）、`GlassSurfaceCard`、`OpticalGlassModifiers`、`AppSpringTokens`
- Produces:
  - `data class ReadRecordBentoUi(val todayMillis: Long, val monthMillis: Long, val totalMillis: Long, val weeklyBarFractions: List<Float>, val weeklyAverageMillis: Long, val streakDays: Int, val readBookCount: Int, val activeDays: Int)`
  - `object ReadRecordBentoPolicy { fun build(dailyMillisByDate: Map<LocalDate, Long>, today: LocalDate, monthMillis: Long, totalMillis: Long, readBookCount: Int, activeDays: Int): ReadRecordBentoUi; fun computeStreakDays(dailyMillisByDate: Map<LocalDate, Long>, today: LocalDate): Int }`
  - `@Composable fun ReadRecordBentoDashboard(bento: ReadRecordBentoUi, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing unit test `ReadRecordBentoPolicyTest`**

验证（严格覆盖 Q5）：
1. `weeklyBarFractions` 固定返回最近 7 天（`today.minusDays(6)..today`）的 `[0f, 1f]` 归一化柱高；全 0 输入返回 7 个 `0f` 无 NaN。
2. `computeStreakDays`：今日有阅读则从今日起向前回溯连续 `> 0L` 天数；今日暂未读但昨日有读，仍保留截至昨日的连续天数（鼓励不误断签）；连续中断即止。
3. `weeklyAverageMillis` 为最近 7 天总时长除以 7（非负整数，不溢出）。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.about.ReadRecordBentoPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `ReadRecordBentoPolicy.kt` + `ReadRecordBentoDashboard.kt` and wire into `ReadRecordScreen.kt`**

1. `ReadRecordBentoDashboard`：2 列非对称 Bento 卡片布局（不画今日目标环，零重复既有 `GOAL_CARD`）——左侧大卡（今日/本月阅读时长 + `Canvas` 7 日圆角微柱趋势图，带入场弹簧高度动画，E-Ink 静态实线），右侧上下双小卡（「连续阅读 Streak 天数」+「近 7 日日均时长 & 累计书数」）；卡片均走 `GlassSurfaceCard` + `tonalSurfaceSheen`，文本走 `MaterialTheme.typography.*` 且用 `heightIn(min = ...)` 适配 1.5x 字号。
2. 在 `ReadRecordScreen.kt` 的 `ReadRecordComponentType.OVERVIEW` 分支直接消费内存 `ReadRecordDashboard` 数据（零新增 DB 查询，过 `check_ui_perf_hotspots.py --strict`），中英文文案入 `strings.xml`。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.ui.about.ReadRecordBentoPolicyTest"`
- `python3 tools/check_ui_perf_hotspots.py --strict && python3 tools/check_visual_tokens.py --strict && python3 tools/check_ui_layout_tokens.py --strict && python3 tools/check_r58_resources.py`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/legado/app/ui/about/ReadRecordBentoPolicy.kt \
  app/src/main/java/io/legado/app/ui/about/ReadRecordBentoDashboard.kt \
  app/src/main/java/io/legado/app/ui/about/ReadRecordScreen.kt \
  app/src/main/res/values/strings.xml app/src/main/res/values-zh/strings.xml \
  app/src/test/java/io/legado/app/ui/about/ReadRecordBentoPolicyTest.kt
git commit -m "feat(read-record): upgrade overview into zero-migration asymmetric Bento dashboard"
```

---

### Task 11：出版物级书摘海报内置模板库（3 套离线杂志/信笺/氛围模板）

**Files:**
- Create: `app/src/main/assets/share_note_templates/editorial_serif/template.html`
- Create: `app/src/main/assets/share_note_templates/letterpress_paper/template.html`
- Create: `app/src/main/assets/share_note_templates/cover_atmosphere/template.html`
- Modify: `app/src/main/java/io/legado/app/help/config/ShareNoteTemplateManager.kt`（符号：`ShareNoteTemplateManager` L18、`BUILTIN_DIR_NAME` L20）
- Modify: `app/src/main/java/io/legado/app/ui/config/ShareNoteTemplateManageScreen.kt`（区分展示内置精选模板与用户导入模板）
- Modify: `app/src/main/res/values/strings.xml` & `app/src/main/res/values-zh/strings.xml`
- Test: `app/src/test/java/io/legado/app/help/config/ShareNoteTemplateRegistryTest.kt`

**Interfaces:**
- Consumes: `ShareNoteImageRenderer.Payload`（`ShareNoteImageRenderer.kt` L71）与现有 6 套 `StylePalette` / 4 套 `fontFamilies`
- Produces:
  - `data class BuiltinTemplateSpec(val id: String, val assetDir: String, val nameRes: Int, val descRes: Int)`
  - `ShareNoteTemplateManager.builtinTemplates: List<BuiltinTemplateSpec>`（`builtin_default`、`builtin_editorial_serif`、`builtin_letterpress_paper`、`builtin_cover_atmosphere`）
  - `ShareNoteTemplateManager.resolveBuiltinSpec(id: String): BuiltinTemplateSpec?`
  - `ShareNoteTemplateManager.resolveEffectiveTemplateId(activeId: String?, customIds: Set<String>): String`

- [ ] **Step 1: Write failing unit test `ShareNoteTemplateRegistryTest`**

验证：
1. `builtinTemplates` 含 4 套模板，全部以 `builtin_` 开头、ID 唯一、`assetDir` 非空。
2. 外部自定义目录命名碰撞或已删除时，`resolveEffectiveTemplateId` 优先命中内置模板，无效 ID 安全回退 `BUILTIN_DIR_NAME`。
3. 任意 `builtinTemplates` ID 均受删除保护。

- [ ] **Step 2: Run targeted unit test to verify failure**

Run: `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.ShareNoteTemplateRegistryTest"`
Expected: FAIL.

- [ ] **Step 3: Author 3 offline editorial HTML templates and upgrade `ShareNoteTemplateManager`**

1. 复用 `share_note_templates/default/template.html` 的 `window.renderShareCard(payload)` 契约与 CSS 变量，编写 3 套纯静态离线模板（不外链网络资源）：
   - `editorial_serif/template.html`：极简杂志留白排印（大衬线装饰引号、宽松段距、发丝分割线 + 书名/章节落款）。
   - `letterpress_paper/template.html`：复古纸纹信笺（纯 SVG 极细纸纹、双层细框信纸、竖向日期印章）。
   - `cover_atmosphere/template.html`：封面氛围磨砂卡（书籍封面放大高斯模糊为底、磨砂高光前景卡、精装缩略封面与批注区）。
2. 在 `ShareNoteTemplateManager.kt` 扩展多内置模板注册表，同步更新 `ShareNoteTemplateManageScreen.kt` 与中英文文案。

- [ ] **Step 4: Run tests & static gates**

Run:
- `./gradlew :app:testAppDebugUnitTest --tests "io.legado.app.help.config.ShareNoteTemplateRegistryTest"`
- `python3 tools/check_r58_resources.py && python3 tools/check_visual_tokens.py --strict`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/assets/share_note_templates/editorial_serif/template.html \
  app/src/main/assets/share_note_templates/letterpress_paper/template.html \
  app/src/main/assets/share_note_templates/cover_atmosphere/template.html \
  app/src/main/java/io/legado/app/help/config/ShareNoteTemplateManager.kt \
  app/src/main/java/io/legado/app/ui/config/ShareNoteTemplateManageScreen.kt \
  app/src/main/res/values/strings.xml app/src/main/res/values-zh/strings.xml \
  app/src/test/java/io/legado/app/help/config/ShareNoteTemplateRegistryTest.kt
git commit -m "feat(share-note): add 3 offline editorial built-in poster templates and multi-builtin registry"
```

---

### Task 12：设计规范同步与全量静态门禁 / 验收收口

**Files:**
- Modify: `docs/visual-design-system.md`（补充光学玻璃、弹簧物理、语义触觉、呼吸骨架屏选型表）
- Modify: `docs/agent-work-ledger.md`（登记本计划各 Wave 状态与最终产物/证据）

**Interfaces:**
- Consumes: Wave 1–4 全部新增原语与策略类名
- Produces: 更新后的唯一权威视觉规范与台账记录

- [ ] **Step 1: Update `docs/visual-design-system.md`**

在 §3（颜色与材质契约）补充 `OpticalGlassModifiers` 与暗黑 `tonalSurfaceSheen` 约定；在 §5（共享组件唯一选型表）补齐 `AppSpringTokens`、`tactilePressScale`、`AppHapticType` / `rememberSemanticHaptic`、`AppSkeletonComponents` 与 E-Ink 降级契约。

- [ ] **Step 2: Run full compile & static verification gate**

Run:
```bash
./gradlew :app:compileAppDebugKotlin
python3 tools/check_visual_tokens.py --strict
python3 tools/check_ui_layout_tokens.py --strict
python3 tools/check_ui_component_governance.py
python3 tools/check_glass_governance.py
python3 tools/check_ui_perf_hotspots.py --strict
python3 tools/check_compose_theme_coverage.py
python3 tools/check_file_size.py
python3 tools/check_settings_mapping.py
python3 tools/check_r58_resources.py
python3 tools/check_work_ledger.py
```
Expected: 全部 EXIT 0，且 `git diff --name-only` 确认未触碰 6 个冻结文件。

- [ ] **Step 3: Independent review & regression test handoff**

按 `docs/harness-test-contract.md`（运动员 ≠ 裁判）将 Wave 1–4 交由独立评审方执行：
- `./gradlew :app:testAppDebugUnitTest`（全量回归 + 9 个新增纯 JVM 策略单测类）
- 真机抽查矩阵：浅色玻璃 / 深色玻璃 / 暗黑实底 / E-Ink 墨水屏 / 1.5x 系统字号下的书架、详情、阅读浮层、听书、阅读统计与书摘导出。

- [ ] **Step 4: Commit docs & ledger**

```bash
git add docs/visual-design-system.md docs/agent-work-ledger.md
git commit -m "docs(ui): sync visual design system and work ledger for aesthetic elevation"
```
