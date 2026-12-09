package io.legado.app.ui.debug

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.LegadoComposeTheme

/**
 * 正则测试（移植自 Legado_Max）
 *
 * 测试替换规则的正则匹配效果：实时预览匹配位置、分组信息与替换结果。
 * 从替换规则编辑页右上角菜单进入时，自动带入当前规则的匹配串与替换串。
 */
class RegexTestActivity : BaseActivity<ViewBinding>() {

    companion object {
        fun startIntent(
            context: Context,
            pattern: String = "",
            replacement: String = "",
            isRegex: Boolean = true
        ): Intent {
            return Intent(context, RegexTestActivity::class.java).apply {
                putExtra("pattern", pattern)
                putExtra("replacement", replacement)
                putExtra("isRegex", isRegex)
            }
        }
    }

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val pattern = intent.getStringExtra("pattern").orEmpty()
        val replacement = intent.getStringExtra("replacement").orEmpty()
        val isRegex = intent.getBooleanExtra("isRegex", true)
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.regex_test),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        RegexTestScreen(
                            initialPattern = pattern,
                            initialReplacement = replacement,
                            initialIsRegex = isRegex
                        )
                    }
                }
            }
        }
    }
}
