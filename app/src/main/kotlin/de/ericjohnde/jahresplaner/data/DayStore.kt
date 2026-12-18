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
import de.ericjohnde.jahresplaner.core.MojouDay
import de.ericjohnde.jahresplaner.core.MojouPunch
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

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

@Entity(tableName = "mojou_days")
data class MojouDayEntity(
    @PrimaryKey val date: String,
    val calendarWeek: Int?,
    val remark: String?,
    val absenceReason: String?,
    val targetMinutes: Int?,
    val dayBalanceMinutes: Int?,
    val actualMinutes: Int?,
    val pauseMinutes: Int?,
    val balanceMinutes: Int?,
    val overtimeAvailableMinutes: Int?,
    val overtimeUnusedMinutes: Int?,
    val overtimeUsedMinutes: Int?,
    val punchesText: String?,
)

@Dao
interface DayDao {
    @Query("SELECT * FROM day_entries WHERE date >= :start AND date < :end")
    fun observeRange(start: String, end: String): Flow<List<DayEntryEntity>>

    @Query("SELECT date FROM day_entries WHERE date >= :start AND date <= :end")
    suspend fun datesBetween(start: String, end: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DayEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<DayEntryEntity>)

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

@Dao
interface MojouDao {
    @Query("SELECT * FROM mojou_days WHERE date >= :start AND date < :end")
    fun observeRange(start: String, end: String): Flow<List<MojouDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<MojouDayEntity>)
}

@Database(
    entities = [DayEntryEntity::class, SchoolClosureEntity::class, MojouDayEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun schoolClosureDao(): SchoolClosureDao
    abstract fun mojouDao(): MojouDao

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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mojou_days (
                        date TEXT NOT NULL PRIMARY KEY,
                        calendarWeek INTEGER,
                        remark TEXT,
                        absenceReason TEXT,
                        targetMinutes INTEGER,
                        dayBalanceMinutes INTEGER,
                        actualMinutes INTEGER,
                        pauseMinutes INTEGER,
                        balanceMinutes INTEGER,
                        overtimeAvailableMinutes INTEGER,
                        overtimeUnusedMinutes INTEGER,
                        overtimeUsedMinutes INTEGER,
                        punchesText TEXT
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}

fun MojouDay.toEntity(): MojouDayEntity = MojouDayEntity(
    date = date.toString(),
    calendarWeek = calendarWeek,
    remark = remark,
    absenceReason = absenceReason,
    targetMinutes = targetMinutes,
    dayBalanceMinutes = dayBalanceMinutes,
    actualMinutes = actualMinutes,
    pauseMinutes = pauseMinutes,
    balanceMinutes = balanceMinutes,
    overtimeAvailableMinutes = overtimeAvailableMinutes,
    overtimeUnusedMinutes = overtimeUnusedMinutes,
    overtimeUsedMinutes = overtimeUsedMinutes,
    punchesText = punches.joinToString("\n") { punch ->
        listOf(
            punch.inbound.orEmpty(),
            punch.outbound.orEmpty(),
            punch.remark.orEmpty(),
            punch.reason.orEmpty(),
        ).joinToString("\t")
    }.ifBlank { null },
)

fun MojouDayEntity.toDay(): MojouDay = MojouDay(
    date = LocalDate.parse(date),
    calendarWeek = calendarWeek,
    remark = remark,
    absenceReason = absenceReason,
    targetMinutes = targetMinutes,
    dayBalanceMinutes = dayBalanceMinutes,
    actualMinutes = actualMinutes,
    pauseMinutes = pauseMinutes,
    balanceMinutes = balanceMinutes,
    overtimeAvailableMinutes = overtimeAvailableMinutes,
    overtimeUnusedMinutes = overtimeUnusedMinutes,
    overtimeUsedMinutes = overtimeUsedMinutes,
    punches = punchesText.orEmpty().lineSequence().mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t')
        MojouPunch(
            inbound = parts.getOrNull(0)?.ifBlank { null },
            outbound = parts.getOrNull(1)?.ifBlank { null },
            remark = parts.getOrNull(2)?.ifBlank { null },
            reason = parts.getOrNull(3)?.ifBlank { null },
        )
    }.toList(),
)
