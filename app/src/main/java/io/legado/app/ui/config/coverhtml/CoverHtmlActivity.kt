package io.legado.app.ui.config.coverhtml

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.CoverHtmlTemplateConfig
import io.legado.app.help.glide.HtmlCoverRenderer
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.glassPageBackgroundColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

/**
 * HTML 封面模板管理页。（移植自 Max，界面按 H 的 Compose 风格实现）
 *
 * 支持模板列表、选用、新建、编辑（复用 CodeEditActivity）、重命名、预览与删除；
 * 模板变更后清空渲染缓存并刷新书架。
 */
class CoverHtmlActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var versionState = mutableIntStateOf(0)
    private var editingTemplateId: String? = null
    private var editingCursorPosition: Int = 0

    private val templateEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                result.data?.getStringExtra("text")?.let { text ->
                    editingCursorPosition =
                        result.data?.getIntExtra("cursorPosition", text.length) ?: text.length
                    editingTemplateId?.let { id ->
                        val template = CoverHtmlTemplateConfig.getTemplateById(id) ?: return@let
                        template.htmlCode = text
                        CoverHtmlTemplateConfig.updateTemplate(template)
                        HtmlCoverRenderer.clearCache()
                        versionState.intValue++
                    }
                }
            }
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.cover_html_template),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        CoverHtmlTemplateScreen(
                            version = versionState.intValue,
                            onEdit = ::editTemplate
                        )
                    }
                }
            }
        }
    }

    private fun editTemplate(template: CoverHtmlTemplateConfig.Template) {
        editingTemplateId = template.id
        templateEditLauncher.launch(Intent(this, CodeEditActivity::class.java).apply {
            putExtra("text", template.htmlCode)
            putExtra("title", template.name)
            putExtra("cursorPosition", editingCursorPosition.coerceIn(0, template.htmlCode.length))
        })
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, CoverHtmlActivity::class.java))
        }
    }
}

private sealed interface OverlaySpec {
    data class TextInput(
        val title: String,
        val initial: String,
        val onConfirm: (String) -> Unit
    ) : OverlaySpec

    data class Confirm(
        val title: String,
        val message: String,
        val onConfirm: () -> Unit
    ) : OverlaySpec

    data class Preview(val bitmap: Bitmap?) : OverlaySpec
}

@Composable
private fun CoverHtmlTemplateScreen(
    version: Int,
    onEdit: (CoverHtmlTemplateConfig.Template) -> Unit
) {
    val palette = rememberAppManagementPalette()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val renameTitleStr = stringResource(R.string.cover_html_template_name)
    val deleteTitleStr = stringResource(R.string.draw)
    val keepOneStr = stringResource(R.string.cover_html_keep_one_template)
    val newTemplatePrefix = stringResource(R.string.cover_html_template)
    var versionTick by remember(version) { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<OverlaySpec?>(null) }

    fun refresh() {
        HtmlCoverRenderer.clearCache()
        postEvent(EventBus.BOOKSHELF_REFRESH, "")
        versionTick++
    }

    val templates = remember(version, versionTick) {
        CoverHtmlTemplateConfig.templateList.toList()
    }
    val selectedId = templates.firstOrNull { it.isSelected }?.id
    // 根背景原先铺 palette.settings.page 整页不透明——壁纸模式下卡片的玻璃层只能采到被本页盖住
    // 的壁纸。背景图可用且非墨水屏时改铺透明（BaseActivity 已把根 View 背景置空，壁纸由此透出）；
    // 无背景图 / 墨水屏时仍返回原页色，观感逐值不变。
    val wallpaperVisible = rememberHasUsableBgImage() && !AppConfig.isEInkMode
    // 一个页面算一次签名往下传：每张卡各注册偏好监听会白跑 N 份回调。
    val glassSignature = rememberGlassConfigSignature()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glassPageBackgroundColor(palette.settings.page, wallpaperVisible))
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = templates,
                key = { _, template -> template.id }
            ) { _, template ->
                TemplateRow(
                    template = template,
                    selected = template.id == selectedId,
                    glassSignature = glassSignature.takeIf { wallpaperVisible },
                    onEdit = { onEdit(template) },
                    onSelect = {
                        CoverHtmlTemplateConfig.setSelectedTemplate(template.id)
                        refresh()
                    },
                    onRename = {
                        overlay = OverlaySpec.TextInput(
                            title = renameTitleStr,
                            initial = template.name
                        ) { name ->
                            if (name.isNotBlank()) {
                                template.name = name
                                CoverHtmlTemplateConfig.updateTemplate(template)
                                versionTick++
                            }
                        }
                    },
                    onDelete = {
                        if (CoverHtmlTemplateConfig.templateList.size <= 1) {
                            context.toastOnUi(keepOneStr)
                        } else {
                            overlay = OverlaySpec.Confirm(
                                title = deleteTitleStr,
                                message = template.name
                            ) {
                                CoverHtmlTemplateConfig.deleteTemplateById(template.id)
                                refresh()
                            }
                        }
                    },
                    onPreview = {
                        scope.launch {
                            overlay = OverlaySpec.Preview(
                                HtmlCoverRenderer.load("斗破苍穹", "天蚕土豆")
                            )
                        }
                    }
                )
            }
        }
        LegadoMiuixActionButton(
            text = "+ " + stringResource(R.string.add),
            palette = rememberAppManagementPalette().miuix,
            primary = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            onClick = {
                val template = CoverHtmlTemplateConfig.Template(
                    id = CoverHtmlTemplateConfig.generateId(),
                    name = "$newTemplatePrefix " +
                        (CoverHtmlTemplateConfig.templateList.size + 1),
                    htmlCode = ""
                )
                CoverHtmlTemplateConfig.addTemplate(template)
                versionTick++
                onEdit(template)
            }
        )
    }

    when (val spec = overlay) {
        is OverlaySpec.TextInput -> TextInputOverlay(
            title = spec.title,
            initial = spec.initial,
            onConfirm = {
                spec.onConfirm(it)
                overlay = null
            },
            onDismiss = { overlay = null }
        )

        is OverlaySpec.Confirm -> ConfirmOverlay(
            title = spec.title,
            message = spec.message,
            onConfirm = {
                spec.onConfirm()
                overlay = null
            },
            onDismiss = { overlay = null }
        )

        is OverlaySpec.Preview -> PreviewOverlay(
            bitmap = spec.bitmap,
            onDismiss = { overlay = null }
        )

        null -> Unit
    }
}

