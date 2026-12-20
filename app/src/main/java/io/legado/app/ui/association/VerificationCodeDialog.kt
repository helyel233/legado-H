package io.legado.app.ui.association

import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.viewModels
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.help.source.SourceVerificationHelp
import io.legado.app.model.ImageProvider
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.showDialogFragment

/**
 * 图片验证码对话框
 * 结果保存在内存中
 * val key = "${sourceOrigin ?: ""}_verificationResult"
 * CacheManager.get(key)
 */
class VerificationCodeDialog() : ComposeDialogFragment() {

    constructor(
        imageUrl: String,
        sourceOrigin: String? = null,
        sourceName: String? = null,
        sourceType: Int
    ) : this() {
        arguments = Bundle().apply {
            putString("imageUrl", imageUrl)
            putString("sourceOrigin", sourceOrigin)
            putString("sourceName", sourceName)
            putInt("sourceType", sourceType)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    val viewModel by viewModels<VerificationCodeViewModel>()
    private var sourceOrigin: String? = null
    private var sourceName by mutableStateOf<String?>(null)
    private var imageUrl by mutableStateOf<String?>(null)
    private var verificationCode by mutableStateOf("")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    val currentUrl = imageUrl
                    AppDialogFrame(
                        title = stringResource(R.string.input_verification_code),
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                sourceName?.takeIf { it.isNotBlank() }?.let { name ->
                                    Text(
                                        text = name,
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                if (!currentUrl.isNullOrBlank()) {
                                    AndroidView(
                                        factory = { ctx ->
                                            AppCompatImageView(ctx).apply {
                                                scaleType = ImageView.ScaleType.FIT_CENTER
                                                contentDescription = ctx.getString(R.string.verification_code)
                                            }
                                        },
                                        update = { imageView ->
                                            if (imageView.tag != currentUrl) {
                                                imageView.tag = currentUrl
                                                loadImageInto(imageView, currentUrl, sourceOrigin)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(100.dp)
                                            .clickable {
                                                showDialogFragment(PhotoDialog(currentUrl, sourceOrigin))
                                            }
                                    )
                                }
                                AppDialogTextField(
                                    value = verificationCode,
                                    onValueChange = { verificationCode = it },
                                    label = stringResource(R.string.verification_code),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitCode() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.disable_source),
                                        palette = palette,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = {
                                            viewModel.disableSource {
                                                dismissAllowingStateLoss()
                                            }
                                        }
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.delete_source),
                                        palette = palette,
                                        danger = true,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = ::confirmDeleteSource
                                    )
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.cancel),
                                palette = palette,
                                cornerRadius = style.actionRadius,
                                onClick = { dismissAllowingStateLoss() }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ok),
                                palette = palette,
                                primary = true,
                                cornerRadius = style.actionRadius,
                                onClick = ::submitCode
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val args = arguments ?: return
        viewModel.initData(args)
        sourceName = args.getString("sourceName")
        sourceOrigin = args.getString("sourceOrigin")
        imageUrl = args.getString("imageUrl")
    }

    private fun loadImageInto(
        imageView: AppCompatImageView,
        url: String,
        sourceUrl: String?
    ) {
        ImageProvider.remove(url)
        ImageLoader.loadBitmap(requireContext(), url).apply {
            sourceUrl?.let {
                apply(RequestOptions().set(OkHttpModelLoader.sourceOriginOption, it))
            }
        }.error(R.drawable.image_loading_error)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(true)
            .listener(object : RequestListener<Bitmap> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Bitmap?>,
                    isFirstResource: Boolean
                ): Boolean {
                    return false
                }

                override fun onResourceReady(
                    resource: Bitmap,
                    model: Any,
                    target: Target<Bitmap?>?,
                    dataSource: DataSource,
                    isFirstResource: Boolean
                ): Boolean {
                    val targetConfig = resource.config?.takeIf {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || it != Bitmap.Config.HARDWARE
                    } ?: Bitmap.Config.ARGB_8888
                    runCatching { resource.copy(targetConfig, true) }.getOrNull()?.let {
                        ImageProvider.put(url, it)
                    }
                    return false
                }
            })
            .into(imageView)
    }

    private fun submitCode() {
        sourceOrigin?.let { origin ->
            SourceVerificationHelp.setResult(origin, verificationCode)
        }
        dismissAllowingStateLoss()
    }

    private fun confirmDeleteSource() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + viewModel.sourceName,
            dangerPositive = true,
            onPositive = {
                viewModel.deleteSource {
                    dismissAllowingStateLoss()
                }
            }
        )
    }

    override fun onDestroy() {
        sourceOrigin?.let { SourceVerificationHelp.checkResult(it) }
        super.onDestroy()
        activity?.finish()
    }
}
