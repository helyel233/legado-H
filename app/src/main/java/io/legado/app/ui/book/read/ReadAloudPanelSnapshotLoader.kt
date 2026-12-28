package io.legado.app.ui.book.read

import android.content.Context
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.AiReadAloudRoleCache
import io.legado.app.data.entities.AiReadAloudUsageRecord
import io.legado.app.data.entities.BookCharacter
import io.legado.app.data.entities.ReadAloudBgmTrack
import io.legado.app.help.ai.AiReadAloudBgmService
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.readaloud.speech.SpeechRoute
import io.legado.app.help.readaloud.speech.SpeechVoiceCatalogRepository
import io.legado.app.model.ReadAloud
import io.legado.app.ui.book.read.config.routeMatchesGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.util.concurrent.ConcurrentHashMap

/**
 * Offloads ReadAloudPlayerPanel and ReadAloudConfigDialog SQLite queries onto Dispatchers.IO
 * with lightweight in-memory caches so UI state construction never blocks the main thread.
 */
internal class ReadAloudPanelSnapshotLoader {

    private sealed interface RoleCacheEntry {
        data class Hit(val value: AiReadAloudRoleCache) : RoleCacheEntry
        data object Miss : RoleCacheEntry
    }

    private val chapterPreviews = ConcurrentHashMap<String, List<ReadAloudPlayerPanel.ChapterPreviewUi>>()
    private val characterPreviews = ConcurrentHashMap<String, List<ReadAloudPlayerPanel.CharacterPreviewUi>>()
    private val audioInfos = ConcurrentHashMap<String, ReadAloudPlayerPanel.AudioInfoUi>()
    private val roleCaches = ConcurrentHashMap<String, RoleCacheEntry>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    private fun <V : Any> ConcurrentHashMap<String, V>.putBounded(key: String, value: V) {
        if (size >= MAX_CACHE_ENTRIES && !containsKey(key)) clear()
        this[key] = value
    }

    @Volatile
    private var ttsEngineKey: String = ""

    @Volatile
    private var ttsEngineOptions: List<ReadAloudPlayerPanel.TtsEngineUi> = emptyList()

    fun peekRoleCache(cacheKey: String?, onLoaded: () -> Unit): AiReadAloudRoleCache? {
        if (cacheKey.isNullOrBlank()) return null
        roleCaches[cacheKey]?.let { entry ->
            return (entry as? RoleCacheEntry.Hit)?.value
        }
        val taskKey = "role:$cacheKey"
        if (inFlight.add(taskKey)) {
            Coroutine.async(Coroutine.defaultScope) {
                runCatching { appDb.aiReadAloudRoleCacheDao.get(cacheKey) }.getOrNull()
            }.onSuccess { loaded ->
                inFlight.remove(taskKey)
                roleCaches.putBounded(
                    cacheKey,
                    if (loaded != null) RoleCacheEntry.Hit(loaded) else RoleCacheEntry.Miss
                )
                if (loaded != null) onLoaded()
            }.onError {
                inFlight.remove(taskKey)
            }
        }
        return null
    }

    fun peekChapterPreview(
        bookUrl: String?,
        currentIndex: Int,
        chapterCount: Int,
        onLoaded: () -> Unit
    ): List<ReadAloudPlayerPanel.ChapterPreviewUi> {
        if (bookUrl.isNullOrBlank() || chapterCount <= 0) return emptyList()
        val key = "$bookUrl|$currentIndex|$chapterCount"
        chapterPreviews[key]?.let { return it }
        val taskKey = "ch:$key"
        if (inFlight.add(taskKey)) {
            val start = (currentIndex - 5).coerceAtLeast(0)
            val end = (currentIndex + 6).coerceAtMost(chapterCount - 1)
            Coroutine.async(Coroutine.defaultScope) {
                runCatching {
                    appDb.bookChapterDao.getChapterList(bookUrl, start, end).map { chapter ->
                        ReadAloudPlayerPanel.ChapterPreviewUi(
                            index = chapter.index,
                            title = chapter.title.ifBlank { appCtx.getString(R.string.ra_panel_untitled_chapter) },
                            indexText = if (chapter.isVolume) {
                                appCtx.getString(R.string.ra_panel_volume)
                            } else {
                                "${chapter.index + 1}/$chapterCount"
                            },
                            current = chapter.index == currentIndex,
                            volume = chapter.isVolume,
                            key = "$bookUrl:${chapter.index}:${chapter.title}"
                        )
                    }
                }.getOrDefault(emptyList())
            }.onSuccess { list ->
                inFlight.remove(taskKey)
                chapterPreviews.putBounded(key, list)
                if (list.isNotEmpty()) onLoaded()
            }.onError {
                inFlight.remove(taskKey)
            }
        }
        return emptyList()
    }

