package io.legado.app.help.config

import io.legado.app.constant.PreferKey
import io.legado.app.ui.main.ai.AiChatSession
import io.legado.app.ui.main.ai.AiImageProviderConfig
import io.legado.app.ui.main.ai.AiMcpServerConfig
import io.legado.app.ui.main.ai.AiModelConfig
import io.legado.app.ui.main.ai.AiProviderConfig
import io.legado.app.ui.main.ai.AiSkillConfig
import io.legado.app.utils.canvasrecorder.CanvasRecorderFactory
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import splitties.init.appCtx
import java.util.Collections

/**
 * Volatile hot-key and immutable AI JSON list caches for [AppConfig] and [AppAiConfig].
 * Kept in a separate file to respect `file_size_baseline.json` line ceilings.
 */
internal object AppConfigHotCache {

    private val lock = Any()
    @Volatile private var version = 0L

    @Volatile private var bookshelfListItemStyle: Int? = null
    @Volatile private var loadCoverOnlyWifi: Boolean? = null
    @Volatile private var bookshelfMargin: Int? = null
    @Volatile private var searchGroup: String? = null
    @Volatile private var importKeepName: Boolean? = null
    @Volatile private var importKeepGroup: Boolean? = null
    @Volatile private var importKeepEnable: Boolean? = null
    @Volatile private var importShowComment: Boolean? = null

    @Volatile private var aiProviderList: List<AiProviderConfig>? = null
    @Volatile private var aiModelConfigList: Pair<Set<String>, List<AiModelConfig>>? = null
    @Volatile private var aiMcpServerList: List<AiMcpServerConfig>? = null
    @Volatile private var aiChatSessionList: List<AiChatSession>? = null
    @Volatile private var aiSkillList: List<AiSkillConfig>? = null
    @Volatile private var aiImageProviderList: List<AiImageProviderConfig>? = null

    private inline fun <T : Any> getOrLoad(
        read: () -> T?,
        crossinline write: (T) -> Unit,
        loader: () -> T
    ): T {
        read()?.let { return it }
        val stamp = version
        val loaded = loader()
        synchronized(lock) {
            // Skip caching if a writer or pref-change invalidated the snapshot while loading.
            if (version == stamp) write(loaded)
        }
        return loaded
    }

    private inline fun mutate(block: () -> Unit) = synchronized(lock) {
        version++
        block()
    }

    fun getBookshelfListItemStyle(loader: () -> Int): Int =
        getOrLoad({ bookshelfListItemStyle }, { bookshelfListItemStyle = it }, loader)

    fun setBookshelfListItemStyle(value: Int) = mutate { bookshelfListItemStyle = value }

    fun getLoadCoverOnlyWifi(loader: () -> Boolean): Boolean =
        getOrLoad({ loadCoverOnlyWifi }, { loadCoverOnlyWifi = it }, loader)

    fun getBookshelfMargin(loader: () -> Int): Int =
        getOrLoad({ bookshelfMargin }, { bookshelfMargin = it }, loader)

    fun setBookshelfMargin(value: Int) = mutate { bookshelfMargin = value }

    fun getSearchGroup(loader: () -> String): String =
        getOrLoad({ searchGroup }, { searchGroup = it }, loader)

    fun setSearchGroup(value: String) = mutate { searchGroup = value }

    fun getImportKeepName(loader: () -> Boolean): Boolean =
        getOrLoad({ importKeepName }, { importKeepName = it }, loader)

    fun setImportKeepName(value: Boolean) = mutate { importKeepName = value }

    fun getImportKeepGroup(loader: () -> Boolean): Boolean =
        getOrLoad({ importKeepGroup }, { importKeepGroup = it }, loader)

    fun setImportKeepGroup(value: Boolean) = mutate { importKeepGroup = value }

    fun getImportKeepEnable(loader: () -> Boolean): Boolean =
        getOrLoad({ importKeepEnable }, { importKeepEnable = it }, loader)

