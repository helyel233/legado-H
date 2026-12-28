package io.legado.app.ui.main.bookshelf.style1

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.main.bookshelf.style1.books.BooksFragment
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.widget.RoundedTagBarView
import io.legado.app.ui.widget.compose.ComposeMultiChoiceDialog
import io.legado.app.ui.widget.recycler.ViewPager2Container
import io.legado.app.utils.applyStatusBarPadding
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch

/**
 * 书架界面
 */
class BookshelfFragment1 : BaseBookshelfFragment(0) {

    private var rootLayout: ConstraintLayout? = null
    private var topBarView: MainTopBarView? = null
    private var pagerContainer: ViewPager2Container? = null
    private var pagerView: ViewPager2? = null
    private val adapter by lazy { TabFragmentPageAdapter(this) }
    private val bookGroups = mutableListOf<BookGroup>()
    private val tabRegistry = BookshelfTabRegistry()
    private val fragmentMap = hashMapOf<Long, BooksFragment>()
    private var groupMenuPopup: ModernActionPopup.Handle? = null
    private var bookTags = emptyList<String>()
    private var selectedBookTag = ""
    private val groupShelfCache = hashMapOf<Long, List<BookShelfDisplay>>()
    private var currentGroupIndex = 0
    private var hasPreservedGroupIndex = false
    private var topOverlaySpace = 0
    private var topOverlayEnabled = false
    private var topOverlayInitialized = false
    private var structureVersion = 0
    private val appearanceRefreshRunnable = Runnable { refreshAppearanceNow() }
    override val groupId: Long get() = selectedGroup?.groupId ?: 0

    override val books: List<Book>
        get() {
            val fragment = findBooksFragment(groupId)
            return fragment?.getBooks() ?: emptyList()
        }

    override var onlyUpdateRead = false

    private val childFragmentLifecycleCallbacks =
        object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentCreated(
                fm: FragmentManager,
                f: Fragment,
                savedInstanceState: Bundle?
            ) {
                val fragment = f as? BooksFragment ?: return
                val id = fragment.arguments?.getLong("groupId", Long.MIN_VALUE)
                    ?.takeIf { it != Long.MIN_VALUE }
                    ?: return
                fragmentMap[id] = fragment
            }

