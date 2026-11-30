package org.cowpedia.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.cowpedia.app.data.farm.RoomFarmRepository
import org.junit.Assert.assertEquals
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
                RoomFarmRepository(writer.observations()).save("  গাভী  ", "  সকাল  ")
            } finally {
                writer.close()
            }
            val reader = open()
            try {
                val record = RoomFarmRepository(reader.observations()).records.first().single()
                assertEquals("গাভী", record.animal)
                assertEquals("সকাল", record.note)
            } finally {
                reader.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
