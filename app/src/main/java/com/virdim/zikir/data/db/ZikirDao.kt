package com.virdim.zikir.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ZikirDao {

    // Başlıklar
    @Query(
        """
        SELECT g.*, COUNT(s.id) AS sectionCount,
               SUM(CASE WHEN s.lastReadDate = :today THEN 1 ELSE 0 END) AS readCount
        FROM zikir_group g LEFT JOIN zikir_section s ON s.groupId = g.id
        GROUP BY g.id ORDER BY g.sortOrder, g.id
        """
    )
    fun observeGroupsWithProgress(today: String): Flow<List<GroupWithProgress>>

    @Query("SELECT * FROM zikir_group ORDER BY sortOrder, id")
    fun observeGroups(): Flow<List<ZikirGroup>>

    @Query("SELECT * FROM zikir_group ORDER BY sortOrder, id")
    suspend fun groups(): List<ZikirGroup>

    @Query("SELECT * FROM zikir_group WHERE id = :id")
    fun observeGroup(id: Long): Flow<ZikirGroup?>

    @Query("SELECT * FROM zikir_group WHERE id = :id")
    suspend fun group(id: Long): ZikirGroup?

    @Query(
        "SELECT g.* FROM zikir_group g JOIN zikir_section s ON s.groupId = g.id WHERE s.id = :sectionId"
    )
    fun observeGroupOfSection(sectionId: Long): Flow<ZikirGroup?>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM zikir_group")
    suspend fun nextGroupOrder(): Int

    @Insert
    suspend fun insertGroup(group: ZikirGroup): Long

    @Update
    suspend fun updateGroup(group: ZikirGroup)

    @Query("UPDATE zikir_group SET sortOrder = :order WHERE id = :id")
    suspend fun setGroupOrder(id: Long, order: Int)

    @Query("DELETE FROM zikir_group WHERE id = :id")
    suspend fun deleteGroup(id: Long)

    @Query("DELETE FROM zikir_group")
    suspend fun deleteAllGroups()

    // Bölümler
    @Query("SELECT * FROM zikir_section WHERE groupId = :groupId ORDER BY sortOrder, id")
    fun observeSections(groupId: Long): Flow<List<ZikirSection>>

    @Query("SELECT * FROM zikir_section ORDER BY sortOrder, id")
    fun observeAllSections(): Flow<List<ZikirSection>>

    @Query("SELECT * FROM zikir_section WHERE groupId = :groupId ORDER BY sortOrder, id")
    suspend fun sections(groupId: Long): List<ZikirSection>

    @Query("SELECT * FROM zikir_section WHERE id = :id")
    fun observeSection(id: Long): Flow<ZikirSection?>

    @Query("SELECT * FROM zikir_section WHERE id = :id")
    suspend fun section(id: Long): ZikirSection?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM zikir_section WHERE groupId = :groupId")
    suspend fun nextSectionOrder(groupId: Long): Int

    @Insert
    suspend fun insertSection(section: ZikirSection): Long

    @Query("UPDATE zikir_section SET title = :title, targetCount = :target WHERE id = :id")
    suspend fun updateSection(id: Long, title: String, target: Int)

    @Query("UPDATE zikir_section SET sortOrder = :order WHERE id = :id")
    suspend fun setSectionOrder(id: Long, order: Int)

    @Query("DELETE FROM zikir_section WHERE id = :id")
    suspend fun deleteSection(id: Long)

    @Query("UPDATE zikir_section SET lastReadDate = :date WHERE id = :id")
    suspend fun setReadDate(id: Long, date: String?)

    @Query(
        """
        UPDATE zikir_section
        SET currentCount = CASE WHEN countDate = :today THEN currentCount + 1 ELSE 1 END,
            countDate = :today
        WHERE id = :id
        """
    )
    suspend fun incrementCount(id: Long, today: String)

    @Query("UPDATE zikir_section SET currentCount = 0, countDate = :today WHERE id = :id")
    suspend fun resetCount(id: Long, today: String)

    @Query("UPDATE zikir_section SET currentCount = 0, countDate = :today WHERE countDate != :today")
    suspend fun resetOldCounts(today: String)

    @Query("UPDATE zikir_section SET scrollIndex = :index, scrollOffset = :offset WHERE id = :id")
    suspend fun saveScroll(id: Long, index: Int, offset: Int)

    // Metin blokları
    @Query("SELECT * FROM zikir_item WHERE sectionId = :sectionId ORDER BY sortOrder, id")
    fun observeItems(sectionId: Long): Flow<List<ZikirItem>>

    @Query("SELECT * FROM zikir_item WHERE sectionId = :sectionId ORDER BY sortOrder, id")
    suspend fun items(sectionId: Long): List<ZikirItem>

    @Query("SELECT * FROM zikir_item WHERE arabicText LIKE :prefix || '%'")
    suspend fun itemsStartingWith(prefix: String): List<ZikirItem>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM zikir_item WHERE sectionId = :sectionId")
    suspend fun nextItemOrder(sectionId: Long): Int

    @Insert
    suspend fun insertItem(item: ZikirItem): Long

    @Update
    suspend fun updateItem(item: ZikirItem)

    @Query("UPDATE zikir_item SET sortOrder = :order WHERE id = :id")
    suspend fun setItemOrder(id: Long, order: Int)

    @Query("DELETE FROM zikir_item WHERE id = :id")
    suspend fun deleteItem(id: Long)

    // Geçmiş
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: ReadLog)

    @Query("DELETE FROM read_log WHERE date = :date AND sectionId = :sectionId")
    suspend fun deleteLog(date: String, sectionId: Long)

    @Query("SELECT * FROM read_log ORDER BY date DESC, groupTitle, sectionTitle")
    fun observeLogs(): Flow<List<ReadLog>>

    @Query("SELECT * FROM read_log")
    suspend fun logs(): List<ReadLog>

    @Query("DELETE FROM read_log")
    suspend fun deleteAllLogs()
}
