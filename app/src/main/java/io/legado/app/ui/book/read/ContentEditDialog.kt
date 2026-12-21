package io.legado.app.ui.book.read

import android.app.Application
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isLocal
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.lib.theme.view.ThemeEditText
import io.legado.app.model.ReadBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 内容编辑
 */
class ContentEditDialog : ComposeDialogFragment() {

    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    val viewModel by viewModels<ContentEditViewModel>()

    private var titleText by mutableStateOf("")
    private var isLoading by mutableStateOf(false)
    private var pendingContent: String? = null
    private var pendingJumpToCursor = false
    private var contentEditRef: ThemeEditText? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = titleText.ifBlank { "edit" },
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(onClick = ::openTitleEditor)
                                )
                                val palette = style.toMiuixPalette()
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.action_save),
                                        palette = palette,
                                        primary = true,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = {
                                            save()
                                            dismissAllowingStateLoss()
                                        }
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.reset),
                                        palette = palette,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = {
                                            viewModel.initContent(true) { content ->
                                                applyContent(content, jumpToCursor = false)
                                                refreshCurrentChapter()
                                            }
                                        }
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.copy_all),
                                        palette = palette,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = {
                                            val text = contentEditRef?.text?.toString().orEmpty()
                                            requireContext().sendToClip("${titleText}\n$text")
                                        }
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.close),
                                        palette = palette,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = { dismissAllowingStateLoss() }
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        ThemeEditText(ctx).apply {
                                            background = null
                                            gravity = Gravity.TOP or Gravity.START
                                            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                                            ViewCompat.setImportantForAutofill(this, View.IMPORTANT_FOR_AUTOFILL_NO)
                                            setTextColor(style.primaryText.toArgb())
                                            typeface = ctx.uiTypeface()
                                            contentEditRef = this
                                            pendingContent?.let { content ->
                                                val jump = pendingJumpToCursor
                                                pendingContent = null
                                                pendingJumpToCursor = false
                                                applyToEditText(this, content, jump)
                                            }
                                        }
                                    },
                                    update = { edit ->
                                        edit.setTextColor(style.primaryText.toArgb())
                                        contentEditRef = edit
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isLoading) {
                                    io.legado.app.ui.widget.compose.ListLoadingIndicator(
                                        accentColor = style.accent,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        titleText = ReadBook.curTextChapter?.title.orEmpty()
        viewModel.loadStateLiveData.observe(viewLifecycleOwner) { loading ->
            isLoading = loading
        }
        viewModel.initContent { content ->
            applyContent(content, jumpToCursor = true)
        }
    }

    private fun applyContent(content: String, jumpToCursor: Boolean) {
        val edit = contentEditRef
        if (edit == null) {
            pendingContent = content
            pendingJumpToCursor = jumpToCursor
            return
        }
        applyToEditText(edit, content, jumpToCursor)
    }

    private fun applyToEditText(
        edit: ThemeEditText,
        content: String,
        jumpToCursor: Boolean
    ) {
        edit.setText(content)
        if (jumpToCursor) {
            edit.post {
                val layout = edit.layout ?: return@post
                val lineIndex = layout.getLineForOffset(ReadBook.durChapterPos)
                val lineHeight = layout.getLineTop(lineIndex)
                edit.scrollTo(0, lineHeight)
            }
        }
    }

    private fun openTitleEditor() {
        lifecycleScope.launch {
            val book = ReadBook.book ?: return@launch
            val chapter = withContext(IO) {
                appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
            } ?: return@launch
            editTitle(chapter)
        }
    }

    private fun editTitle(chapter: BookChapter) {
        showComposeTextInputDialog(
            title = getString(R.string.edit),
            initialValue = chapter.title,
            onPositive = { newTitle ->
                chapter.title = newTitle
                lifecycleScope.launch {
                    withContext(IO) {
                        chapter.update()
                    }
                    titleText = chapter.getDisplayTitle()
                    refreshCurrentChapter()
                }
            }
        )
    }

    override fun handleDialogBack(): Boolean {
        save()
        return super.handleDialogBack()
    }

    override fun onCancel(dialog: DialogInterface) {
        // save() 依赖 contentEditRef，super.onCancel 会触发 dismiss 并销毁视图，必须先保存
        save()
        super.onCancel(dialog)
    }

    override fun onDestroyView() {
        contentEditRef = null
        super.onDestroyView()
    }

    private fun save() {
        val content = contentEditRef?.text?.toString() ?: return
        Coroutine.async(Coroutine.defaultScope) {
            val book = ReadBook.book ?: return@async
            val chapter = appDb.bookChapterDao
                .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@async
            BookHelp.saveText(book, chapter, content)
            refreshCurrentChapter()
        }
    }

    private fun refreshCurrentChapter() {
        ReadBook.clearTextChapter()
        postEvent(EventBus.UP_CONFIG, arrayListOf(5))
    }

    class ContentEditViewModel(application: Application) : BaseViewModel(application) {
        val loadStateLiveData = MutableLiveData<Boolean>()
        var content: String? = null

        fun initContent(reset: Boolean = false, success: (String) -> Unit) {
            execute {
                val book = ReadBook.book ?: return@execute null
                val chapter = appDb.bookChapterDao
                    .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                    ?: return@execute null
                if (reset) {
                    content = null
                    BookHelp.delContent(book, chapter)
                    if (!book.isLocal) ReadBook.bookSource?.let { bookSource ->
                        WebBook.getContentAwait(bookSource, book, chapter)
                    }
                }
                return@execute content ?: let {
                    val contentProcessor = ContentProcessor.get(book.name, book.origin)
                    val raw = BookHelp.getContent(book, chapter) ?: return@let null
                    contentProcessor.getContent(book, chapter, raw, includeTitle = false)
                        .toString()
                }
            }.onStart {
                loadStateLiveData.postValue(true)
            }.onSuccess {
                content = it
                success.invoke(it ?: "")
            }.onFinally {
                loadStateLiveData.postValue(false)
            }
        }
    }
}
