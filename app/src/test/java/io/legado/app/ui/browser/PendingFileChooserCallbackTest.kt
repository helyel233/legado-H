package io.legado.app.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class PendingFileChooserCallbackTest {

    @Test
    fun replaceCancelsPreviousAndDeliverRunsOnce() {
        val holder = PendingFileChooserCallback<String>()
        val firstEvents = mutableListOf<String?>()
        val secondEvents = mutableListOf<String?>()

        holder.replace { firstEvents.add(it) }
        holder.replace { secondEvents.add(it) }
        assertEquals(listOf<String?>(null), firstEvents)

        holder.deliver("picked")
        holder.deliver("ignored")
        holder.cancel()
        assertEquals(listOf<String?>("picked"), secondEvents)
    }

    @Test
    fun cancelDeliversNullOnce() {
        val holder = PendingFileChooserCallback<String>()
        val events = mutableListOf<String?>()

        holder.replace { events.add(it) }
        holder.cancel()
        holder.cancel()
        assertEquals(listOf<String?>(null), events)
    }
}
