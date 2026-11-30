package org.cowpedia.app.data.farm

import android.database.sqlite.SQLiteException
import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.cowpedia.app.CattleProfileEntity
import org.cowpedia.app.FarmDatabase
import org.cowpedia.app.FarmEntity
import org.cowpedia.app.FarmEventEntity
import org.cowpedia.app.FarmPhotoEntity
import org.cowpedia.app.Observation
import org.cowpedia.app.VetContactEntity

internal data class FarmRecord(
    val id: Long, val animal: String, val note: String, val createdAt: Long, val cattleId: Long?,
    val photoId: String? = null
)

internal data class CattleProfile(
    val id: Long, val tag: String, val name: String, val birthDate: String?,
    val archived: Boolean, val photoId: String?, val farmId: Long?
) {
    val title get() = name.ifBlank { tag }
}

internal enum class FarmEventKind { MILK, WEIGHT, BREEDING, CALVING, REMINDER }

internal data class ProfileDraft(
    val tag: String, val name: String, val birthDate: String?,
    val photo: ByteArray?, val removePhoto: Boolean = false, val farmId: Long? = null
)

internal interface FarmRepository {
    val farms: Flow<List<FarmEntity>>
    suspend fun addFarm(name: String): Long?
    val records: Flow<List<FarmRecord>>
    val cattle: Flow<List<CattleProfile>>
    val reminders: Flow<List<FarmEventEntity>>
    val vet: Flow<VetContactEntity?>
    fun timeline(cattleId: Long): Flow<List<FarmRecord>>
    fun events(cattleId: Long): Flow<List<FarmEventEntity>>
    suspend fun addCattle(tag: String, name: String): Boolean
    suspend fun saveProfile(id: Long?, draft: ProfileDraft): Boolean
    suspend fun archive(id: Long, archived: Boolean)
    suspend fun copyPhoto(uri: Uri): ByteArray
    suspend fun photo(id: String): ByteArray?
    suspend fun saveForCattle(cattleId: Long, note: String, photo: ByteArray? = null): Boolean
    suspend fun link(recordId: Long, cattleId: Long): Boolean
    suspend fun save(animal: String, note: String, photo: ByteArray? = null)
    suspend fun update(id: Long, animal: String, note: String): Boolean
    suspend fun delete(id: Long)
    suspend fun addEvent(cattleId: Long, kind: FarmEventKind, at: Long, amount: Double?, note: String): Long?
    suspend fun completeReminder(id: Long)
    suspend fun saveVet(name: String, phone: String)
    suspend fun report(cattleId: Long): FarmReport?
}

internal data class FarmReport(
    val profile: CattleProfile,
    val observations: List<FarmRecord>,
    val photos: Map<String, ByteArray>
)

internal class FarmStorageException(cause: Throwable) : Exception(cause)

internal class RoomFarmRepository(private val database: FarmDatabase, private val resolver: ContentResolver? = null) : FarmRepository {
    private val dao = database.observations()
    override val farms = dao.watchFarms()
    override suspend fun addFarm(name: String): Long? {
        require(name.isNotBlank() && name.length <= 80)
        return write { dao.addFarm(FarmEntity(name = name.trim())).takeIf { it > 0 } }
    }

    override val records = dao.watch().map { observations -> observations.map { it.toRecord() } }
    override val cattle = dao.watchCattle().map { profiles -> profiles.map { it.toProfile() } }
    override val reminders = dao.watchReminders()
    override val vet = dao.watchVet()

    override fun timeline(cattleId: Long) = dao.watchTimeline(cattleId).map { rows -> rows.map { it.toRecord() } }
    override fun events(cattleId: Long) = dao.watchEvents(cattleId)
    override suspend fun copyPhoto(uri: Uri): ByteArray =
        readFarmPhoto(checkNotNull(resolver), uri)

    override suspend fun photo(id: String) = write { dao.photo(id) }

    override suspend fun addCattle(tag: String, name: String) =
        saveProfile(null, ProfileDraft(tag, name, null, null))

