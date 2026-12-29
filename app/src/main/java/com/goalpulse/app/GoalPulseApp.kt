package com.goalpulse.app

import android.app.Application
import com.goalpulse.app.data.local.UserPreferencesStore
import com.goalpulse.app.data.notifications.GoalPulseMessagingService
import com.goalpulse.app.data.remote.FootballRepository

class GoalPulseApp : Application() {
    lateinit var preferencesStore: UserPreferencesStore
        private set
    lateinit var repository: FootballRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesStore = UserPreferencesStore(this)
        repository = FootballRepository()
        GoalPulseMessagingService.createChannels(this)
    }
}

