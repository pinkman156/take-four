package com.example

import android.app.Application
import com.example.audio.AudioCoordinator
import com.example.audio.MetronomeEngine
import com.example.audio.RecorderEngine
import com.example.audio.RiffPlayerEngine
import com.example.audio.TunerEngine
import com.example.data.TakeFourRepository
import com.example.data.db.TakeFourDatabase
import com.example.data.prefs.TakeFourPreferences

/** Manual dependency container keeping all state strictly local and single-owner. */
class AppContainer(application: Application) {
    val database: TakeFourDatabase = TakeFourDatabase.getInstance(application)
    val preferences: TakeFourPreferences = TakeFourPreferences(application)
    val repository: TakeFourRepository = TakeFourRepository(application, database.dao(), preferences)

    val audioCoordinator: AudioCoordinator = AudioCoordinator()
    val metronomeEngine: MetronomeEngine = MetronomeEngine()
    val tunerEngine: TunerEngine = TunerEngine(audioCoordinator)
    val recorderEngine: RecorderEngine = RecorderEngine(audioCoordinator, repository)
    val riffPlayerEngine: RiffPlayerEngine = RiffPlayerEngine()
}

class TakeFourApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
