package com.gamey.offline

import android.app.Application
import com.gamey.offline.core.data.GameStatsRepository
import com.gamey.offline.core.data.OfflineGameStatsStore

class GameyApp : Application() {
    lateinit var statsRepository: GameStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        statsRepository = OfflineGameStatsStore(this)
    }
}
