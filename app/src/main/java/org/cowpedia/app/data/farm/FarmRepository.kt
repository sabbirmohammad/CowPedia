package org.cowpedia.app.data.farm

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.cowpedia.app.Observation
import org.cowpedia.app.ObservationDao

internal data class FarmRecord(val id: Long, val animal: String, val note: String, val createdAt: Long)

internal interface FarmRepository {
    val records: Flow<List<FarmRecord>>
    suspend fun save(animal: String, note: String)
    suspend fun update(id: Long, animal: String, note: String): Boolean
    suspend fun delete(id: Long)
}

internal class FarmStorageException(cause: Throwable) : Exception(cause)

internal class RoomFarmRepository(private val dao: ObservationDao) : FarmRepository {
    override val records = dao.watch().map { observations ->
        observations.map { FarmRecord(it.id, it.animal, it.note, it.createdAt) }
    }

    override suspend fun save(animal: String, note: String) {
        require(RecordRules.valid(animal, note))
        write {
            dao.insert(Observation(animal = animal.trim(), note = note.trim(), createdAt = System.currentTimeMillis()))
        }
    }

    override suspend fun update(id: Long, animal: String, note: String): Boolean {
        require(RecordRules.valid(animal, note))
        return write { dao.update(id, animal.trim(), note.trim()) == 1 }
    }

    override suspend fun delete(id: Long) = write { dao.delete(id) }

    private suspend fun <T> write(operation: suspend () -> T): T = try {
        operation()
    } catch (failure: SQLiteException) {
        throw FarmStorageException(failure)
    }
}
