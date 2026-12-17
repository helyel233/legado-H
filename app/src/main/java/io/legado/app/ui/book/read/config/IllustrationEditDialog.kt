package io.legado.app.ui.book.read.config

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookIllustration
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.illustration.IllustrationAnchor
import io.legado.app.help.illustration.IllustrationHelp
import io.legado.app.help.illustration.imageSrcsToJson
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogOptionGroup
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.SelectImagesContract
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import splitties.init.appCtx

/**
 * 插入媒体对话框：选择图片、视频或音频，设置显示高度、布局、独占一页、备注。
 * 备注默认统一填写（本次插入的所有记录共用）；取消"统一备注"后按媒体逐条填写，
 * 排版只管显示分组，不管备注条数，两者解构。
 */
class IllustrationEditDialog() : ComposeDialogFragment() {

    constructor(anchor: IllustrationAnchor) : this() {
        arguments = Bundle().apply {
            putString("anchorType", anchor.anchorType)
            putInt("anchorPos", anchor.anchorPos)
            putString("frontParagraph", anchor.frontParagraph)
            putString("backParagraph", anchor.backParagraph)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    /** 成组单元：firstIndex 为单元内第一个媒体的下标，indexes 为单元包含的媒体下标 */
    private data class MediaUnit(
        val firstIndex: Int,
        val indexes: List<Int>,
        val isAudio: Boolean
    )

    private val anchor by lazy {
        IllustrationAnchor(
            anchorType = arguments?.getString("anchorType").orEmpty(),
            anchorPos = arguments?.getInt("anchorPos") ?: -1,
            frontParagraph = arguments?.getString("frontParagraph").orEmpty(),
            backParagraph = arguments?.getString("backParagraph").orEmpty()
        )
    }

    private val viewModel by viewModels<IllustrationEditViewModel>()

    private val selectImages = registerForActivityResult(SelectImagesContract()) { result ->
        if (result.uris.isNotEmpty()) {
            // 回调在主线程，先取可空 context：IO 里读大文件期间对话框可能已关闭，
            // IO 线程里 requireContext()/Fragment.toastOnUi(requireActivity()) 都会抛未捕获异常
            val context = context ?: return@registerForActivityResult
            // 代际号：快速连续两次选择时，完成顺序不定，过期结果不能覆盖最新选择
            val requestId = ++viewModel.selectRequestId
            // 选择器回调在主线程：readBytes 会把选中的视频/音频整文件读进内存（可达数十~数百 MB），
            // 必须放 IO；读完回主线程再更新 UI 状态
            lifecycleScope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    val list = arrayListOf<Pair<ByteArray, String>>()
                    result.uris.forEach { uri ->
                        // 选择器放开 */* 后可能选到非媒体文件，先统一读取字节并解析类型
                        val bytes = kotlin.runCatching {
                            context.contentResolver.openInputStream(uri)?.use { s ->
                                s.readBytes()
                            }
                        }.getOrNull()
                        if (bytes == null || bytes.isEmpty()) {
                            appCtx.toastOnUi(appCtx.getString(R.string.ui_book_failed_read_media_file))
                            return@forEach
                        }
                        // 文件选择器返回的 MIME 可能不可靠（null/octet-stream/报成 image 类），
                        // 按文件名扩展名 → MIME → 文件头嗅探三级判断，确保视频/音频不会落成 jpg
                        val name = IllustrationHelp.queryDisplayName(context, uri)
                        val mime = context.contentResolver.getType(uri)
                        val ext = IllustrationHelp.resolveMediaExt(name, mime, bytes)
                        if (ext !in IllustrationHelp.VIDEO_EXTS &&
                            ext !in IllustrationHelp.AUDIO_EXTS &&
                            ext !in IllustrationHelp.IMAGE_EXTS
                        ) {
                            appCtx.toastOnUi(appCtx.getString(R.string.ui_book_only_image_video_audio_files))
                            return@forEach
                        }
                        list.add(bytes to ext)
                    }
                    list
                }
                if (requestId != viewModel.selectRequestId) {
                    // 已经有更新的选择，丢弃本次过期结果
                    return@launch
                }
                if (parsed.size != result.uris.size) {
                    // 有媒体读取或解析失败：本次选择整体不生效，直接暴露问题
                    return@launch
                }
                viewModel.selectedUris = result.uris.toList()
                viewModel.parsedMedia = parsed.toList()
                // 换了一批媒体，旧下标对应的备注与展开态全部失效，留着会套到新图身上
                viewModel.unitNotes.clear()
                viewModel.expandedNotes.clear()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val layoutOptions = listOf(
                        BookIllustration.LAYOUT_SINGLE to stringResource(R.string.illustration_layout_single),
                        BookIllustration.LAYOUT_DOUBLE to stringResource(R.string.illustration_layout_double),
                        BookIllustration.LAYOUT_TRIPLE to stringResource(R.string.illustration_layout_triple),
                        BookIllustration.LAYOUT_QUAD to stringResource(R.string.illustration_layout_quad),
                        BookIllustration.LAYOUT_QUAD_GRID to stringResource(R.string.illustration_layout_quad_grid)
                    )
                    AppDialogFrame(
                        title = stringResource(R.string.illustration_title),
                        content = {
                            val style = rememberAppDialogStyle()
                            val palette = style.toMiuixPalette()
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.illustration_pick_images),
                                    palette = palette,
                                    onClick = { selectImages.launch(0) },
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = style.actionRadius
                                )

                                if (viewModel.selectedUris.isNotEmpty()) {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(
                                            items = viewModel.selectedUris,
                                            key = { it.toString() }
                                        ) { uri ->
                                            AndroidView(
                                                factory = { ctx ->
                                                    ImageView(ctx).apply {
                                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                                        setImageResource(R.drawable.image_loading_error)
                                                        contentDescription =
                                                            ctx.getString(R.string.illustration_title)
                                                    }
                                                },
                                                update = { view ->
                                                    if (view.tag != uri) {
                                                        view.tag = uri
                                                        ImageLoader.load(view.context, uri).into(view)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(80.dp)
                                                    .clip(MaterialTheme.shapes.small)
                                            )
                                        }
                                    }
                                }

                                AppDialogTextField(
                                    value = viewModel.heightText,
                                    onValueChange = {
                                        viewModel.heightText = it.filter(Char::isDigit)
                                    },
                                    label = stringResource(R.string.illustration_height),
                                    placeholder = stringResource(R.string.illustration_height_hint),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                AppDialogOptionGroup(
                                    title = stringResource(R.string.illustration_layout),
                                    options = layoutOptions.map { it.second },
                                    selectedIndex = layoutOptions
                                        .indexOfFirst { it.first == viewModel.selectedLayout }
                                        .coerceAtLeast(0),
                                    onSelected = { index ->
                                        viewModel.selectedLayout = layoutOptions[index].first
                                    }
                                )

                                AppDialogSwitchRow(
                                    text = stringResource(R.string.illustration_page_break),
                                    checked = viewModel.pageBreak,
                                    onCheckedChange = { viewModel.pageBreak = it }
                                )

                                // 排版只管显示分组，不管备注条数：切排版不重置备注
                                AppDialogSwitchRow(
                                    text = stringResource(R.string.illustration_unified_note),
                                    checked = viewModel.unifiedNote,
                                    onCheckedChange = { viewModel.unifiedNote = it }
                                )

                                if (viewModel.unifiedNote) {
                                    AppDialogTextField(
                                        value = viewModel.unifiedNoteText,
                                        onValueChange = { viewModel.unifiedNoteText = it },
                                        placeholder = stringResource(R.string.illustration_note_hint),
                                        minLines = 2,
                                        maxLines = 5
                                    )
                                } else {
                                    // 一媒体一条：四宫格 4 张图就是 4 条备注，排版只决定显示分组，不合并备注
                                    val imageCount = viewModel.parsedMedia
                                        .count { it.second !in IllustrationHelp.AUDIO_EXTS }
                                    val noteLabels =
                                        mediaNoteLabels(viewModel.parsedMedia.map { it.second })
                                    noteLabels.forEachIndexed { mediaIndex, (ordinal, isAudio) ->
                                        val unitTitle = if (isAudio) {
                                            stringResource(
                                                R.string.illustration_note_audio_unit,
                                                ordinal
                                            )
                                        } else {
                                            stringResource(
                                                R.string.illustration_note_media_unit,
                                                ordinal,
                                                imageCount
                                            )
                                        }
                                        val isExpanded = viewModel.expandedNotes[mediaIndex] == true
                                        val noteValue = viewModel.unitNotes[mediaIndex].orEmpty()
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = unitTitle,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.expandedNotes[mediaIndex] =
                                                            !isExpanded
                                                    }
                                                    .padding(vertical = 2.dp)
                                            )
                                            if (isExpanded) {
                                                AppDialogTextField(
                                                    value = noteValue,
                                                    onValueChange = {
                                                        viewModel.unitNotes[mediaIndex] = it
                                                    },
                                                    placeholder = stringResource(R.string.illustration_note_hint),
                                                    minLines = 2,
                                                    maxLines = 5
                                                )
                                            } else {
                                                Text(
                                                    text = previewTextOf(noteValue),
                                                    color = style.secondaryText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 32.dp)
                                                        .clickable {
                                                            viewModel.expandedNotes[mediaIndex] = true
                                                        }
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            val style = rememberAppDialogStyle()
                            val palette = style.toMiuixPalette()
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.cancel),
                                palette = palette,
                                onClick = { dismissAllowingStateLoss() },
                                cornerRadius = style.actionRadius
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ok),
                                palette = palette,
                                onClick = { save() },
                                primary = true,
                                enabled = !viewModel.isSaving,
                                cornerRadius = style.actionRadius
                            )
                        }
                    )
                }
            }
        }
    }

    private fun layoutCellCount(): Int {
        return when (viewModel.selectedLayout) {
            BookIllustration.LAYOUT_DOUBLE -> 2
            BookIllustration.LAYOUT_TRIPLE -> 3
            BookIllustration.LAYOUT_QUAD -> 4
            BookIllustration.LAYOUT_QUAD_GRID -> 4
            else -> 1
        }
    }

    /**
     * 成组单元与保存时的记录一一对应：图片/视频按所选布局分块，音频永不参与宫格单独成格；
     * 各块按原始选择顺序排序（音频夹在宫格区间内时排在宫格块之后）。
     */
    private fun computeUnits(): List<MediaUnit> {
        val cellCount = layoutCellCount()
        val units = arrayListOf<MediaUnit>()
        viewModel.parsedMedia.mapIndexedNotNull { index, m ->
            if (m.second in IllustrationHelp.AUDIO_EXTS) null else index
        }.chunked(cellCount).forEach { chunk ->
            units.add(MediaUnit(chunk.first(), chunk, false))
        }
        viewModel.parsedMedia.forEachIndexed { index, m ->
            if (m.second in IllustrationHelp.AUDIO_EXTS) {
                units.add(MediaUnit(index, listOf(index), true))
            }
        }
        units.sortBy { it.firstIndex }
        return units
    }

    /** 备注收起行：取首个非空行，空的就是无备注 */
    private fun previewTextOf(text: CharSequence): String {
        val first = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        return first.ifBlank { getString(R.string.illustration_note_empty) }
    }

    private fun save() {
        if (viewModel.isSaving) return
        if (viewModel.parsedMedia.isEmpty()) {
            toastOnUi(R.string.illustration_no_images)
            return
        }
        val book = ReadBook.book ?: return
        val chapter = ReadBook.curTextChapter?.chapter ?: return
        val displayHeight = viewModel.heightText.trim().toIntOrNull() ?: 0
        val unified = viewModel.unifiedNote
        val unifiedNoteValue = viewModel.unifiedNoteText
        val noteSnapshot = viewModel.unitNotes.toMap()
        val units = computeUnits()
        val parsed = viewModel.parsedMedia.toList()
        viewModel.isSaving = true
        // 媒体写盘必须离开主线程：选择器允许选大视频，整段 writeBytes 会 ANR。
        // 挂 viewLifecycleOwner.lifecycleScope：视图销毁即取消，协程内不再操作视图状态
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // 保存媒体文件，选择顺序与单元下标一致
                val srcs = withContext(Dispatchers.IO) {
                    parsed.map { (bytes, ext) ->
                        val src = IllustrationHelp.newSrc(ext)
                        IllustrationHelp.saveImage(book, src, bytes)
                        src
                    }
                }
                val records = arrayListOf<BookIllustration>()
                units.forEach { unit ->
                    val unitSrcs = unit.indexes.map { srcs[it] }
                    // 记录按排版分组存（宫格渲染靠它），备注按媒体各写各的：
                    // 统一备注/单媒体组走 note 字段；多媒体组 note 置空，每图备注进 srcNotes
                    val (note, srcNotes) = if (unified) {
                        unifiedNoteValue to "{}"
                    } else if (unit.indexes.size == 1) {
                        noteSnapshot[unit.firstIndex].orEmpty() to "{}"
                    } else {
                        val map = unit.indexes.mapNotNull { mediaIndex ->
                            val text = noteSnapshot[mediaIndex].orEmpty()
                            if (text.isBlank()) null else srcs[mediaIndex] to text
                        }.toMap()
                        "" to JSONObject(map as Map<*, *>).toString()
                    }
                    records.add(
                        newRecord(
                            book,
                            chapter,
                            unitSrcs,
                            displayHeight,
                            viewModel.pageBreak,
                            records.size,
                            note = note,
                            srcNotes = srcNotes,
                            single = unit.isAudio
                        )
                    )
                }
                if (records.isEmpty()) return@launch
                withContext(Dispatchers.IO) {
                    appDb.bookIllustrationDao.insert(*records.toTypedArray())
                }
                dismissAllowingStateLoss()
                appCtx.toastOnUi(R.string.illustration_inserted)
                callback?.invoke()
            } finally {
                viewModel.isSaving = false
            }
        }
    }

    private fun newRecord(
        book: Book,
        chapter: BookChapter,
        srcs: List<String>,
        displayHeight: Int,
        pageBreak: Boolean,
        sortOrder: Int,
        note: String,
        srcNotes: String = "{}",
        single: Boolean = false
    ): BookIllustration {
        return BookIllustration(
            bookUrl = book.bookUrl,
            chapterIndex = chapter.index,
            chapterUrl = chapter.url,
            chapterName = chapter.title,
            anchorType = anchor.anchorType,
            anchorPos = anchor.anchorPos,
            frontParagraphText = anchor.frontParagraph,
            backParagraphText = anchor.backParagraph,
            frontFingerprint = IllustrationHelp.fingerprint(anchor.frontParagraph, false),
            backFingerprint = IllustrationHelp.fingerprint(anchor.backParagraph, true),
            imageSrcs = imageSrcsToJson(srcs),
            layoutType = if (single) BookIllustration.LAYOUT_SINGLE else viewModel.selectedLayout,
            displayHeight = displayHeight,
            pageBreak = pageBreak,
            sortOrder = sortOrder,
            note = note,
            srcNotes = srcNotes
        )
    }

    private var callback: (() -> Unit)? = null

    fun setOnInserted(callback: () -> Unit) {
        this.callback = callback
    }
}

/**
 * 逐条备注标题的编号：返回每个媒体下标的 (显示序号, 是否音频)。
 * 图片序号只在图片之间连续（音频不占号），音频按自身下标 + 1 编号。
 */
internal fun mediaNoteLabels(exts: List<String>): List<Pair<Int, Boolean>> {
    var imageOrdinal = 0
    return exts.mapIndexed { index, ext ->
        if (ext in IllustrationHelp.AUDIO_EXTS) index + 1 to true
        else ++imageOrdinal to false
    }
}
