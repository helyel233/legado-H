package io.legado.app.ui.config

import io.legado.app.ui.main.explore.DiscoverySuiteManageActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M4 纯 JVM 单测：验证 [SearchDestination.Activity] 白名单校验与可构造性。
 */
class SettingsSearchRoutingTest {

    @Test
    fun allowedManageActivities_passWhitelistCheck() {
        val allowed = listOf(
            AppearanceKitActivity::class.java.name,
            BubbleManageActivity::class.java.name,
            AdvancedTitleManageActivity::class.java.name,
            AdvancedTipManageActivity::class.java.name,
            EpubLoadingTemplateManageActivity::class.java.name,
            ShareNoteTemplateManageActivity::class.java.name,
            DiscoverySuiteManageActivity::class.java.name,
            BookInfoManageActivity::class.java.name
        )
        allowed.forEach { className ->
            val dest = SearchDestination.Activity(className)
            assertTrue("Expected allowed: $className", SettingsSearchIndex.isAllowedActivityDestination(dest))
        }
    }

    @Test
    fun arbitraryOrUnknownActivity_isRejectedByWhitelist() {
        listOf(
            "io.legado.app.ui.config.ThemeManageActivity",
            "io.legado.app.ui.config.TopBarManageActivity",
            "io.legado.app.ui.config.NavigationBarManageActivity",
            "io.legado.app.ui.config.CoverCollectionManageActivity",
            "io.legado.app.ui.main.MainActivity",
            "com.example.EvilActivity"
        ).forEach { className ->
            assertFalse(
                "Expected rejected: $className",
                SettingsSearchIndex.isAllowedActivityDestination(
                    SearchDestination.Activity(className)
                )
            )
        }
    }
}
