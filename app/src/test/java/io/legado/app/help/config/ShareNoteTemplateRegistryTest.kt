package io.legado.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ShareNoteTemplateRegistryTest {

    @Test
    fun `builtinTemplates contains four unique entries starting with default`() {
        val templates = ShareNoteTemplateManager.builtinTemplates
        assertEquals(4, templates.size)
        assertEquals(ShareNoteTemplateManager.BUILTIN_DIR_NAME, templates.first().id)
        assertEquals(templates.size, templates.map { it.id }.toSet().size)
        assertEquals(templates.size, templates.map { it.assetDir }.toSet().size)
    }

    @Test
    fun `resolveBuiltinSpec and isBuiltinId recognize all builtins and protect prefix`() {
        val ids = listOf(
            ShareNoteTemplateManager.BUILTIN_DIR_NAME,
            ShareNoteTemplateManager.BUILTIN_EDITORIAL_SERIF,
            ShareNoteTemplateManager.BUILTIN_LETTERPRESS_PAPER,
            ShareNoteTemplateManager.BUILTIN_COVER_ATMOSPHERE
        )
        ids.forEach { id ->
            assertNotNull("Expected builtin spec for $id", ShareNoteTemplateManager.resolveBuiltinSpec(id))
            assertTrue("Expected isBuiltinId=true for $id", ShareNoteTemplateManager.isBuiltinId(id))
        }
        assertNull(ShareNoteTemplateManager.resolveBuiltinSpec("custom_template"))
        assertNull(ShareNoteTemplateManager.resolveBuiltinSpec("  "))
        assertTrue(ShareNoteTemplateManager.isBuiltinId("builtin_future_pack"))
        assertFalse(ShareNoteTemplateManager.isBuiltinId("my_custom_note"))
        assertFalse(ShareNoteTemplateManager.isBuiltinId(null))
    }

    @Test
    fun `resolveEffectiveTemplateId preserves valid saved id and falls back to default`() {
        val available = ShareNoteTemplateManager.builtinTemplates.map { it.id }.toSet() + "custom_1"
        assertEquals(
            ShareNoteTemplateManager.BUILTIN_EDITORIAL_SERIF,
            ShareNoteTemplateManager.resolveEffectiveTemplateId(
                ShareNoteTemplateManager.BUILTIN_EDITORIAL_SERIF,
                available
            )
        )
        assertEquals(
            "custom_1",
            ShareNoteTemplateManager.resolveEffectiveTemplateId("custom_1", available)
        )
        assertEquals(
            ShareNoteTemplateManager.BUILTIN_DIR_NAME,
            ShareNoteTemplateManager.resolveEffectiveTemplateId("deleted_template", available)
        )
        assertEquals(
            ShareNoteTemplateManager.BUILTIN_DIR_NAME,
            ShareNoteTemplateManager.resolveEffectiveTemplateId("", available)
        )
    }

    @Test
    fun `all builtin asset templates exist offline and obey capture contract`() {
        val assetsRoot = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.exists() }
        assertNotNull("Assets directory should exist in test working dir", assetsRoot)

        ShareNoteTemplateManager.builtinTemplates.forEach { spec ->
            val file = File(assetsRoot!!, "${spec.assetDir}/template.html")
            assertTrue("Missing asset template: ${file.path}", file.exists())
            val html = file.readText()
            assertTrue("${spec.id} missing data-reeden-capture", html.contains("data-reeden-capture"))
            assertTrue(
                "${spec.id} missing render bootstrap call",
                html.contains("window.ReedenShareTemplate.render(window.ReedenShareTemplateMock);")
            )
            assertFalse("${spec.id} must be offline (no http://)", html.contains("http://"))
            assertFalse("${spec.id} must be offline (no https://)", html.contains("https://"))
        }
    }
}