    fun setImportKeepEnable(value: Boolean) = mutate { importKeepEnable = value }

    fun getImportShowComment(loader: () -> Boolean): Boolean =
        getOrLoad({ importShowComment }, { importShowComment = it }, loader)

    fun setImportShowComment(value: Boolean) = mutate { importShowComment = value }

    private fun <T> immutableCopy(list: List<T>): List<T> =
        Collections.unmodifiableList(list.toList())

    fun getOrLoadAiProviders(loader: () -> List<AiProviderConfig>): List<AiProviderConfig> =
        getOrLoad({ aiProviderList }, { aiProviderList = it }, { immutableCopy(loader()) })

    fun putAiProviders(list: List<AiProviderConfig>): List<AiProviderConfig> =
        immutableCopy(list).also { copy ->
            mutate {
                aiProviderList = copy
                aiModelConfigList = null
            }
        }

    fun getOrLoadAiModels(
        validProviderIds: Set<String>,
        loader: () -> List<AiModelConfig>
    ): List<AiModelConfig> {
        val cached = aiModelConfigList
        if (cached != null && cached.first == validProviderIds) {
            return cached.second
        }
        val stamp = version
        val keyCopy = validProviderIds.toSet()
        val loaded = immutableCopy(loader())
        synchronized(lock) {
            if (version == stamp) aiModelConfigList = keyCopy to loaded
        }
        return loaded
    }

    fun invalidateAiModels() = mutate { aiModelConfigList = null }

    fun getOrLoadAiMcpServers(loader: () -> List<AiMcpServerConfig>): List<AiMcpServerConfig> =
        getOrLoad({ aiMcpServerList }, { aiMcpServerList = it }, { immutableCopy(loader()) })

    fun putAiMcpServers(list: List<AiMcpServerConfig>): List<AiMcpServerConfig> =
        immutableCopy(list).also { copy -> mutate { aiMcpServerList = copy } }

    fun getOrLoadAiChatSessions(loader: () -> List<AiChatSession>): List<AiChatSession> =
        getOrLoad({ aiChatSessionList }, { aiChatSessionList = it }, { immutableCopy(loader()) })

    fun putAiChatSessions(list: List<AiChatSession>): List<AiChatSession> =
        immutableCopy(list).also { copy -> mutate { aiChatSessionList = copy } }

    fun invalidateAiChatSessions() = mutate { aiChatSessionList = null }

    fun getOrLoadAiSkills(loader: () -> List<AiSkillConfig>): List<AiSkillConfig> =
        getOrLoad({ aiSkillList }, { aiSkillList = it }, { immutableCopy(loader()) })

    fun putAiSkills(list: List<AiSkillConfig>): List<AiSkillConfig> =
        immutableCopy(list).also { copy -> mutate { aiSkillList = copy } }

    fun getOrLoadAiImageProviders(loader: () -> List<AiImageProviderConfig>): List<AiImageProviderConfig> =
        getOrLoad({ aiImageProviderList }, { aiImageProviderList = it }, { immutableCopy(loader()) })

    fun putAiImageProviders(list: List<AiImageProviderConfig>): List<AiImageProviderConfig> =
        immutableCopy(list).also { copy -> mutate { aiImageProviderList = copy } }

    fun onPrefChanged(key: String?) {
        if (key == null) {
            clearAll()
            return
        }
        mutate {
            when (key) {
                PreferKey.bookshelfListItemStyle -> bookshelfListItemStyle = null
                PreferKey.loadCoverOnlyWifi -> loadCoverOnlyWifi = null
                PreferKey.bookshelfMargin -> bookshelfMargin = null
                PreferKey.searchGroup -> searchGroup = null
                PreferKey.importKeepName -> importKeepName = null
                PreferKey.importKeepGroup -> importKeepGroup = null
                PreferKey.importKeepEnable -> importKeepEnable = null
                PreferKey.importShowComment -> importShowComment = null
                PreferKey.aiProviderList -> {
                    aiProviderList = null
                    aiModelConfigList = null
                }
                PreferKey.aiModelConfigList -> aiModelConfigList = null
                PreferKey.aiMcpServerList -> aiMcpServerList = null
                PreferKey.aiChatSessionList -> aiChatSessionList = null
                PreferKey.aiSkillList -> aiSkillList = null
                PreferKey.aiImageProviderList -> aiImageProviderList = null
            }
        }
    }

