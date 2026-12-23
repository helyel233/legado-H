package io.legado.app.data.dao

import androidx.room.*
import io.legado.app.data.entities.RssReadRecord

@Dao
interface RssReadRecordDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertRecord(vararg rssReadRecord: RssReadRecord)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertRecordsIgnore(records: List<RssReadRecord>)

    @Query("update rssReadRecords set read = 1, readTime = :readTime where record in (:links)")
    fun markReadByLinks(links: List<String>, readTime: Long)

    @Query("update rssReadRecords set read = :read where record = :record and (origin = :origin or origin = '' or :origin = '')")
    fun updateReadStatus(record: String, origin: String, read: Boolean): Int

    @Query("update rssReadRecords set read = :read where record = :record")
    fun updateReadStatusByLink(record: String, read: Boolean): Int

    @Query("update rssReadRecords set durPos = :durPos where record = :record and (origin = :origin or origin = '' or :origin = '')")
    fun updateDurPos(record: String, origin: String, durPos: Int): Int

    @Query("update rssReadRecords set durPos = :durPos where record = :record")
    fun updateDurPosByLink(record: String, durPos: Int): Int

    @Query("select * from rssReadRecords where record = :record")
    fun getRecordByLink(record: String): RssReadRecord?

    @Query("delete from rssReadRecords where record = :record and (origin = :origin or origin = '' or :origin = '')")
    fun deleteRecord(record: String, origin: String)

    /**
     * 批量标记已读且绝不覆盖既有 durPos。
     * RssReadRecord 共 10 列，按 90 条分批可避免触及 SQLite 999 绑定参数上限。
     */
    @Transaction
    fun markAllReadPreservingProgress(records: List<RssReadRecord>, readTime: Long) {
        if (records.isEmpty()) return
        records.chunked(90).forEach { chunk ->
            insertRecordsIgnore(chunk)
            markReadByLinks(chunk.map { it.record }, readTime)
        }
    }

    @Transaction
    fun toggleReadPreservingProgress(record: RssReadRecord, targetRead: Boolean, readTime: Long) {
        if (!targetRead) {
            updateReadStatusByLink(record.record, false)
        } else {
            markAllReadPreservingProgress(listOf(record.copy(read = true, readTime = readTime)), readTime)
        }
    }

    @Query("select * from rssReadRecords order by readTime desc")
    fun getRecords(): List<RssReadRecord>

    @Query("select * from rssReadRecords where origin = :origin order by readTime desc")
    fun getRecordsByOrigin(origin: String): List<RssReadRecord>

    @Query("select * from rssReadRecords where record = :record and origin = :origin")
    fun getRecord( record: String, origin: String): RssReadRecord?

    @Update
    fun update(vararg rssRecord: RssReadRecord)

    @get:Query("select count(1) from rssReadRecords")
    val countRecords: Int

    @Query("select count(1) from rssReadRecords where origin = :origin")
    fun countRecordsByOrigin(origin: String): Int

    @Query("delete from rssReadRecords")
    fun deleteAllRecord()

    @Query("delete from rssReadRecords where origin = :origin")
    fun deleteRecordsByOrigin(origin: String)

}
