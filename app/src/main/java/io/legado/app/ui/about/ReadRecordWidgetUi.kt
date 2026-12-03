package io.legado.app.ui.about

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.help.config.CoverCollectionManager.isRealCoverPath
import io.legado.app.lib.theme.UiCorner
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.model.BookCover
import io.legado.app.help.glide.ImageLoader
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.findAppCompatActivity
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi

fun Context.openReadRecordBook(
    book: io.legado.app.data.entities.Book?,
    fallbackName: String? = null
) {
    if (book == null) {
        fallbackName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            SearchActivity.start(this, it)
            return
        }
        toastOnUi(getString(R.string.read_record_goal_open_missing))
        return
    }
    startActivityForBook(book)
}

fun Context.openReadRecordBookInfo(
    book: Book?,
    fallbackName: String? = null
) {
    if (book == null) {
        fallbackName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            SearchActivity.start(this, it)
            return
        }
        toastOnUi(getString(R.string.read_record_goal_open_missing))
        return
    }
    BookInfoNavigator.open(this, book)
}

fun Context.showReadRecordBookActionDialog(
    title: String,
    book: Book?,
    fallbackName: String? = null,
    onDeleteRecord: () -> Unit
) {
    findAppCompatActivity()?.showComposeActionListDialog(
        title = title,
        labels = listOf(
            getString(R.string.read_record_open_book_info),
            getString(R.string.read_record_delete_entry)
        ),
        dangerIndices = setOf(1)
    ) { index ->
        when (index) {
            0 -> openReadRecordBookInfo(book, fallbackName)
            1 -> onDeleteRecord()
        }
    }
}

fun ImageView.loadReadRecordCover(path: String?) {
    BookCover.load(context, path).into(this)
}

fun CoverImageView.loadReadRecordCover(
    book: Book?,
    snapshot: ReadRecentVisualSnapshot?,
    fallbackPath: String? = null
) {
    if (book != null) {
        load(book)
        return
    }
    val originalCover = snapshot?.displayCover() ?: fallbackPath
    val bookKey = snapshot?.bookUrl
        ?.takeIf { it.isNotBlank() }
        ?: listOf(snapshot?.name, snapshot?.author).joinToString("|")
    val collectionCover = CoverCollectionManager.selectedCollectionCover(bookKey, originalCover)
    val usingCollectionCover = collectionCover != null
    val forceOriginalCover = collectionCover == null &&
        CoverCollectionManager.isMixedMode() &&
        originalCover.isRealCoverPath()
    load(
        path = collectionCover ?: originalCover,
        name = snapshot?.name,
        author = snapshot?.author,
        forcePath = usingCollectionCover || forceOriginalCover,
        allowNameOverlay = usingCollectionCover || !originalCover.isRealCoverPath()
    )
}

fun ImageView.loadReadRecordAvatar(path: String?) {
    ImageLoader.load(context, path)
        .placeholder(R.drawable.ic_read_record_default_avatar)
        .error(R.drawable.ic_read_record_default_avatar)
        .centerCrop()
        .into(this)
}

object ReadRecordRankDialog {
    fun show(
        context: Context,
        items: List<ReadRecordRankItem>,
        formatDuring: (Long) -> String,
        onDeleteRecord: ((ReadRecordRankItem) -> Unit)? = null
    ) {
        val activity = context.findAppCompatActivity() ?: return
        activity.showDialogFragment(
            ReadRecordRankDialogFragment.create(items, formatDuring, onDeleteRecord)
        )
    }
}

