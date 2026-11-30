package org.cowpedia.app

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "farms", indices = [Index(value = ["name"], unique = true)])
data class FarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String
)

@Entity(
    tableName = "cattle_profiles",
    indices = [Index(value = ["tag"], unique = true), Index("farmId")],
    foreignKeys = [ForeignKey(
        entity = FarmEntity::class, parentColumns = ["id"], childColumns = ["farmId"],
        onDelete = ForeignKey.SET_NULL
    )]
)
data class CattleProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val tag: String,
    val name: String,
    val birthDate: String? = null,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    val photoId: String? = null,
    val farmId: Long? = null
)

@Entity(tableName = "farm_photos")
data class FarmPhotoEntity(@PrimaryKey val id: String, val jpeg: ByteArray)

@Entity(
    tableName = "farm_events",
    indices = [Index("cattleId"), Index(value = ["kind", "at"])],
    foreignKeys = [ForeignKey(
        entity = CattleProfileEntity::class,
        parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.CASCADE
    )]
)
data class FarmEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long,
    val kind: String,
    val at: Long,
    val amount: Double? = null,
    val note: String,
    val done: Boolean = false,
    val notified: Boolean = false
)

@Entity(tableName = "vet_contact")
data class VetContactEntity(@PrimaryKey val id: Int = 1, val name: String, val phone: String)

@Entity(
    tableName = "observations",
    indices = [Index("cattleId")],
    foreignKeys = [ForeignKey(
        entity = CattleProfileEntity::class,
        parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.SET_NULL
    )]
)
data class Observation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val animal: String,
    val note: String,
    val createdAt: Long,
    val cattleId: Long? = null,
    val photoId: String? = null
)

@Dao
interface ObservationDao {
    @Query("SELECT * FROM farms ORDER BY name, id")
    fun watchFarms(): Flow<List<FarmEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFarm(farm: FarmEntity): Long

    @Query("SELECT * FROM farms")
    suspend fun allFarms(): List<FarmEntity>

    @Query("DELETE FROM farms")
    suspend fun clearFarms()

    @Insert
    suspend fun restoreFarms(farms: List<FarmEntity>)

    @Query("SELECT * FROM observations ORDER BY createdAt DESC, id DESC")
    fun watch(): Flow<List<Observation>>

    @Query("SELECT * FROM observations WHERE cattleId = :id ORDER BY createdAt DESC, id DESC")
    fun watchTimeline(id: Long): Flow<List<Observation>>

    @Query("UPDATE observations SET animal = :animal, note = :note WHERE id = :id")
    suspend fun update(id: Long, animal: String, note: String): Int

    @Query("UPDATE observations SET cattleId = :cattleId WHERE id = :id")
    suspend fun link(id: Long, cattleId: Long): Int

    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insert(observation: Observation)

    @Query("SELECT * FROM cattle_profiles ORDER BY tag, id")
    fun watchCattle(): Flow<List<CattleProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCattle(profile: CattleProfileEntity): Long

    @Query("SELECT * FROM cattle_profiles WHERE id = :id")
    suspend fun cattle(id: Long): CattleProfileEntity?

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun updateCattle(profile: CattleProfileEntity): Int

    @Query("UPDATE cattle_profiles SET archived = :archived WHERE id = :id")
    suspend fun archive(id: Long, archived: Boolean)

    @Query("SELECT * FROM observations WHERE id = :id")
    suspend fun observation(id: Long): Observation?

    @Query("SELECT jpeg FROM farm_photos WHERE id = :id")
    suspend fun photo(id: String): ByteArray?

    @Insert
    suspend fun insertPhoto(photo: FarmPhotoEntity)

    @Query("DELETE FROM farm_photos WHERE id = :id")
    suspend fun deletePhoto(id: String)

    @Insert
    suspend fun insertEvent(event: FarmEventEntity): Long

    @Query("SELECT * FROM farm_events WHERE cattleId = :id AND kind != 'REMINDER' ORDER BY `at` DESC, id DESC")
    fun watchEvents(id: Long): Flow<List<FarmEventEntity>>

    @Query("SELECT * FROM farm_events WHERE kind = 'REMINDER' ORDER BY done, `at`, id")
    fun watchReminders(): Flow<List<FarmEventEntity>>

    @Query("SELECT * FROM farm_events WHERE kind = 'REMINDER' AND done = 0 AND notified = 0")
    suspend fun pendingNotifications(): List<FarmEventEntity>

    @Query("SELECT id FROM farm_events WHERE cattleId = :cattleId AND kind = 'REMINDER' AND done = 0")
    suspend fun unfinishedReminderIds(cattleId: Long): List<Long>

