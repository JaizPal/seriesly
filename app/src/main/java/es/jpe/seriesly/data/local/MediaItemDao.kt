package es.jpe.seriesly.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaItemDao {

    @Query("SELECT * FROM media_items ORDER BY addedAt DESC")
    fun getAllMediaItemsFlow(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY addedAt DESC")
    suspend fun getAllMediaItems(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE posterUrl IS NULL OR posterUrl = ''")
    suspend fun getItemsWithoutPoster(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE platformsJson IS NULL OR platformsJson = '[]' OR platformsJson = ''")
    suspend fun getItemsWithoutPlatforms(): List<MediaItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MediaItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MediaItemEntity>): List<Long>

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query("UPDATE media_items SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE media_items SET posterUrl = :posterUrl WHERE id = :id")
    suspend fun updatePosterUrl(id: Long, posterUrl: String)

    @Query("UPDATE media_items SET platformsJson = :platformsJson, platformsCheckedDate = :checkedDate WHERE id = :id")
    suspend fun updatePlatforms(id: Long, platformsJson: String, checkedDate: String)

    @Delete
    suspend fun delete(item: MediaItemEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM media_items")
    suspend fun deleteAll()
}
