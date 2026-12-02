package io.legado.app.ui.widget.dialog

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.help.book.BookHelp
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.help.illustration.IllustrationHelp
import io.legado.app.model.BookCover
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.image.PhotoView
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 全屏查看媒体：图片 / 视频。
 *
 * 多图/多视频可左右滑动，滑走即停止播放；单个视频不可滑动，可横屏。
 * 配图图片长按从底部弹出"保存到相册"。
 */
class PhotoDialog() : ComposeDialogFragment() {

    constructor(src: String, sourceOrigin: String? = null, isBook: Boolean = false) : this() {
        arguments = Bundle().apply {
            putStringArrayList("srcs", arrayListOf(src))
            putInt("position", 0)
            putString("sourceOrigin", sourceOrigin)
            putBoolean("isBook", isBook)
        }
    }

    constructor(
        srcs: List<String>,
        position: Int = 0,
        sourceOrigin: String? = null,
        isBook: Boolean = false
    ) : this() {
        arguments = Bundle().apply {
            putStringArrayList("srcs", ArrayList(srcs))
            putInt("position", position)
            putString("sourceOrigin", sourceOrigin)
            putBoolean("isBook", isBook)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogWindowAnimations: Int = 0

    private val srcs by lazy {
        arguments?.getStringArrayList("srcs").orEmpty()
    }

    private var currentPage = 0
    private val players = hashMapOf<Int, ExoPlayer>()
    private var isLandscape = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val initialPage = if (srcs.isEmpty()) 0 else {
            (arguments?.getInt("position") ?: 0).coerceIn(0, srcs.size - 1)
        }
        currentPage = initialPage
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    // 全屏看图背景固定黑色，不受主题 dialogSurface 覆盖影响
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        if (srcs.isNotEmpty()) {
                            val pagerState = rememberPagerState(
                                initialPage = initialPage,
                                pageCount = { srcs.size }
                            )
                            LaunchedEffect(pagerState.currentPage) {
                                currentPage = pagerState.currentPage
                                // 滑走即停止播放：只保留当前页播放
                                players.forEach { (pos, player) ->
                                    player.playWhenReady = pos == currentPage
                                }
                            }
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = srcs.size > 1,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                val src = srcs[page]
                                if (IllustrationHelp.isVideoSrc(src)) {
                                    VideoPagerPage(page = page, src = src)
                                } else {
                                    ImagePagerPage(src = src)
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
        if (srcs.isEmpty()) {
            dismissAllowingStateLoss()
        }
    }

    @Composable
    private fun ImagePagerPage(src: String) {
        AndroidView(
            factory = { ctx ->
                PhotoView(ctx).apply {
                    // 单击图片关闭全屏返回阅读页；PhotoView 内部单击与双击/缩放/长按互不冲突
                    setOnClickListener { dismissAllowingStateLoss() }
                    setOnLongClickListener {
                        if (src.startsWith(IllustrationHelp.SRC_PREFIX)) {
                            showSaveSheet(src)
                            true
                        } else {
                            false
                        }
                    }
                }
            },
            update = { photoView ->
                if (photoView.tag != src) {
                    photoView.tag = src
                    loadImage(photoView, src)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    @OptIn(UnstableApi::class)
    @Composable
    private fun VideoPagerPage(page: Int, src: String) {
        val context = LocalContext.current
        val player = remember(page, src) {
            val file = ReadBook.book?.let { IllustrationHelp.getImageFile(it, src) }
            if (file != null && file.exists()) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                    prepare()
                    playWhenReady = page == currentPage
                }
            } else {
                null
            }
        }
        DisposableEffect(page, src, player) {
            if (player != null) {
                players.remove(page)?.release()
                players[page] = player
            }
            onDispose {
                if (player != null) {
                    if (players[page] === player) {
                        players.remove(page)
                    }
                    player.release()
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = true
                        controllerShowTimeoutMs = 0
                        this.player = player
                    }
                },
                update = { pv ->
                    if (pv.player !== player) {
                        pv.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = ::toggleLandscape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 12.dp)
                    .size(48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fullscreen),
                    contentDescription = stringResource(R.string.screen_landscape),
                    tint = Color.White
                )
            }
        }
    }

    private fun showSaveSheet(src: String) {
        showComposeChoiceListDialog(
            title = getString(R.string.save_image),
            labels = listOf(getString(R.string.illustration_save_to_album))
        ) { index ->
            if (index == 0) saveToAlbum(src)
        }
    }

    private fun saveToAlbum(src: String) {
        val book = ReadBook.book ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                IllustrationHelp.saveToAlbum(requireContext(), book, src)
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                toastOnUi(
                    if (ok) R.string.illustration_saved_to_album else R.string.illustration_save_failed
                )
            }
        }
    }

    override fun onDestroy() {
        players.values.forEach { it.release() }
        players.clear()
        if (isLandscape) {
            requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        super.onDestroy()
    }

    private fun toggleLandscape() {
        isLandscape = !isLandscape
        requireActivity().requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    @SuppressLint("CheckResult")
    private fun loadImage(photoView: PhotoView, src: String) {
        ImageProvider.get(src)?.let {
            photoView.setImageBitmap(it)
            return
        }
        val isBook = arguments?.getBoolean("isBook") == true
        val file = if (isBook) ReadBook.book?.let { book ->
            BookHelp.getImage(book, src)
        } else null
        if (file?.exists() == true) {
            ImageLoader.load(requireContext(), file)
                .error(R.drawable.image_loading_error)
                .dontTransform()
                .downsample(DownsampleStrategy.NONE)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .into(photoView)
        } else {
            ImageLoader.load(requireContext(), src).apply {
                arguments?.getString("sourceOrigin")?.let { sourceOrigin ->
                    apply(RequestOptions().set(OkHttpModelLoader.sourceOriginOption, sourceOrigin))
                }
            }.error(if (isBook) BookCover.defaultDrawable else R.drawable.image_loading_error)
                .dontTransform()
                .downsample(DownsampleStrategy.NONE)
                .into(photoView)
        }
    }
}