    fun peekCharacterPreview(
        bookUrl: String?,
        onLoaded: () -> Unit
    ): List<ReadAloudPlayerPanel.CharacterPreviewUi> {
        if (bookUrl.isNullOrBlank()) return emptyList()
        characterPreviews[bookUrl]?.let { return it }
        val taskKey = "char:$bookUrl"
        if (inFlight.add(taskKey)) {
            Coroutine.async(Coroutine.defaultScope) {
                runCatching {
                    appDb.bookCharacterDao.characters(bookUrl).take(8).map { character ->
                        ReadAloudPlayerPanel.CharacterPreviewUi(
                            id = character.id,
                            name = character.displayName(),
                            role = character.roleLabel(),
                            summary = character.snapshotPreviewSummary(),
                            key = "character:${character.id}"
                        )
                    }
                }.getOrDefault(emptyList())
            }.onSuccess { list ->
                inFlight.remove(taskKey)
                characterPreviews.putBounded(bookUrl, list)
                if (list.isNotEmpty()) onLoaded()
            }.onError {
                inFlight.remove(taskKey)
            }
        }
        return emptyList()
    }

    fun peekAudioInfo(
        bookUrl: String?,
        chapterIndex: Int,
        onLoaded: () -> Unit
    ): ReadAloudPlayerPanel.AudioInfoUi {
        if (bookUrl.isNullOrBlank() || chapterIndex < 0) {
            return ReadAloudPlayerPanel.AudioInfoUi(enabled = AppConfig.aiReadAloudBgmEnabled)
        }
        val key = "$bookUrl|$chapterIndex|${AppConfig.aiReadAloudBgmEnabled}"
        audioInfos[key]?.let { return it }
        val taskKey = "audio:$key"
        if (inFlight.add(taskKey)) {
            Coroutine.async(Coroutine.defaultScope) {
                val cached = runCatching {
                    AiReadAloudBgmService.cachedAudioInfoForChapter(bookUrl, chapterIndex)
                }.getOrNull()
                val usage = runCatching {
                    appDb.aiReadAloudUsageRecordDao
                        .list(AiReadAloudUsageRecord.TYPE_AUDIO, bookUrl, limit = 80)
                        .firstOrNull { it.chapterIndex == chapterIndex }
                }.getOrNull()
                val fingerprint = buildString {
                    append(AppConfig.aiReadAloudBgmEnabled)
                    append('|')
                    append(cached?.cacheKey.orEmpty())
                    append('|')
                    append(cached?.status.orEmpty())
                    append('|')
                    append(cached?.assignmentCount ?: 0)
                    append('|')
                    append(cached?.soundEffectCount ?: 0)
                    append('|')
                    append(cached?.updatedAt ?: 0L)
                    append('|')
                    append(usage?.id ?: 0L)
                    append('|')
                    append(usage?.totalTokens ?: 0)
                }
                ReadAloudPlayerPanel.AudioInfoUi(
                    enabled = AppConfig.aiReadAloudBgmEnabled,
                    cacheKey = cached?.cacheKey.orEmpty(),
                    status = cached?.status.orEmpty(),
                    bgmCount = cached?.assignmentCount ?: 0,
                    soundEffectCount = cached?.soundEffectCount ?: 0,
                    bgmNames = cached?.bgmTrackNames.orEmpty(),
                    soundEffectNames = cached?.soundEffectTrackNames.orEmpty(),
                    elapsedMillis = usage?.elapsedMillis ?: 0L,
                    requestCount = usage?.requestCount ?: 0,
                    inputTokens = usage?.inputTokens ?: 0,
                    cachedInputTokens = usage?.cachedInputTokens ?: 0,
                    outputTokens = usage?.outputTokens ?: 0,
                    totalTokens = usage?.totalTokens ?: 0,
                    error = usage?.error.orEmpty(),
                    fingerprint = fingerprint
                )
            }.onSuccess { info ->
                inFlight.remove(taskKey)
                audioInfos.putBounded(key, info)
                onLoaded()
            }.onError {
                inFlight.remove(taskKey)
            }
        }
        return ReadAloudPlayerPanel.AudioInfoUi(enabled = AppConfig.aiReadAloudBgmEnabled)
    }

