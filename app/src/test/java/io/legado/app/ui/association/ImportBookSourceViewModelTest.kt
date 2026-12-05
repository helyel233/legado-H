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

    private fun keepAllLocalOptions() = BookSourceImportOptions(
        keepName = true,
        keepGroup = true,
        keepEnable = true,
        groupName = null,
        addGroup = false
    )
}
