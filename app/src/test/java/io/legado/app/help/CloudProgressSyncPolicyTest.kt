package io.legado.app.help

import io.legado.app.data.entities.BookProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudProgressSyncPolicyTest {

    @Test
    fun remoteAheadAppliesProgress() {
        val result = ProgressFetchResult.Found(
            BookProgress("", "", durChapterIndex = 3, durChapterPos = 20, durChapterTime = 100L, durChapterTitle = null)
        )
        assertEquals(
            SyncMergeAction.APPLY_REMOTE_AND_MARK_SYNCED,
            CloudProgressSyncPolicy.decide(2, 50, result)
        )
    }

    @Test
    fun remoteEqualOrBehindMarksSyncedWithoutOverwrite() {
        val result = ProgressFetchResult.Found(
            BookProgress("", "", durChapterIndex = 2, durChapterPos = 50, durChapterTime = 100L, durChapterTitle = null)
        )
        assertEquals(
            SyncMergeAction.MARK_SYNCED_ONLY,
            CloudProgressSyncPolicy.decide(2, 50, result)
        )
    }

    @Test
    fun fetchErrorRetriesLater() {
        assertEquals(
            SyncMergeAction.RETRY_LATER,
            CloudProgressSyncPolicy.decide(1, 1, ProgressFetchResult.Error(RuntimeException("network")))
        )
    }
}