    fun peekTtsEngineOptions(
        context: Context,
        onLoaded: () -> Unit
    ): List<ReadAloudPlayerPanel.TtsEngineUi> {
        val currentEngine = ReadAloud.ttsEngine.orEmpty()
        val cached = ttsEngineOptions
        if (ttsEngineKey == currentEngine && cached.isNotEmpty()) {
            return cached
        }
        val taskKey = "tts:$currentEngine"
        if (inFlight.add(taskKey)) {
            val appContext = context.applicationContext
            Coroutine.async(Coroutine.defaultScope) {
                val httpTtsList = runCatching { appDb.httpTTSDao.all }.getOrDefault(emptyList())
                val currentRoute = SpeechRoute.fromTtsEngineValue(currentEngine)
                SpeechVoiceCatalogRepository
                    .allGroups(appContext, httpTtsList)
                    .map { group ->
                        ReadAloudPlayerPanel.TtsEngineUi(
                            title = group.title,
                            subtitle = group.subtitle,
                            value = group.engineValue,
                            selected = routeMatchesGroup(currentRoute, group),
                            key = group.key,
                            group = group
                        )
                    }
            }.onSuccess { list ->
                inFlight.remove(taskKey)
                ttsEngineKey = currentEngine
                ttsEngineOptions = list
                onLoaded()
            }.onError {
                inFlight.remove(taskKey)
            }
        }
        return cached
    }

    fun invalidateTtsEngineOptions() {
        ttsEngineKey = ""
        ttsEngineOptions = emptyList()
    }

    fun invalidateChapterCaches() {
        roleCaches.clear()
        audioInfos.clear()
        characterPreviews.clear()
    }

    fun loadChapterTitleAsync(bookUrl: String, chapterIndex: Int, onLoaded: (String?) -> Unit) {
        if (bookUrl.isBlank()) return
        Coroutine.async(Coroutine.defaultScope) {
            runCatching { appDb.bookChapterDao.getChapter(bookUrl, chapterIndex)?.title }.getOrNull()
        }.onSuccess { title ->
            onLoaded(title)
        }
    }

    fun loadHttpTtsLoginAsync(engineValue: String, onNeedsLogin: (Long) -> Unit) {
        val httpId = engineValue.toLongOrNull() ?: return
        Coroutine.async(Coroutine.defaultScope) {
            runCatching { appDb.httpTTSDao.get(httpId) }.getOrNull()
                ?.takeIf { !it.loginUrl.isNullOrBlank() && it.getLoginInfo().isNullOrBlank() }
                ?.id
        }.onSuccess { loginId ->
            if (loginId != null) onNeedsLogin(loginId)
        }
    }

    private fun BookCharacter.snapshotPreviewSummary(): String {
        return listOf(identity, skills, attributes, biography)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .take(80)
            .ifBlank { appCtx.getString(R.string.ra_panel_no_character_summary) }
    }

    private companion object {
        const val MAX_CACHE_ENTRIES = 128
    }
}

internal object ReadAloudConfigSummaryCache {

    data class Snapshot(
        val httpEngineId: Long? = null,
        val httpEngineName: String? = null,
        val bgmCount: Int = 0,
        val sfxCount: Int = 0,
        val usageCount: Int = 0
    )

    @Volatile
    var snapshot: Snapshot = Snapshot()
        private set

    fun refreshAsync(scope: CoroutineScope, httpEngineId: Long?, onUpdated: () -> Unit) {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val name = httpEngineId?.let { runCatching { appDb.httpTTSDao.getName(it) }.getOrNull() }
                val bgm = runCatching {
                    appDb.readAloudBgmDao.enabledTracksByType(ReadAloudBgmTrack.TYPE_BGM).size
                }.getOrDefault(0)
                val sfx = runCatching {
                    appDb.readAloudBgmDao.enabledTracksByType(ReadAloudBgmTrack.TYPE_SFX).size
                }.getOrDefault(0)
                val usage = runCatching {
                    appDb.aiReadAloudUsageRecordDao.list(limit = 1000).size
                }.getOrDefault(0)
                Snapshot(httpEngineId, name, bgm, sfx, usage)
            }
            if (loaded != snapshot) {
                snapshot = loaded
                onUpdated()
            }
        }
    }
}
