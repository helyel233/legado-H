package io.legado.app.data

import android.app.Application
import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 119 → 120 的纯加索引迁移：索引名、列顺序与幂等。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class DatabaseMigration120Test {

    private val dbName = "migration-119-120-test.db"
    private lateinit var context: Context
    private var helper: SupportSQLiteOpenHelper? = null

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        helper?.close()
        context.deleteDatabase(dbName)
    }

    private fun openLegacyDb(): SupportSQLiteDatabase {
        val h = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(119) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `rssArticles` (`origin` TEXT NOT NULL, `sort` TEXT NOT NULL, `order` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE `readRecord` (`bookName` TEXT NOT NULL, `readTime` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE `rssStars` (`group` TEXT NOT NULL, `starTime` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE `readRecentBooks` (`lastRead` INTEGER NOT NULL)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper = h
        return h.writableDatabase
    }

    @Test
    fun `migration creates the five indexes with the room column order and is idempotent`() {
        val db = openLegacyDb()
        assertEquals(emptySet<String>(), indexNames(db))

        MIGRATION_119_120.migrate(db)
        assertEquals(
            setOf(
                "index_rssArticles_origin_sort_order",
                "index_readRecord_bookName",
                "index_rssStars_group_starTime",
                "index_rssStars_starTime",
                "index_readRecentBooks_lastRead"
            ),
            indexNames(db)
        )
        assertEquals(listOf("origin", "sort", "order"), indexColumns(db, "index_rssArticles_origin_sort_order"))
        assertEquals(listOf("bookName"), indexColumns(db, "index_readRecord_bookName"))
        assertEquals(listOf("group", "starTime"), indexColumns(db, "index_rssStars_group_starTime"))
        assertEquals(listOf("starTime"), indexColumns(db, "index_rssStars_starTime"))
        assertEquals(listOf("lastRead"), indexColumns(db, "index_readRecentBooks_lastRead"))

        MIGRATION_119_120.migrate(db)
    }

    private fun indexNames(db: SupportSQLiteDatabase): Set<String> =
        db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }

    private fun indexColumns(db: SupportSQLiteDatabase, index: String): List<String> =
        db.query("PRAGMA index_info(`$index`)").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(2)) }
        }
}
