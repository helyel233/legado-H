package io.legado.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_119_120 = object : Migration(119, 120) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rssArticles_origin_sort_order` ON `rssArticles` (`origin`, `sort`, `order`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_readRecord_bookName` ON `readRecord` (`bookName`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rssStars_group_starTime` ON `rssStars` (`group`, `starTime`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rssStars_starTime` ON `rssStars` (`starTime`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_readRecentBooks_lastRead` ON `readRecentBooks` (`lastRead`)")
    }
}
