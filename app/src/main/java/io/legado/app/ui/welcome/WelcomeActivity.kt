package io.legado.app.ui.welcome

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.applyGlobalStatusBarInset
import io.legado.app.utils.fullScreen
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class WelcomeActivity : BaseActivity<ViewBinding>(imageBg = false) {

    override val binding: ViewBinding by lazy {
        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        object : ViewBinding {
            override fun getRoot(): View = root
        }
    }

    override fun initTheme() {
        setTheme(R.style.AppTheme_Welcome)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0) {
            // 避免从桌面启动程序后，会重新实例化入口类的activity
            finish()
        } else {
            startMainActivity()
        }
    }

    override fun setupSystemBar() {
        fullScreen()
        // 与全局「覆盖状态栏」开关同向：不再写死透明档，避免与 BaseActivity
        // 其余页面的状态栏口径不一致（背景色本身由 upBackgroundImage / 主题兜底）。
        val isTransparentStatusBar = AppConfig.isTransparentStatusBar
        setStatusBarColorAuto(
            ThemeStore.statusBarColor(this, isTransparentStatusBar),
            isTransparentStatusBar,
            fullScreen
        )
        applyGlobalStatusBarInset()
        upNavigationBarColor()
    }

    override fun upBackgroundImage() {
        // Keep the launcher hand-off visually neutral. The welcome activity is
        // still used for default-to-read routing, but it must not flash the old
        // branded splash artwork before MainActivity is ready.
        window.decorView.setBackgroundColor(backgroundColor)
    }

    private fun startMainActivity() {
        if (!getPrefBoolean(PreferKey.defaultToRead)) {
            startActivity<MainActivity>()
            finish()
            return
        }
        lifecycleScope.launch {
            // 避免在主线程同步查询数据库导致启动卡顿；查完再联合入栈，避免先闪一下书架
            val lastReadBook = withContext(IO) { appDb.bookDao.lastReadBook }
            if (lastReadBook != null) {
                startActivities(
                    arrayOf(
                        Intent(this@WelcomeActivity, MainActivity::class.java),
                        Intent(this@WelcomeActivity, ReadBookActivity::class.java)
                    )
                )
            } else {
                startActivity<MainActivity>()
            }
            finish()
        }
    }

}

class Launcher1 : WelcomeActivity()
class Launcher2 : WelcomeActivity()
class Launcher3 : WelcomeActivity()
class Launcher4 : WelcomeActivity()
class Launcher5 : WelcomeActivity()
class Launcher6 : WelcomeActivity()
class Launcher7 : WelcomeActivity()
