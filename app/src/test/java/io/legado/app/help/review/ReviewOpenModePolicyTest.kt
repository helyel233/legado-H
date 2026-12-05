package io.legado.app.help.review

import io.legado.app.help.book.BookImgClick
import io.legado.app.help.config.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewOpenModePolicyTest {

    @Test
    fun snapshotFirstFallsBackToNetworkWhenSnapshotMissing() {
        assertEquals(
            BookImgClick.OpenAction.OPEN_NETWORK,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.SNAPSHOT_FIRST, hasSnapshot = false),
        )
        assertEquals(
            BookImgClick.OpenAction.OPEN_SNAPSHOT,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.SNAPSHOT_FIRST, hasSnapshot = true),
        )
    }

    @Test
    fun snapshotFirstAndNetworkModesKeepExistingFallbackSemantics() {
        assertEquals(
            BookImgClick.OpenAction.OPEN_SNAPSHOT,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.SNAPSHOT_FIRST, hasSnapshot = true),
        )
        assertEquals(
            BookImgClick.OpenAction.OPEN_NETWORK,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.SNAPSHOT_FIRST, hasSnapshot = false),
        )
        assertEquals(
            BookImgClick.OpenAction.OPEN_NETWORK,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.NETWORK, hasSnapshot = true),
        )
        assertEquals(
            BookImgClick.OpenAction.OPEN_NETWORK,
            BookImgClick.decideOpenAction(AppConfig.ReviewOpenMode.NETWORK, hasSnapshot = false),
        )
    }

    @Test
    fun normalizeReviewOpenModeMapsLegacyAndUnknownValuesCleanly() {
        assertEquals(
            AppConfig.ReviewOpenMode.SNAPSHOT_FIRST,
            ReviewOpenModePolicy.normalize("offline"),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.SNAPSHOT_FIRST,
            ReviewOpenModePolicy.normalize(AppConfig.ReviewOpenMode.SNAPSHOT_FIRST),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.SNAPSHOT_FIRST,
            ReviewOpenModePolicy.normalize("snapshot_only"),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.NETWORK,
            ReviewOpenModePolicy.normalize(AppConfig.ReviewOpenMode.NETWORK),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.NETWORK,
            ReviewOpenModePolicy.normalize("network_only"),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.NETWORK,
            ReviewOpenModePolicy.normalize(null),
        )
        assertEquals(
            AppConfig.ReviewOpenMode.NETWORK,
            ReviewOpenModePolicy.normalize("unknown_legacy_mode"),
        )
    }
}
