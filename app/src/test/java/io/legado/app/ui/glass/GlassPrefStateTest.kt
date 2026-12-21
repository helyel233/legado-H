package io.legado.app.ui.glass

import android.app.Application
import android.os.Looper
import io.legado.app.constant.PreferKey
import io.legado.app.utils.defaultSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * [GlassPrefState] 版本号的触发面：只认玻璃相关的偏好键，主线程直接加，
 * 后台线程投递回主线程。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class GlassPrefStateTest {

    @Test
    fun `relevant keys cover theme and ignore unrelated prefs`() {
        assertTrue(GlassPrefState.isRelevantKey(null))
        assertTrue(GlassPrefState.isRelevantKey(PreferKey.themeMode))
        assertTrue(GlassPrefState.isRelevantKey(PreferKey.bgImage))
        assertFalse(GlassPrefState.isRelevantKey("some.unrelated.pref"))
    }

    @Test
    fun `main thread key bumps the version`() {
        val before = GlassPrefState.version
        GlassPrefState.onPreferenceChanged(PreferKey.themeMode)
        assertEquals(before + 1, GlassPrefState.version)
        GlassPrefState.onPreferenceChanged("some.unrelated.pref")
        assertEquals(before + 1, GlassPrefState.version)
    }

    @Test
    fun `background thread change is posted to the main thread`() {
        val before = GlassPrefState.version
        val t = Thread { GlassPrefState.onPreferenceChanged(PreferKey.themeMode) }
        t.start()
        t.join()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before + 1, GlassPrefState.version)
    }

    @Test
    fun `ensureRegistered turns a real pref write into a version bump`() {
        val context = RuntimeEnvironment.getApplication()
        GlassPrefState.ensureRegistered(context)
        val before = GlassPrefState.version
        context.defaultSharedPreferences.edit().putString(PreferKey.themeMode, "1").commit()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before + 1, GlassPrefState.version)
    }
}
