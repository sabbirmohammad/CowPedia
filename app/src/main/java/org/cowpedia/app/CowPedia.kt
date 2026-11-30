package org.cowpedia.app

import android.app.Application
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import org.cowpedia.app.data.farm.RoomFarmRepository
import org.cowpedia.app.data.gemini.HttpObservationRepository
import org.cowpedia.app.data.settings.AppSettings
import org.cowpedia.app.feature.farm.FarmViewModel
import org.cowpedia.app.feature.organizer.OrganizerViewModel

class CowPedia : Application() {
    internal val dependencies by lazy { AppDependencies(this) }
}

internal class AppDependencies(app: Application) {
    val settings = AppSettings(app)
    private val farmRepository by lazy {
        val database = Room.databaseBuilder(app, FarmDatabase::class.java, "farm.db").build()
        RoomFarmRepository(database.observations())
    }
    private val observationRepository = HttpObservationRepository()

    val viewModels = viewModelFactory {
        initializer { FarmViewModel(farmRepository, createSavedStateHandle()) }
        initializer { OrganizerViewModel(observationRepository, settings, BuildConfig.DEBUG) }
    }
}
