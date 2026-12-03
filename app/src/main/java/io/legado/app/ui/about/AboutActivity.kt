package io.legado.app.ui.about

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.utils.openUrl
import io.legado.app.utils.share

class AboutActivity : BaseActivity<ViewBinding>() {

    private lateinit var titleComposeView: ComposeView

    override val binding: ViewBinding by lazy {
        titleComposeView = ComposeView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(
                titleComposeView,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                FrameLayout(this@AboutActivity).apply {
                    id = R.id.fl_fragment
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
        }
        object : ViewBinding {
            override fun getRoot(): View = root
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        titleComposeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        titleComposeView.setContent {
            LegadoComposeTheme {
                AppComposeTopBar(
                    title = getString(R.string.about),
                    actions = listOf(
                        AppManagementAction(
                            text = getString(R.string.share),
                            iconRes = R.drawable.ic_share,
                            onClick = {
                                share(
                                    getString(R.string.app_share_description_sigma),
                                    getString(R.string.app_name)
                                )
                            }
                        ),
                        AppManagementAction(
                            text = getString(R.string.scoring),
                            iconRes = R.drawable.ic_scoring,
                            onClick = { openUrl("market://details?id=$packageName") }
                        )
                    ),
                    onBack = ::finish
                )
            }
        }
        val fTag = "aboutFragment"
        var aboutFragment = supportFragmentManager.findFragmentByTag(fTag)
        if (aboutFragment == null) aboutFragment = AboutFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.fl_fragment, aboutFragment, fTag)
            .commit()
    }

}
