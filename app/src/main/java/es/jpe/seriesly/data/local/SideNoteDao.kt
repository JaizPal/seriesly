package es.jpe.seriesly.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SideNoteDao {

    @Query("SELECT * FROM side_notes ORDER BY updatedAt DESC")
    fun getAllSideNotesFlow(): Flow<List<SideNoteEntity>>

    @Query("SELECT * FROM side_notes ORDER BY updatedAt DESC")
    suspend fun getAllSideNotes(): List<SideNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: SideNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<SideNoteEntity>): List<Long>

    @Update
    suspend fun update(note: SideNoteEntity)

    @Delete
    suspend fun delete(note: SideNoteEntity)

    @Query("DELETE FROM side_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM side_notes")
    suspend fun deleteAll()
}
