package io.legado.app.ui.main.explore

import android.annotation.SuppressLint
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatSpinner
import androidx.collection.LruCache
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import com.google.android.flexbox.FlexboxLayout
import com.script.rhino.runScriptWithContext
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.data.entities.rule.ExploreKind.Type
import io.legado.app.databinding.ItemFilletTextBinding
import io.legado.app.databinding.ItemFindBookBinding
import io.legado.app.databinding.ItemFilletSelectorSingleBinding
import io.legado.app.databinding.ItemFilletCompleteTextBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.help.source.getExploreKindsVersion
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.glass.GLASS_SIGNATURE_TAG
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.ui.widget.text.AccentTextView
import io.legado.app.utils.InfoMap
import io.legado.app.utils.activity
import io.legado.app.utils.dpToPx
import io.legado.app.utils.gone
import io.legado.app.utils.setSelectionSafely
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.visible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.views.onLongClick
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.collections.set
import kotlin.text.isNullOrEmpty

internal object ExploreBindBatchPolicy {
    const val INITIAL_BATCH_SIZE = 24
    const val NEXT_BATCH_SIZE = 24

    fun nextRange(total: Int, renderedCount: Int): IntRange? {
        if (total <= 0 || renderedCount >= total) return null
        val start = renderedCount.coerceAtLeast(0)
        val batchSize = if (start == 0) INITIAL_BATCH_SIZE else NEXT_BATCH_SIZE
        return start until (start + batchSize).coerceAtMost(total)
    }
}

internal fun shouldRebindGlassBackground(
    lastSignature: String?,
    currentSignature: String,
    hasBackground: Boolean
): Boolean = !hasBackground || lastSignature != currentSignature

internal fun exploreKindsInFlightKey(
    sourceUrl: String,
    lastUpdateTime: Long,
    version: Long
): String = "$sourceUrl|$lastUpdateTime|$version"

internal fun normalizeExploreActionScript(action: String): String {
    var value = action.trim()
    if (value.startsWith("@js:", ignoreCase = true)) {
        return value.substring(4).trim()
    }
    if (value.startsWith("<js>", ignoreCase = true) && value.endsWith("</js>", ignoreCase = true)) {
        return value.substring(4, value.length - 5).trim()
    }
    value = when {
        value.startsWith("{\\{") && value.endsWith("}}") -> value.substring(3, value.length - 2)
        value.startsWith("{{") && value.endsWith("}}") -> value.substring(2, value.length - 2)
        value.startsWith("{") && value.endsWith("}") && isExploreExecutableObjectScript(value) ->
            value.substring(1, value.length - 1)
        else -> value
    }
    return value.trim()
}

private fun isExploreExecutableObjectScript(value: String): Boolean {
    return value.contains("java.", ignoreCase = true) ||
        value.contains("source.", ignoreCase = true) ||
        value.contains("infoMap", ignoreCase = true)
}