@Composable
private fun TemplateRow(
    template: CoverHtmlTemplateConfig.Template,
    selected: Boolean,
    glassSignature: String?,
    onEdit: () -> Unit,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    val radius = 12.dp
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    // 卡片自带布局（单选 + 四个按钮），走不了 AppManagementCard 的签名机制，这里直接用
    // GlassPanel 声明采样域：回退就是改动前那一句「row 色 + 12dp 圆角」，无背景图 / 墨水屏 /
    // solid 档 / 低内存时逐值不变。
    val fallback = Modifier.background(Color(palette.settings.row), RoundedCornerShape(radius))
    val outerModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
    val cardContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                RadioButton(selected = selected, onClick = onSelect)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                ) {
                    Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.settings.primaryText
                    )
                    Text(
                        text = if (template.htmlCode.isBlank()) {
                            stringResource(R.string.cover_html_empty)
                        } else {
                            stringResource(R.string.html_code) + " (${template.htmlCode.length})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.settings.secondaryText
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onEdit) {
                    Text(text = stringResource(R.string.edit))
                }
                TextButton(onClick = onPreview) {
                    Text(text = stringResource(R.string.cover_html_preview))
                }
                TextButton(onClick = onRename) {
                    Text(text = stringResource(R.string.rename))
                }
                TextButton(onClick = onDelete) {
                    Text(text = stringResource(R.string.delete))
                }
            }
        }
    }
    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = radiusPx,
            configSignature = glassSignature,
            // 页面内卡片：要求宿主页面真的露出壁纸，否则会采到被页面自身盖住的壁纸。
            requireWallpaperHost = true,
            modifier = outerModifier.clip(RoundedCornerShape(radius)),
            fallback = fallback
        ) {
            cardContent()
        }
    } else {
        Column(modifier = outerModifier.then(fallback)) {
            cardContent()
        }
    }
}

@Composable
private fun TextInputOverlay(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val palette = rememberAppManagementPalette().miuix
    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = title,
            content = {
                AppDialogTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.cancel),
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.ok),
                    palette = palette,
                    primary = true,
                    onClick = { onConfirm(text) }
                )
            }
        )
    }
}

@Composable
private fun ConfirmOverlay(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberAppManagementPalette().miuix
    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = title,
            message = message,
            content = {},
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.cancel),
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.ok),
                    palette = palette,
                    primary = true,
                    onClick = onConfirm
                )
            }
        )
    }
}

@Composable
private fun PreviewOverlay(
    bitmap: Bitmap?,
    onDismiss: () -> Unit
) {
    val palette = rememberAppManagementPalette().miuix
    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = stringResource(R.string.cover_html_preview),
            content = {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = stringResource(R.string.cover_html_empty),
                        color = palette.secondaryText
                    )
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.close),
                    palette = palette,
                    primary = true,
                    onClick = onDismiss
                )
            }
        )
    }
}
