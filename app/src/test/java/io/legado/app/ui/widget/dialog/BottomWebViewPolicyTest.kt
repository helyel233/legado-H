package io.legado.app.ui.widget.dialog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomWebViewPolicyTest {

    @Test
    fun `decideUrlLoad routes http and https in app`() {
        assertEquals(BottomWebViewPolicy.UrlLoadAction.OPEN_IN_APP, BottomWebViewPolicy.decideUrlLoad("http"))
        assertEquals(BottomWebViewPolicy.UrlLoadAction.OPEN_IN_APP, BottomWebViewPolicy.decideUrlLoad("https"))
    }

    @Test
    fun `decideUrlLoad routes legado and yuedu schemes to import`() {
        assertEquals(BottomWebViewPolicy.UrlLoadAction.IMPORT_LEGADO_URI, BottomWebViewPolicy.decideUrlLoad("legado"))
        assertEquals(BottomWebViewPolicy.UrlLoadAction.IMPORT_LEGADO_URI, BottomWebViewPolicy.decideUrlLoad("yuedu"))
    }

    @Test
    fun `decideUrlLoad asks external for other blank or null schemes`() {
        assertEquals(BottomWebViewPolicy.UrlLoadAction.ASK_EXTERNAL, BottomWebViewPolicy.decideUrlLoad("mailto"))
        assertEquals(BottomWebViewPolicy.UrlLoadAction.ASK_EXTERNAL, BottomWebViewPolicy.decideUrlLoad(""))
        assertEquals(BottomWebViewPolicy.UrlLoadAction.ASK_EXTERNAL, BottomWebViewPolicy.decideUrlLoad(null))
    }

    @Test
    fun `shouldBlockOfflineRequest only blocks http and https when offline`() {
        assertTrue(BottomWebViewPolicy.shouldBlockOfflineRequest("http", offlineMode = true))
        assertTrue(BottomWebViewPolicy.shouldBlockOfflineRequest("https", offlineMode = true))
        assertFalse(BottomWebViewPolicy.shouldBlockOfflineRequest("data", offlineMode = true))
        assertFalse(BottomWebViewPolicy.shouldBlockOfflineRequest(null, offlineMode = true))
        assertFalse(BottomWebViewPolicy.shouldBlockOfflineRequest("http", offlineMode = false))
        assertFalse(BottomWebViewPolicy.shouldBlockOfflineRequest("https", offlineMode = false))
    }
}
