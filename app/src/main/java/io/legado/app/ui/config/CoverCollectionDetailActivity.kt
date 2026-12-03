package io.legado.app.ui.config

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

class CoverCollectionDetailActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var isNight = false
    private var collectionId: String? = null
    private var collectionState by mutableStateOf<CoverCollectionManager.Collection?>(null)
    private val importImages = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val current = collectionState ?: return@registerForActivityResult
        lifecycleScope.launch {
            kotlin.runCatching {
                collectionState = CoverCollectionManager.addImages(this@CoverCollectionDetailActivity, current, uris)
            }.onFailure {
                toastOnUi(it.localizedMessage)
            }
            collectionState?.let { title = it.name }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        isNight = intent.getBooleanExtra("isNight", false)
        collectionId = intent.getStringExtra("id")
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val current = collectionState
                val images = current?.images.orEmpty()
                AppManagementScaffold(
                    title = current?.name ?: getString(R.string.cover_collection_manage),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.cover_collection_import_images),
                            showText = true,
                            onClick = { importImages.launch("image/*") }
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    val innerRadius = (with(LocalDensity.current) { palette.settings.panelRadiusPx.toDp() } - 4.dp)
                        .coerceAtLeast(4.dp)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = images,
                            key = { idx, path -> "$idx:$path" }
                        ) { _, imagePath ->
                            AppManagementCard(
                                palette = palette,
                                insidePadding = PaddingValues(4.dp),
                                onLongClick = { confirmDeleteImage(imagePath) }
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        ImageView(ctx).apply {
                                            scaleType = ImageView.ScaleType.CENTER_CROP
                                            contentDescription = ctx.getString(R.string.cover_collection_manage)
                                        }
                                    },
                                    update = { iv ->
                                        if (iv.tag != imagePath) {
                                            iv.tag = imagePath
                                            Glide.with(iv).load(imagePath).centerCrop().into(iv)
                                        }
                                    },
                                    onRelease = { iv ->
                                        runCatching { Glide.with(iv).clear(iv) }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(innerRadius))
                                )
                            }
                        }
                    }
                }
            }
        }
        loadCollection()
    }

    private fun loadCollection() {
        lifecycleScope.launch {
            collectionState = CoverCollectionManager.get(isNight, collectionId)
            collectionState?.let { title = it.name }
        }
    }

    private fun confirmDeleteImage(imagePath: String) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.cover_collection_delete_image_confirm),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                deleteImage(imagePath)
            }
        )
    }

    private fun deleteImage(imagePath: String) {
        val current = collectionState ?: return
        lifecycleScope.launch {
            kotlin.runCatching {
                collectionState = CoverCollectionManager.deleteImage(current, imagePath)
            }.onFailure {
                toastOnUi(it.localizedMessage)
            }
            collectionState?.let { title = it.name }
        }
    }
}
