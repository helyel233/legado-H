package io.legado.app.ui.association

import android.app.Application
import androidx.fragment.app.FragmentFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ImportSourceGroupPickerRestorationTest {

    @Test
    fun pickerCanBeInstantiatedByFragmentFactoryAfterRecreation() {
        val restored = FragmentFactory().instantiate(
            javaClass.classLoader!!,
            "io.legado.app.ui.association.ImportSourceGroupPickerDialog"
        )

        assertNotNull(restored)
    }

    @Test
    fun pickerInputsAreStoredInFragmentArguments() {
        val picker = ImportSourceGroupPickerDialog.create(
            initialGroup = "Research",
            initialAppendMode = true,
            existingGroups = listOf("Fiction", "Non-fiction")
        )

        assertEquals("Research", picker.arguments?.getString("initialGroup"))
        assertEquals(true, picker.arguments?.getBoolean("initialAppendMode"))
        assertEquals(
            arrayListOf("Fiction", "Non-fiction"),
            picker.arguments?.getStringArrayList("existingGroups")
        )
    }
}
