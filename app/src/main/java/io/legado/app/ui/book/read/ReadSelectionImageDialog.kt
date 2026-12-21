package io.legado.app.ui.book.read

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.ai.AiImagePromptRewriter
import io.legado.app.help.ai.AiImageService
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.glide.ImageLoader
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.PhotoView
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReadSelectionImageDialog() : ComposeDialogFragment() {

    constructor(prompt: String, paragraphIndex: Int, paragraphText: String) : this() {
        arguments = Bundle().apply {
            putString(EXTRA_PROMPT, prompt)
            putInt(EXTRA_PARAGRAPH_INDEX, paragraphIndex)
            putString(EXTRA_PARAGRAPH_TEXT, paragraphText)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private var currentImage by mutableStateOf<AiGeneratedImage?>(null)
    private var promptText by mutableStateOf("")
    private var isLoading by mutableStateOf(false)
    private var isOptimizing by mutableStateOf(false)
    private var isInserting by mutableStateOf(false)
    private var errorMessage by mutableStateOf<String?>(null)
    private var generateJob: Job? = null

    private val initialPrompt: String
        get() = arguments?.getString(EXTRA_PROMPT).orEmpty()
    private val paragraphIndex: Int
        get() = arguments?.getInt(EXTRA_PARAGRAPH_INDEX, -1) ?: -1
    private val paragraphText: String
        get() = arguments?.getString(EXTRA_PARAGRAPH_TEXT).orEmpty()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    val image = currentImage
                    val error = errorMessage
                    AppDialogFrame(
                        title = stringResource(R.string.ai_image_generate),
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp)
                                        .clip(RoundedCornerShape(style.actionRadius))
                                        .background(style.fieldSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isLoading -> {
                                            io.legado.app.ui.widget.compose.ListLoadingIndicator(accentColor = style.accent)
                                        }
                                        !error.isNullOrBlank() -> {
                                            Text(
                                                text = error,
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(18.dp)
                                            )
                                        }
                                        image != null -> {
                                            AndroidView(
                                                factory = { ctx ->
                                                    PhotoView(ctx).apply {
                                                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                                                    }
                                                },
                                                update = { photoView ->
                                                    if (photoView.tag != image.localPath) {
                                                        photoView.tag = image.localPath
                                                        ImageLoader.load(photoView.context, image.localPath)
                                                            .error(R.drawable.image_loading_error)
                                                            .into(photoView)
                                                    }
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                                AppDialogTextField(
                                    value = promptText,
                                    onValueChange = { promptText = it },
                                    label = stringResource(R.string.ai_image_prompt_hint),
                                    enabled = !isLoading && !isOptimizing && !isInserting,
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ai_image_optimize_prompt),
                                palette = palette,
                                enabled = !isLoading && !isOptimizing,
                                minWidth = 64.dp,
                                insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                cornerRadius = style.actionRadius,
                                onClick = ::optimizePrompt
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ai_image_regenerate),
                                palette = palette,
                                enabled = !isLoading,
                                minWidth = 64.dp,
                                insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                cornerRadius = style.actionRadius,
                                onClick = ::generateImage
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ai_image_insert),
                                palette = palette,
                                primary = true,
                                enabled = !isLoading && !isInserting && currentImage != null,
                                minWidth = 64.dp,
                                insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                cornerRadius = style.actionRadius,
                                onClick = ::insertCurrentImage
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.close),
                                palette = palette,
                                minWidth = 56.dp,
                                insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                cornerRadius = style.actionRadius,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        promptText = initialPrompt
        generateImage()
    }

    override fun onDestroyView() {
        generateJob?.cancel()
        super.onDestroyView()
    }

    private fun generateImage() {
        val content = promptText.trim()
        if (content.isBlank()) {
            showGenerateError(getString(R.string.ai_image_no_selection))
            return
        }
        generateJob?.cancel()
        currentImage = null
        errorMessage = null
        isLoading = true
        generateJob = lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AiImageService.generateAndStore(
                        content,
                        metadata = readSelectionMetadata()
                    )
                }
            }.onSuccess { image ->
                currentImage = image
                errorMessage = null
                isLoading = false
            }.onFailure { error ->
                when {
                    // 超时也是 CancellationException（TimeoutCancellationException），
                    // 不能当「对话框已关闭」丢掉，否则 isLoading 永远为 true，界面卡在转圈
                    error is TimeoutCancellationException -> showGenerateError(
                        getString(R.string.ai_image_generate_failed)
                    )
                    error is CancellationException -> throw error
                    else -> showGenerateError(
                        error.localizedMessage ?: getString(R.string.ai_image_generate_failed)
                    )
                }
            }
        }
    }

    private fun optimizePrompt() {
        val content = promptText.trim()
        if (content.isBlank()) {
            toastOnUi(R.string.ai_image_no_selection)
            return
        }
        isOptimizing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AiImagePromptRewriter.rewrite(content, paragraphText)
                }
            }.onSuccess { rewritten ->
                promptText = rewritten
            }.onFailure { error ->
                // 对话框关闭会取消协程，此时 requireActivity() 已失效，不可再 toast
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage ?: getString(R.string.ai_image_generate_failed))
            }
            isOptimizing = false
        }
    }

    private fun insertCurrentImage() {
        val image = currentImage ?: return
        isInserting = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    insertImageToCurrentChapter(image)
                }
            }.onSuccess { inserted ->
                if (inserted) {
                    ReadBook.clearTextChapter()
                    postEvent(EventBus.UP_CONFIG, arrayListOf(5))
                    toastOnUi(R.string.ai_image_inserted)
                    dismissAllowingStateLoss()
                } else {
                    toastOnUi(R.string.ai_image_insert_failed)
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage ?: getString(R.string.ai_image_insert_failed))
            }
            isInserting = false
        }
    }

    private fun insertImageToCurrentChapter(image: AiGeneratedImage): Boolean {
        val book = ReadBook.book ?: return false
        val chapter = ReadBook.curTextChapter?.chapter ?: return false
        val rawContent = BookHelp.getContent(book, chapter).orEmpty()
        if (rawContent.isBlank()) return false
        val contentProcessor = ContentProcessor.get(book.name, book.origin)
        val lines = contentProcessor.getContent(book, chapter, rawContent, includeTitle = false)
            .textList
            .toMutableList()
        if (lines.isEmpty()) return false
        val targetIndex = paragraphIndex.takeIf { it in lines.indices }
            ?: findParagraphIndex(lines, paragraphText)
            ?: return false
        val imageTag = """<img src="${AiImageGalleryManager.imageUri(image.id)}">"""
        if (!lines[targetIndex].contains(imageTag)) {
            lines[targetIndex] = lines[targetIndex].trimEnd() + imageTag
            BookHelp.saveText(book, chapter, lines.joinToString("\n"))
        }
        AiImageGalleryManager.setFavorite(image.id, true, null)
        return true
    }

    private fun readSelectionMetadata(): AiImageGalleryManager.ImageMetadata {
        val book = ReadBook.book
        val chapter = ReadBook.curTextChapter?.chapter
        return AiImageGalleryManager.ImageMetadata(
            bookName = book?.name.orEmpty(),
            bookAuthor = book?.author.orEmpty(),
            chapterIndex = chapter?.index ?: ReadBook.durChapterIndex,
            chapterTitle = chapter?.title.orEmpty(),
            sourceType = AiImageGalleryManager.SOURCE_TYPE_READ_INSERT,
            sourceText = paragraphText
        )
    }

    private fun findParagraphIndex(lines: List<String>, target: String): Int? {
        val normalizedTarget = normalizeParagraph(target)
        if (normalizedTarget.isBlank()) return null
        return lines.indexOfFirst { line ->
            val normalizedLine = normalizeParagraph(line)
            normalizedLine == normalizedTarget ||
                normalizedLine.contains(normalizedTarget) ||
                normalizedTarget.contains(normalizedLine)
        }.takeIf { it >= 0 }
    }

    private fun normalizeParagraph(text: String): String {
        return text.replace(Regex("""\s+"""), "")
            .replace("\u3000", "")
            .trim()
    }

    // 仅生成路径可用：会清掉当前预览图；插入/改写失败只 toast，别动已生成的图
    private fun showGenerateError(message: String) {
        isLoading = false
        currentImage = null
        errorMessage = message
    }

    companion object {
        private const val EXTRA_PROMPT = "prompt"
        private const val EXTRA_PARAGRAPH_INDEX = "paragraphIndex"
        private const val EXTRA_PARAGRAPH_TEXT = "paragraphText"
    }
}
