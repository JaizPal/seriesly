package es.jpe.seriesly.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import es.jpe.seriesly.domain.model.NoteType
import es.jpe.seriesly.domain.model.SideNote

@Entity(tableName = "side_notes")
data class SideNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String,
    val title: String,
    val detail: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): SideNote {
        return SideNote(
            id = id,
            type = NoteType.fromRaw(type),
            title = title,
            detail = detail,
            updatedAt = updatedAt
        )
    }

    companion object {
        fun fromDomain(domain: SideNote): SideNoteEntity {
            return SideNoteEntity(
                id = domain.id,
                type = domain.type.name,
                title = domain.title,
                detail = domain.detail,
                updatedAt = domain.updatedAt
            )
        }
    }
}
