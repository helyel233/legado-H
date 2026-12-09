package io.legado.app.ui.source.recycle

import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
 * 规则回收站（移植自 Legado_Max）
 */
class SourceRecycleBinActivity :
    BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.source_recycle_bin),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        SourceRecycleBinScreen()
                    }
                }
            }
        }
    }
}
