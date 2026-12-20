package io.legado.app.ui.qrcode

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.viewbinding.ViewBinding
import com.google.zxing.Result
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.QRCodeUtils

class QrCodeActivity : BaseActivity<ViewBinding>(), ScanResultCallback {

    override val binding: ViewBinding by lazy {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(
                ComposeView(this@QrCodeActivity).apply {
                    id = View.generateViewId()
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        LegadoComposeTheme {
                            AppComposeTopBar(
                                title = stringResource(R.string.scan_qr_code),
                                onBack = { finish() },
                                actions = listOf(
                                    AppManagementAction(
                                        text = stringResource(R.string.gallery),
                                        showText = true,
                                        onClick = { selectQrImage.launch { mode = HandleFileContract.IMAGE } }
                                    )
                                )
                            )
                        }
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                FrameLayout(this@QrCodeActivity).apply {
                    id = R.id.fl_fragment
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        object : ViewBinding {
            override fun getRoot(): View = root
        }
    }

    private val selectQrImage = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val bitmap = decodeQrBitmap(uri)
            onScanResultCallback(bitmap?.let { QRCodeUtils.parseCodeResult(it) })
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val fTag = "qrCodeFragment"
        val qrCodeFragment = QrCodeFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.fl_fragment, qrCodeFragment, fTag)
            .commit()
    }

    override fun onScanResultCallback(result: Result?) {
        val intent = Intent()
        intent.putExtra("result", result?.text)
        setResult(RESULT_OK, intent)
        finish()
    }

    private fun decodeQrBitmap(uri: Uri): Bitmap? {
        return BitmapUtils.decodeBitmap(
            inputFactory = { contentResolver.openInputStream(uri) },
            width = MAX_QR_IMAGE_SIZE,
            height = MAX_QR_IMAGE_SIZE
        )
    }

    companion object {
        private const val MAX_QR_IMAGE_SIZE = 2048
    }

}
