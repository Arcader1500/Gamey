package com.gamey.offline

import android.app.Application
import com.gamey.offline.core.data.AppPreferencesRepository
import com.gamey.offline.core.data.GameStatsRepository
import com.gamey.offline.core.data.OfflineGameStatsStore
import com.gamey.offline.core.data.SharedPreferencesAppPreferencesStore
import com.gamey.offline.core.update.AppUpdateManager

class GameyApp : Application() {
    lateinit var statsRepository: GameStatsRepository
        private set

    lateinit var preferencesRepository: AppPreferencesRepository
        private set

    lateinit var updateManager: AppUpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        statsRepository = OfflineGameStatsStore(this)
        preferencesRepository = SharedPreferencesAppPreferencesStore(this)
        updateManager = AppUpdateManager(this)
    }
}
