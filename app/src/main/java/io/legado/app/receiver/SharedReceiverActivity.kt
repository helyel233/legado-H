package io.legado.app.receiver

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.help.book.TextBookImporter
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ExternalIntentSecurityGuard
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import io.legado.app.utils.DateFormatPool
import java.util.Date
import java.util.Locale

class SharedReceiverActivity : AppCompatActivity() {

    private val receivingType = "text/plain"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 文本成书弹窗展示时不能立即 finish，否则 dialog 随之销毁
        if (!initIntent()) {
            finish()
        }
    }

    /**
     * @return true 表示已弹出待交互的对话框，由后续流程负责 finish
     */
    @SuppressLint("ObsoleteSdkInt")
    private fun initIntent(): Boolean {
        if (ExternalIntentSecurityGuard.isBlockedFileUri(this, intent.data)) {
            toastOnUi(R.string.external_intent_private_path_blocked)
            return false
        }
        when {
            intent.action == Intent.ACTION_SEND && intent.type == receivingType -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let {
                    return dispose(it)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && intent.action == Intent.ACTION_PROCESS_TEXT
                    && intent.type == receivingType -> {
                intent.getStringExtra(Intent.EXTRA_PROCESS_TEXT)?.let {
                    return dispose(it)
                }
            }
            intent.getStringExtra("action") == "readAloud" -> {
                MediaButtonReceiver.readAloud(appCtx, false)
            }
        }
        return false
    }

    private fun dispose(text: String): Boolean {
        if (!ExternalIntentSecurityGuard.isTextPayloadWithinLimit(text)) {
            toastOnUi(R.string.external_intent_payload_too_large)
            return false
        }
        if (text.isBlank()) {
            return false
        }
        val urls = text.split("\\s".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        val result = StringBuilder()
        for (url in urls) {
            if (url.matches("http.+".toRegex()))
                result.append("\n").append(url.trim { it <= ' ' })
        }
        if (result.length > 1) {
            startActivity<MainActivity>()
            return false
        }
        if (text.length >= textToBookMinLength) {
            showImportAsBookDialog(text)
            return true
        }
        SearchActivity.start(this, text)
        return false
    }

    private var importingAsBook = false

    private fun showImportAsBookDialog(text: String) {
        val firstLine = text.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val defaultName = firstLine.takeIf { it.isNotBlank() && it.length <= 30 }
            ?: appCtx.getString(R.string.i18n_final_shared_text_name, DateFormatPool.format("yyyyMMdd", Date(), Locale.US))
        showComposeConfirmDialog(
            title = getString(R.string.text_to_book),
            message = getString(R.string.text_to_book_message, text.length, defaultName),
            positiveText = getString(R.string.text_to_book_confirm),
            onPositive = {
                importingAsBook = true
                importAsBook(text, defaultName)
            },
            onDismissAction = {
                if (!importingAsBook) {
                    finish()
                }
            }
        )
    }

    private fun importAsBook(text: String, bookName: String) {
        lifecycleScope.launch {
            val book = withContext(IO) {
                TextBookImporter.import(text, bookName)
            }
            if (book != null) {
                toastOnUi(R.string.text_to_book_done)
                startActivity<ReadBookActivity> {
                    putExtra("bookUrl", book.bookUrl)
                }
            } else {
                toastOnUi(R.string.text_to_book_failed)
            }
            finish()
        }
    }

    companion object {
        /** 非链接文本达到该长度时提供存为本地书籍 */
        const val textToBookMinLength = 300
    }
}