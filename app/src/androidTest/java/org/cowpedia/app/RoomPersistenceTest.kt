package org.cowpedia.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.cowpedia.app.data.farm.RoomFarmRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomPersistenceTest {
    @Test fun observationsSurviveReopeningDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "test-" + UUID.randomUUID()
        fun open() = Room.databaseBuilder(context, FarmDatabase::class.java, name).build()
        try {
            val writer = open()
            try {
                RoomFarmRepository(writer).save("  গাভী  ", "  সকাল  ")
            } finally {
                writer.close()
            }
            val reader = open()
            try {
                val record = RoomFarmRepository(reader).records.first().single()
                assertEquals("গাভী", record.animal)
                assertEquals("সকাল", record.note)
            } finally {
                reader.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun upgradesVersionOneAndLinksRecordsWithoutRewritingThem() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-" + UUID.randomUUID()
        val path = context.getDatabasePath(name)
        check(path.parentFile!!.isDirectory || path.parentFile!!.mkdirs())
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
                old.execSQL("""
                    CREATE TABLE observations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        animal TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
                old.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
                old.execSQL("INSERT INTO room_master_table VALUES (42, '0a5869126a550ca58e77b740099c7d49')")
                old.execSQL(
                    "INSERT INTO observations (id, animal, note, createdAt) VALUES (?, ?, ?, ?)",
                    arrayOf(7, "পুরোনো ট্যাগ", "সকালের পর্যবেক্ষণ", 17L)
                )
                old.version = 1
            }
            val database = Room.databaseBuilder(context, FarmDatabase::class.java, name)
                .addMigrations(FarmDatabase.migration1To2, FarmDatabase.migration2To3, FarmDatabase.migration3To4)
                .build()
            try {
                val farm = RoomFarmRepository(database)
                val old = farm.records.first().single()
                assertEquals(7L, old.id)
                assertEquals("পুরোনো ট্যাগ", old.animal)
                assertEquals("সকালের পর্যবেক্ষণ", old.note)
                assertEquals(17L, old.createdAt)
                assertNull(old.cattleId)
                assertTrue(farm.addCattle(" BD-17 ", " পদ্মা "))
                assertFalse(farm.addCattle("bd-17", "Duplicate"))
                val profile = farm.cattle.first().single()
                assertEquals("পদ্মা", profile.name)
                assertTrue(farm.link(old.id, profile.id))
                assertEquals(old.copy(cattleId = profile.id), farm.timeline(profile.id).first().single())
                assertTrue(farm.saveForCattle(profile.id, "বিকেলের পর্যবেক্ষণ"))
                val timeline = farm.timeline(profile.id).first()
                assertEquals(listOf("বিকেলের পর্যবেক্ষণ", "সকালের পর্যবেক্ষণ"), timeline.map { it.note })
                assertEquals("BD-17", timeline.first().animal)
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
