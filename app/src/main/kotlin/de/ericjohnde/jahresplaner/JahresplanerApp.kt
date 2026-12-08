package de.ericjohnde.jahresplaner

import android.app.Application
import androidx.room.Room
import de.ericjohnde.jahresplaner.data.AppDatabase
import de.ericjohnde.jahresplaner.data.SettingsRepository

class JahresplanerApp : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "jahresplaner.db").build()
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}
