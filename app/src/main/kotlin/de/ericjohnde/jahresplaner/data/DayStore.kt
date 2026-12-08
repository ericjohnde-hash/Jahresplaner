package de.ericjohnde.jahresplaner.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "day_entries")
data class DayEntryEntity(
    @PrimaryKey val date: String,
    val type: String,
    val place: String? = null,
    val minutes: Int? = null,
    val halfDay: Boolean = false,
)

@Entity(tableName = "school_closures")
data class SchoolClosureEntity(
    @PrimaryKey val date: String,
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

@Dao
interface SchoolClosureDao {
    @Query("SELECT * FROM school_closures")
    fun observeAll(): Flow<List<SchoolClosureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SchoolClosureEntity)

    @Query("DELETE FROM school_closures WHERE date = :date")
    suspend fun delete(date: String)
}

@Database(
    entities = [DayEntryEntity::class, SchoolClosureEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun schoolClosureDao(): SchoolClosureDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_entries ADD COLUMN place TEXT")
                db.execSQL("ALTER TABLE day_entries ADD COLUMN minutes INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS school_closures (date TEXT NOT NULL PRIMARY KEY)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_entries ADD COLUMN halfDay INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