class ExploreAdapter(context: Context, val callBack: CallBack) :
    RecyclerAdapter<BookSourcePart, ItemFindBookBinding>(context) {
    private data class FlexboxBindState(
        var token: Long = 0L,
        var boundSourceUrl: String? = null,
        var boundKinds: List<ExploreKind>? = null,
        var completed: Boolean = false
    )

    companion object {
        val exploreInfoMapList = LruCache<String, InfoMap>(99)

        fun trimMemory(aggressive: Boolean) {
            val cleanKeys = exploreInfoMapList.snapshot()
                .entries
                .filter { !it.value.needSave }
                .map { it.key }
            if (cleanKeys.isEmpty()) return
            val evictCount = if (aggressive) cleanKeys.size else cleanKeys.size / 2
            for (i in 0 until evictCount) {
                val key = cleanKeys[i]
                val current = exploreInfoMapList[key]
                if (current != null && !current.needSave) {
                    exploreInfoMapList.remove(key)
                }
            }
        }
    }
    private var modernMenuPopup: ModernActionPopup.Handle? = null
    private val recycler = arrayListOf<TextView>()
    private val textRecycler = arrayListOf<AutoCompleteTextView>()
    private val selectRecycler = arrayListOf<LinearLayout>()

    private var exIndex = -1
    /** 展开行的源 URL：exIndex 会随数据集变化漂移，锚定/恢复都以它为准 */
    var expandedSourceUrl: String? = null
        private set
    /** 视图重建后待恢复的（展开源, 滚动位置），首个非空列表落地时消费 */
    private var pendingViewRestore: Pair<String?, Int>? = null
    private var scrollTo = -1
    private var lastClickTime: Long = 0
    private val sourceCache = LruCache<String, BookSource>(32)
    private val sourceKinds = LruCache<String, List<ExploreKind>>(32)
    private val sourceKindsVersions = ConcurrentHashMap<String, Long>()
    private val inFlightKinds = ConcurrentHashMap<String, CompletableDeferred<Pair<BookSource?, List<ExploreKind>>>>()
    private val inFlightViewNames = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private var saveInfoMapJob: Job? = null

    override fun getViewBinding(parent: ViewGroup): ItemFindBookBinding {
        return ItemFindBookBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemFindBookBinding,
        item: BookSourcePart,
        payloads: MutableList<Any>
    ) {
        binding.run {
            // 书源名行毛玻璃背景：三档材质与底栏共用同一套预设参数，
            // 玻璃档强度为 0 / 设备降级时返回 null，保留默认透明背景；
            // 无玻璃档返回底栏 solid 同款实底壳层，不受强度 0 影响，也不走这里的回退。
            // 注意：行内禁止使用 StableLiquidGlassView（每帧按采样源整树录制 RenderNode，
            // 行内绑定会让宿主 RecyclerView 重入录制直接 native 崩溃，见 1.25.9 修复）。
            val glassSig = exploreGlassSignature()
            val lastTitleSig = llTitle.getTag(GLASS_SIGNATURE_TAG) as? String
            if (shouldRebindGlassBackground(lastTitleSig, glassSig, llTitle.background != null)) {
                llTitle.background = GlassSurface.rowBackground(
                    llTitle,
                    GlassSamplingDomain.WALLPAPER
                ) ?: ContextCompat.getDrawable(context, R.drawable.bg_find_book_group)
                llTitle.setTag(GLASS_SIGNATURE_TAG, glassSig)
            }
            if (holder.layoutPosition == itemCount - 1) {
                root.setPadding(16.dpToPx(), 12.dpToPx(), 16.dpToPx(), 12.dpToPx())
            } else {
                root.setPadding(16.dpToPx(), 12.dpToPx(), 16.dpToPx(), 0)
            }
            if (payloads.isEmpty()) {
                tvName.text = item.bookSourceName
            }
            //展开判定须校验该位置的源仍是当初展开的源：
            //exIndex 是位置，数据集变化（diff/置顶/删除）后可能已漂移到别的源
            val expandedHere = exIndex == holder.layoutPosition &&
                getItemByLayoutPosition(exIndex)?.bookSourceUrl == item.bookSourceUrl
            if (expandedHere) {
                ivStatus.setImageResource(R.drawable.ic_arrow_down)
                evictIfStale(item.bookSourceUrl, item.lastUpdateTime)
                val cachedKinds = sourceKinds.get(item.bookSourceUrl)
                val cachedSource = sourceCache.get(item.bookSourceUrl)
                val state = getFlexboxBindState(flexbox)
                if (state.completed &&
                    state.boundSourceUrl == item.bookSourceUrl &&
                    flexbox.childCount > 0 &&
                    cachedKinds != null &&
                    cachedSource != null &&
                    state.boundKinds === cachedKinds
                ) {
                    flexbox.children.forEach { it.applyGlassControlBackground(glassSig) }
                    rotateLoading.gone()
                    flexbox.visible()
                    if (scrollTo >= 0) {
                        callBack.scrollTo(scrollTo)
                        scrollTo = -1
                    }
                    return@run
                }
                if (!cachedKinds.isNullOrEmpty() && cachedSource != null) {
                    rotateLoading.gone()
                    upKindList(this@run, item, cachedSource, cachedKinds, exIndex)
                    if (scrollTo >= 0) {
                        callBack.scrollTo(scrollTo)
                        scrollTo = -1
                    }
                } else {
                    rotateLoading.loadingColor = context.accentColor
                    rotateLoading.visible()
                    Coroutine.async(callBack.scope) {
                        loadExploreKinds(item)
                    }.onSuccess { (bookSource, kindList) ->
                        //异步期间行可能被复用为其它源，校验位置与源后再注入，避免错行与错误点击
                        if (holder.layoutPosition == exIndex &&
                            getItemByLayoutPosition(exIndex)?.bookSourceUrl == item.bookSourceUrl
                        ) {
                            upKindList(this@run, item, bookSource, kindList, exIndex)
                        }
                    }.onFinally {
                        rotateLoading.gone()
                        if (scrollTo >= 0) {
                            callBack.scrollTo(scrollTo)
                            scrollTo = -1
                        }
                    }
                }
            } else kotlin.runCatching {
                ivStatus.setImageResource(R.drawable.ic_arrow_right)
                rotateLoading.gone()
                recyclerFlexbox(flexbox)
                flexbox.gone()
            }
        }
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun upKindList(
        binding: ItemFindBookBinding,
        item: BookSourcePart,
        source: BookSource?,
        kinds: List<ExploreKind>,
        exIndex: Int
    ) {
        val flexbox = binding.flexbox
        val glassSig = exploreGlassSignature()
        recyclerFlexbox(flexbox)
        val state = getFlexboxBindState(flexbox)
        val bindToken = ++state.token
        state.boundSourceUrl = item.bookSourceUrl
        state.boundKinds = kinds
        state.completed = false
        if (kinds.isEmpty()) {
            //解析不到分类时给一行提示，而不是无声的空白展开行（下拉刷新可重试）
            kotlin.runCatching {
                // 复用同一条创建路径，提示条也跟随材质，不会退化成硬编码纯色块
                val tv = getFlexboxChild(flexbox, glassSig)
                flexbox.addView(tv)
                flexbox.visible()
                tv.text = context.getString(R.string.explore_kinds_empty)
                tv.gravity = Gravity.CENTER
                tv.isClickable = false
                tv.setOnTouchListener(null)
                tv.alpha = 0.65f
                state.completed = true
            }
            return
        }
        val sourceUrl = item.bookSourceUrl
        kotlin.runCatching {
            flexbox.visible()
            val infoMap by lazy {
                exploreInfoMapList[sourceUrl] ?:  InfoMap(sourceUrl).also {
                    exploreInfoMapList.put(sourceUrl, it)
                }
            }
            val reUiCount = AtomicInteger(0)
            val triggerRefresh = { refreshExplore(item, exIndex, binding) }
            val jsCallback = object : SourceLoginJsExtensions.Callback {
                override fun upUiData(data: Map<String, Any?>?) {
                }

                override fun reUiView(deltaUp: Boolean) {
                    reUiCount.incrementAndGet()
                    // evalButtonClick 在 IO 线程运行，切回主线程再操作 View 避免 CalledFromWrongThreadException
                    callBack.scope.launch(Main) {
                        triggerRefresh()
                    }
                }
            }
            val sourceJsExtensions by lazy {
                SourceLoginJsExtensions(
                    context as? AppCompatActivity,
                    source,
                    callback = jsCallback
                )
            }
            fun appendKindView(kind: ExploreKind) {
                val type = kind.type
                val title = kind.title
                val viewName = kind.viewName
                when (type) {
                    Type.url -> {
                        val tv = getFlexboxChild(flexbox, glassSig)
                        flexbox.addView(tv)
                        kind.style().apply {
                            when (this.layout_justifySelf) {
                                "flex_start" -> tv.gravity = Gravity.START
                                "flex_end" -> tv.gravity = Gravity.END
                                else -> tv.gravity = Gravity.CENTER
                            }
                            apply(tv)
                        }
                        if (viewName == null) {
                            tv.text = title
                        } else if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
                            val n = viewName.substring(1, viewName.length - 1)
                            tv.text = n
                        } else {
                            tv.text = title
                            Coroutine.async(callBack.scope, IO) {
                                evalUiJs(viewName, source, infoMap)
                            }.onSuccess { n ->
                                if (n.isNullOrEmpty()) {
                                    tv.text = "null"
                                } else {
                                    tv.text = n
                                }
                            }.onError { _ ->
                                tv.text = "err"
                            }
                        }
                        tv.setOnClickListener {// 辅助触发无障碍功能正常
                            val url = kind.url ?: return@setOnClickListener
                            if (kind.title.startsWith("ERROR:")) {
                                it.activity?.showDialogFragment(TextDialog("ERROR", url))
                            } else {
                                callBack.openExplore(sourceUrl, kind.title, url)
                            }
                        }
                        tv.setOnTouchListener { view, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN -> {
                                    view.isSelected = true
                                }
                                MotionEvent.ACTION_UP -> {
                                    view.isSelected = false
                                    val upTime = System.currentTimeMillis()
                                    if (upTime - lastClickTime < 200) {
                                        return@setOnTouchListener true
                                    }
                                    lastClickTime = upTime
                                    val url = kind.url?.takeIf { it.isNotBlank() } ?: return@setOnTouchListener true
                                    if (kind.title.startsWith("ERROR:")) {
                                        view.activity?.showDialogFragment(TextDialog("ERROR", url))
                                    } else {
                                        callBack.openExplore(sourceUrl, kind.title, url)
                                    }
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    view.isSelected = false
                                }
                            }
                            return@setOnTouchListener true
                        }
                    }

                    Type.button -> {
                        val tv = getFlexboxChild(flexbox, glassSig)
                        flexbox.addView(tv)
                        kind.style().apply {
                            when (this.layout_justifySelf) {
                                "flex_start" -> tv.gravity = Gravity.START
                                "flex_end" -> tv.gravity = Gravity.END
                                else -> tv.gravity = Gravity.CENTER
                            }
                            apply(tv)
                        }
                        if (viewName == null) {
                            tv.text = title
                        } else if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
                            val n = viewName.substring(1, viewName.length - 1)
                            tv.text = n
                        } else {
                            tv.text = title
                            Coroutine.async(callBack.scope, IO) {
                                evalUiJs(viewName, source, infoMap)
                            }.onSuccess { n ->
                                if (n.isNullOrEmpty()) {
                                    tv.text = "null"
                                } else {
                                    tv.text = n
                                }
                            }.onError{ _ ->
                                tv.text = "err"
                            }
                        }
                        tv.setOnClickListener {
                            val action = kind.action?.takeIf { it.isNotBlank() } ?: return@setOnClickListener
                            callBack.scope.launch(IO) {
                                evalButtonClick(action, source, infoMap, title, sourceJsExtensions, reUiCount, triggerRefresh)
                            }
                        }
                        tv.setOnTouchListener { view, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN -> {
                                    view.isSelected = true
                                }
                                MotionEvent.ACTION_UP -> {
                                    view.isSelected = false
                                    val upTime = System.currentTimeMillis()
                                    if (upTime - lastClickTime < 200) {
                                        return@setOnTouchListener true
                                    }
                                    lastClickTime = upTime
                                    val action = kind.action?.takeIf { it.isNotBlank() } ?: return@setOnTouchListener true
                                    callBack.scope.launch(IO) {
                                        evalButtonClick(action, source, infoMap, title, sourceJsExtensions, reUiCount, triggerRefresh)
                                    }
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    view.isSelected = false
                                }
                            }
                            return@setOnTouchListener true
                        }
                    }

                    Type.text -> {
                        val ti = getFlexboxChildText(flexbox, glassSig)
                        flexbox.addView(ti)
                        kind.style().apply {
                            when (this.layout_justifySelf) {
                                "center" -> ti.gravity = Gravity.CENTER
                                "flex_end" -> ti.gravity = Gravity.END
                                else -> ti.gravity = Gravity.START
                            }
                            apply(ti)
                        }
                        if (viewName == null) {
                            ti.hint = title
                        } else if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
                            val n = viewName.substring(1, viewName.length - 1)
                            ti.hint = n
                        } else {
                            ti.hint = title
                            Coroutine.async(callBack.scope, IO) {
                                evalUiJs(viewName, source, infoMap)
                            }.onSuccess { n ->
                                if (n.isNullOrEmpty()) {
                                    ti.hint = "null"
                                } else {
                                    ti.hint = n
                                }
                            }.onError{ _ ->
                                ti.hint = "err"
                            }
                        }
                        //先移除可能残留的旧 watcher，防止异步回收未完成时旧闭包被 setText 误触发
                        (ti.getTag(R.id.text_watcher) as? TextWatcher)?.let {
                            ti.removeTextChangedListener(it)
                        }
                        ti.setText(infoMap[title])
                        var actionJob: Job? = null
                        val watcher = object : TextWatcher {
                            var content: String? = null
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                                content = s.toString()
                            }

                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                            override fun afterTextChanged(s: Editable?) {
                                val reContent = s.toString()
                                infoMap[title] = reContent
                                if (kind.action != null && reContent != content) {
                                    actionJob?.cancel()
                                    actionJob = callBack.scope.launch(IO) {
                                        delay(600) //防抖
                                        evalButtonClick(kind.action, source, infoMap, title, sourceJsExtensions, reUiCount, triggerRefresh)
                                        content = reContent
                                    }
                                }
                            }
                        }
                        ti.setTag(R.id.text_watcher, watcher)
                        ti.addTextChangedListener(watcher)
                    }

                    Type.toggle -> {
                        var newName = title
                        var left = true
                        val tv = getFlexboxChild(flexbox, glassSig)
                        flexbox.addView(tv)
                        kind.style().apply {
                            when (this.layout_justifySelf) {
                                "flex_start" -> tv.gravity = Gravity.START
                                "flex_end" -> tv.gravity = Gravity.END
                                "right" -> left = false
                                else -> tv.gravity = Gravity.CENTER
                            }
                            apply(tv)
                        }
                        val chars = kind.chars?.filterNotNull() ?: listOf("chars","is null")
                        val infoV = infoMap[title]
                        var char = if (infoV.isNullOrEmpty()) {
                            (kind.default ?: chars[0]).also {
                                infoMap[title] = it
                            }
                        } else {
                            infoV
                        }
                        if (viewName == null) {
                            tv.text = if (left) char + title else title + char
                        } else if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
                            val n = viewName.substring(1, viewName.length - 1)
                            newName = n
                            tv.text = if (left) char + n else n + char
                        } else {
                            tv.text = if (left) char + title else title + char
                            Coroutine.async(callBack.scope, IO) {
                                evalUiJs(viewName, source, infoMap)
                            }.onSuccess { n ->
                                if (n.isNullOrEmpty()) {
                                    tv.text = char + "null"
                                } else {
                                    newName = n
                                    tv.text = if (left) char + n else n + char
                                }
                            }.onError{ _ ->
                                tv.text = char + "err"
                            }
                        }
                        tv.setOnClickListener {
                            val currentIndex = chars.indexOf(char)
                            val nextIndex = (currentIndex + 1) % chars.size
                            char = chars.getOrNull(nextIndex) ?: ""
                            infoMap[title] = char
                            tv.text = if (left) char + newName else newName + char
                            val action = kind.action?.takeIf { it.isNotBlank() } ?: return@setOnClickListener
                            callBack.scope.launch(IO) {
                                evalButtonClick(action, source, infoMap, title, sourceJsExtensions, reUiCount, triggerRefresh)
                            }
                        }
                        tv.setOnTouchListener { view, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN -> {
                                    view.isSelected = true
                                }
                                MotionEvent.ACTION_UP -> {
                                    view.isSelected = false
                                    val upTime = System.currentTimeMillis()
                                    if (upTime - lastClickTime < 200) {
                                        return@setOnTouchListener true
                                    }
                                    lastClickTime = upTime
                                    val currentIndex = chars.indexOf(char)
                                    val nextIndex = (currentIndex + 1) % chars.size
                                    char = chars.getOrNull(nextIndex) ?: ""
                                    infoMap[title] = char
                                    tv.text = if (left) char + newName else newName + char
                                    val action = kind.action?.takeIf { it.isNotBlank() } ?: return@setOnTouchListener true
                                    callBack.scope.launch(IO) {
                                        evalButtonClick(action, source, infoMap, title, sourceJsExtensions, reUiCount, triggerRefresh)
                                    }
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    view.isSelected = false
                                }
                            }
                            return@setOnTouchListener true
                        }
                    }

                    Type.select -> {
                        val sl = getFlexboxChildSelect(flexbox, glassSig)
                        flexbox.addView(sl)
                        kind.style().apply {
                            when (this.layout_justifySelf) {
                                "flex_start" -> sl.gravity = Gravity.START
                                "flex_end" -> sl.gravity = Gravity.END
                                else -> sl.gravity = Gravity.CENTER
                            }
                            apply(sl)
                        }
                        val spName = sl.findViewById<AccentTextView>(R.id.sp_name)
                        if (viewName == null) {
                            spName.text = title
                        } else if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
                            val n = viewName.substring(1, viewName.length - 1)
                            spName.text = n
                        } else {
                            spName.text = title
                            Coroutine.async(callBack.scope, IO) {
                                evalUiJs(viewName, source, infoMap)
                            }.onSuccess { n ->
                                if (n.isNullOrEmpty()) {
                                    spName.text = "null"
                                } else {
                                    spName.text = n
                                }
                            }.onError{ _ ->
                                spName.text = "err"
                            }
                        }
                        val chars = kind.chars?.filterNotNull() ?: listOf("chars","is null")
                        val adapter = ArrayAdapter(
                            context,
                            R.layout.item_text_common,
                            chars
                        )
                        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown)
                        val selector = sl.findViewById<AppCompatSpinner>(R.id.sp_type)
                        selector.adapter = adapter
                        val infoV = infoMap[title]
                        val char = if (infoV.isNullOrEmpty()) {
                            (kind.default ?: chars[0]).also {
                                infoMap[title] = it
                            }
                        } else {
                            infoV
                        }
                        val initialIndex = if (chars.isEmpty()) -1 else chars.indexOf(char).coerceIn(0, chars.lastIndex)
                        // 旧值已不在选项里：先对齐到实际显示项，避免下拉显示与 infoMap 长期不一致
                        chars.getOrNull(initialIndex)?.let { shown ->
                            if (shown != char) infoMap[title] = shown
                        }
                        selector.setSelectionSafely(initialIndex)
                        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                            var lastSelectedPosition = initialIndex
                            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                                if (position !in chars.indices || position == lastSelectedPosition) {
                                    return
                                }
                                lastSelectedPosition = position
                                infoMap[title] = chars[position]
                                callBack.scope.launch(IO) {
                                    infoMap.saveNow()
                                    val action = kind.action?.takeIf { it.isNotBlank() }
                                    if (action != null) {
                                        evalButtonClick(
                                            action,
                                            source,
                                            infoMap,
                                            title,
                                            sourceJsExtensions,
                                            reUiCount,
                                            triggerRefresh,
                                            forceRefresh = true
                                        )
                                    } else {
                                        withContext(Main) {
                                            triggerRefresh()
                                        }
                                    }
                                }
                            }
                            override fun onNothingSelected(parent: AdapterView<*>?) {
                            }
                        }
                    }
                }
            }
            fun bindChunk(renderedCount: Int) {
                val range = ExploreBindBatchPolicy.nextRange(kinds.size, renderedCount)
                if (range == null) {
                    state.completed = true
                    return
                }
                for (i in range) {
                    appendKindView(kinds[i])
                }
                val nextRendered = range.last + 1
                if (nextRendered >= kinds.size) {
                    state.completed = true
                } else {
                    flexbox.postOnAnimation {
                        if (state.token != bindToken || !flexbox.isAttachedToWindow) {
                            return@postOnAnimation
                        }
                        kotlin.runCatching {
                            bindChunk(nextRendered)
                        }
                    }
                }
            }
            bindChunk(0)
        }
    }

    private suspend fun evalUiJs(jsStr: String, source: BookSource?, infoMap: InfoMap): String? {
        val source = source ?: return null
        // 去重键必须包含 infoMap：exploreUi 脚本读取 infoMap 渲染，同一 (url, js)
        // 在选择变更后重绑时 infoMap 已变，若复用变更前的在途任务会拿回旧 UI
        val cacheKey = "${source.bookSourceUrl}\u001F$jsStr\u001F${infoMap.hashCode()}"
        inFlightViewNames[cacheKey]?.let { return it.await() }
        val deferred = CompletableDeferred<String?>()
        val prev = inFlightViewNames.putIfAbsent(cacheKey, deferred)
        if (prev != null) {
            return prev.await()
        }
        try {
            val result = try {
                runScriptWithContext {
                    source.evalJS(jsStr) {
                        put("infoMap", infoMap)
                    }.toString()
                }
            } catch (e: Exception) {
                AppLog.put(source.getTag() + " exploreUi err:" + (e.localizedMessage ?: e.toString()), e)
                null
            }
            deferred.complete(result)
            return result
        } finally {
            inFlightViewNames.remove(cacheKey)
        }
    }

    private suspend fun evalButtonClick(
        jsStr: String,
        source: BaseSource?,
        infoMap: InfoMap,
        name: String,
        java: SourceLoginJsExtensions,
        reUiCount: AtomicInteger? = null,
        onStateChanged: (() -> Unit)? = null,
        forceRefresh: Boolean = false
    ) {
        val source = source ?: return
        val sourceKey = source.getKey()
        val beforeVersion = getExploreKindsVersion(sourceKey)
        val beforeReUi = reUiCount?.get() ?: 0
        val script = normalizeExploreActionScript(jsStr)
        try {
            runScriptWithContext {
                source.evalJS(script) {
                    put("java", java)
                    put("infoMap", infoMap)
                }
            }
        } catch (e: Exception) {
            AppLog.put("ExploreUI Button $name JavaScript error", e)
        }
        if (onStateChanged != null &&
            (forceRefresh || getExploreKindsVersion(sourceKey) != beforeVersion) &&
            (reUiCount == null || reUiCount.get() == beforeReUi)
        ) {
            withContext(Main) {
                onStateChanged()
            }
        }
    }

    @Synchronized
    private fun getFlexboxChild(flexbox: FlexboxLayout, glassSig: String): TextView {
        // 回收复用的控件也按签名决定是否重铺主题/玻璃背景，避免重复创建 Drawable 与重绑跟踪
        return (if (recycler.isEmpty()) {
            ItemFilletTextBinding.inflate(inflater, flexbox, false).root
        } else {
            recycler.removeAt(recycler.lastIndex)
        }).apply {
            applyGlassControlBackground(glassSig)
        }
    }

    @Synchronized
    private fun getFlexboxChildText(flexbox: FlexboxLayout, glassSig: String): AutoCompleteTextView {
        return (if (textRecycler.isEmpty()) {
            ItemFilletCompleteTextBinding.inflate(inflater, flexbox, false).root
        } else {
            textRecycler.removeAt(textRecycler.lastIndex)
        }).apply {
            applyGlassControlBackground(glassSig)
        }
    }

    @Synchronized
    private fun getFlexboxChildSelect(flexbox: FlexboxLayout, glassSig: String): LinearLayout {
        return (if (selectRecycler.isEmpty()) {
            ItemFilletSelectorSingleBinding.inflate(inflater, flexbox, false).root
        } else {
            selectRecycler.removeAt(selectRecycler.lastIndex)
        }).apply {
            applyGlassControlBackground(glassSig)
        }
    }

    /**
     * 展开行内部小控件背景：与书源名行、底栏同一份材质与同一条降级矩阵
     * （液态 / 硬件高斯 / 软件预模糊 / 实底），跟随三档预设与滑杆。
     * 统一走 [GlassSurface.filletControlBackground]：设备降级（墨水屏 / 低内存）时
     * 玻璃入口返回 null，回退主题纯色控件背景，行为与改造前一致。
     */
    private fun exploreGlassSignature(): String =
        "${GlassSurface.configSignature(context)}|${ThemeConfig.hasUsableBgImage(context)}|${AppConfig.isEInkMode}"

    private fun View.applyGlassControlBackground(glassSig: String) {
        val lastSig = getTag(GLASS_SIGNATURE_TAG) as? String
        if (!shouldRebindGlassBackground(lastSig, glassSig, background != null)) return
        background = GlassSurface.filletControlBackground(this, GlassSamplingDomain.WALLPAPER)
        setTag(GLASS_SIGNATURE_TAG, glassSig)
    }

    private fun getFlexboxBindState(flexbox: FlexboxLayout): FlexboxBindState {
        return (flexbox.getTag(R.id.tag1) as? FlexboxBindState) ?: FlexboxBindState().also {
            flexbox.setTag(R.id.tag1, it)
        }
    }

    private fun invalidateFlexboxBindState(flexbox: FlexboxLayout) {
        val state = getFlexboxBindState(flexbox)
        state.token++
        state.boundSourceUrl = null
        state.boundKinds = null
        state.completed = false
    }

    override fun onViewRecycled(holder: ItemViewHolder) {
        super.onViewRecycled(holder)
        (holder.binding as? ItemFindBookBinding)?.let {
            recyclerFlexbox(it.flexbox)
        }
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        clearFlexboxPools()
    }

    @Synchronized
    private fun clearFlexboxPools() {
        for (view in recycler) {
            GlassSurface.releaseBackgroundTracking(view)
            view.setTag(GLASS_SIGNATURE_TAG, null)
        }
        recycler.clear()
        for (view in textRecycler) {
            GlassSurface.releaseBackgroundTracking(view)
            view.setTag(GLASS_SIGNATURE_TAG, null)
        }
        textRecycler.clear()
        for (view in selectRecycler) {
            GlassSurface.releaseBackgroundTracking(view)
            view.setTag(GLASS_SIGNATURE_TAG, null)
        }
        selectRecycler.clear()
    }

    @Synchronized
    private fun recyclerFlexbox(flexbox: FlexboxLayout) {
        invalidateFlexboxBindState(flexbox)
        val children = flexbox.children.toList()
        if (children.isEmpty()) return
        flexbox.removeAllViews()
        //同步搬入回收池：若放入协程，锁在真正修改池之前就已释放，
        //与 getFlexboxChild*/upKindList 交叉执行会重复入池/错位
        for (child in children) {
            when (child) {
                is AutoCompleteTextView -> {
                    val watcher = child.getTag(R.id.text_watcher) as? TextWatcher
                    if (watcher != null) {
                        child.removeTextChangedListener(watcher)
                        child.setTag(R.id.text_watcher, null)
                    }
                    textRecycler.add(child)
                }
                is TextView -> {
                    child.setOnTouchListener(null)
                    child.setOnClickListener(null)
                    recycler.add(child)
                }
                is LinearLayout -> {
                    child.findViewById<AppCompatSpinner>(R.id.sp_type)?.onItemSelectedListener = null
                    selectRecycler.add(child)
                }
            }
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemFindBookBinding) {
        binding.apply {
            llTitle.setOnClickListener {
                val position = holder.layoutPosition
                val oldEx = exIndex
                exIndex = if (exIndex == position) -1 else position
                expandedSourceUrl = if (exIndex == -1) null else getItem(position)?.bookSourceUrl
                notifyItemChanged(oldEx, false)
                if (exIndex != -1) {
                    scrollTo = position
                    callBack.scrollTo(position)
                    notifyItemChanged(position, false)
                }
            }
            llTitle.onLongClick {
                showMenu(binding, holder.layoutPosition)
            }
        }
    }

    fun compressExplore(): Boolean {
        return if (exIndex < 0) {
            false
        } else {
            val oldExIndex = exIndex
            exIndex = -1
            expandedSourceUrl = null
            notifyItemChanged(oldExIndex)
            true
        }
    }

    /**
     * 数据集变化（diff/排序/增删）落地后，把展开锚点按源 URL 重新定位，
     * 防止 exIndex 停在旧位置造成展开行错行或丢失。由 onCurrentListChanged 调用。
     */
    private fun reanchorExpanded() {
        val url = expandedSourceUrl ?: return
        val oldIndex = exIndex
        if (oldIndex >= 0 && getItem(oldIndex)?.bookSourceUrl == url) return
        val newIndex = getItems().indexOfFirst { it.bookSourceUrl == url }
        if (newIndex < 0) {
            exIndex = -1
            expandedSourceUrl = null
            if (oldIndex >= 0) notifyItemChanged(oldIndex, false)
            return
        }
        exIndex = newIndex
        if (oldIndex >= 0 && oldIndex != newIndex) notifyItemChanged(oldIndex, false)
        notifyItemChanged(newIndex, false)
    }

    /**
     * 记住视图重建前的状态（展开的源、滚动位置），首个非空列表落地时恢复。
     * 展开源恢复成功则滚动到该行（与手动展开行为一致），否则退回滚动位置。
     */
    fun setPendingViewRestore(expandedSourceUrl: String?, scrollPosition: Int) {
        pendingViewRestore = expandedSourceUrl to scrollPosition
    }

    private fun consumePendingViewRestore() {
        val pending = pendingViewRestore ?: return
        if (isEmpty()) return
        pendingViewRestore = null
        if (pending.first == null || !restoreExpanded(pending.first)) {
            val saved = pending.second
            if (saved >= 0) {
                val target = saved.coerceAtMost(itemCount - 1)
                if (target >= 0) callBack.scrollTo(target)
            }
        }
    }

    /**
     * 视图重建后恢复记忆的展开源；找不到返回 false。
     * 需当前没有已展开行（exIndex < 0）才生效。
     */
    private fun restoreExpanded(sourceUrl: String?): Boolean {
        if (sourceUrl == null || exIndex >= 0) return false
        val index = getItems().indexOfFirst { it.bookSourceUrl == sourceUrl }
        if (index < 0) return false
        exIndex = index
        expandedSourceUrl = sourceUrl
        notifyItemChanged(index, false)
        callBack.scrollTo(index)
        return true
    }

    override fun onCurrentListChanged() {
        super.onCurrentListChanged()
        //在 items 真正落地（diff 派发完成）后执行，此时按位置查询才是新数据
        reanchorExpanded()
        consumePendingViewRestore()
    }

    fun refreshExpandedIfNoKinds(): Boolean {
        val position = exIndex
        if (position < 0) return false
        val source = getItem(position) ?: return false
        if (!sourceKinds.get(source.bookSourceUrl).isNullOrEmpty()) return false
        refreshExplore(source, position, null)
        return true
    }

    fun refreshExpandedIfStale(): Boolean {
        val position = exIndex
        if (position < 0) return false
        val source = getItem(position) ?: return false
        val url = source.bookSourceUrl
        if (sourceKinds.get(url) == null) return false
        if (sourceKindsVersions[url] == getExploreKindsVersion(url)) return false
        clearSourceCache(url)
        notifyItemChanged(position, false)
        return true
    }

    fun onPause() {
        saveInfoMapJob?.cancel()
        saveInfoMapJob = callBack.scope.launch {
            exploreInfoMapList.snapshot().filter { (_, infoMap) -> infoMap.needSave }.map { (_, infoMap) ->
                launch {
                    infoMap.saveNow()
                }
            }.joinAll()
        }
    }

    private fun clearSourceCache(url: String) {
        sourceKinds.remove(url)
        sourceCache.remove(url)
        sourceKindsVersions.remove(url)
    }

    private fun evictIfStale(url: String, lastUpdateTime: Long) {
        val updateTimeChanged = sourceCache.get(url)?.let { it.lastUpdateTime != lastUpdateTime } == true
        val versionChanged = sourceKinds.get(url) != null && sourceKindsVersions[url] != getExploreKindsVersion(url)
        if (updateTimeChanged || versionChanged) {
            clearSourceCache(url)
        }
    }

    private suspend fun loadExploreKinds(source: BookSourcePart): Pair<BookSource?, List<ExploreKind>> {
        val url = source.bookSourceUrl
        evictIfStale(url, source.lastUpdateTime)
        val inFlightKey = exploreKindsInFlightKey(
            sourceUrl = url,
            lastUpdateTime = source.lastUpdateTime,
            version = getExploreKindsVersion(url)
        )
        val cachedSource = sourceCache.get(url)
        val cachedKinds = sourceKinds.get(url)?.takeIf { it.isNotEmpty() }
        if (cachedSource != null && cachedKinds != null) {
            return cachedSource to cachedKinds
        }
        // 同源已有在途求值：等待它完成，避免行复用导致的重复 JS 求值
        val existing = inFlightKinds[inFlightKey]
        if (existing != null) {
            return try {
                existing.await()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // 求值失败的在途任务会让等待者直接吃异常；缓存为空时重新尝试一次
                sourceCache.get(url) to
                    (sourceKinds.get(url)?.takeIf { it.isNotEmpty() } ?: emptyList())
            }
        }
        val deferred = CompletableDeferred<Pair<BookSource?, List<ExploreKind>>>()
        val prev = inFlightKinds.putIfAbsent(inFlightKey, deferred)
        if (prev != null) {
            return try {
                prev.await()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                sourceCache.get(url) to
                    (sourceKinds.get(url)?.takeIf { it.isNotEmpty() } ?: emptyList())
            }
        }
        try {
            evictIfStale(url, source.lastUpdateTime)
            val bookSource = sourceCache.get(url) ?: withContext(IO) {
                source.getBookSource()
            }?.also {
                sourceCache.put(url, it)
            }
            var kinds = sourceKinds.get(url)?.takeIf { it.isNotEmpty() }
                ?: bookSource?.exploreKinds()
                ?: emptyList()
            if (kinds.isEmpty() && bookSource != null) {
                bookSource.clearExploreKindsCache()
                kinds = bookSource.exploreKinds()
            }
            sourceKinds.put(url, kinds)
            sourceKindsVersions[url] = getExploreKindsVersion(url)
            val result = bookSource to kinds
            deferred.complete(result)
            return result
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightKinds.remove(inFlightKey)
        }
    }

    private fun refreshExplore(source: BookSourcePart, position: Int, binding: ItemFindBookBinding?) {
        val url = source.bookSourceUrl
        clearSourceCache(url)
        binding?.flexbox?.let { invalidateFlexboxBindState(it) }
        binding?.rotateLoading?.visible()
        Coroutine.async(callBack.scope) {
            val bookSource = withContext(IO) {
                source.getBookSource()
            }?.also {
                sourceCache.put(url, it)
            }
            if (bookSource != null) {
                bookSource.clearExploreKindsCache()
                sourceKinds.put(url, bookSource.exploreKinds())
            } else {
                source.clearExploreKindsCache()
                sourceKinds.put(url, emptyList())
            }
            sourceKindsVersions[url] = getExploreKindsVersion(url)
        }.onSuccess {
            val targetPos = getItems().indexOfFirst { it.bookSourceUrl == url }
            if (targetPos >= 0) {
                notifyItemChanged(targetPos, false)
            }
        }.onFinally {
            binding?.rotateLoading?.gone()
        }
    }

    private fun showMenu(binding: ItemFindBookBinding, position: Int): Boolean {
        val source = getItem(position) ?: return true
        val actions = buildList {
            add(ModernActionPopup.Action(context.getString(R.string.edit)) {
                clearSourceCache(source.bookSourceUrl)
                callBack.editSource(source.bookSourceUrl)
            })
            add(ModernActionPopup.Action(context.getString(R.string.to_top)) {
                callBack.toTop(source)
            })
            if (source.hasLoginUrl) {
                add(ModernActionPopup.Action(context.getString(R.string.login)) {
                    context.startActivity<SourceLoginActivity> {
                        putExtra("type", "bookSource")
                        putExtra("key", source.bookSourceUrl)
                    }
                })
            }
            add(ModernActionPopup.Action(context.getString(R.string.search)) {
                callBack.searchBook(source)
            })
            add(ModernActionPopup.Action(context.getString(R.string.refresh)) {
                refreshExplore(source, position, binding)
            })
            add(ModernActionPopup.Action(context.getString(R.string.delete)) {
                clearSourceCache(source.bookSourceUrl)
                callBack.deleteSource(source)
            })
        }
        modernMenuPopup = ModernActionPopup.show(binding.llTitle, actions, modernMenuPopup)
        return true
    }

    interface CallBack {
        val scope: CoroutineScope
        fun scrollTo(pos: Int)
        fun openExplore(sourceUrl: String, title: String, exploreUrl: String?)
        fun editSource(sourceUrl: String)
        fun toTop(source: BookSourcePart)
        fun deleteSource(source: BookSourcePart)
        fun searchBook(bookSource: BookSourcePart)
    }
}
