package io.legado.app.ui.file

import android.content.DialogInterface
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.file.HandleFileContract.Companion.FILE
import io.legado.app.ui.file.utils.FilePickerIcon
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.FileUtils
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx
import java.io.File

class FilePickerDialog : ComposeDialogFragment() {

    companion object {
        const val tag = "FileChooserDialog"

        fun show(
            manager: FragmentManager,
            mode: Int = FILE,
            title: String? = null,
            initPath: String? = null,
            isShowHideDir: Boolean = false,
            allowExtensions: Array<String>? = null,
        ) {
            FilePickerDialog().apply {
                val bundle = Bundle()
                bundle.putInt("mode", mode)
                bundle.putString("title", title)
                bundle.putBoolean("isShowHideDir", isShowHideDir)
                bundle.putString("initPath", initPath)
                bundle.putStringArray("allowExtensions", allowExtensions)
                arguments = bundle
            }.show(manager, tag)
        }
    }

    private val viewModel by viewModels<FilePickerViewModel>()
    private val dirParent = ".."
    private var files by mutableStateOf<List<File>>(emptyList())
    private var subDocs by mutableStateOf<List<File>>(emptyList())
    private var selectedFile by mutableStateOf<File?>(null)

    override fun onStart() {
        super.onStart()
        setLayout(0.9f, 0.8f)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val customTitle = arguments?.getString("title")
        val isSelectDir = arguments?.getInt("mode", FILE) == HandleFileContract.DIR
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val palette = style.toMiuixPalette()
                    val arrowBitmap = remember {
                        FilePickerIcon.getArrow().let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                    val upBitmap = remember {
                        FilePickerIcon.getUpDir().let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                    val folderBitmap = remember {
                        FilePickerIcon.getFolder().let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                    val fileBitmap = remember {
                        FilePickerIcon.getFile().let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                    val dialogTitle = customTitle ?: stringResource(
                        if (isSelectDir) R.string.folder_chooser else R.string.file_chooser
                    )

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
                                    text = dialogTitle,
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = style.titleFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = ::openCreateFolderDialog) {
                                    Text(
                                        text = stringResource(R.string.create_folder),
                                        color = style.accent
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 36.dp)
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable {
                                            viewModel.subDocs.clear()
                                            subDocs = emptyList()
                                            viewModel.upFiles(viewModel.rootDoc)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "root",
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    arrowBitmap?.let {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Image(
                                            bitmap = it,
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(style.secondaryText),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                subDocs.forEachIndexed { index, doc ->
                                    Row(
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable {
                                                viewModel.subDocs = viewModel.subDocs
                                                    .take(index + 1)
                                                    .toMutableList()
                                                subDocs = viewModel.subDocs.toList()
                                                viewModel.upFiles(doc)
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = doc.name,
                                            color = style.primaryText,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        arrowBitmap?.let {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Image(
                                                bitmap = it,
                                                contentDescription = null,
                                                colorFilter = ColorFilter.tint(style.secondaryText),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = style.stroke.copy(alpha = 0.6f))

                            if (files.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.empty),
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    items(
                                        items = files,
                                        key = { item ->
                                            if (item == viewModel.lastDir) {
                                                "__parent__"
                                            } else {
                                                item.absolutePath
                                            }
                                        }
                                    ) { item ->
                                        val isParent = item == viewModel.lastDir
                                        val isDir = item.isDirectory
                                        val allowedExtensions = viewModel.allowExtensions
                                        val isSelectableFile = !isDir &&
                                            viewModel.isSelectFile &&
                                            (allowedExtensions.isNullOrEmpty() ||
                                                allowedExtensions.contains(FileUtils.getExtension(item.path)))
                                        val isEnabled = isParent || isDir || isSelectableFile
                                        val isSelected = item == selectedFile
                                        val iconBitmap = when {
                                            isParent -> upBitmap
                                            isDir -> folderBitmap
                                            else -> fileBitmap
                                        }
                                        val rowShape = MaterialTheme.shapes.small
                                        val rowBg = if (isSelected) {
                                            style.accent.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        }
                                        val rowBorder = if (isSelected) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = style.accent.copy(alpha = 0.55f),
                                                shape = rowShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clip(rowShape)
                                                .background(rowBg)
                                                .then(rowBorder)
                                                .clickable(enabled = isEnabled) {
                                                    when {
                                                        isParent -> {
                                                            viewModel.subDocs.removeLastOrNull()
                                                            subDocs = viewModel.subDocs.toList()
                                                            viewModel.upFiles(
                                                                viewModel.subDocs.lastOrNull()
                                                                    ?: viewModel.rootDoc
                                                            )
                                                        }

                                                        isDir -> {
                                                            viewModel.subDocs.add(item)
                                                            subDocs = viewModel.subDocs.toList()
                                                            viewModel.upFiles(item)
                                                        }

                                                        isSelectableFile -> {
                                                            selectedFile = item
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            iconBitmap?.let {
                                                Image(
                                                    bitmap = it,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Text(
                                                text = if (isParent) dirParent else item.name,
                                                color = if (isEnabled) {
                                                    style.primaryText
                                                } else {
                                                    style.secondaryText.copy(alpha = 0.45f)
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        HorizontalDivider(color = style.stroke.copy(alpha = 0.4f))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.cancel),
                                    palette = palette,
                                    onClick = { dismissAllowingStateLoss() },
                                    cornerRadius = style.actionRadius
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.ok),
                                    palette = palette,
                                    onClick = ::confirmSelection,
                                    primary = true,
                                    cornerRadius = style.actionRadius
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.filesLiveData.observe(viewLifecycleOwner) {
            selectedFile = null
            files = it
            subDocs = viewModel.subDocs.toList()
        }
        // 进程被回收后重建时 ViewModel 是新的，只要还没加载过就必须重读 arguments，
        // 否则 mode/allowExtensions/initPath 全丢（判 savedInstanceState == null 会跳过）
        if (viewModel.filesLiveData.value == null) {
            viewModel.initData(arguments)
        } else {
            files = viewModel.filesLiveData.value.orEmpty()
            subDocs = viewModel.subDocs.toList()
        }
    }

    private fun openCreateFolderDialog() {
        showComposeTextInputDialog(
            title = getString(R.string.create_folder),
            hint = getString(R.string.misc_folder_name),
            validateInput = { text ->
                if (text.isBlank()) {
                    toastOnUi(appCtx.getString(R.string.misc_folder_name_cannot_be_empty))
                    false
                } else {
                    true
                }
            },
            onPositive = { text ->
                viewModel.createFolder(text.trim())
            }
        )
    }

    private fun confirmSelection() {
        if (viewModel.isSelectDir) {
            viewModel.lastDir?.let {
                setResultData(it.path)
                dismissAllowingStateLoss()
            }
        } else {
            val file = selectedFile
            if (file == null) {
                toastOnUi(appCtx.getString(R.string.misc_please_select_file))
            } else {
                setResultData(file.path)
                dismissAllowingStateLoss()
            }
        }
    }

    private fun setResultData(path: String) {
        val data = Intent().setData(Uri.fromFile(File(path)))
        (parentFragment as? CallBack)?.onResult(data)
        (activity as? CallBack)?.onResult(data)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        // 配置变更重建时 DialogFragment 会 dismiss 旧实例触发本回调，此时不能关闭宿主
        if (activity?.isChangingConfigurations != true) {
            activity?.finish()
        }
    }

    interface CallBack {
        fun onResult(data: Intent)
    }
}