    override suspend fun saveProfile(id: Long?, draft: ProfileDraft): Boolean {
        require(draft.tag.isNotBlank() && draft.tag.length <= RecordRules.animalLimit &&
            draft.name.length <= RecordRules.animalLimit &&
            (draft.birthDate == null || validFarmDate(draft.birthDate)))
        return write {
            database.withTransaction {
                val previous = id?.let { dao.cattle(it) ?: return@withTransaction false }
                val newPhoto = storePhoto(draft.photo)
                val photoId = newPhoto ?: previous?.photoId.takeUnless { draft.removePhoto }
                val row = CattleProfileEntity(id ?: 0, draft.tag.trim(), draft.name.trim(), draft.birthDate,
                    previous?.archived ?: false, photoId, draft.farmId)
                val saved = if (id == null) dao.insertCattle(row) != -1L else dao.updateCattle(row) == 1
                if (!saved) newPhoto?.let { dao.deletePhoto(it) }
                else previous?.photoId?.takeIf { it != photoId }?.let { dao.deletePhoto(it) }
                saved
            }
        }
    }

    override suspend fun archive(id: Long, archived: Boolean) = write {
        dao.archive(id, archived)
    }

    override suspend fun saveForCattle(cattleId: Long, note: String, photo: ByteArray?): Boolean {
        require(note.isNotBlank() && note.length <= RecordRules.noteLimit)
        return write {
            database.withTransaction {
                val profile = dao.cattle(cattleId) ?: return@withTransaction false
                if (profile.archived) return@withTransaction false
                dao.insert(Observation(animal = profile.tag, note = note.trim(), createdAt = System.currentTimeMillis(),
                    cattleId = cattleId, photoId = storePhoto(photo)))
                true
            }
        }
    }

    override suspend fun link(recordId: Long, cattleId: Long): Boolean = write { dao.link(recordId, cattleId) == 1 }

    override suspend fun save(animal: String, note: String, photo: ByteArray?) {
        require(RecordRules.valid(animal, note))
        write {
            database.withTransaction {
                dao.insert(Observation(animal = animal.trim(), note = note.trim(), createdAt = System.currentTimeMillis(),
                    photoId = storePhoto(photo)))
            }
        }
    }

    override suspend fun update(id: Long, animal: String, note: String): Boolean {
        require(RecordRules.valid(animal, note))
        return write { dao.update(id, animal.trim(), note.trim()) == 1 }
    }

    override suspend fun delete(id: Long) = write {
        database.withTransaction {
            val record = dao.observation(id)
            dao.delete(id)
            record?.photoId?.let { dao.deletePhoto(it) }
            Unit
        }
    }

    override suspend fun addEvent(cattleId: Long, kind: FarmEventKind, at: Long, amount: Double?, note: String): Long? {
        require(at > 0 && validFarmEvent(kind, amount, note))
        return write {
            database.withTransaction {
                if (dao.cattle(cattleId)?.archived != false) return@withTransaction null
                dao.insertEvent(FarmEventEntity(cattleId = cattleId, kind = kind.name, at = at,
                    amount = amount, note = note.trim()))
            }
        }
    }

    override suspend fun completeReminder(id: Long) = write { dao.completeReminder(id) }

    override suspend fun saveVet(name: String, phone: String) = write {
        require(name.length <= RecordRules.animalLimit && (phone.isBlank() || validVetPhone(phone.trim())))
        if (phone.isBlank()) dao.clearVet() else dao.saveVet(VetContactEntity(name = name.trim(), phone = phone.trim()))
    }

    override suspend fun report(cattleId: Long): FarmReport? = write {
        database.withTransaction {
            val profile = dao.cattle(cattleId)?.toProfile() ?: return@withTransaction null
            val observations = dao.reportObservations(cattleId).map { it.toRecord() }
            val ids = (listOfNotNull(profile.photoId) + observations.mapNotNull { it.photoId }).distinct()
            FarmReport(profile, observations, ids.mapNotNull { id -> dao.photo(id)?.let { id to it } }.toMap())
        }
    }

    private suspend fun storePhoto(bytes: ByteArray?): String? = bytes?.let {
        require(it.size in 1..maxFarmPhotoBytes)
        val id = UUID.randomUUID().toString()
        dao.insertPhoto(FarmPhotoEntity(id, it))
        id
    }

    private fun Observation.toRecord() = FarmRecord(id, animal, note, createdAt, cattleId, photoId)
    private fun CattleProfileEntity.toProfile() = CattleProfile(id, tag, name, birthDate, archived, photoId, farmId)

    private suspend fun <T> write(operation: suspend () -> T): T = try {
        operation()
    } catch (failure: SQLiteException) {
        throw FarmStorageException(failure)
    }
}