class ReadRecordRankDialogFragment : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var items: List<ReadRecordRankItem>? = null
    private var formatDuring: ((Long) -> String)? = null
    private var onDeleteRecord: ((ReadRecordRankItem) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val context = requireContext()
        return ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val rankItems = items
                    val formatter = formatDuring
                    DismissWhenCallbackMissing(
                        missing = rankItems == null || formatter == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    if (rankItems != null && formatter != null) {
                        val palette = rememberAppDialogStyle().toMiuixPalette()
                        AppDialogFrame(
                            title = stringResource(R.string.read_record_read_rank),
                            scrollContent = false,
                            content = {
                                Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                                    ReadRecordRankDialogContent(
                                        items = rankItems,
                                        formatDuring = formatter,
                                        onClick = {
                                            context.openReadRecordBook(it.book, it.displayName)
                                        },
                                        onLongClick = { item, removeItem ->
                                            context.showReadRecordBookActionDialog(
                                                title = item.book?.name ?: item.snapshot?.name ?: item.displayName,
                                                book = item.book,
                                                fallbackName = item.displayName
                                            ) {
                                                onDeleteRecord?.invoke(item)
                                                removeItem()
                                            }
                                        },
                                        modifier = Modifier.height(420.dp)
                                    )
                                }
                            },
                            actions = {
                                LegadoMiuixActionButton(
                                    text = stringResource(android.R.string.ok),
                                    palette = palette,
                                    primary = true,
                                    onClick = ::dismissAllowingStateLoss
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun create(
            items: List<ReadRecordRankItem>,
            formatDuring: (Long) -> String,
            onDeleteRecord: ((ReadRecordRankItem) -> Unit)?
        ): ReadRecordRankDialogFragment {
            return ReadRecordRankDialogFragment().apply {
                this.items = items
                this.formatDuring = formatDuring
                this.onDeleteRecord = onDeleteRecord
            }
        }
    }
}

fun Context.showReadRecordGoalDialog(
    initial: ReadRecordGoalConfig,
    onPickAvatarRequest: (((String) -> Unit) -> Unit)? = null,
    onSave: (ReadRecordGoalConfig) -> Unit
) {
    val activity = findAppCompatActivity() ?: return
    activity.showDialogFragment(
        ReadRecordGoalDialogFragment.create(initial, onPickAvatarRequest, onSave)
    )
}

class ReadRecordGoalDialogFragment : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var initial: ReadRecordGoalConfig? = null
    private var onPickAvatarRequest: (((String) -> Unit) -> Unit)? = null
    private var onSave: ((ReadRecordGoalConfig) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val config = initial
                    DismissWhenCallbackMissing(
                        missing = config == null || onSave == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    if (config != null) {
                        val palette = rememberAppDialogStyle().toMiuixPalette()
                        var userName by remember(config) { mutableStateOf(config.userName.orEmpty()) }
                        var avatar by remember(config) { mutableStateOf(config.avatar.orEmpty()) }
                        var goalMinutes by remember(config) { mutableStateOf(config.dailyGoalMinutes.toString()) }
                        AppDialogFrame(
                            title = stringResource(R.string.read_record_goal_card),
                            content = {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AppDialogTextField(
                                        value = userName,
                                        onValueChange = { userName = it },
                                        label = stringResource(R.string.read_record_goal_user_name),
                                        placeholder = stringResource(R.string.read_record_goal_user_name_hint),
                                        singleLine = true
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AppDialogTextField(
                                            value = avatar,
                                            onValueChange = { avatar = it },
                                            label = stringResource(R.string.read_record_goal_avatar),
                                            placeholder = stringResource(R.string.read_record_goal_avatar_hint),
                                            maxLines = 2,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (onPickAvatarRequest != null) {
                                            LegadoMiuixActionButton(
                                                text = stringResource(R.string.read_record_goal_avatar_pick),
                                                palette = palette,
                                                onClick = {
                                                    onPickAvatarRequest?.invoke { value ->
                                                        avatar = value
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    AppDialogTextField(
                                        value = goalMinutes,
                                        onValueChange = { goalMinutes = it },
                                        label = stringResource(R.string.read_record_goal_target),
                                        placeholder = stringResource(R.string.read_record_goal_minutes),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                            },
                            actions = {
                                LegadoMiuixActionButton(
                                    text = stringResource(android.R.string.cancel),
                                    palette = palette,
                                    onClick = ::dismissAllowingStateLoss
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                LegadoMiuixActionButton(
                                    text = stringResource(android.R.string.ok),
                                    palette = palette,
                                    primary = true,
                                    onClick = {
                                        val minutes = goalMinutes.trim().toIntOrNull()?.coerceAtLeast(1) ?: 120
                                        dismissAllowingStateLoss()
                                        onSave?.invoke(
                                            ReadRecordGoalConfig(
                                                userName = userName.trim().ifBlank { null },
                                                avatar = avatar.trim().ifBlank { null },
                                                dailyGoalMinutes = minutes
                                            )
                                        )
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun create(
            initial: ReadRecordGoalConfig,
            onPickAvatarRequest: (((String) -> Unit) -> Unit)?,
            onSave: (ReadRecordGoalConfig) -> Unit
        ): ReadRecordGoalDialogFragment {
            return ReadRecordGoalDialogFragment().apply {
                this.initial = initial
                this.onPickAvatarRequest = onPickAvatarRequest
                this.onSave = onSave
            }
        }
    }
}

fun buildReadRecordPreviewBackground(context: Context, weight: Float = 1f): GradientDrawable {
    return UiCorner.rounded(
        ColorUtils.adjustAlpha(context.themeMutedColorOrDefault(), 0.92f),
        UiCorner.panelRadius(context) * weight.coerceAtLeast(0.8f)
    )
}
