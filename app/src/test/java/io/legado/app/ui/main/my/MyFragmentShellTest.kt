package io.legado.app.ui.main.my

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.widget.FrameLayout
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.FragmentActivity
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

/**
 * 我的页顶栏/搜索栏是程序化构造的，两个 id 是**隐式契约**：
 * `BaseFragment.applyTitleBarWallpaperGlass` 靠 `R.id.title_bar` 找顶栏铺壁纸玻璃，
 * `onFragmentCreated` 靠 `R.id.search_view` 取搜索栏接监听。
 * 丢了任何一个都不会编译报错，只会静默失效，因此在这里锁住。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class MyFragmentShellTest {

    /** 只到 start，不调 visible()：视图不进窗口，ComposeView 就不会启动合成，测试只需视图树。 */
    @Test
    fun `programmatic shell keeps title_bar and search_view ids`() {
        val app = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
        // AppConst 的 clinit 会读本包签名，Robolectric 默认没有签名 → 塞一个假的
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).installPackage(PackageInfo().apply {
            packageName = app.packageName
            signatures = arrayOf(Signature(byteArrayOf(0x30, 0x31)))
        })

        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().start().get()
        activity.setTheme(R.style.AppTheme_Light)
        val container = FrameLayout(activity).apply { id = 7001 }
        activity.setContentView(container)

        val fragment = MyFragment()
        activity.supportFragmentManager.beginTransaction()
            .add(container.id, fragment, "my").commitNow()

        val root = requireNotNull(fragment.view) { "MyFragment.onCreateView 没有返回视图" }
        assertNotNull(root.findViewById<TitleBar>(R.id.title_bar))
        assertNotNull(root.findViewById<SearchView>(R.id.search_view))
    }
}
