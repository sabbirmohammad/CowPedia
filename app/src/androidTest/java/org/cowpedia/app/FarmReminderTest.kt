package org.cowpedia.app

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.cowpedia.app.data.farm.FarmEventKind
import org.cowpedia.app.data.farm.RoomFarmRepository
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmReminderTest {
    @Test fun dueReminderShowsAnAndroidNotification() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<CowPedia>()
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val database = context.dependencies.farmDatabase
        val dao = database.observations()
        val farm = RoomFarmRepository(database)
        val tag = "Reminder-" + UUID.randomUUID()
        assertTrue(farm.addCattle(tag, "Test cattle"))
        val profile = farm.cattle.first().first { it.tag == tag }
        val event = checkNotNull(farm.addEvent(profile.id, FarmEventKind.REMINDER,
            System.currentTimeMillis() - 200, null, "Scheduled check"))
        val manager = context.getSystemService(NotificationManager::class.java)
        val notificationTag = "farm-reminder-$event"
        try {
            context.dependencies.reminderScheduler.refresh()
            withTimeout(15_000) {
                while (dao.reminder(event)?.notified != true) delay(100)
            }
            assertTrue(manager.activeNotifications.any { it.tag == notificationTag })
        } finally {
            manager.cancel(notificationTag, 0)
            dao.deleteEvent(event)
            farm.archive(profile.id, true)
        }
    }
}
