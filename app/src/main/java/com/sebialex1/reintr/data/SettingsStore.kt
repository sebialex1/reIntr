package com.sebialex1.reintr.data

import android.content.SharedPreferences

class SettingsStore(private val prefs: SharedPreferences) {
    var providerBaseUrl: String
        get() = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL)!!
        set(value) = prefs.edit().putString(KEY_BASE_URL, value.trimEnd('/')).apply()

    var model: String
        get() = prefs.getString(KEY_MODEL, DEFAULT_MODEL)!!
        set(value) = prefs.edit().putString(KEY_MODEL, value).apply()

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_API_KEY, value).apply()

    // Keystore lives outside the app, e.g. /sdcard/reIntr/signing/reintr.jks
    var keystorePath: String
        get() = prefs.getString(KEY_KEYSTORE_PATH, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_KEYSTORE_PATH, value).apply()

    var keyAlias: String
        get() = prefs.getString(KEY_ALIAS, "reintr").orEmpty()
        set(value) = prefs.edit().putString(KEY_ALIAS, value).apply()

    var storePassword: String
        get() = prefs.getString(KEY_STORE_PASS, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_STORE_PASS, value).apply()

    var keyPassword: String
        get() = prefs.getString(KEY_KEY_PASS, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_KEY_PASS, value).apply()

    fun hasApiKey() = apiKey.isNotBlank()

    private companion object {
        const val KEY_BASE_URL = "provider_base_url"
        const val KEY_MODEL = "model"
        const val KEY_API_KEY = "api_key"
        const val KEY_KEYSTORE_PATH = "keystore_path"
        const val KEY_ALIAS = "key_alias"
        const val KEY_STORE_PASS = "store_password"
        const val KEY_KEY_PASS = "key_password"
        const val DEFAULT_BASE_URL = "https://bansos.cc.cd/v1"
        const val DEFAULT_MODEL = "subq/subq-savant-1.4"
    }
}
