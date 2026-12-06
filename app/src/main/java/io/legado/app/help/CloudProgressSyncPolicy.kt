package io.legado.app.help

import io.legado.app.data.entities.BookProgress

sealed class ProgressFetchResult {
    data class Found(val progress: BookProgress) : ProgressFetchResult()
    object NotFound : ProgressFetchResult()
    data class Error(val throwable: Throwable) : ProgressFetchResult()
}

enum class SyncMergeAction {
    APPLY_REMOTE_AND_MARK_SYNCED,
    MARK_SYNCED_ONLY,
    RETRY_LATER
}

object CloudProgressSyncPolicy {

    fun decide(
        localChapter: Int,
        localPos: Int,
        fetchResult: ProgressFetchResult
    ): SyncMergeAction = when (fetchResult) {
        is ProgressFetchResult.Found -> {
            val remote = fetchResult.progress
            if (remote.durChapterIndex > localChapter ||
                (remote.durChapterIndex == localChapter && remote.durChapterPos > localPos)
            ) {
                SyncMergeAction.APPLY_REMOTE_AND_MARK_SYNCED
            } else {
                SyncMergeAction.MARK_SYNCED_ONLY
            }
        }
        ProgressFetchResult.NotFound -> SyncMergeAction.MARK_SYNCED_ONLY
        is ProgressFetchResult.Error -> SyncMergeAction.RETRY_LATER
    }
}
