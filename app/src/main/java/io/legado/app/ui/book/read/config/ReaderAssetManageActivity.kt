package io.legado.app.ui.book.read.config

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.help.reader.ReaderAsset
import io.legado.app.help.reader.ReaderAssetFolder
import io.legado.app.help.reader.ReaderAssetLibrary
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.FileDoc
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File

/** One shared library, with optional image/font picker modes used by both editors. */
class ReaderAssetManageActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var navigation by mutableStateOf<List<FileDoc>>(emptyList())
    private var library by mutableStateOf(ReaderAssetLibrary())
    private var localFiles by mutableStateOf<List<FileDoc>>(emptyList())
    private var query by mutableStateOf("")
    private var filter by mutableStateOf("all")
    private var loaded by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var loading by mutableStateOf(true)
    private var loadJob: Job? = null

    private val pickKind get() = intent.getStringExtra("pickKind").orEmpty().takeIf { it in setOf("font", "image", "any") }.orEmpty()
    private val canInteract get() = loaded && !busy && !loading

    private val importFile = registerForActivityResult(HandleFileContract()) { result -> result.uri?.let(::importOne) }
    private val folderPicker = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            work {
                withContext(Dispatchers.IO) {
                    if (uri.scheme == "content") runCatching {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ReaderAssets.addFolder(uri)
                }
                filter = "folder"
                navigation = emptyList()
            }
        }
    }
    private val exportFile = registerForActivityResult(HandleFileContract()) { result ->
        if (result.uri != null) toastOnUi(R.string.export_success)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        filter = savedInstanceState?.getString("filter") ?: pickKind.takeIf { it in setOf("image", "font") } ?: "all"
        query = savedInstanceState?.getString("query").orEmpty()
        val directoryNames = savedInstanceState?.getStringArrayList("directoryNames").orEmpty()
        val directoryUris = savedInstanceState?.getStringArrayList("directoryUris").orEmpty()
        navigation = directoryNames.zip(directoryUris).map { (name, uri) ->
            FileDoc(name, true, 0L, 0L, uri.toUri())
        }
        onBackPressedDispatcher.addCallback(this) { if (navigation.isNotEmpty() && !busy) up() else finish() }

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val entries = filteredEntries()
                val interact = canInteract
                val selectedId = intent.getStringExtra("selectedId")
                AppManagementScaffold(
                    title = getString(
                        when (pickKind) {
                            "font" -> R.string.reader_assets_font_select
                            "image" -> R.string.reader_assets_image_select
                            else -> R.string.reader_assets_title
                        }
                    ),
                    selectedCount = 0,
                    totalCount = 0,
                    searchQuery = query,
                    searchHint = getString(R.string.reader_assets_search),
                    onSearchChange = { query = it.take(256) },
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.reader_assets_import_folder),
                                        onClick = ::importFolder
                                    ),
                                    AppManagementMenuAction(
                                        text = appCtx.getString(R.string.refresh),
                                        onClick = { if (!busy) reload() }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.help),
                                        onClick = {
                                            showComposeConfirmDialog(
                                                getString(R.string.reader_assets_title),
                                                getString(R.string.reader_assets_hint) + "\n\n" +
                                                    getString(R.string.reader_assets_supported),
                                                showNegative = false,
                                                onPositive = {}
                                            )
                                        }
                                    )
                                )
                            }
                        )
                    ),
                    onBack = { if (navigation.isNotEmpty() && !busy) up() else finish() }
                ) { palette ->
                    val filterOptions = listOf(
                        "all" to getString(R.string.reader_assets_all),
                        "image" to getString(R.string.reader_assets_images),
                        "font" to getString(R.string.reader_assets_fonts),
                        "folder" to getString(R.string.reader_assets_folders)
                    ).filterNot { (kind, _) ->
                        (pickKind == "font" && kind in setOf("image", "all")) ||
                            (pickKind == "image" && kind in setOf("font", "all"))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterOptions.forEach { (kind, label) ->
                                AppPackageManageActionButton(
                                    text = label,
                                    palette = palette.miuix,
                                    selected = filter == kind,
                                    enabled = interact,
                                    onClick = {
                                        filter = kind
                                        navigation = emptyList()
                                        localFiles = emptyList()
                                    }
                                )
                            }
                        }
                        Text(
                            text = getString(if (filter == "folder") R.string.reader_assets_folder_hint else R.string.reader_assets_hint),
                            color = palette.settings.secondaryText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontFamily = palette.settings.bodyFontFamily,
                            style = LocalTextStyle.current.copy(shadow = imageBgTextShadow(palette.settings.secondaryText)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                        if (navigation.isNotEmpty()) {
                            LegadoMiuixActionButton(
                                text = getString(R.string.reader_assets_up),
                                palette = palette.miuix,
                                enabled = interact,
                                onClick = ::up,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        if (pickKind in setOf("font", "image")) {
                            LegadoMiuixActionButton(
                                text = getString(if (pickKind == "font") R.string.reader_assets_follow_font else R.string.reader_assets_no_image),
                                palette = palette.miuix,
                                enabled = interact,
                                onClick = {
                                    setResult(RESULT_OK, Intent().putExtra("assetId", ""))
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        val summaryText = if (busy || loading) {
                            getString(R.string.reader_assets_busy)
                        } else {
                            navigation.lastOrNull()?.let { appCtx.getString(R.string.ui_book_items, it.name, entries.size) }
                                ?: "${entries.size} 项 · 素材库 ${Formatter.formatFileSize(this@ReaderAssetManageActivity, library.assets.sumOf { it.size })}"
                        }
                        Text(
                            text = summaryText,
                            color = palette.settings.secondaryText,
                            fontSize = 13.sp,
                            fontFamily = palette.settings.bodyFontFamily,
                            style = LocalTextStyle.current.copy(shadow = imageBgTextShadow(palette.settings.secondaryText)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        if (entries.isEmpty()) {
                            ListStatePlaceholder(
                                text = getString(
                                    when {
                                        !loaded && (busy || loading) -> R.string.reader_assets_loading
                                        !loaded -> R.string.reader_assets_load_failed
                                        query.isNotBlank() || navigation.isNotEmpty() -> R.string.reader_assets_search_empty
                                        filter == "folder" -> R.string.reader_assets_folder_empty
                                        else -> R.string.reader_assets_empty
                                    }
                                ),
                                textColor = palette.settings.secondaryText,
                                accentColor = palette.settings.accent,
                                fontFamily = palette.settings.bodyFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            val primaryTextArgb = palette.settings.primaryText.toArgb()
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = AppLayoutTokens.pageContentPadding(top = 4.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.CardGap)
                            ) {
                                items(entries, key = { it.key }) { entry ->
                                    val asset = entry.asset
                                    val isFont = asset?.kind == "font" ||
                                        entry.local?.name?.substringAfterLast('.')?.lowercase() in setOf("ttf", "otf", "ttc", "woff", "woff2")
                                    val infoText = when {
                                        asset != null -> listOf(
                                            if (asset.id == selectedId) getString(R.string.reader_assets_current) else asset.extension.uppercase(),
                                            if (asset.kind == "image") "${asset.width} × ${asset.height}" else getString(R.string.reader_assets_fonts),
                                            Formatter.formatFileSize(this@ReaderAssetManageActivity, asset.size)
                                        ).joinToString(" · ")
                                        entry.isFolder -> if (entry.folder != null) {
                                            appCtx.getString(R.string.ui_book_local_source_tap_browse)
                                        } else {
                                            appCtx.getString(R.string.sub_dir)
                                        }
                                        else -> appCtx.getString(
                                            R.string.i18n_final_pending_import,
                                            Formatter.formatFileSize(this@ReaderAssetManageActivity, entry.local?.size ?: 0)
                                        )
                                    }
                                    val useText = when {
                                        entry.isFolder -> appCtx.getString(R.string.open)
                                        entry.local != null -> appCtx.getString(R.string.import_str)
                                        pickKind.isNotBlank() -> getString(R.string.reader_assets_select)
                                        else -> getString(R.string.reader_assets_use)
                                    }
                                    AppManagementCard(
                                        palette = palette,
                                        enabled = interact,
                                        onClick = {
                                            when {
                                                entry.isFolder -> openFolder(entry)
                                                asset != null -> preview(asset)
                                                entry.local != null -> importOne(entry.local.uri)
                                            }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier.size(48.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isFont) {
                                                    val fontFace by produceState<Typeface?>(null, asset?.id) {
                                                        value = asset?.id?.let { id ->
                                                            withContext(Dispatchers.IO) { ReaderAssets.typeface(id) }
                                                        }
                                                    }
                                                    AndroidView(
                                                        factory = { ctx ->
                                                            TextView(ctx).apply {
                                                                gravity = Gravity.CENTER
                                                                textSize = 18f
                                                                setText(R.string.reader_assets_font_tile_sample)
                                                            }
                                                        },
                                                        update = { tv ->
                                                            tv.setTextColor(primaryTextArgb)
                                                            tv.typeface = fontFace ?: this@ReaderAssetManageActivity.uiTypeface()
                                                        },
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    AndroidView(
                                                        factory = { ctx ->
                                                            ImageView(ctx).apply {
                                                                scaleType = ImageView.ScaleType.FIT_CENTER
                                                                contentDescription = entry.name
                                                            }
                                                        },
                                                        update = { iv ->
                                                            val loadKey = if (entry.isFolder) {
                                                                "folder"
                                                            } else {
                                                                asset?.id ?: entry.local?.uri?.toString().orEmpty()
                                                            }
                                                            if (iv.tag != loadKey) {
                                                                iv.tag = loadKey
                                                                if (entry.isFolder) {
                                                                    iv.setImageResource(android.R.drawable.ic_menu_agenda)
                                                                } else {
                                                                    Glide.with(iv)
                                                                        .load(asset?.let { File(ReaderAssets.store.directory, "files/${it.id}") } ?: entry.local?.uri)
                                                                        .fitCenter()
                                                                        .error(android.R.drawable.ic_menu_report_image)
                                                                        .into(iv)
                                                                }
                                                            }
                                                        },
                                                        onRelease = { iv ->
                                                            runCatching { Glide.with(iv).clear(iv) }
                                                        },
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.name,
                                                    color = palette.settings.primaryText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = palette.settings.bodyFontFamily,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = infoText,
                                                    color = palette.settings.secondaryText,
                                                    fontSize = 12.sp,
                                                    fontFamily = palette.settings.bodyFontFamily,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = AppLayoutTokens.TextMetaSpacing)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                AppPackageManageActionButton(
                                                    text = useText,
                                                    palette = palette.miuix,
                                                    selected = true,
                                                    enabled = interact,
                                                    onClick = {
                                                        when {
                                                            entry.isFolder -> openFolder(entry)
                                                            entry.local != null -> importOne(entry.local.uri)
                                                            asset != null -> select(asset)
                                                        }
                                                    }
                                                )
                                                if (entry.local == null) {
                                                    AppPackageManageActionButton(
                                                        text = getString(R.string.more),
                                                        palette = palette.miuix,
                                                        enabled = interact,
                                                        onClick = {
                                                            if (asset != null) actions(asset) else entry.folder?.let(::folderActions)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegadoMiuixActionButton(
                                text = getString(R.string.reader_assets_import),
                                palette = palette.miuix,
                                enabled = interact,
                                onClick = ::pickFile,
                                modifier = Modifier.weight(1f)
                            )
                            LegadoMiuixActionButton(
                                text = getString(R.string.reader_assets_add_folder),
                                palette = palette.miuix,
                                enabled = interact,
                                onClick = ::pickFolder,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!busy) reload()
    }

    private fun pickFile() {
        if (!canInteract) return
        importFile.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.reader_assets_import)
            showUploadUrl = false
            allowExtensions = when (pickKind) {
                "font" -> arrayOf("ttf", "otf", "ttc", "woff", "woff2")
                "image" -> arrayOf("png", "jpg", "jpeg", "gif", "webp")
                else -> ReaderAssets.extensions
            }
        }
    }

    private fun pickFolder() {
        if (!canInteract) return
        folderPicker.launch {
            mode = HandleFileContract.DIR
            title = getString(R.string.reader_assets_add_folder)
            showUploadUrl = false
        }
    }

    private fun importOne(uri: Uri) = work {
        val asset = withContext(Dispatchers.IO) { ReaderAssets.importUri(uri) }
        changed()
        if (pickKind.isNotBlank()) select(asset) else toastOnUi(appCtx.getString(R.string.ui_book_imported, asset.name))
    }

    private fun importFolder() {
        if (!canInteract) return
        if (navigation.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.ui_book_open_source_folder_first))
            return
        }
        val files = filteredEntries().mapNotNull { it.local }.filterNot { it.isDir }
        if (files.isEmpty()) {
            toastOnUi(R.string.reader_assets_search_empty)
            return
        }
        if (files.size > 100) {
            toastOnUi(appCtx.getString(R.string.ui_book_import_at_most_100_assets))
            return
        }
        showComposeConfirmDialog(
            getString(R.string.reader_assets_import_folder),
            getString(R.string.reader_assets_import_folder_hint) + appCtx.getString(R.string.ui_book_n_n_files, files.size),
            onPositive = {
                work {
                    val failures = arrayListOf<String>()
                    val count = withContext(Dispatchers.IO) {
                        files.count { file ->
                            runCatching { ReaderAssets.importUri(file.uri) }
                                .onFailure { failures.add(file.name + "：" + it.localizedMessage) }.isSuccess
                        }
                    }
                    changed()
                    showComposeConfirmDialog(
                        getString(R.string.reader_assets_import),
                        appCtx.getString(R.string.ui_book_assets_imported_or_merged, count) +
                            if (failures.isEmpty()) "" else "\n\n" + failures.take(10).joinToString("\n"),
                        showNegative = false,
                        onPositive = {}
                    )
                }
            }
        )
    }

    private fun openFolder(entry: Entry) {
        if (!canInteract) return
        work {
            val folder = withContext(Dispatchers.IO) {
                entry.local ?: FileDoc.fromUri(requireNotNull(entry.folder).uri.toUri(), true)
            }
            // Read before changing navigation, so an expired grant leaves a usable screen.
            val children = withContext(Dispatchers.IO) { ReaderAssets.browse(folder) }
            navigation = navigation + folder
            localFiles = children
            filter = "folder"
            query = ""
        }
    }

    private fun up() {
        if (busy || navigation.isEmpty()) return
        navigation = navigation.dropLast(1)
        query = ""
        reload()
    }

    private fun select(asset: ReaderAsset) {
        if (pickKind.isBlank()) {
            copyReference(asset)
            return
        }
        if (pickKind != "any" && asset.kind != pickKind) {
            toastOnUi(
                appCtx.getString(
                    R.string.i18n_final_select_asset_kind,
                    appCtx.getString(if (pickKind == "font") R.string.i18n_final_font else R.string.i18n_final_image)
                )
            )
            return
        }
        setResult(RESULT_OK, Intent().putExtra("assetId", asset.id).putExtra("kind", asset.kind))
        finish()
    }

    private fun actions(asset: ReaderAsset) {
        if (!canInteract) return
        showComposeChoiceListDialog(
            asset.name,
            listOf(
                getString(R.string.reader_assets_preview),
                getString(R.string.reader_assets_rename),
                getString(R.string.reader_assets_references),
                getString(R.string.export_str),
                getString(if (asset.kind == "font") R.string.reader_assets_copy_font else R.string.reader_assets_copy_url),
                getString(R.string.delete)
            )
        ) { index ->
            when (index) {
                0 -> preview(asset)
                1 -> showComposeTextInputDialog(
                    getString(R.string.reader_assets_rename),
                    initialValue = asset.name,
                    message = getString(R.string.reader_assets_rename_hint),
                    validateInput = { it.isNotBlank() && it.length <= 256 },
                    onPositive = { name -> work { withContext(Dispatchers.IO) { ReaderAssets.store.rename(asset.id, name) } } }
                )
                2 -> work {
                    val used = withContext(Dispatchers.IO) { ReaderAssets.references(asset.id) }
                    showComposeConfirmDialog(
                        getString(R.string.reader_assets_references),
                        used.joinToString("\n").ifEmpty { getString(R.string.reader_assets_unused) },
                        showNegative = false,
                        messageInContent = true,
                        onPositive = {}
                    )
                }
                3 -> work {
                    val bytes = withContext(Dispatchers.IO) { ReaderAssets.store.verifiedBytes(asset.id) }
                    exportFile.launch {
                        mode = HandleFileContract.EXPORT
                        showUploadUrl = false
                        val name = asset.name.takeIf { it.endsWith(".${asset.extension}", true) } ?: "${asset.name}.${asset.extension}"
                        fileData = HandleFileContract.FileData(name, bytes, asset.mimeType)
                    }
                }
                4 -> copyReference(asset)
                5 -> checkDelete(asset)
            }
        }
    }

    private fun checkDelete(asset: ReaderAsset) = work {
        val used = withContext(Dispatchers.IO) { ReaderAssets.references(asset.id) }
        if (used.isNotEmpty()) {
            showComposeConfirmDialog(
                getString(R.string.reader_assets_references),
                getString(R.string.reader_assets_reference_block) + "\n\n" + used.joinToString("\n"),
                showNegative = false,
                messageInContent = true,
                onPositive = {}
            )
        } else {
            showComposeConfirmDialog(
                getString(R.string.delete),
                asset.name + "\n\n" + getString(R.string.reader_assets_delete_hint),
                dangerPositive = true,
                onPositive = {
                    work {
                        withContext(Dispatchers.IO) { ReaderAssets.deleteUnused(asset.id) }
                        changed()
                    }
                }
            )
        }
    }

    private fun folderActions(folder: ReaderAssetFolder) {
        if (!canInteract) return
        showComposeChoiceListDialog(folder.name, listOf("打开文件夹", getString(R.string.reader_assets_remove_folder))) {
            if (it == 0) openFolder(Entry(folder = folder))
            else showComposeConfirmDialog(
                getString(R.string.reader_assets_remove_folder),
                getString(R.string.reader_assets_remove_folder_hint),
                onPositive = {
                    work {
                        withContext(Dispatchers.IO) { ReaderAssets.store.removeFolder(folder.id) }
                    }
                }
            )
        }
    }

    private fun preview(asset: ReaderAsset) = startActivity<ReaderAssetPreviewActivity> { putExtra("assetId", asset.id) }

    private fun copyReference(asset: ReaderAsset) {
        sendToClip(
            if (asset.kind == "font") "font-family:'${ReaderAssetReferences.fontFamily(asset.id)}';"
            else ReaderAssetReferences.url(asset.id)
        )
    }

    private fun changed() {
        postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
    }

    private suspend fun readContent() {
        val directory = navigation.lastOrNull()
        val result = withContext(Dispatchers.IO) {
            ReaderAssets.store.library() to (directory?.let(ReaderAssets::browse) ?: emptyList())
        }
        library = result.first
        localFiles = result.second
        loaded = true
    }

    private fun reload() {
        if (busy) return
        loadJob?.cancel()
        loading = true
        loadJob = lifecycleScope.launch {
            try {
                readContent()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                if (isActive) loading = false
            }
        }
    }

    private fun work(action: suspend () -> Unit) {
        if (busy) return
        loadJob?.cancel()
        loading = false
        busy = true
        lifecycleScope.launch {
            try {
                // A file/index commit may finish after rotation; the next instance reloads it.
                action()
                if (!isFinishing) readContent()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                if (isActive && !isDestroyed) busy = false
            }
        }
    }

    private fun filteredEntries(): List<Entry> {
        val entries = when {
            navigation.isNotEmpty() -> localFiles.filter { file ->
                file.isDir || pickKind !in setOf("font", "image") ||
                    (file.name.substringAfterLast('.', "").lowercase() in setOf("ttf", "otf", "ttc", "woff", "woff2")) == (pickKind == "font")
            }.map { Entry(local = it) }
            filter == "folder" -> library.folders.map { Entry(folder = it) }
            else -> library.assets.filter {
                (filter == "all" || it.kind == filter) &&
                    (pickKind !in setOf("font", "image") || it.kind == pickKind)
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .map { Entry(asset = it) }
        }
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return entries.filter { entry -> terms.all { (entry.name + " " + entry.asset?.extension.orEmpty()).contains(it, true) } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("query", query)
        outState.putString("filter", filter)
        outState.putStringArrayList("directoryNames", ArrayList(navigation.map { it.name }))
        outState.putStringArrayList("directoryUris", ArrayList(navigation.map { it.uri.toString() }))
        super.onSaveInstanceState(outState)
    }

    private data class Entry(
        val asset: ReaderAsset? = null,
        val folder: ReaderAssetFolder? = null,
        val local: FileDoc? = null
    ) {
        val key get() = asset?.id ?: folder?.id ?: local?.uri.toString()
        val name get() = asset?.name ?: folder?.name ?: local?.name.orEmpty()
        val isFolder get() = folder != null || local?.isDir == true
    }
}
