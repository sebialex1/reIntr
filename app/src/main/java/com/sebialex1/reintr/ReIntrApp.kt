package com.sebialex1.reintr

import android.app.Application
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.sebialex1.reintr.data.SettingsStore
import rikka.sui.Sui

class ReIntrApp : Application() {
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(encryptedPrefs(this))
        // Sui (Magisk) users are supported automatically when the provider is present.
        Sui.init(packageName)
    }

    private fun encryptedPrefs(context: Context) = EncryptedSharedPreferences.create(
        "reintr-secure",
        MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}
