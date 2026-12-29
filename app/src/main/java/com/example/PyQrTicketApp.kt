package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.remote.TicketApiClient
import com.example.data.repository.StationRepository
import com.example.data.repository.TicketRepository

class AppContainer(application: Application) {
    val stationRepository = StationRepository(application)
    private val database = AppDatabase.getInstance(application)
    private val settingsStore = SettingsStore(application)
    private val apiClient = TicketApiClient()
    val ticketRepository = TicketRepository(
        dao = database.ticketDao(),
        settingsStore = settingsStore,
        apiClient = apiClient,
    )
}

class PyQrTicketApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
