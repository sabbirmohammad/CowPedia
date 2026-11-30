package org.cowpedia.app.data.farm

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cowpedia.app.*
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal data class FarmArchive(
    val cattle: List<CattleProfileEntity>,
    val observations: List<Observation>,
    val events: List<FarmEventEntity>,
    val photos: List<FarmPhotoEntity>,
    val vet: VetContactEntity?,
    val farms: List<FarmEntity> = emptyList()
)

internal class FarmArchiveService(private val resolver: ContentResolver, private val database: FarmDatabase) {
    private val dao = database.observations()

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val archive = database.withTransaction {
            require(dao.photoBytes() <= FarmArchiveFormat.sizeLimit * 3L / 4L)
            FarmArchive(dao.allCattle(), dao.allObservations(), dao.allEvents(), dao.allPhotos(), dao.vet(), dao.allFarms())
        }
        val bytes = FarmArchiveFormat.encode(archive).toByteArray(Charsets.UTF_8)
        require(bytes.size <= FarmArchiveFormat.sizeLimit)
        val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("Backup destination unavailable")
        output.use { it.write(bytes) }
    }

    suspend fun preview(uri: Uri): FarmArchive = withContext(Dispatchers.IO) {
        val input = resolver.openInputStream(uri) ?: throw IOException("Backup source unavailable")
        val bytes = input.use { stream ->
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                require(count <= FarmArchiveFormat.sizeLimit - output.size())
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        val json = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        FarmArchiveFormat.decode(json)
    }

    suspend fun restore(archive: FarmArchive) = database.withTransaction {
        dao.clearObservations()
        dao.clearEvents()
        dao.clearCattle()
        dao.clearFarms()
        dao.clearPhotos()
        dao.clearVet()
        dao.restorePhotos(archive.photos)
        dao.restoreFarms(archive.farms)
        dao.restoreCattle(archive.cattle)
        dao.restoreObservations(archive.observations)
        dao.restoreEvents(archive.events)
        archive.vet?.let { dao.saveVet(it) }
        Unit
    }
}

internal object FarmArchiveFormat {
    const val sizeLimit = 32 * 1024 * 1024
    private const val rowLimit = 25_000

    fun encode(archive: FarmArchive): String {
        require(listOf(archive.cattle, archive.observations, archive.events, archive.photos, archive.farms).all { it.size <= rowLimit })
        return JSONObject().apply {
            put("format", "cowpedia-farm")
            put("version", 2)
            put("farms", archive.farms.json { row -> put("id", row.id).put("name", row.name) })
            put("cattle", archive.cattle.json { row ->
                put("id", row.id).put("tag", row.tag).put("name", row.name)
                    .put("birthDate", row.birthDate).put("archived", row.archived).put("photo", row.photoId)
                    .put("farmId", row.farmId)
            })
            put("observations", archive.observations.json { row ->
                put("id", row.id).put("animal", row.animal).put("note", row.note).put("date", row.createdAt)
                    .put("cattleId", row.cattleId).put("photo", row.photoId)
            })
            put("events", archive.events.json { row ->
                put("id", row.id).put("cattleId", row.cattleId).put("kind", row.kind).put("date", row.at)
                    .put("amount", row.amount).put("note", row.note).put("done", row.done).put("notified", row.notified)
            })
            put("photos", archive.photos.json { row ->
                put("id", row.id).put("jpeg", Base64.encodeToString(row.jpeg, Base64.NO_WRAP))
            })
            archive.vet?.let { put("vet", JSONObject().put("name", it.name).put("phone", it.phone)) }
        }.toString()
    }