            override fun onFragmentDestroyed(fm: FragmentManager, f: Fragment) {
                val fragment = f as? BooksFragment ?: return
                val id = fragment.arguments?.getLong("groupId", Long.MIN_VALUE)
                    ?.takeIf { it != Long.MIN_VALUE }
                    ?: fragment.groupId
                if (fragmentMap[id] === fragment) {
                    fragmentMap.remove(id)
                }
            }
        }

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            if (position !in bookGroups.indices) return
            currentGroupIndex = position
            selectedBookTag = ""
            updateHeaderTitle()
            val group = bookGroups[position]
            findBooksFragment(group.groupId)?.setBookTagFilter("")
            renderBookTags(groupShelfCache[group.groupId].orEmpty())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        childFragmentManager.registerFragmentLifecycleCallbacks(childFragmentLifecycleCallbacks, false)
    }

    override fun onDestroy() {
        childFragmentManager.unregisterFragmentLifecycleCallbacks(childFragmentLifecycleCallbacks)
        super.onDestroy()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val topBarId = View.generateViewId()
        val pagerContainerId = View.generateViewId()
        val root = ConstraintLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            clipChildren = false
            clipToPadding = false
        }
        val topBar = MainTopBarView(ctx).apply {
            id = topBarId
        }
        val topBarLp = ConstraintLayout.LayoutParams(
            0,
            ConstraintLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            topToTop = ConstraintLayout.LayoutParams.PARENT_ID
        }
        val vpContainer = ViewPager2Container(ctx).apply {
            id = pagerContainerId
        }
        val pager = ViewPager2(ctx).apply {
            id = View.generateViewId()
        }
        vpContainer.addView(
            pager,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val containerLp = ConstraintLayout.LayoutParams(0, 0).apply {
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            topToBottom = topBarId
            topMargin = resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
        }
        // 原生 ConstraintLayout 根下 topBar 与 vpContainer 为平级兄弟，
        // 满足 MainTopBarView.setBackdropBlur 兄弟子树采样不变量。
        root.addView(topBar, topBarLp)
        root.addView(vpContainer, containerLp)
        rootLayout = root
        topBarView = topBar
        pagerContainer = vpContainer
        pagerView = pager
        return root
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_CURRENT_GROUP_INDEX)) {
            currentGroupIndex = savedInstanceState.getInt(STATE_CURRENT_GROUP_INDEX, 0)
            hasPreservedGroupIndex = true
        }
        initView()
        initBookGroupData()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val indexToSave = if (view != null && bookGroups.isNotEmpty()) {
            pagerView?.currentItem ?: currentGroupIndex
        } else {
            currentGroupIndex
        }
        outState.putInt(STATE_CURRENT_GROUP_INDEX, indexToSave)
    }

    override fun onDestroyView() {
        topOverlayInitialized = false
        view?.removeCallbacks(appearanceRefreshRunnable)
        pagerView?.unregisterOnPageChangeCallback(pageChangeCallback)
        pagerView?.adapter = null
        topBarView?.setBackdropBlur(null)
        rootLayout = null
        topBarView = null
        pagerContainer = null
        pagerView = null
        super.onDestroyView()
    }

    private val selectedGroup: BookGroup?
        get() {
            val index = if (view != null) {
                pagerView?.currentItem ?: currentGroupIndex
            } else {
                currentGroupIndex
            }
            return bookGroups.getOrNull(index)
        }

    private fun findBooksFragment(groupId: Long): BooksFragment? {
        val cached = fragmentMap[groupId]
        if (cached != null && cached.isAdded) {
            return cached
        }
        val itemId = adapter.itemIdForGroup(groupId)
        if (itemId != null) {
            val fromManager = childFragmentManager.findFragmentByTag("f$itemId") as? BooksFragment
            if (fromManager != null) {
                fragmentMap[groupId] = fromManager
                return fromManager
            }
        }
        return cached
    }

    private fun initView() {
        val root = rootLayout ?: return
        val topBar = topBarView ?: return
        val vpContainer = pagerContainer ?: return
        val pager = pagerView ?: return
        topBar.applyStatusBarPadding(withInitialPadding = true)
        (pager.getChildAt(0) as? RecyclerView)
            ?.setEdgeEffectColor(primaryColor)
        topBar.setMode(MainTopBarView.Mode.BOOKSHELF)
        topBar.moreButton.setOnClickListener {
            showModernBookshelfMenu(it)
        }
        topBar.searchButton.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), SearchActivity::class.java))
        }
        topBar.setSearchHint(getString(R.string.search_book_key))
        topBar.searchEntry.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), SearchActivity::class.java))
        }
        topBar.setOnHeightChangedListener {
            updateTopBarOverlay()
        }
        topBar.titleSelect.setOnClickListener {
            showGroupSwitchMenu(it)
        }
        topBar.primaryBar.setOnTagClickListener { index ->
            selectedBookTag = ""
            switchToGroup(index)
        }
        topBar.showTags(true)
        topBar.tagsBar.setOnTagClickListener { index ->
            val tag = bookTags.getOrNull(index).orEmpty()
            if (tag == selectedBookTag) {
                selectedGroup?.let { group ->
                    findBooksFragment(group.groupId)?.let { fragment ->
                        val label = tag.ifBlank { getString(R.string.bookshelf_tag_all) }
                        toastOnUi("${group.groupName} · $label(${fragment.getBooksCount()})")
                    }
                }
            } else {
                selectedBookTag = tag
                topBar.tagsBar.setSelectedIndex(index, smooth = true)
                findBooksFragment(groupId)?.setBookTagFilter(tag)
            }
        }
        topBar.tagsBar.setOnTagLongClickListener { index ->
            selectedBookTag = bookTags.getOrNull(index).orEmpty()
            findBooksFragment(groupId)?.setBookTagFilter(selectedBookTag)
            true
        }
        vpContainer.disallowParentInterceptDownEvent(false)
        pager.offscreenPageLimit = 1
        pager.isUserInputEnabled = AppConfig.bottomBarLayoutMode != "sidebar"
        pager.adapter = adapter
        if (currentGroupIndex in bookGroups.indices) {
            pager.setCurrentItem(currentGroupIndex, false)
        }
        pager.registerOnPageChangeCallback(pageChangeCallback)
        topBar.doOnLayout {
            updateTopBarOverlay()
        }
        root.post {
            updateTopBarOverlay()
        }
        updateHeaderTitle()
    }

    override fun onResume() {
        super.onResume()
        val root = rootLayout ?: return
        val topBar = topBarView ?: return
        pagerView?.isUserInputEnabled = AppConfig.bottomBarLayoutMode != "sidebar"
        val expectedOverlay = topBar.isOverlayMode() && topBar.supportsBackdropBlur()
        val expectedSpace = if (expectedOverlay) topBar.height else 0
        if (!topOverlayInitialized || topOverlayEnabled != expectedOverlay || topOverlaySpace != expectedSpace) {
            root.post {
                updateTopBarOverlay()
            }
        }
    }

    private fun updateTopBarOverlay() {
        if (!isAdded) return
        val root = rootLayout ?: return
        val topBar = topBarView ?: return
        val vpContainer = pagerContainer ?: return
        // 仅 API>=33 走覆盖式(顶栏背景毛玻璃);低版本降级为非覆盖布局,避免透明顶栏透出滚动列表。
        val overlay = topBar.isOverlayMode() && topBar.supportsBackdropBlur()
        val contentMargin = resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
        val newSpace = if (overlay) topBar.height else 0
        if (topOverlayEnabled != overlay) {
            val containerId = vpContainer.id
            val topBarId = topBar.id
            ConstraintSet().apply {
                clone(root)
                clear(containerId, ConstraintSet.TOP)
                if (overlay) {
                    connect(
                        containerId,
                        ConstraintSet.TOP,
                        ConstraintSet.PARENT_ID,
                        ConstraintSet.TOP
                    )
                    setMargin(containerId, ConstraintSet.TOP, 0)
                } else {
                    connect(
                        containerId,
                        ConstraintSet.TOP,
                        topBarId,
                        ConstraintSet.BOTTOM
                    )
                    setMargin(containerId, ConstraintSet.TOP, contentMargin)
                }
                applyTo(root)
            }
        }
        topOverlayEnabled = overlay
        topOverlaySpace = newSpace
        topOverlayInitialized = true
        bookGroups.forEach { group ->
            findBooksFragment(group.groupId)?.setTopOverlaySpace(topOverlaySpace, topOverlayEnabled)
        }
        // 1.25.10 顶栏液态玻璃：采样源取平级兄弟 ViewPager2Container —— 与 topBar 在同一个
        // ConstraintLayout 下平级，满足兄弟子树采样不变量；非覆盖式保持 null。
        topBar.setBackdropBlur(if (overlay) vpContainer else null)
        topBar.bringToFront()
    }

    private fun scheduleTopBarOverlayUpdate() {
        if (!isAdded) return
        topBarView?.post {
            updateTopBarOverlay()
        }
    }

    @Synchronized
    override fun upGroup(data: List<BookGroup>) {
        if (data.isEmpty()) {
            lifecycleScope.launch(IO) {
                appDb.bookGroupDao.enableGroup(BookGroup.IdAll)
            }
        } else if (data != bookGroups) {
            val hadGroups = bookGroups.isNotEmpty()
            val previousGroupId = if (hadGroups) selectedGroup?.groupId else null
            bookGroups.clear()
            bookGroups.addAll(data)
            val newItems = tabRegistry.buildItems(structureVersion, bookGroups)
            adapter.submitItems(newItems)
            bookGroups.forEachIndexed { index, group ->
                findBooksFragment(group.groupId)?.let { fragment ->
                    fragment.updatePosition(index)
                    fragment.setEnableRefresh(group.enableRefresh)
                    val sort = group.getRealBookSort()
                    if (fragment.bookSort != sort) {
                        fragment.upBookSort(sort)
                    }
                    fragment.setTopOverlaySpace(topOverlaySpace, topOverlayEnabled)
                }
            }
            renderGroupSelector()
            val preservedIndex = when {
                hadGroups && previousGroupId != null ->
                    bookGroups.indexOfFirst { it.groupId == previousGroupId }
                hasPreservedGroupIndex && currentGroupIndex in bookGroups.indices ->
                    currentGroupIndex
                else -> -1
            }
            hasPreservedGroupIndex = false
            if (preservedIndex >= 0) {
                currentGroupIndex = preservedIndex
                pagerView?.let { pager ->
                    if (pager.currentItem != preservedIndex) {
                        pager.setCurrentItem(preservedIndex, false)
                    }
                }
                AppConfig.saveTabPosition = preservedIndex
            } else {
                selectSavedGroup()
            }
        } else {
            renderGroupSelector()
            renderGroupTags()
        }
        updateHeaderTitle()
    }

    override fun upSort() {
        // 与 BookshelfFragment2 同源：View 已销毁时 adapter 已经跟着 RecyclerView 走掉，
        // 保持同一套「先问一句」的调用约定
        if (!isViewReady()) return
        bookGroups.forEach { group ->
            val sort = group.getRealBookSort()
            findBooksFragment(group.groupId)?.let { fragment ->
                fragment.setEnableRefresh(group.enableRefresh)
                if (fragment.bookSort != sort) {
                    fragment.upBookSort(sort)
                }
            }
        }
    }

    private fun selectSavedGroup() {
        val pager = pagerView ?: return
        pager.post {
            if (!isAdded || view == null) return@post
            if (bookGroups.isEmpty()) {
                topBarView?.setPrimaryItems(emptyList(), -1)
                topBarView?.tagsBar?.submitItems(emptyList(), -1)
                updateHeaderTitle()
                return@post
            }
            val target = AppConfig.saveTabPosition.coerceIn(0, bookGroups.lastIndex)
            switchToGroup(target)
        }
    }

    override fun gotoTop() {
        findBooksFragment(groupId)?.gotoTop()
    }

    private fun renderGroupTags() {
        renderBookTags(emptyList())
    }

    private fun updateHeaderTitle() {
        topBarView?.setTitle(selectedGroup?.groupName ?: getString(R.string.bookshelf))
        renderGroupSelector()
    }

    private fun renderGroupSelector() {
        topBarView?.setPrimaryItems(
            bookGroups.map { RoundedTagBarView.Item(it.groupName) },
            currentGroupIndex.coerceIn(-1, bookGroups.lastIndex)
        )
        scheduleTopBarOverlayUpdate()
    }

    fun onBooksChanged(groupId: Long, books: List<Book>) {
        onShelfDisplaysChanged(groupId, books.map { it.toShelfDisplay() })
    }

    fun onShelfDisplaysChanged(groupId: Long, books: List<BookShelfDisplay>) {
        groupShelfCache[groupId] = books
        if (groupId != this.groupId) return
        renderBookTags(books)
    }

    private fun renderBookTags(books: List<BookShelfDisplay>) {
        if (!isAdded) return
        val allText = getString(R.string.bookshelf_tag_all)
        val storedTags = AppConfig.bookshelfGroupTags[groupId].orEmpty()
        val tags = storedTags.ifEmpty {
            val migratedTags = books.asSequence()
                .flatMap { BookTagHelper.parse(it.customTag).asSequence() }
                .distinct()
                .sorted()
                .toList()
            if (migratedTags.isNotEmpty()) {
                val map = AppConfig.bookshelfGroupTags.toMutableMap()
                map[groupId] = migratedTags
                AppConfig.bookshelfGroupTags = map
            }
            migratedTags
        }
            .filterNot { it in AppConfig.bookshelfHiddenTags[groupId].orEmpty() }
        bookTags = listOf("") + tags
        if (selectedBookTag.isNotBlank() && selectedBookTag !in tags) {
            selectedBookTag = ""
            findBooksFragment(groupId)?.setBookTagFilter("")
        }
        topBarView?.tagsBar?.submitItems(
            bookTags.map { tag ->
                val label = tag.ifBlank { allText }
                val count = if (tag.isBlank()) books.size
                else books.count { BookTagHelper.has(it.customTag, tag) }
                RoundedTagBarView.Item("$label ($count)")
            },
            bookTags.indexOf(selectedBookTag).takeIf { it >= 0 } ?: 0
        )
        scheduleTopBarOverlayUpdate()
    }

    private fun showGroupSwitchMenu(anchor: View) {
        if (bookGroups.isEmpty()) return
        groupMenuPopup?.dismiss()
        val selectedId = selectedGroup?.groupId
        val actions = bookGroups.mapIndexed { index, group ->
            val prefix = if (group.groupId == selectedId) "✓ " else ""
            ModernActionPopup.Action(prefix + group.groupName) {
                selectedBookTag = ""
                switchToGroup(index)
            }
        }
        groupMenuPopup = ModernActionPopup.show(anchor, actions, groupMenuPopup)
    }

    private fun switchToGroup(index: Int) {
        if (index !in bookGroups.indices) return
        currentGroupIndex = index
        pagerView?.setCurrentItem(index, false)
        AppConfig.saveTabPosition = index
        selectedBookTag = ""
        findBooksFragment(groupId)?.setBookTagFilter("")
        renderBookTags(groupShelfCache[groupId].orEmpty())
        updateHeaderTitle()
    }

    fun switchToGroupId(groupId: Long) {
        val index = bookGroups.indexOfFirst { it.groupId == groupId }
        if (index >= 0) {
            switchToGroup(index)
        }
    }

    override fun showBookTagManageAlert() {
        val group = selectedGroup ?: return
        val targetBooks = groupShelfCache[group.groupId].orEmpty()
        val tags = targetBooks
            .flatMap { BookTagHelper.parse(it.customTag) }
            .distinct()
            .sorted()
        if (tags.isEmpty()) {
            toastOnUi(R.string.bookshelf_tag_none)
            return
        }
        val checked = BooleanArray(tags.size) { true }
        val labels = tags.map { tag ->
            "$tag (${targetBooks.count { BookTagHelper.has(it.customTag, tag) }})"
        }
        showDialogFragment(
            ComposeMultiChoiceDialog.create(
                title = "${group.groupName} · ${getString(R.string.bookshelf_tag_manage)}",
                labels = labels,
                checked = checked,
                message = getString(R.string.bookshelf_tag_manage_hint),
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = { result ->
                    val keepTags = tags.filterIndexed { index, _ -> result[index] }.toSet()
                lifecycleScope.launch(IO) {
                    val fullBooks = appDb.bookDao.getBooksSafe(targetBooks.map { it.bookUrl })
                    fullBooks.forEach { book ->
                        val normalized = BookTagHelper.join(
                            BookTagHelper.parse(book.customTag).filter { it in keepTags }
                        )
                        if (normalized != book.customTag) {
                            book.customTag = normalized
                            appDb.bookDao.update(book)
                        }
                    }
                    postEvent(EventBus.BOOKSHELF_REFRESH, "")
                }
                }
            )
        )
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.BOOKSHELF_REFRESH) {
            renderBookTags(groupShelfCache[groupId].orEmpty())
        }
        observeEvent<String>(EventBus.BOOKSHELF_STRUCTURE_CHANGED) {
            rebuildBookshelfContent()
        }
        observeEvent<Boolean>(EventBus.MAIN_APPEARANCE_KIT_CHANGED) {
            scheduleAppearanceRefresh()
        }
        observeEvent<Boolean>(EventBus.MAIN_THEME_BACKGROUND_CHANGED) {
            scheduleAppearanceRefresh()
        }
    }

    private fun scheduleAppearanceRefresh() {
        val rootView = view ?: return
        rootView.removeCallbacks(appearanceRefreshRunnable)
        rootView.post(appearanceRefreshRunnable)
    }

    private fun refreshAppearanceNow() {
        if (!isAdded || view == null) return
        val ctx = requireContext()
        val root = rootLayout ?: return
        val topBar = topBarView ?: return
        (pagerView?.getChildAt(0) as? RecyclerView)
            ?.setEdgeEffectColor(primaryColor)
        topBar.refreshStyle()
        topBar.titleText.applyUiTitleTypeface(ctx)
        topBar.applyUiBodyTypefaceDeep(ctx.uiTypeface())
        root.applyUiBodyTypefaceDeep(ctx.uiTypeface())
        updateTopBarOverlay()
        val activeFragments = LinkedHashSet<BooksFragment>()
        bookGroups.forEach { group ->
            findBooksFragment(group.groupId)?.let(activeFragments::add)
        }
        activeFragments.addAll(fragmentMap.values)
        activeFragments.forEach { it.refreshAppearance() }
    }

    private fun rebuildBookshelfContent() {
        if (!isAdded || view == null) return
        val targetGroupId = groupId
        dismissBookshelfTransientUi()
        groupMenuPopup?.dismiss()
        groupMenuPopup = null
        structureVersion++
        fragmentMap.clear()
        selectedBookTag = ""
        pagerView?.post {
            if (!isAdded || view == null) return@post
            adapter.submitItems(tabRegistry.buildItems(structureVersion, bookGroups))
            if (bookGroups.any { it.groupId == targetGroupId }) {
                switchToGroupId(targetGroupId)
            } else {
                selectSavedGroup()
            }
            renderBookTags(groupShelfCache[groupId].orEmpty())
            updateTopBarOverlay()
        }
    }

    private inner class TabFragmentPageAdapter(fragment: Fragment) :
        FragmentStateAdapter(fragment) {

        private var adapterItems: List<BookshelfTabItem> = emptyList()

        fun itemIdForGroup(groupId: Long): Long? {
            return adapterItems.firstOrNull { it.group.groupId == groupId }?.itemId
        }

        fun submitItems(newItems: List<BookshelfTabItem>) {
            val oldItems = adapterItems
            if (oldItems == newItems) return
            val diffResult = DiffUtil.calculateDiff(BookshelfTabDiffCallback(oldItems, newItems))
            adapterItems = newItems
            diffResult.dispatchUpdatesTo(this)
        }

        override fun getItemCount(): Int = adapterItems.size

        override fun getItemId(position: Int): Long = adapterItems[position].itemId

        override fun containsItem(itemId: Long): Boolean =
            adapterItems.any { it.itemId == itemId }

        override fun createFragment(position: Int): Fragment {
            val item = adapterItems[position]
            val group = item.group
            onlyUpdateRead = group.onlyUpdateRead
            return BooksFragment(position, group).also { fragment ->
                fragment.structureVersion = structureVersion
                fragment.setTopOverlaySpace(topOverlaySpace, topOverlayEnabled)
                fragmentMap[group.groupId] = fragment
            }
        }

    }

    private fun Book.toShelfDisplay(): BookShelfDisplay {
        return BookShelfDisplay(
            bookUrl = bookUrl,
            origin = origin,
            originName = originName,
            name = name,
            author = author,
            intro = intro,
            customIntro = customIntro,
            customTag = customTag,
            coverUrl = coverUrl,
            customCoverUrl = customCoverUrl,
            type = type,
            group = group,
            latestChapterTitle = latestChapterTitle,
            latestChapterTime = latestChapterTime,
            lastCheckCount = lastCheckCount,
            totalChapterNum = totalChapterNum,
            durChapterTitle = durChapterTitle,
            durChapterIndex = durChapterIndex,
            durChapterTime = durChapterTime,
            canUpdate = canUpdate,
            order = order,
            readConfig = readConfig
        )
    }

    companion object {
        private const val STATE_CURRENT_GROUP_INDEX = "currentGroupIndex"
    }
}
