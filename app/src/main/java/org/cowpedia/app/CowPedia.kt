package org.cowpedia.app

import android.app.Application
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import org.cowpedia.app.data.farm.RoomFarmRepository
import org.cowpedia.app.data.gemini.HttpObservationRepository
import org.cowpedia.app.data.gemini.OrganizerAccessStore
import org.cowpedia.app.data.settings.AppSettings
import org.cowpedia.app.feature.farm.FarmViewModel
import org.cowpedia.app.feature.farm.CattleViewModel
import org.cowpedia.app.feature.organizer.OrganizerViewModel

class CowPedia : Application() {
    internal val dependencies by lazy { AppDependencies(this) }
}

internal class AppDependencies(app: Application) {
    val settings = AppSettings(app)
    val farmDatabase by lazy {
        Room.databaseBuilder(app, FarmDatabase::class.java, "farm.db")
            .addMigrations(FarmDatabase.migration1To2, FarmDatabase.migration2To3, FarmDatabase.migration3To4)
            .build()
    }
    private val farmRepository by lazy { RoomFarmRepository(farmDatabase, app.contentResolver) }
    val reminderScheduler by lazy { FarmReminderScheduler(app, farmDatabase) }
    private val archiveService by lazy {
        org.cowpedia.app.data.farm.FarmArchiveService(app.contentResolver, farmDatabase)
    }
    private val reportService by lazy { org.cowpedia.app.data.farm.FarmReportService(app) }
    private val organizerAccess by lazy { OrganizerAccessStore(app) }
    private val observationRepository = HttpObservationRepository()

    val viewModels = viewModelFactory {
        initializer {
            org.cowpedia.app.feature.settings.UpdateCheckViewModel {
                org.cowpedia.app.feature.updates.ReleaseUpdates.availability(app)
            }
        }
        initializer { FarmViewModel(farmRepository, createSavedStateHandle()) }
        initializer { CattleViewModel(farmRepository, reminderScheduler, reportService, createSavedStateHandle()) }
        initializer {
            org.cowpedia.app.feature.farm.FarmToolsViewModel(farmRepository, archiveService, reminderScheduler)
        }
        initializer { OrganizerViewModel(observationRepository, settings, organizerAccess, BuildConfig.GEMINI_SERVER_URL, BuildConfig.DEBUG) }
    }
}
