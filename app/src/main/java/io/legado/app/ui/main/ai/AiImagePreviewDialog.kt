package io.legado.app.ui.main.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.glide.ImageLoader
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.PhotoView
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AiImagePreviewDialog() : ComposeDialogFragment() {

    constructor(imageId: String) : this() {
        arguments = Bundle().apply {
            putString(EXTRA_IMAGE_ID, imageId)
        }
    }

    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private var imageId: String = ""
    private var image by mutableStateOf<AiGeneratedImage?>(null)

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
                    val palette = style.toMiuixPalette()
                    val target = image
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = target?.name.orEmpty(),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                            }
                            if (target != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        PhotoView(ctx).apply {
                                            scaleType = ImageView.ScaleType.CENTER_INSIDE
                                        }
                                    },
                                    update = { photoView ->
                                        if (photoView.tag != target.localPath) {
                                            photoView.tag = target.localPath
                                            ImageLoader.load(photoView.context, target.localPath)
                                                .error(R.drawable.image_loading_error)
                                                .into(photoView)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LegadoMiuixActionButton(
                                        text = stringResource(
                                            if (target.favorite) R.string.ai_image_cancel_favorite else R.string.favorite
                                        ),
                                        palette = palette,
                                        minWidth = 64.dp,
                                        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        cornerRadius = style.actionRadius,
                                        onClick = ::toggleFavorite
                                    )
                                    if (target.favorite) {
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.ai_image_group),
                                            palette = palette,
                                            minWidth = 64.dp,
                                            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            cornerRadius = style.actionRadius,
                                            onClick = ::selectGroup
                                        )
                                    }
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.ai_image_rename),
                                        palette = palette,
                                        enabled = target.favorite,
                                        minWidth = 64.dp,
                                        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        cornerRadius = style.actionRadius,
                                        onClick = ::renameImage
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.delete),
                                        palette = palette,
                                        danger = true,
                                        minWidth = 64.dp,
                                        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        cornerRadius = style.actionRadius,
                                        onClick = ::confirmDelete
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
        imageId = arguments?.getString(EXTRA_IMAGE_ID).orEmpty()
        reload()
    }

    private fun reload() {
        val target = AiImageGalleryManager.getImage(imageId)
        image = target
        if (target == null) {
            dismissAllowingStateLoss()
        }
    }

    private fun toggleFavorite() {
        val target = image ?: return
        if (target.favorite) {
            AiImageGalleryManager.setFavorite(target.id, false, null)
            toastOnUi(R.string.out_favorites)
            reload()
        } else {
            showGroupSelector(getString(R.string.ai_image_favorite_to)) { groupId ->
                AiImageGalleryManager.setFavorite(target.id, true, groupId)
                toastOnUi(R.string.in_favorites)
                reload()
            }
        }
    }

    private fun selectGroup() {
        val target = image ?: return
        if (!target.favorite) return
        showGroupSelector(getString(R.string.ai_image_group)) { groupId ->
            AiImageGalleryManager.setFavorite(target.id, true, groupId)
            reload()
        }
    }

    private fun showGroupSelector(title: String, onSelected: (String) -> Unit) {
        val groups = AiImageGalleryManager.listGroups()
        val labels = groups.map { it.name } + getString(R.string.ai_image_new_group)
        showComposeChoiceListDialog(title = title, labels = labels) { index ->
            if (index == groups.size) {
                createGroup(onSelected)
            } else {
                onSelected(groups[index].id)
            }
        }
    }

    private fun createGroup(onCreated: (String) -> Unit) {
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_new_group),
            hint = getString(R.string.ai_image_new_group),
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isNotBlank()) {
                    onCreated(AiImageGalleryManager.createGroup(name).id)
                }
            }
        )
    }

    private fun renameImage() {
        val target = image ?: return
        if (!target.favorite) return
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_rename),
            initialValue = target.name,
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isNotBlank()) {
                    AiImageGalleryManager.renameImage(target.id, name)
                    reload()
                }
            }
        )
    }

    private fun confirmDelete() {
        val target = image ?: return
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.ai_image_delete_confirm),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AiImageGalleryManager.deleteImage(target.id)
                    }
                    dismissAllowingStateLoss()
                }
            }
        )
    }

    companion object {
        private const val EXTRA_IMAGE_ID = "imageId"
    }
}
