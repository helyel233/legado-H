package io.legado.app.ui.book.character

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.data.entities.AiImageGroup
import io.legado.app.data.entities.BookCharacter
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.ai.AiImageGalleryManager.GalleryFilter
import io.legado.app.help.ai.AiImageService
import io.legado.app.help.character.BookCharacterIdentityMigrator
import io.legado.app.help.character.BookCharacterProfileMeta
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.readaloud.ReadAloudConfigChangeNotifier
import io.legado.app.help.readaloud.speech.SpeechVoiceCatalogRepository
import io.legado.app.ui.book.character.compose.CharacterEditDraft
import io.legado.app.ui.book.character.compose.CharacterEditScreen
import io.legado.app.ui.book.character.compose.CharacterSpeechEngineUi
import io.legado.app.ui.book.character.compose.toDraft
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.FileUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.inputStream
import io.legado.app.utils.readUri
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import splitties.init.appCtx
import io.legado.app.ui.widget.compose.AppStrokeTokens

class BookCharacterEditActivity : BaseActivity<ViewBinding>(
    fullScreen = false,
    imageBg = false
) {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        SimpleViewBinding(composeView)
    }

    private var bookUrl: String = ""
    private var characterBookKey: String = ""
    private var characterId: Long = 0L
    private var character = BookCharacter()
    private var draft by mutableStateOf(CharacterEditDraft())
    private var speechEngines by mutableStateOf<List<CharacterSpeechEngineUi>>(emptyList())
    private val waitDialog by lazy { WaitDialog(this) }

    private val selectAvatar = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let(::copyAvatar)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        bookUrl = intent.getStringExtra(BookCharacterManageActivity.EXTRA_BOOK_URL).orEmpty()
        characterBookKey = intent.getStringExtra(BookCharacterManageActivity.EXTRA_CHARACTER_BOOK_KEY).orEmpty()
        characterId = intent.getLongExtra(BookCharacterManageActivity.EXTRA_CHARACTER_ID, 0L)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
            CharacterEditScreen(
                title = if (characterId > 0L) appCtx.getString(R.string.bchar_edit_character) else appCtx.getString(R.string.bchar_add_character),
                draft = draft,
                speechEngines = speechEngines,
                onDraftChange = { draft = it },
                onBack = ::finish,
                onSave = ::save,
                onPickLocalAvatar = {
                    selectAvatar.launch {
                        mode = HandleFileContract.IMAGE
                    }
                },
                onPickOnlineAvatar = ::showOnlineAvatarDialog,
                onPickGalleryAvatar = ::showGalleryAvatarSelector,
                onRegenerateAvatar = ::showRegenerateAvatarDialog,
                onClearAvatar = { draft = draft.copy(avatar = "") }
            )
                    }
        }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            character = withContext(IO) {
                val loaded = appDb.bookCharacterDao.getCharacter(characterId)
                val key = characterBookKey.ifBlank {
                    loaded?.bookUrl ?: BookCharacterIdentityMigrator.migrate(appDb.bookDao.getBook(bookUrl))
                }
                characterBookKey = key
                loaded ?: BookCharacter(bookUrl = key)
            }
            speechEngines = withContext(IO) {
                SpeechVoiceCatalogRepository
                    .allGroups(applicationContext, appDb.httpTTSDao.all)
                    .map { CharacterSpeechEngineUi(it) }
            }
            draft = character.toDraft()
        }
    }

    private fun save() {
        val name = draft.name.trim()
        if (characterBookKey.isBlank()) {
            toastOnUi(appCtx.getString(R.string.bchar_current_book_not_found))
            return
        }
        if (name.isBlank()) {
            toastOnUi(appCtx.getString(R.string.bchar_character_name_cannot_be_empty))
            return
        }
        lifecycleScope.launch {
            val now = System.currentTimeMillis()
            val result = withContext(IO) {
                val duplicated = appDb.bookCharacterDao.getCharacter(characterBookKey, name)
                    ?.takeIf { it.id != character.id }
                if (duplicated != null) {
                    return@withContext false
                }
                val saving = character.copy(
                    bookUrl = characterBookKey,
                    name = name,
                    avatar = draft.avatar.trim(),
                    gender = BookCharacter.normalizeGender(draft.gender),
                    roleLevel = draft.roleLevel.coerceIn(
                        BookCharacter.ROLE_NORMAL,
                        BookCharacter.ROLE_MAIN
                    ),
                    identity = draft.identity.trim(),
                    skills = draft.skills.trim(),
                    attributes = BookCharacterProfileMeta.mergeAgeIntoAttributes(
                        draft.age,
                        draft.attributes
                    ),
                    appearance = draft.appearance.trim(),
                    personality = draft.personality.trim(),
                    biography = draft.biography.trim(),
                    speechRouteJson = draft.speechRouteJson.trim(),
                    sortOrder = character.sortOrder.takeIf { it > 0 }
                        ?: ((appDb.bookCharacterDao.maxCharacterOrder(characterBookKey) ?: -1) + 1),
                    createdAt = character.createdAt.takeIf { it > 0 } ?: now,
                    updatedAt = now
                )
                if (saving.id > 0) {
                    appDb.bookCharacterDao.updateCharacter(saving)
                } else {
                    appDb.bookCharacterDao.insertCharacter(saving)
                }
                true
            }
            if (!result) {
                toastOnUi(appCtx.getString(R.string.bchar_character_this_name_already_exists))
                return@launch
            }
            ReadAloudConfigChangeNotifier.notifySpeech()
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun showOnlineAvatarDialog() {
        showComposeTextInputDialog(
            title = appCtx.getString(R.string.bchar_online_avatar),
            hint = appCtx.getString(R.string.bchar_enter_online_image_url),
            initialValue = draft.avatar.takeIf { it.startsWith("http", ignoreCase = true) }.orEmpty(),
            onPositive = { raw ->
                val value = raw.trim()
                if (value.isNotBlank()) {
                    draft = draft.copy(avatar = value)
                }
            }
        )
    }

    private fun showGalleryAvatarSelector() {
        lifecycleScope.launch {
            val data = withContext(IO) {
                AiImageGalleryManager.listGroups() to AiImageGalleryManager.listImages(GalleryFilter.ALL)
            }
            val groups = data.first
            val images = data.second
            showGalleryAvatarPicker(groups, images)
        }
    }

    private fun showGalleryAvatarPicker(groups: List<AiImageGroup>, images: List<AiGeneratedImage>) {
        if (images.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.bchar_no_images_ai_gallery))
            return
        }
        showDialogFragment(
            GalleryAvatarPickerDialog.create(
                groups = groups,
                images = images,
                onPick = ::setGalleryAvatar
            )
        )
    }

    private fun setGalleryAvatar(image: AiGeneratedImage) {
        lifecycleScope.launch {
            withContext(IO) {
                AiImageGalleryManager.setFavorite(image.id, true, null)
            }
            draft = draft.copy(avatar = AiImageGalleryManager.imageUri(image.id))
            toastOnUi(appCtx.getString(R.string.bchar_character_avatar_set))
        }
    }

    private fun showRegenerateAvatarDialog() {
        if (AppConfig.aiEnabledImageProviders.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.bchar_no_image_provider_configured))
            return
        }
        showComposeTextInputDialog(
            title = appCtx.getString(R.string.bchar_generate_character_avatar),
            hint = appCtx.getString(R.string.bchar_enter_avatar_prompt),
            initialValue = buildAvatarPrompt(),
            minLines = 5,
            maxLines = 8,
            onPositive = { raw ->
                val prompt = raw.trim()
                if (prompt.isNotBlank()) generateAvatar(prompt)
            }
        )
    }

    private fun buildAvatarPrompt(): String {
        return buildList {
            add(appCtx.getString(R.string.bchar_generate_clear_well_framed_character))
            add(appCtx.getString(R.string.i18n_final_character_name, draft.name.ifBlank { appCtx.getString(R.string.i18n_final_unnamed_character) }))
            draft.identity.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_identity_2, it)) }
            draft.skills.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_skills_2, it)) }
            draft.attributes.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_attributes_2, it)) }
            draft.appearance.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_appearance_2, it)) }
            draft.personality.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_personality_2, it)) }
            draft.biography.takeIf { it.isNotBlank() }?.let { add(appCtx.getString(R.string.bchar_biography_2, it)) }
        }.joinToString("\n")
    }

    private fun generateAvatar(prompt: String) {
        waitDialog.setText(appCtx.getString(R.string.bchar_generating_character_avatar))
        waitDialog.show()
        lifecycleScope.launch {
            val result = withContext(IO) {
                runCatching {
                    val book = appDb.bookDao.getBook(bookUrl)
                    AiImageService.generateAndStore(
                        prompt,
                        metadata = AiImageGalleryManager.ImageMetadata(
                            bookName = book?.name.orEmpty(),
                            bookAuthor = book?.author.orEmpty(),
                            characterId = character.id,
                            characterName = draft.name,
                            sourceType = AiImageGalleryManager.SOURCE_TYPE_CHARACTER_AVATAR,
                            sourceText = prompt
                        )
                    ).also { image ->
                        AiImageGalleryManager.setFavorite(image.id, true, null)
                    }
                }
            }
            waitDialog.dismiss()
            result.onSuccess { image ->
                draft = draft.copy(avatar = AiImageGalleryManager.imageUri(image.id))
                toastOnUi(appCtx.getString(R.string.bchar_character_avatar_generated_saved))
            }.onFailure {
                toastOnUi(appCtx.getString(R.string.bchar_failed_generate_character_avatar, it.localizedMessage ?: it.javaClass.simpleName))
            }
        }
    }

    private fun copyAvatar(uri: Uri) {
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            draft = draft.copy(avatar = uri.toString())
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            runCatching {
                inputStream.use {
                    val suffix = "." + fileDoc.name.substringAfterLast(".", "png")
                    val fileName = uri.inputStream(this).getOrThrow().use { stream ->
                        MD5Utils.md5Encode(stream) + suffix
                    }
                    val file = FileUtils.createFileIfNotExist(
                        externalFiles,
                        "bookCharacters",
                        "avatars",
                        fileName
                    )
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    draft = draft.copy(avatar = file.absolutePath)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: appCtx.getString(R.string.bchar_failed_import_avatar))
            }
        }
    }

}

class GalleryAvatarPickerDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private var groups: List<AiImageGroup> = emptyList()
    private var images: List<AiGeneratedImage> = emptyList()
    private var onPick: ((AiGeneratedImage) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    DismissWhenCallbackMissing(
                        missing = onPick == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    var currentGroupId by remember { mutableStateOf<String?>(null) }
                    var query by remember { mutableStateOf("") }
                    val filteredImages = remember(images, currentGroupId, query) {
                        val trimmed = query.trim()
                        images.filter { image ->
                            val matchGroup = currentGroupId == null || image.groupId == currentGroupId
                            val text = "${image.name}\n${image.prompt}\n${image.bookName}\n${image.chapterTitle}\n${image.characterName}"
                            val matchQuery = trimmed.isBlank() || text.contains(trimmed, ignoreCase = true)
                            matchGroup && matchQuery
                        }
                    }

                    AppDialogFrame(
                        title = appCtx.getString(R.string.bchar_choose_ai_gallery_avatar),
                        scrollContent = false,
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppDialogTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    placeholder = stringResource(R.string.search),
                                    singleLine = true
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "__all__") {
                                        val selected = currentGroupId == null
                                        val chipShape = RoundedCornerShape(style.actionRadius)
                                        Box(
                                            modifier = Modifier
                                                .clip(chipShape)
                                                .background(if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface)
                                                .border(
                                                    AppStrokeTokens.Standard,
                                                    if (selected) style.accent.copy(alpha = 0.45f) else style.stroke,
                                                    chipShape
                                                )
                                                .clickable { currentGroupId = null }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = appCtx.getString(R.string.all),
                                                color = if (selected) style.accent else style.secondaryText,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    items(groups, key = { it.id }) { group ->
                                        val selected = currentGroupId == group.id
                                        val chipShape = RoundedCornerShape(style.actionRadius)
                                        Box(
                                            modifier = Modifier
                                                .clip(chipShape)
                                                .background(if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface)
                                                .border(
                                                    AppStrokeTokens.Standard,
                                                    if (selected) style.accent.copy(alpha = 0.45f) else style.stroke,
                                                    chipShape
                                                )
                                                .clickable { currentGroupId = group.id }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = group.name,
                                                color = if (selected) style.accent else style.secondaryText,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 420.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filteredImages, key = { it.id }) { image ->
                                        val cardShape = RoundedCornerShape(style.actionRadius)
                                        val subtitle = buildList {
                                            image.bookName.takeIf { it.isNotBlank() }?.let(::add)
                                            image.chapterTitle.takeIf { it.isNotBlank() }?.let(::add)
                                            image.characterName.takeIf { it.isNotBlank() }?.let(::add)
                                            add(image.prompt.replace(Regex("\\s+"), " ").take(48))
                                        }.joinToString(" · ")
                                        Column(
                                            modifier = Modifier
                                                .clip(cardShape)
                                                .background(style.fieldSurface)
                                                .border(AppStrokeTokens.Standard, style.stroke, cardShape)
                                                .clickable {
                                                    dismissAllowingStateLoss()
                                                    onPick?.invoke(image)
                                                }
                                                .padding(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    ImageView(ctx).apply {
                                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                                    }
                                                },
                                                update = { iv ->
                                                    if (iv.tag != image.localPath) {
                                                        iv.tag = image.localPath
                                                        ImageLoader.load(iv.context, image.localPath)
                                                            .error(R.drawable.image_loading_error)
                                                            .into(iv)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(0.85f)
                                                    .clip(cardShape)
                                            )
                                            Text(
                                                text = image.name,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = subtitle,
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (image.favorite) {
                                                    stringResource(R.string.in_favorites)
                                                } else {
                                                    stringResource(R.string.ai_image_gallery_temporary)
                                                },
                                                color = if (image.favorite) style.accent else style.secondaryText,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.cancel),
                                palette = palette,
                                onClick = { dismissAllowingStateLoss() },
                                cornerRadius = style.actionRadius
                            )
                            Spacer(modifier = Modifier.width(0.dp))
                        }
                    )
                }
            }
        }
    }

    companion object {
        fun create(
            groups: List<AiImageGroup>,
            images: List<AiGeneratedImage>,
            onPick: (AiGeneratedImage) -> Unit
        ): GalleryAvatarPickerDialog {
            return GalleryAvatarPickerDialog().apply {
                this.groups = groups
                this.images = images
                this.onPick = onPick
            }
        }
    }
}