    @Query("SELECT * FROM farm_events WHERE id = :id AND kind = 'REMINDER'")
    suspend fun reminder(id: Long): FarmEventEntity?

    @Query("UPDATE farm_events SET notified = 1 WHERE id = :id AND `at` = :at")
    suspend fun markNotified(id: Long, at: Long)

    @Query("UPDATE farm_events SET done = 1 WHERE id = :id AND kind = 'REMINDER'")
    suspend fun completeReminder(id: Long)

    @Query("DELETE FROM farm_events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    @Query("SELECT * FROM vet_contact WHERE id = 1")
    fun watchVet(): Flow<VetContactEntity?>

    @Query("SELECT * FROM vet_contact WHERE id = 1")
    suspend fun vet(): VetContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVet(contact: VetContactEntity)

    @Query("DELETE FROM vet_contact")
    suspend fun clearVet()

    @Query("SELECT * FROM cattle_profiles")
    suspend fun allCattle(): List<CattleProfileEntity>

    @Query("SELECT * FROM observations")
    suspend fun allObservations(): List<Observation>

    @Query("SELECT * FROM farm_events")
    suspend fun allEvents(): List<FarmEventEntity>

    @Query("SELECT * FROM farm_photos")
    suspend fun allPhotos(): List<FarmPhotoEntity>

    @Query("SELECT coalesce(sum(length(jpeg)), 0) FROM farm_photos")
    suspend fun photoBytes(): Long

    @Query("SELECT * FROM observations WHERE cattleId = :id ORDER BY createdAt DESC, id DESC LIMIT 8")
    suspend fun reportObservations(id: Long): List<Observation>

    @Query("DELETE FROM observations")
    suspend fun clearObservations()

    @Query("DELETE FROM farm_events")
    suspend fun clearEvents()

    @Query("DELETE FROM cattle_profiles")
    suspend fun clearCattle()

    @Query("DELETE FROM farm_photos")
    suspend fun clearPhotos()

    @Insert
    suspend fun restoreCattle(profiles: List<CattleProfileEntity>)

    @Insert
    suspend fun restorePhotos(photos: List<FarmPhotoEntity>)

    @Insert
    suspend fun restoreObservations(observations: List<Observation>)

    @Insert
    suspend fun restoreEvents(events: List<FarmEventEntity>)
}

@Database(
    entities = [Observation::class, CattleProfileEntity::class, FarmPhotoEntity::class,
        FarmEventEntity::class, VetContactEntity::class, FarmEntity::class],
    version = 4
)
abstract class FarmDatabase : RoomDatabase() {
    abstract fun observations(): ObservationDao

    companion object {
        val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS cattle_profiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        tag TEXT COLLATE NOCASE NOT NULL,
                        name TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cattle_profiles_tag ON cattle_profiles(tag)")
                db.execSQL("""
                    ALTER TABLE observations ADD COLUMN cattleId INTEGER
                    REFERENCES cattle_profiles(id) ON DELETE SET NULL ON UPDATE NO ACTION
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_observations_cattleId ON observations(cattleId)")
            }
        }

        val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cattle_profiles ADD COLUMN birthDate TEXT")
                db.execSQL("ALTER TABLE cattle_profiles ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cattle_profiles ADD COLUMN photoId TEXT")
                db.execSQL("ALTER TABLE observations ADD COLUMN photoId TEXT")
                db.execSQL("CREATE TABLE farm_photos (id TEXT PRIMARY KEY NOT NULL, jpeg BLOB NOT NULL)")
                db.execSQL("""
                    CREATE TABLE farm_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, cattleId INTEGER NOT NULL,
                        kind TEXT NOT NULL, `at` INTEGER NOT NULL, amount REAL, note TEXT NOT NULL,
                        done INTEGER NOT NULL, notified INTEGER NOT NULL,
                        FOREIGN KEY(cattleId) REFERENCES cattle_profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX index_farm_events_cattleId ON farm_events(cattleId)")
                db.execSQL("CREATE INDEX index_farm_events_kind_at ON farm_events(kind, `at`)")
                db.execSQL("CREATE TABLE vet_contact (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL)")
            }
        }

        val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE farms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT COLLATE NOCASE NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX index_farms_name ON farms(name)")
                db.execSQL("ALTER TABLE cattle_profiles ADD COLUMN farmId INTEGER REFERENCES farms(id) ON DELETE SET NULL ON UPDATE NO ACTION")
                db.execSQL("CREATE INDEX index_cattle_profiles_farmId ON cattle_profiles(farmId)")
            }
        }
    }
}
