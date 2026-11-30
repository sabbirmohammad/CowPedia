package org.cowpedia.app

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "observations")
data class Observation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val animal: String,
    val note: String,
    val createdAt: Long
)

@Dao
interface ObservationDao {
    @Query("SELECT * FROM observations ORDER BY createdAt DESC, id DESC")
    fun watch(): Flow<List<Observation>>

    @Query("UPDATE observations SET animal = :animal, note = :note WHERE id = :id")
    suspend fun update(id: Long, animal: String, note: String): Int

    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insert(observation: Observation)
}

@Database(entities = [Observation::class], version = 1)
abstract class FarmDatabase : RoomDatabase() {
    abstract fun observations(): ObservationDao
}
