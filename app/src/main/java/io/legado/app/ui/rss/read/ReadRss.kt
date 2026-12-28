package io.legado.app.ui.rss.read

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.app.help.coroutine.Coroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.constant.AppLog
import io.legado.app.constant.SourceType
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssReadRecord
import io.legado.app.data.entities.RssSource
import io.legado.app.exception.ContentEmptyException
import io.legado.app.model.rss.Rss
import io.legado.app.ui.video.VideoPlayerActivity
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity

object ReadRss {
    /**
     * 通过RSS历史记录点击阅读
     */
    fun readRss(activity: AppCompatActivity, record: RssReadRecord) {
        val type = record.type
        if (type == 0) {
            ReadRssActivity.start(
                activity,
                record.origin,
                record.title,
                link = record.record,
                sort = record.sort
            )
            return
        }
        if (type == 2) {
            activity.startActivity<VideoPlayerActivity> {
                putExtra("sourceKey", record.origin)
                putExtra("sourceType", SourceType.rss)
                putExtra("record", record.record)
            }
            return
        }
        readNoHtml(activity, record, type)
    }

    fun readRss(fragment: Fragment, rssArticle: RssArticle, rssSource: RssSource? = null) {
        readRss(
            context = fragment.requireContext(),
            rssArticle = rssArticle,
            startVideo = {
                fragment.startActivity<VideoPlayerActivity> {
                    putExtra("sourceKey", rssArticle.origin)
                    putExtra("sourceType", SourceType.rss)
                    putExtra("record", rssArticle.link)
                }
            },
            readNoHtmlBlock = { type ->
                readNoHtml(
                    scope = fragment.viewLifecycleOwner.lifecycleScope,
                    rssArticle = rssArticle,
                    fallbackLink = rssArticle.link,
                    rssSource = rssSource,
                    type = type,
                    requireNonBlankBody = true
                ) { url ->
                    fragment.showDialogFragment(PhotoDialog(url))
                }
            }
        )
    }

    fun readRss(activity: AppCompatActivity, rssArticle: RssArticle, rssSource: RssSource? = null) {
        readRss(
            context = activity,
            rssArticle = rssArticle,
            startVideo = {
                activity.startActivity<VideoPlayerActivity> {
                    putExtra("sourceKey", rssArticle.origin)
                    putExtra("sourceType", SourceType.rss)
                    putExtra("record", rssArticle.link)
                }
            },
            readNoHtmlBlock = { type ->
                readNoHtml(
                    scope = activity.lifecycleScope,
                    rssArticle = rssArticle,
                    fallbackLink = rssArticle.link,
                    rssSource = rssSource,
                    type = type,
                    requireNonBlankBody = true
                ) { url ->
                    activity.showDialogFragment(PhotoDialog(url))
                }
            }
        )
    }

    private inline fun readRss(
        context: android.content.Context,
        rssArticle: RssArticle,
        startVideo: () -> Unit,
        readNoHtmlBlock: (Int) -> Unit
    ) {
        val rssReadRecord = rssArticle.toRecord()
        Coroutine.async(Coroutine.defaultScope) {
            appDb.rssReadRecordDao.insertRecord(rssReadRecord)
        }
        val type = rssArticle.type
        if (type == 0) {
            //web网页
            ReadRssActivity.start(
                context,
                rssArticle.origin,
                rssArticle.title,
                link = rssArticle.link,
                sort = rssArticle.sort
            )
            return
        }
        if (type == 2) {
            //视频播放
            startVideo()
            return
        }
        readNoHtmlBlock(type)
    }

    private fun readNoHtml(activity: AppCompatActivity, record: RssReadRecord, type: Int) {
        readNoHtml(
            scope = activity.lifecycleScope,
            rssArticle = record.toRssArticle(),
            fallbackLink = record.record,
            rssSource = null,
            type = type,
            requireNonBlankBody = false
        ) { url ->
            activity.showDialogFragment(PhotoDialog(url))
        }
    }

    private fun readNoHtml(
        scope: CoroutineScope,
        rssArticle: RssArticle,
        fallbackLink: String,
        rssSource: RssSource?,
        type: Int,
        requireNonBlankBody: Boolean,
        showPhoto: (String) -> Unit
    ) {
        if (rssSource != null) {
            dispatchReadNoHtml(scope, rssArticle, fallbackLink, rssSource, type, requireNonBlankBody, showPhoto)
            return
        }
        scope.launch {
            val resolvedSource = withContext(Dispatchers.IO) {
                appDb.rssSourceDao.getByKey(rssArticle.origin)
            } ?: return@launch
            dispatchReadNoHtml(scope, rssArticle, fallbackLink, resolvedSource, type, requireNonBlankBody, showPhoto)
        }
    }

    private fun dispatchReadNoHtml(
        scope: CoroutineScope,
        rssArticle: RssArticle,
        fallbackLink: String,
        s: RssSource,
        type: Int,
        requireNonBlankBody: Boolean,
        showPhoto: (String) -> Unit
    ) {
        val ruleContent = s.ruleContent
        if (ruleContent.isNullOrBlank()) {
            when (type) {
                1 -> showPhoto(fallbackLink)
            }
        } else {
            Rss.getContent(scope, rssArticle, ruleContent, s)
                // 回调必须留在主线程：showDialogFragment 走 FragmentTransaction.commit，
                // 在 IO 线程执行会抛 IllegalStateException(Must be called from main thread)
                .onSuccess { body ->
                    if (requireNonBlankBody && body.isBlank()) {
                        throw ContentEmptyException("正文为空")
                    }
                    val url = NetworkUtils.getAbsoluteURL(fallbackLink, body)
                    when (type) {
                        1 -> showPhoto(url)
                    }
                }.onError {
                    AppLog.put("加载为链接的正文失败", it, true)
                }
        }
    }

}