    fun decode(json: String): FarmArchive {
        require('\u0000' !in json)
        val reader = JSONTokener(json)
        val data = reader.nextValue()
        require(data is JSONObject && reader.nextClean() == '\u0000')
        val version = data.integer("version")
        require(data.text("format", 32) == "cowpedia-farm" && version in 1L..2L)
        val farms = if (version == 1L) emptyList() else data.rows("farms") {
            FarmEntity(positiveId("id"), text("name", 80, false))
        }
        val farmIds = farms.map { it.id }.toSet()
        require(farmIds.size == farms.size && farms.map { it.name.sqliteCaseFold() }.toSet().size == farms.size)
        val cattle = data.rows("cattle") {
            val birthDate = optionalText("birthDate")
            require(birthDate == null || validFarmDate(birthDate))
            val farmId = if (isNull("farmId")) null else positiveId("farmId")
            require(farmId == null || farmId in farmIds)
            CattleProfileEntity(positiveId("id"), text("tag", 80, false), text("name", 80),
                birthDate, boolean("archived"), optionalText("photo"), farmId)
        }
        val profiles = cattle.map { it.id }.toSet()
        require(profiles.size == cattle.size && cattle.map { it.tag.sqliteCaseFold() }.toSet().size == cattle.size)
        val observations = data.rows("observations") {
            val cattleId = if (isNull("cattleId")) null else positiveId("cattleId")
            require(cattleId == null || cattleId in profiles)
            Observation(positiveId("id"), text("animal", 80, false), text("note", 1000, false),
                integer("date").also { require(it >= 0) }, cattleId, optionalText("photo"))
        }
        val events = data.rows("events") {
            val cattleId = positiveId("cattleId")
            require(cattleId in profiles)
            val kind = FarmEventKind.valueOf(text("kind", 16))
            val note = text("note", 1000)
            val amount = if (isNull("amount")) null else (get("amount") as? Number ?: throw IllegalArgumentException("Invalid amount")).toDouble()
            require(validFarmEvent(kind, amount, note))
            FarmEventEntity(positiveId("id"), cattleId, kind.name, positiveId("date"), amount, note,
                boolean("done"), boolean("notified"))
        }
        require(observations.map { it.id }.toSet().size == observations.size)
        require(events.map { it.id }.toSet().size == events.size)
        val photos = data.rows("photos") {
            val id = text("id", 64, false)
            val bytes = Base64.decode(text("jpeg", maxFarmPhotoBytes * 2, false), Base64.DEFAULT)
            require(bytes.size in 3..maxFarmPhotoBytes && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte())
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth in 1..1250 && bounds.outHeight in 1..1250)
            FarmPhotoEntity(id, bytes)
        }
        val referencedPhotos = cattle.mapNotNull { it.photoId } + observations.mapNotNull { it.photoId }
        val photoIds = photos.map { it.id }.toSet()
        require(photoIds.size == photos.size && photoIds == referencedPhotos.toSet() &&
            referencedPhotos.size == photoIds.size)
        val vet = if (data.isNull("vet")) null else data.getJSONObject("vet").let {
            VetContactEntity(name = it.text("name", 80), phone = it.text("phone", 28, false).also { phone ->
                require(validVetPhone(phone))
            })
        }
        return FarmArchive(cattle, observations, events, photos, vet, farms)
    }

    private fun String.sqliteCaseFold() = map { if (it in 'A'..'Z') it.lowercaseChar() else it }.joinToString("")
    private fun <T> List<T>.json(block: JSONObject.(T) -> Unit) =
        JSONArray().also { array -> forEach { row -> array.put(JSONObject().apply { block(row) }) } }
    private fun JSONObject.positiveId(key: String) = integer(key).also { require(it in 1 until Long.MAX_VALUE) }
    private fun JSONObject.integer(key: String): Long = when (val value = get(key)) {
        is Int -> value.toLong()
        is Long -> value
        else -> throw IllegalArgumentException("Invalid integer")
    }

    private fun JSONObject.boolean(key: String) =
        get(key) as? Boolean ?: throw IllegalArgumentException("Invalid boolean")

    private fun JSONObject.optionalText(key: String) = if (isNull(key)) null else text(key, 64)
    private fun JSONObject.text(key: String, limit: Int, allowBlank: Boolean = true): String {
        val value = get(key) as? String ?: throw IllegalArgumentException("Invalid text")
        require(value.length <= limit && (allowBlank || value.isNotBlank()) && '\u0000' !in value)
        return value
    }

    private fun <T> JSONObject.rows(key: String, block: JSONObject.() -> T): List<T> {
        val array = getJSONArray(key)
        require(array.length() <= rowLimit)
        return List(array.length()) { array.getJSONObject(it).block() }
    }
}
