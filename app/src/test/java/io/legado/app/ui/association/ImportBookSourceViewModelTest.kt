package io.legado.app.ui.association

import android.app.Application
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ImportBookSourceViewModelTest {

    @Test
    fun filterValidBookSourcesKeepsOnlyUsableEntries() {
        val valid = BookSource(
            bookSourceUrl = "https://valid.example",
            bookSourceName = "valid",
            searchUrl = "https://valid.example/search"
        )
        val result = filterValidBookSources(
            listOf(
                valid,
                BookSource(bookSourceUrl = "  "),
                BookSource(bookSourceUrl = "https://empty.example"),
                BookSource()
            )
        )

        assertEquals(listOf(valid), result.valid)
        assertEquals(3, result.skippedCount)
    }

    @Test
    fun filterValidBookSourcesRejectsAllInvalidEntries() {
        val result = filterValidBookSources(
            listOf(
                BookSource(),
                BookSource(bookSourceUrl = " "),
                BookSource(bookSourceUrl = "https://empty.example")
            )
        )

        assertTrue(result.valid.isEmpty())
        assertEquals(3, result.skippedCount)
    }

    @Test
    fun resetImportStateClearsPreviousImportData() {
        val viewModel = ImportBookSourceViewModel(RuntimeEnvironment.getApplication())
        viewModel.skippedInvalidCountLiveData.value = 3
        viewModel.allSources.add(
            BookSource(
                bookSourceUrl = "https://old.example",
                bookSourceName = "old"
            )
        )
        viewModel.checkSources.add(null)
        viewModel.selectStatus.add(true)
        viewModel.newSourceStatus.add(true)
        viewModel.updateSourceStatus.add(true)

        viewModel.resetImportState()

        assertTrue(viewModel.allSources.isEmpty())
        assertTrue(viewModel.checkSources.isEmpty())
        assertTrue(viewModel.selectStatus.isEmpty())
        assertTrue(viewModel.newSourceStatus.isEmpty())
        assertTrue(viewModel.updateSourceStatus.isEmpty())
        assertEquals(0, viewModel.skippedInvalidCountLiveData.value)
    }

    @Test
    fun newerImportMakesOlderGenerationStale() {
        val viewModel = ImportBookSourceViewModel(RuntimeEnvironment.getApplication())

        val firstGeneration = viewModel.beginImportGeneration()
        val secondGeneration = viewModel.beginImportGeneration()

        assertTrue(viewModel.isCurrentImportGeneration(secondGeneration))
        assertTrue(!viewModel.isCurrentImportGeneration(firstGeneration))
    }

    @Test
    fun staleLocalCandidateFromOldUrlIsIgnored() {
        val imported = BookSource(
            bookSourceUrl = "https://new.example/source",
            bookSourceName = "remote name",
            bookSourceGroup = "remote group",
            customOrder = 7,
            enabled = true,
            enabledExplore = true
        )
        val oldLocal = BookSourcePart(
            bookSourceUrl = "https://old.example/source",
            bookSourceName = "old local name",
            bookSourceGroup = "old local group",
            customOrder = 99,
            enabled = false,
            enabledExplore = false
        )

        val prepared = prepareBookSourceForImport(
            importedSource = imported,
            localCandidate = oldLocal,
            options = keepAllLocalOptions()
        )

        assertEquals("remote name", prepared.bookSourceName)
        assertEquals("remote group", prepared.bookSourceGroup)
        assertEquals(7, prepared.customOrder)
        assertTrue(prepared.enabled)
        assertTrue(prepared.enabledExplore)
        assertNull(resolveBookSourceImportConflict(imported, oldLocal).localSource)
    }

    @Test
    fun matchingLocalCandidateSuppliesPreservedFields() {
        val url = "https://same.example/source"
        val imported = BookSource(
            bookSourceUrl = url,
            bookSourceName = "remote name",
            bookSourceGroup = "remote group",
            customOrder = 7,
            enabled = true,
            enabledExplore = true
        )
        val matchingLocal = BookSourcePart(
            bookSourceUrl = url,
            bookSourceName = "local name",
            bookSourceGroup = "local group",
            customOrder = 99,
            enabled = false,
            enabledExplore = false
        )

        val prepared = prepareBookSourceForImport(
            importedSource = imported,
            localCandidate = matchingLocal,
            options = keepAllLocalOptions()
        )

        assertEquals("local name", prepared.bookSourceName)
        assertEquals("local group", prepared.bookSourceGroup)
        assertEquals(99, prepared.customOrder)
        assertEquals(false, prepared.enabled)
        assertEquals(false, prepared.enabledExplore)
    }

    @Test
    fun conflictSelectionKeepsExistingTimestampPolicy() {
        val imported = BookSource(
            bookSourceUrl = "https://same.example/source",
            lastUpdateTime = 20
        )
        val olderLocal = BookSourcePart(
            bookSourceUrl = imported.bookSourceUrl,
            lastUpdateTime = 10
        )

        val conflict = resolveBookSourceImportConflict(imported, olderLocal)

        assertEquals(false, conflict.isNew)
        assertTrue(conflict.isUpdate)
        assertTrue(conflict.selectedByDefault)
    }

    @Test
    fun mergeGroupInputTogglesMultipleGroupsAndReplacesTrailingFilter() {
        val existing = listOf("小说", "轻小说", "漫画", "听书")

        assertEquals("小说", mergeGroupInput("", "小说", existing))
        assertEquals("小说,轻小说", mergeGroupInput("小说", "轻小说", existing))
        assertEquals("轻小说", mergeGroupInput("小说,轻小说", "小说", existing))
        assertEquals("", mergeGroupInput("小说", "小说", existing))
        assertEquals("小说,漫画", mergeGroupInput("小说,漫", "漫画", existing))
        assertEquals("新分组,漫画", mergeGroupInput("新分组,", "漫画", existing))
    }

    @Test
    fun extractGroupFilterKeyKeepsOtherGroupsVisibleAfterSelection() {
        val existing = listOf("小说", "轻小说", "漫画")

        assertEquals("", extractGroupFilterKey("", existing))
        assertEquals("", extractGroupFilterKey("小说", existing))
        assertEquals("", extractGroupFilterKey("小说,轻小说", existing))
        assertEquals("漫", extractGroupFilterKey("小说,漫", existing))
        assertEquals("", extractGroupFilterKey("新分组,", existing))
    }

    @Test
    fun prepareBookSourceForImportAppliesMultipleCustomGroups() {
        val imported = BookSource(
            bookSourceUrl = "https://multi.example/source",
            bookSourceName = "source",
            bookSourceGroup = "原分组,小说"
        )

        val replaced = prepareBookSourceForImport(
            importedSource = imported,
            localCandidate = null,
            options = BookSourceImportOptions(
                keepName = false,
                keepGroup = false,
                keepEnable = false,
                groupName = "小说， 漫画, 小说,",
                addGroup = false
            )
        )
        assertEquals("小说,漫画", replaced.bookSourceGroup)

        val appended = prepareBookSourceForImport(
            importedSource = imported,
            localCandidate = null,
            options = BookSourceImportOptions(
                keepName = false,
                keepGroup = false,
                keepEnable = false,
                groupName = "小说,漫画",
                addGroup = true
            )
        )
        assertEquals("原分组,小说,漫画", appended.bookSourceGroup)
    }

    @Test
    fun collectCurrentGroupsMergesSourceAndCustomGroupsRespectingKeepGroup() {
        val sources = listOf(
            BookSource(bookSourceUrl = "https://a.example", bookSourceGroup = "远程A,小说"),
            BookSource(bookSourceUrl = "https://b.example", bookSourceGroup = "漫画")
        )
        val locals = listOf(
            BookSourcePart(bookSourceUrl = "https://a.example", bookSourceGroup = "本地收藏"),
            null
        )

        assertEquals(
            listOf("远程A", "小说", "漫画", "精品"),
            collectCurrentGroups(sources, locals, keepGroup = false, customGroup = "小说,精品")
        )
        assertEquals(
            listOf("本地收藏", "漫画", "精品"),
            collectCurrentGroups(sources, locals, keepGroup = true, customGroup = "精品")
        )
    }

    @Test
    fun prepareBookSourceForImportRespectsCurrentGroupToggles() {
        val sourceA = BookSource(
            bookSourceUrl = "https://a.example",
            bookSourceName = "A",
            bookSourceGroup = "原分组,小说"
        )
        val sourceB = BookSource(
            bookSourceUrl = "https://b.example",
            bookSourceName = "B",
            bookSourceGroup = "漫画"
        )

        // 未选自定义分组：点击关闭某个自带分组
        val disabledOne = prepareBookSourceForImport(
            importedSource = sourceA,
            localCandidate = null,
            options = BookSourceImportOptions(
                keepName = false,
                keepGroup = false,
                keepEnable = false,
                groupName = null,
                addGroup = false,
                groupOverrides = mapOf("小说" to false)
            )
        )
        assertEquals("原分组", disabledOne.bookSourceGroup)

        // 全部关闭时分组置空
        val disabledAll = prepareBookSourceForImport(
            importedSource = sourceB,
            localCandidate = null,
            options = BookSourceImportOptions(
                keepName = false,
                keepGroup = false,
                keepEnable = false,
                groupName = null,
                addGroup = false,
                groupOverrides = mapOf("漫画" to false)
            )
        )
        assertNull(disabledAll.bookSourceGroup)

        // 替换模式下手动重新开启一个自带分组，并关闭一个自定义分组；且不串到其他书源
        val replaceWithOverrides = BookSourceImportOptions(
            keepName = false,
            keepGroup = false,
            keepEnable = false,
            groupName = "精品,常用",
            addGroup = false,
            groupOverrides = mapOf("原分组" to true, "常用" to false)
        )
        assertEquals(
            "原分组,精品",
            prepareBookSourceForImport(sourceA, null, replaceWithOverrides).bookSourceGroup
        )
        assertEquals(
            "精品",
            prepareBookSourceForImport(sourceB, null, replaceWithOverrides).bookSourceGroup
        )
    }

    private fun keepAllLocalOptions() = BookSourceImportOptions(
        keepName = true,
        keepGroup = true,
        keepEnable = true,
        groupName = null,
        addGroup = false
    )
}
