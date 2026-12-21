package io.legado.app.ui.book.source.manage

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.activityViewModels
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.ComposeGroupManageDialogContent
import io.legado.app.ui.widget.compose.AppDialogSize
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn

class GroupManageDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management
    override val dialogWindowAnimations: Int = R.style.AnimDialogFade
    override val dialogHeight: Int = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
    private val viewModel: BookSourceViewModel by activityViewModels()

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: android.os.Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                val groups by produceState<List<String>>(initialValue = emptyList()) {
                    appDb.bookSourceDao.flowGroups().flowOn(IO).conflate().collect { value = it }
                }
                ComposeGroupManageDialogContent(
                    groups = groups,
                    onAddGroup = viewModel::addGroup,
                    onRenameGroup = { old, new -> viewModel.upGroup(old, new) },
                    onDeleteGroup = viewModel::delGroup,
                    onDismiss = { dismissAllowingStateLoss() }
                )
                            }
            }
        }
    }
}
