package io.legado.app.ui.book.info.edit

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.book.addType
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isImage
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isVideo
import io.legado.app.help.book.removeType
import io.legado.app.ui.book.changecover.ChangeCoverDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialogWithChecks
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.FileUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.inputStream
import io.legado.app.utils.readUri
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx
import java.io.FileOutputStream

class BookInfoEditActivity :
    VMBaseActivity<ViewBinding, BookInfoEditViewModel>(),
    ChangeCoverDialog.CallBack {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<BookInfoEditViewModel>()

    private val selectCover = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            coverChangeTo(uri)
        }
    }

    private var bookNameState by mutableStateOf("")
    private var bookAuthorState by mutableStateOf("")
    private var bookTypeIndex by mutableIntStateOf(0)
    private var coverUrlState by mutableStateOf("")
    private var bookIntroState by mutableStateOf("")
    private var tagsTextState by mutableStateOf("")
    private var coverVersion by mutableIntStateOf(0)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        tagsTextState = getString(R.string.bookshelf_tag_none)
        val bookTypeLabels = resources.getStringArray(R.array.book_type)

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                AppManagementScaffold(
                    title = getString(R.string.book_info_edit),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.action_save),
                            iconRes = R.drawable.ic_save,
                            onClick = ::saveData
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            BookCoverImage(
                                path = coverUrlState.ifBlank { null },
                                name = bookNameState,
                                author = bookAuthorState,
                                sourceOrigin = viewModel.book?.origin,
                                modifier = Modifier
                                    .width(90.dp)
                                    .height(130.dp)
                                    .clip(MaterialTheme.shapes.small),
                                style = CoverImageView.CoverStyle.DETAIL,
                                lifecycle = lifecycle,
                                fillBounds = true,
                                appearanceVersion = coverVersion
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppDialogTextField(
                                    value = bookNameState,
                                    onValueChange = { bookNameState = it },
                                    label = getString(R.string.book_name),
                                    singleLine = true
                                )
                                AppDialogTextField(
                                    value = bookAuthorState,
                                    onValueChange = { bookAuthorState = it },
                                    label = getString(R.string.author),
                                    singleLine = true
                                )
                            }
                        }

                        AppManagementCard(palette = palette) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = getString(R.string.book_type),
                                    color = palette.settings.primaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = palette.settings.bodyFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                AppPackageManageActionButton(
                                    text = bookTypeLabels.getOrElse(bookTypeIndex) { "" },
                                    palette = palette.miuix,
                                    onClick = {
                                        showComposeChoiceListDialog(
                                            title = getString(R.string.book_type),
                                            labels = bookTypeLabels.toList(),
                                            selectedIndex = bookTypeIndex
                                        ) { index ->
                                            bookTypeIndex = index
                                        }
                                    }
                                )
                            }
                        }

                        AppDialogTextField(
                            value = coverUrlState,
                            onValueChange = { coverUrlState = it },
                            label = getString(R.string.cover_path),
                            minLines = 1,
                            maxLines = 4
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppPackageManageActionButton(
                                text = getString(R.string.select_local_image),
                                palette = palette.miuix,
                                onClick = {
                                    selectCover.launch {
                                        mode = HandleFileContract.IMAGE
                                    }
                                }
                            )
                            AppPackageManageActionButton(
                                text = getString(R.string.change_cover_source),
                                palette = palette.miuix,
                                onClick = {
                                    viewModel.bookData.value?.let {
                                        showDialogFragment(ChangeCoverDialog(it.name, it.author))
                                    }
                                }
                            )
                            AppPackageManageActionButton(
                                text = getString(R.string.refresh_cover),
                                palette = palette.miuix,
                                onClick = {
                                    viewModel.book?.customCoverUrl = coverUrlState
                                    coverVersion++
                                }
                            )
                        }

                        AppManagementCard(palette = palette) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tagsTextState,
                                    color = palette.settings.primaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = palette.settings.bodyFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                AppPackageManageActionButton(
                                    text = getString(R.string.bookshelf_tag_edit),
                                    palette = palette.miuix,
                                    onClick = {
                                        viewModel.book?.let { showTagEditDialog(it) }
                                    }
                                )
                            }
                        }

                        AppDialogTextField(
                            value = bookIntroState,
                            onValueChange = { bookIntroState = it },
                            label = getString(R.string.book_intro),
                            minLines = 4,
                            maxLines = 12
                        )
                    }
                }
            }
        }

        viewModel.bookData.observe(this) { upView(it) }
        if (viewModel.bookData.value == null) {
            intent.getStringExtra("bookUrl")?.let {
                viewModel.loadBook(it)
            }
        }
    }

    private fun upView(book: Book) {
        bookNameState = book.name
        bookAuthorState = book.author
        bookTypeIndex = when {
            book.isVideo -> 4
            book.isImage -> 2
            book.isAudio -> 1
            else -> 0
        }
        coverUrlState = book.getDisplayCover().orEmpty()
        bookIntroState = book.getDisplayIntro().orEmpty()
        upBookTags(book)
        coverVersion++
    }

    private fun upBookTags(book: Book) {
        val tags = BookTagHelper.parse(book.customTag)
        tagsTextState = tags.joinToString(" · ").ifBlank {
            getString(R.string.bookshelf_tag_none)
        }
    }

    private fun showTagEditDialog(book: Book) {
        viewModel.loadTagCandidates(book) { candidates ->
            val currentTags = BookTagHelper.parse(book.customTag)
            val allTags = BookTagHelper.parse(BookTagHelper.join(currentTags + candidates))
            val checkedIndices = allTags.indices.filterTo(mutableSetOf()) { idx ->
                currentTags.any { it.equals(allTags[idx], ignoreCase = true) }
            }
            showComposeTextFormDialogWithChecks(
                title = getString(R.string.bookshelf_tag_edit),
                labels = listOf(getString(R.string.bookshelf_tag_new_hint)),
                initialValues = listOf(""),
                checkboxLabels = allTags,
                checkedIndices = checkedIndices,
                message = if (allTags.isEmpty()) getString(R.string.bookshelf_tag_none) else null,
                onPositive = { values, checks ->
                    val selected = allTags.indices
                        .filter { checks.getOrNull(it) == true }
                        .map { allTags[it] } + BookTagHelper.parse(values.firstOrNull())
                    book.customTag = BookTagHelper.join(selected)
                    upBookTags(book)
                }
            )
        }
    }

    private fun saveData() {
        val book = viewModel.book ?: return
        val oldBook = book.copy()
        book.name = bookNameState
        book.author = bookAuthorState
        val local = if (book.isLocal) BookType.local else 0
        val bookType = when (bookTypeIndex) {
            4 -> BookType.video or local
            2 -> BookType.image or local
            1 -> BookType.audio or local
            else -> BookType.text or local
        }
        book.removeType(BookType.video, BookType.local, BookType.image, BookType.audio, BookType.text)
        book.addType(bookType)
        val customCoverUrl = coverUrlState
        book.customCoverUrl = if (customCoverUrl == book.coverUrl) null else customCoverUrl
        val customIntro = bookIntroState
        book.customIntro = if (customIntro == book.intro) null else customIntro
        BookHelp.updateCacheFolder(oldBook, book)
        viewModel.saveBook(book) {
            setResult(RESULT_OK)
            finish()
        }
    }

    override fun coverChangeTo(coverUrl: String) {
        viewModel.book?.customCoverUrl = coverUrl
        coverUrlState = coverUrl
        coverVersion++
    }

    private fun coverChangeTo(uri: Uri) {
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            coverChangeTo(uri.toString())
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            runCatching {
                inputStream.use {
                    var file = this.externalFiles
                    val suffix = if (fileDoc.name.contains(".9.png", true)) {
                        ".9.png"
                    } else {
                        "." + fileDoc.name.substringAfterLast(".")
                    }
                    val fileName = uri.inputStream(this).getOrThrow().use {
                        MD5Utils.md5Encode(it) + suffix
                    }
                    file = FileUtils.createFileIfNotExist(file, "covers", fileName)
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    coverChangeTo(file.absolutePath)
                }
            }.onFailure {
                appCtx.toastOnUi(it.localizedMessage)
            }
        }
    }
}
