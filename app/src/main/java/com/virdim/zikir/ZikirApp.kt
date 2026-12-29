package com.virdim.zikir

import android.app.Application
import com.virdim.zikir.data.BackupManager
import com.virdim.zikir.data.Seeder
import com.virdim.zikir.data.SettingsStore
import com.virdim.zikir.data.ZikirRepository
import com.virdim.zikir.data.db.AppDatabase
import com.virdim.zikir.importer.FileImporter
import com.virdim.zikir.importer.WebPageFetcher
import com.virdim.zikir.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db = AppDatabase.create(app)

    val repository = ZikirRepository(db, scope)
    val backup = BackupManager(db)
    val settings = SettingsStore(app)
    val files = FileImporter(app)
    val web = WebPageFetcher()
    val updater = Updater(app)

    init {
        scope.launch { Seeder(app, repository).run() }
    }
}

class ZikirApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
