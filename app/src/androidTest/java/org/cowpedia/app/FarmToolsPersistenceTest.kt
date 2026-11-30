package org.cowpedia.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.cowpedia.app.data.farm.*
import org.junit.Assert.*
import org.junit.Test

class FarmToolsPersistenceTest {
    @Test fun profileEventsPhotosRemindersBackupAndReportRoundTrip() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, FarmDatabase::class.java).build()
        val file = File.createTempFile("cowpedia-test-backup-", ".json", context.cacheDir)
        try {
            val farm = RoomFarmRepository(database, context.contentResolver)
            val photo = samplePhoto()
            val farmId = checkNotNull(farm.addFarm("Padma Farm"))
            assertNull(farm.addFarm("padma farm"))
            assertTrue(farm.saveProfile(null, ProfileDraft("BD-21", "পদ্মা", "2022-02-28", photo, farmId = farmId)))
            val id = farm.cattle.first().single().id
            assertTrue(farm.saveProfile(id, ProfileDraft("BD-22", "পদ্মা", "2022-02-28", null, farmId = farmId)))
            assertTrue(farm.saveForCattle(id, "সকালে কম পানি খেয়েছে।", photo))
            assertNotNull(farm.addEvent(id, FarmEventKind.MILK, 1L, 9.5, "AM"))
            assertNotNull(farm.addEvent(id, FarmEventKind.WEIGHT, 2L, 185.0, ""))
            assertNotNull(farm.addEvent(id, FarmEventKind.BREEDING, 3L, null, ""))
            assertNotNull(farm.addEvent(id, FarmEventKind.CALVING, 4L, null, ""))
            val pending = farm.addEvent(id, FarmEventKind.REMINDER, Long.MAX_VALUE / 2, null, "Follow up")!!
            val complete = farm.addEvent(id, FarmEventKind.REMINDER, 10L, null, "Earlier visit")!!
            farm.completeReminder(complete)
            assertEquals(listOf(pending), database.observations().pendingNotifications().map { it.id })
            farm.saveVet("Dr Karim", "+৮৮০ ১৭০০ ০০০০০০")
            farm.archive(id, true)
            assertTrue(farm.cattle.first().single().archived)
            assertFalse(farm.saveForCattle(id, "Archived profile"))
            assertEquals(1, farm.timeline(id).first().size)

            val backups = FarmArchiveService(context.contentResolver, database)
            val uri = Uri.fromFile(file)
            backups.export(uri)
            val preview = backups.preview(uri)
            assertTrue(preview.cattle.single().archived)
            assertEquals(1, preview.observations.size)
            assertEquals(6, preview.events.size)
            assertEquals(2, preview.photos.size)
            assertEquals("Padma Farm", preview.farms.single().name)
            assertEquals(farmId, preview.cattle.single().farmId)
            assertEquals("Dr Karim", preview.vet?.name)
            farm.archive(id, false)
            assertTrue(farm.addCattle("EXTRA", "Temporary"))
            backups.restore(preview)
            assertEquals(listOf(id), farm.cattle.first().map { it.id })
            assertEquals("BD-22", farm.cattle.first().single().tag)
            assertEquals(farmId, farm.cattle.first().single().farmId)
            assertTrue(farm.reminders.first().first { it.id == complete }.done)
            assertEquals(4, farm.events(id).first().size)
            assertArrayEquals(photo, farm.photo(farm.cattle.first().single().photoId!!))

            val labels = FarmReportLabels("পশুচিকিৎসকের ভিজিট রিপোর্ট", "ট্যাগ BD-22", "পর্যবেক্ষণের ইতিহাস", "খালি")
            val report = FarmReportService(context).create(farm.report(id)!!, labels, Locale.forLanguageTag("bn"))
            context.contentResolver.openFileDescriptor(report, "r")!!.use { fileDescriptor ->
                PdfRenderer(fileDescriptor).use { renderer ->
                    assertTrue(renderer.pageCount >= 1)
                    renderer.openPage(0).use { page ->
                        val rendered = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        assertTrue((42..300).any { x -> (40..150).any { y ->
                            val color = rendered.getPixel(x, y)
                            Color.alpha(color) > 0 && Color.green(color) < 180
                        } })
                        rendered.recycle()
                    }
                }
            }
            context.contentResolver.delete(report, null, null)
        } finally {
            file.delete()
            database.close()
        }
    }

    @Test fun invalidBackupCannotReachRestorePreview() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, FarmDatabase::class.java).build()
        val file = File.createTempFile("cowpedia-invalid-", ".json", context.cacheDir)
        try {
            val farm = RoomFarmRepository(database, context.contentResolver)
            assertTrue(farm.addCattle("KEEP", "Existing"))
            file.writeText("""{"format":"cowpedia-farm","version":1,"cattle":[]}""")
            val archive = FarmArchiveService(context.contentResolver, database)
            assertTrue(runCatching { archive.preview(Uri.fromFile(file)) }.isFailure)
            assertEquals("KEEP", farm.cattle.first().single().tag)
        } finally {
            file.delete()
            database.close()
        }
    }

    @Test fun rejectsAmbiguousBackupDataAndRollsBackBrokenRestore() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, FarmDatabase::class.java).build()
        try {
            val farm = RoomFarmRepository(database)
            assertTrue(farm.addCattle("KEEP", "Original"))
            val seed = FarmArchive(
                listOf(CattleProfileEntity(78, "RESTORE", "Backup")), emptyList(), emptyList(), emptyList(), null
            )
            val valid = FarmArchiveFormat.encode(seed)
            assertEquals("RESTORE", FarmArchiveFormat.decode(valid).cattle.single().tag)
            for (bad in listOf(
                valid + " {}",
                valid.replace(""""id":78""", """"id":78.5"""),
                valid.replace(""""archived":false""", """"archived":"false"""")
            )) {
                assertTrue(runCatching { FarmArchiveFormat.decode(bad) }.isFailure)
            }
            val broken = seed.copy(cattle = seed.cattle + seed.cattle.single().copy(tag = "Other"))
            assertTrue(runCatching { FarmArchiveService(context.contentResolver, database).restore(broken) }.isFailure)
            assertEquals("KEEP", farm.cattle.first().single().tag)
        } finally {
            database.close()
        }
    }

    private fun samplePhoto(): ByteArray {
        val bitmap = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.GREEN)
        return ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it)
            bitmap.recycle()
            it.toByteArray()
        }
    }
}
