package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.data.prefs.SettingsPreferences
import com.example.data.repository.TypeCRepository

class TypeCVoiceApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsPreferences: SettingsPreferences by lazy { SettingsPreferences(this) }
    val repository: TypeCRepository by lazy {
        TypeCRepository(
            dao = database.typeCDao(),
            settingsPrefs = settingsPreferences
        )
    }
}
