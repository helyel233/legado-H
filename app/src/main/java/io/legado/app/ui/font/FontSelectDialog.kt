package io.legado.app.ui.font

import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.help.AppFont
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.FileDoc
import io.legado.app.utils.FileUtils
import io.legado.app.utils.RealPathUtil
import io.legado.app.utils.cnCompare
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.launch
import io.legado.app.utils.list
import io.legado.app.utils.listFileDocs
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.putPrefString
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder

/**
 * 字体选择对话框
 */
class FontSelectDialog : ComposeDialogFragment() {
    private val fontRegex = Regex("(?i).*\\.[ot]tf")
    private var fontItems by mutableStateOf<List<FileDoc>>(emptyList())
    // 只缓存当前字体列表的 Typeface：列表被替换时整体丢弃（见 fontItems 的两处赋值）。
    // shortcut: 单个目录里字体很多时会全部常驻，需要时再按可见窗口淘汰
    private val typefaceCache = mutableStateMapOf<String, Typeface?>()

    private val selectFontDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            AppFont.invalidateFontList()
            if (uri.isContentScheme()) {
                putPrefString(PreferKey.fontFolder, uri.toString())
                val doc = DocumentFile.fromTreeUri(requireContext(), uri)
                if (doc != null) {
                    loadFontFiles(FileDoc.fromDocumentFile(doc))
                } else {
                    RealPathUtil.getPath(requireContext(), uri)?.let { path ->
                        loadFontFilesByPermission(path)
                    }
                }
            } else {
                uri.path?.let { path ->
                    putPrefString(PreferKey.fontFolder, path)
                    loadFontFilesByPermission(path)
                }
            }
        }
    }

    /**
     * 直接导入字体文件：绕开目录遍历，用单文件授权把字体复制进应用私有字体目录。
     * 部分 ROM 的文件夹选择器返回的 tree URI 查不到任何条目，这条路径不依赖目录授权。
     */
    private val importFontFiles = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val context = context ?: return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            val dir = File(FileUtils.getPath(context.externalFiles, "font"))
            var count = 0
            if (dir.isDirectory || dir.mkdirs()) {
                uris.forEach { uri ->
                    val name = DocumentFile.fromSingleUri(context, uri)?.name
                        ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                    if (!name.matches(fontRegex)) return@forEach
                    val copied = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            File(dir, name).outputStream().use { output -> input.copyTo(output) }
                        } != null
                    }.getOrDefault(false)
                    if (copied) count++
                }
            }
            withContext(Dispatchers.Main) {
                if (count > 0) {
                    AppFont.invalidateFontList()
                    // 刚导入完不该再报「文件夹读不出来」
                    loadInitialFontFiles(showFolderError = false)
                }
                toastOnUi(getString(R.string.import_font_success, count))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        setLayout(0.9f, 0.9f)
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
                    val context = LocalContext.current
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val curPath = callBack?.curFontPath.orEmpty()
                    val curName = remember(curPath) {
                        runCatching { URLDecoder.decode(curPath, "utf-8") }
                            .getOrNull()
                            ?.substringAfterLast(File.separator)
                            ?.takeIf { it.isNotEmpty() }
                    }
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.select_font),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = style.titleFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                                val palette = style.toMiuixPalette()
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.default_font),
                                    palette = palette,
                                    prominentOutline = true,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = ::openDefaultFontPicker
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.more),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = ::openMoreActions
                                )
                            }
                            if (fontItems.isEmpty()) {
                                ListStatePlaceholder(
                                    text = stringResource(R.string.empty),
                                    textColor = style.secondaryText,
                                    accentColor = style.accent,
                                    modifier = Modifier.fillMaxWidth().weight(1f)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    items(
                                        items = fontItems,
                                        key = { it.uri.toString() }
                                    ) { item ->
                                        val cacheKey = item.uri.toString()
                                        val cachedLoaded = cacheKey in typefaceCache
                                        val typeface = typefaceCache[cacheKey]
                                        LaunchedEffect(cacheKey) {
                                            if (!cachedLoaded) {
                                                val loaded = withContext(Dispatchers.IO) {
                                                    loadFontTypeface(context, item)
                                                }
                                                typefaceCache[cacheKey] = loaded
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable { onFontSelect(item) }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = item.name,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = typeface?.let { FontFamily(it) }
                                                    ?: style.bodyFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (item.name == curName) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_check),
                                                    contentDescription = null,
                                                    tint = style.accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = style.stroke.copy(alpha = 0.5f))
                                    }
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
        loadInitialFontFiles()
    }

    private fun openDefaultFontPicker() {
        val ctx = context ?: return
        val labels = resources.getStringArray(R.array.system_typefaces).toList()
        val selectedIndex = if (callBack?.applySystemTypefaceOnDefault != false) {
            AppConfig.systemTypefaces
        } else {
            -1
        }
        ctx.showComposeChoiceListDialog(
            title = getString(R.string.system_typeface),
            labels = labels,
            selectedIndex = selectedIndex
        ) { i ->
            if (callBack?.applySystemTypefaceOnDefault != false) {
                AppConfig.systemTypefaces = i
            }
            onDefaultFontChange()
            dismissAllowingStateLoss()
        }
    }

    private fun openMoreActions() {
        val ctx = context ?: return
        ctx.showComposeChoiceListDialog(
            title = getString(R.string.more),
            labels = listOf(
                getString(R.string.other_folder),
                getString(R.string.import_font)
            )
        ) { index ->
            when (index) {
                0 -> openFolder()
                1 -> importFontFiles.launch(arrayOf("*/*"))
            }
        }
    }

    private fun loadFontTypeface(context: android.content.Context, item: FileDoc): Typeface? {
        return runCatching {
            if (item.isContentScheme) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.contentResolver
                        .openFileDescriptor(item.uri, "r")?.use {
                            Typeface.Builder(it.fileDescriptor).build()
                        }
                } else {
                    Typeface.createFromFile(RealPathUtil.getPath(context, item.uri))
                }
            } else {
                Typeface.createFromFile(item.uri.path!!)
            }
        }.onFailure {
            it.printOnDebug()
            AppLog.put("读取字体 ${item.name} 出错\n${it.localizedMessage}", it, true)
        }.getOrNull()
    }

    private fun loadInitialFontFiles(showFolderError: Boolean = true) {
        val fontPath = getPrefString(PreferKey.fontFolder)
        if (fontPath.isNullOrEmpty()) {
            loadLocalFontFiles()
            return
        }
        if (fontPath.isContentScheme()) {
            val doc = DocumentFile.fromTreeUri(requireContext(), Uri.parse(fontPath))
            if (doc?.canRead() == true) {
                loadFontFiles(FileDoc.fromDocumentFile(doc))
            } else {
                // 授权失效或 ROM 的 tree URI 查不到条目时，不能只给一个空列表
                if (showFolderError) toastOnUi(R.string.font_folder_unreadable)
                loadLocalFontFiles()
            }
            return
        }
        // 部分 ROM 的选择器把字体文件夹记成 file:// 形式，取回真实路径再读
        val folder = if (fontPath.startsWith("file://", ignoreCase = true)) {
            Uri.parse(fontPath).path ?: fontPath
        } else {
            fontPath
        }
        if (File(folder).canRead()) {
            loadFontFiles(FileDoc.fromFile(File(folder)))
        } else {
            if (showFolderError) toastOnUi(R.string.font_folder_unreadable)
            loadLocalFontFiles()
        }
    }

    private fun openFolder() {
        lifecycleScope.launch {
            val defaultPath = "SD${File.separator}Fonts"
            selectFontDir.launch {
                otherActions = arrayListOf(SelectItem(defaultPath, -1))
            }
        }
    }

    private fun getLocalFonts(): ArrayList<FileDoc> {
        val ctx = context ?: return arrayListOf()
        val path = FileUtils.getPath(ctx.externalFiles, "font")
        return File(path).listFileDocs {
            it.name.matches(fontRegex)
        }
    }

    private fun loadLocalFontFiles() {
        lifecycleScope.launch {
            val items = withContext(Dispatchers.IO) {
                getLocalFonts().sortedWith { o1, o2 ->
                    o1.name.cnCompare(o2.name)
                }
            }
            fontItems = items
            typefaceCache.clear()
        }
    }

    private fun loadFontFilesByPermission(path: String) {
        PermissionsCompat.Builder()
            .addPermissions(*Permissions.Group.STORAGE)
            .rationale(R.string.tip_perm_request_storage)
            .onGranted {
                loadFontFiles(
                    FileDoc.fromFile(File(path))
                )
            }
            .request()
    }

    private fun loadFontFiles(fileDoc: FileDoc) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val items = fileDoc.list {
                        it.name.matches(fontRegex)
                    } ?: ArrayList()
                    mergeFontItems(items, getLocalFonts())
                }
            }.onSuccess {
                fontItems = it
                typefaceCache.clear()
            }.onFailure {
                if (it is CancellationException) throw it
                AppLog.put("加载字体文件失败\n${it.localizedMessage}", it)
                toastOnUi("getFontFiles:${it.localizedMessage}")
            }
        }
    }

    private fun mergeFontItems(
        items1: ArrayList<FileDoc>,
        items2: ArrayList<FileDoc>
    ): List<FileDoc> {
        val items = ArrayList(items1)
        items2.forEach { item2 ->
            var isInFirst = false
            items1.forEach for1@{ item1 ->
                if (item2.name == item1.name) {
                    isInFirst = true
                    return@for1
                }
            }
            if (!isInFirst) {
                items.add(item2)
            }
        }
        return items.sortedWith { o1, o2 ->
            o1.name.cnCompare(o2.name)
        }
    }

    private fun onFontSelect(docItem: FileDoc) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                callBack?.selectFont(docItem.toString())
            }
            dismissAllowingStateLoss()
        }
    }

    private fun onDefaultFontChange() {
        callBack?.selectFont("")
    }

    private val callBack: CallBack?
        get() = (parentFragment as? CallBack) ?: (activity as? CallBack)

    interface CallBack {
        fun selectFont(path: String)
        val curFontPath: String
        val applySystemTypefaceOnDefault: Boolean
            get() = true
    }
}
