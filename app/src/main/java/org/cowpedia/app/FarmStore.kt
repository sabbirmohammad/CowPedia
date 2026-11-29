package org.cowpedia.app

import android.app.Application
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

    @Insert
    suspend fun insert(observation: Observation)
}

@Database(entities = [Observation::class], version = 1)
abstract class FarmDatabase : RoomDatabase() {
    abstract fun observations(): ObservationDao
}

class FarmRepository(private val dao: ObservationDao) {
    val observations = dao.watch()

    suspend fun save(animal: String, note: String) {
        require(RecordRules.valid(animal, note))
        dao.insert(Observation(animal = animal.trim(), note = note.trim(), createdAt = System.currentTimeMillis()))
    }
}

class CowPedia : Application() {
    val farm by lazy {
        val database = Room.databaseBuilder(this, FarmDatabase::class.java, "farm.db").build()
        FarmRepository(database.observations())
    }
}
