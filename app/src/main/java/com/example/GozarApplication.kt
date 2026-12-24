package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.local.GozarRepository
import com.example.data.local.UserPreferences
import com.example.network.DnsClient
import com.example.network.NetworkDiagnosticsEngine
import com.example.network.SubscriptionImporter

class AppContainer(application: Application) {
    val database: AppDatabase = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        "gozar_dns.db"
    )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val dnsClient: DnsClient = DnsClient()
    val preferences: UserPreferences = UserPreferences(application)
    val diagnosticsEngine: NetworkDiagnosticsEngine = NetworkDiagnosticsEngine(application, dnsClient)
    val subscriptionImporter: SubscriptionImporter = SubscriptionImporter()
    val repository: GozarRepository = GozarRepository(
        dnsDao = database.dnsDao(),
        tunnelDao = database.tunnelDao(),
        diagnosticDao = database.diagnosticDao(),
        dnsClient = dnsClient
    )
}

class GozarApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
