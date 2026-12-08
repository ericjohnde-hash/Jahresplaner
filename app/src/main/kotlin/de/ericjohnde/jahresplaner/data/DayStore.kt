package de.ericjohnde.jahresplaner.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "day_entries")
data class DayEntryEntity(
    @PrimaryKey val date: String,
    val type: String,
)

@Dao
interface DayDao {
    @Query("SELECT * FROM day_entries WHERE date >= :start AND date < :end")
    fun observeRange(start: String, end: String): Flow<List<DayEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DayEntryEntity)

    @Query("DELETE FROM day_entries WHERE date = :date")
    suspend fun delete(date: String)
}

@Database(entities = [DayEntryEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
}
