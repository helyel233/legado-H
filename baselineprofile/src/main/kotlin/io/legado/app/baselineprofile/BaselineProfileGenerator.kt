package io.legado.app.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

/**
 * 基线性能数据采集
 *
 * 冷启动与首屏滚动的关键路径被 JIT 逐行编译，前几秒必然卡顿；
 * 把这份基线文件打进 APK，装到支持 profileinstaller 的设备上，
 * ART 就会按记录的轨迹做 AOT 预编译，把"首次用才编译"提前到"安装时编译"。
 *
 * app 侧早已依赖 `androidx.profileinstaller`（消费侧就绪），
 * 所以这里补上生成侧，产出 `baseline-prof.txt` 并由插件合并进 APK。
 *
 * ## 怎么跑
 *
 * 需要一台 **API 28+ 且已 root** 的设备（物理机或模拟器都可以，
 * 物理机要 root，因为要写系统 ART profile；模拟器用 API 33 镜像即可）。
 *
 * ```
 * adb devices
 *
 * # 生成基线文件（默认走真机，产物在 baselineprofile/build/outputs/ 与
 * # baselineprofile/src/main/generated/baselineProfiles/）
 * ./gradlew :baselineprofile:generateBaselineProfile
 *
 * # 生成后连跑两轮对比冷启动耗时
 * ./gradlew :baselineprofile:pixel6api33BaselineProfile -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=MacrobenchmarkRule
 * ```
 *
 * ## 正式包（appDebug）怎么用上基线
 *
 * 生成过程会在设备上安装 **release 变体**（`io.legado.app.LegadoH`，未混淆版），
 * 这是插件默认行为，属正常现象。但本项目正式分发的是 appDebug
 * （applicationIdSuffix = `.debug`），基线文件要复制过去才会对它生效：
 *
 * ```
 * # AGP 会把 app/src/main/baseline-prof.txt 合并进所有变体（含 debug），
 * # profileinstaller 已就位，装机后即生效。
 * cp baselineprofile/src/main/generated/baselineProfiles/baseline-prof.txt \
 *    app/src/main/baseline-prof.txt
 * ```
 */
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    /**
     * 冷启动轨迹：从桌面图标点击到书架首屏可交互。
     *
     * Launcher 是 `WelcomeActivity`，但它是纯中转页（立刻 finish 并跳 MainActivity），
     * 所以这条轨迹覆盖的是真实的"点击图标进书架"路径。
     */
    @Test
    fun startup() {
        baselineProfileRule.collect(
            packageName = TARGET_PACKAGE,
            includeInStartupProfile = true
        ) {
            pressHome()
            startActivityAndWait()
            waitForShelf()
        }
    }

    /**
     * 书架滚动轨迹：封面图、列表测量、图片解码这些只在滚动时才会走到的方法，
     * 不进启动 profile（否则启动 AOT 编译会变慢），单独采集更划算。
     *
     * 项目里几乎没有 testTag / viewId，所以这里不按控件 ID 定位，
     * 直接对当前窗口做通用滑动手势；书架为空（空态页）时滑动手势无对象可滚，
     * 但不影响 profile 收集。
     */
    @Test
    fun shelfScroll() {
        baselineProfileRule.collect(
            packageName = TARGET_PACKAGE,
            includeInStartupProfile = false
        ) {
            pressHome()
            startActivityAndWait()
            waitForShelf()

            val width = device.displayWidth
            val height = device.displayHeight
            val fromX = width / 2
            val startY = (height * 0.75f).toInt()
            val endY = (height * 0.25f).toInt()

            // 连滑几屏，让封面加载、列表测量、分组切换这些方法都被覆盖到
            repeat(SCROLL_PAGES) {
                device.swipe(fromX, startY, fromX, endY, SWIPE_STEPS)
                device.waitForIdle()
            }

            // 回到顶部，覆盖反向滚动的轨迹
            device.swipe(fromX, endY, fromX, startY, SWIPE_STEPS)
            device.waitForIdle()
        }
    }

    /**
     * 主界面高频导航、搜索、书情与阅读翻页轨迹（Q7 纳入，不触碰业务生产代码）：
     * - 覆盖底部 Tab 切换（首页 / 发现 / 我的 / 书架）及列表滑动；
     * - 覆盖搜索入口首帧组合与返回；
     * - 若书架存在书籍，覆盖进书情 → 点阅读 → 翻页数次 → 返回书架的完整 ART AOT 预编译路径；
     *   空书架或隐藏 Tab 均防御性跳过，不导致基准采集失败。
     */
    @Test
    fun mainNavigationAndReading() {
        baselineProfileRule.collect(
            packageName = TARGET_PACKAGE,
            includeInStartupProfile = false
        ) {
            pressHome()
            startActivityAndWait()
            waitForShelf()

            val width = device.displayWidth
            val height = device.displayHeight
            val centerX = width / 2
            val downStartY = (height * 0.72f).toInt()
            val downEndY = (height * 0.28f).toInt()

            // 1. 切换底部主 Tab 并滑动列表（首页 / 发现 / 我的 / 回到书架）
            val tabGroups = listOf(
                listOf("首页", "Home"),
                listOf("发现", "Explore", "Discover"),
                listOf("我的", "My", "Profile"),
                listOf("书架", "Bookshelf")
            )
            tabGroups.forEach { labels ->
                if (clickFirstVisible(labels)) {
                    device.waitForIdle()
                    repeat(2) {
                        device.swipe(centerX, downStartY, centerX, downEndY, SWIPE_STEPS)
                        device.waitForIdle()
                    }
                    device.swipe(centerX, downEndY, centerX, downStartY, SWIPE_STEPS)
                    device.waitForIdle()
                }
            }

            // 2. 触发搜索入口并安全返回
            if (clickFirstVisible(listOf("搜索", "Search"))) {
                device.waitForIdle()
                device.pressBack()
                device.waitForIdle()
            }

            // 3. 若书架存在可点书籍，覆盖书情 → 阅读页 → 翻页数次 → 返回
            val scrollable = device.findObject(By.scrollable(true))
            val firstClickable = scrollable?.children?.firstOrNull { it.isClickable }
            if (firstClickable != null) {
                firstClickable.click()
                device.waitForIdle()
                // 若进入了书籍详情页，滑动一次并点击「阅读 / 开始阅读 / 继续阅读」
                device.swipe(centerX, downStartY, centerX, downEndY, SWIPE_STEPS)
                device.waitForIdle()
                if (clickFirstVisible(listOf("阅读", "开始阅读", "继续阅读", "Read"))) {
                    device.waitForIdle()
                }
                // 执行数次翻页手势（兼容左右翻页与阅读主视图绘制路径）
                val pageFromX = (width * 0.82f).toInt()
                val pageToX = (width * 0.18f).toInt()
                val pageY = height / 2
                repeat(READER_TURN_PAGES) {
                    device.swipe(pageFromX, pageY, pageToX, pageY, PAGE_TURN_STEPS)
                    device.waitForIdle()
                }
                repeat(2) {
                    device.pressBack()
                    device.waitForIdle()
                }
            }
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickFirstVisible(
        labels: List<String>
    ): Boolean {
        for (label in labels) {
            val target = device.findObject(By.desc(label))
                ?: device.findObject(By.text(label))
            if (target != null) {
                target.click()
                return true
            }
        }
        return false
    }

    /**
     * 等书架首屏稳定。
     *
     * 优先等到出现可滚动列表；书架为空时列表页可能整页都是空态，
     * 超时也不抛异常（只是少采集一段轨迹），避免空书架直接让基准失败。
     */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.waitForShelf() {
        device.wait(Until.hasObject(By.scrollable(true)), SETTLE_TIMEOUT_MS)
        device.waitForIdle()
    }

    private companion object {
        /**
         * 插件给 :app 构建并安装的是 release 变体（nonMinifiedRelease），
         * applicationId = `io.legado.app` + `.LegadoH` 后缀。包名与设备上
         * 实际安装的包不一致的话，startActivityAndWait 会一直等到超时失败。
         */
        const val TARGET_PACKAGE = "io.legado.app.LegadoH"

        private const val SETTLE_TIMEOUT_MS = 10_000L
        private const val SCROLL_PAGES = 4
        private const val SWIPE_STEPS = 60
        private const val READER_TURN_PAGES = 3
        private const val PAGE_TURN_STEPS = 24
    }
}