    fun clearAll() = mutate {
        bookshelfListItemStyle = null
        loadCoverOnlyWifi = null
        bookshelfMargin = null
        searchGroup = null
        importKeepName = null
        importKeepGroup = null
        importKeepEnable = null
        importShowComment = null
        aiProviderList = null
        aiModelConfigList = null
        aiMcpServerList = null
        aiChatSessionList = null
        aiSkillList = null
        aiImageProviderList = null
    }

    fun reloadAppConfigScalars(config: AppConfig) {
        clearAll()
        config.editFontScale = appCtx.getPrefInt(PreferKey.editFontScale, 16)
        config.editNonPrintable = appCtx.getPrefInt(PreferKey.editNonPrintable, 0)
        config.editAutoWrap = appCtx.getPrefBoolean(PreferKey.editAutoWrap, true)
        config.editAutoComplete = appCtx.getPrefBoolean(PreferKey.editAutoComplete, true)
        config.showBoardLine = appCtx.getPrefInt(PreferKey.showBoardLine, 1)
        config.adaptSpecialStyle = appCtx.getPrefBoolean(PreferKey.adaptSpecialStyle, true)
        val nextMode = appCtx.getPrefString(PreferKey.themeMode, "0")
        config.themeMode = nextMode
        config.isEInkMode = appCtx.getPrefBoolean(PreferKey.eInkMode, false) || nextMode == "3"
        config.clickActionTL = appCtx.getPrefInt(PreferKey.clickActionTL, 2)
        config.clickActionTC = appCtx.getPrefInt(PreferKey.clickActionTC, 2)
        config.clickActionTR = appCtx.getPrefInt(PreferKey.clickActionTR, 1)
        config.clickActionML = appCtx.getPrefInt(PreferKey.clickActionML, 2)
        config.clickActionMC = appCtx.getPrefInt(PreferKey.clickActionMC, 0)
        config.clickActionMR = appCtx.getPrefInt(PreferKey.clickActionMR, 1)
        config.clickActionBL = appCtx.getPrefInt(PreferKey.clickActionBL, 2)
        config.clickActionBC = appCtx.getPrefInt(PreferKey.clickActionBC, 1)
        config.clickActionBR = appCtx.getPrefInt(PreferKey.clickActionBR, 1)
        config.userAgent = config.getPrefUserAgent()
        config.customHosts = appCtx.getPrefString(PreferKey.customHosts)
        config._hostMap = null
        config.editTheme = appCtx.getPrefInt(PreferKey.editTheme, 0)
        config.editThemeDark = appCtx.getPrefInt(PreferKey.editThemeDark, 0)
        config.editThemeAuto = appCtx.getPrefBoolean(PreferKey.editThemeAuto)
        config.useAntiAlias = appCtx.getPrefBoolean(PreferKey.antiAlias)
        config.useHighRefreshRate = appCtx.getPrefBoolean(PreferKey.highBrush, true)
        config.useDefaultCover = appCtx.getPrefBoolean(PreferKey.useDefaultCover, false)
        config.loadCoverHighQuality = appCtx.getPrefBoolean(PreferKey.loadCoverHighQuality, false)
        config.optimizeRender = CanvasRecorderFactory.isSupport &&
            appCtx.getPrefBoolean(PreferKey.optimizeRender, true)
        config.pageTurnPrewarm = appCtx.getPrefBoolean(PreferKey.pageTurnPrewarm, true)
        config.recordLog = appCtx.getPrefBoolean(PreferKey.recordLog)
    }
}
