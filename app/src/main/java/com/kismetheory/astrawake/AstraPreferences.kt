package com.kismetheory.astrawake

import android.content.Context

class AstraPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("astra", Context.MODE_PRIVATE)

    var phrase: String
        get() = preferences.getString(KEY_PHRASE, "Hey Astra") ?: "Hey Astra"
        set(value) = preferences.edit().putString(KEY_PHRASE, value.trim()).apply()

    var accessKey: String
        get() = preferences.getString(KEY_ACCESS_KEY, "") ?: ""
        set(value) = preferences.edit().putString(KEY_ACCESS_KEY, value.trim()).apply()

    var modelPath: String
        get() = preferences.getString(KEY_MODEL_PATH, "") ?: ""
        set(value) = preferences.edit().putString(KEY_MODEL_PATH, value).apply()

    var sensitivity: Float
        get() = preferences.getFloat(KEY_SENSITIVITY, DEFAULT_SENSITIVITY)
        set(value) = preferences.edit().putFloat(KEY_SENSITIVITY, value.coerceIn(0f, 1f)).apply()

    var listening: Boolean
        get() = preferences.getBoolean(KEY_LISTENING, false)
        set(value) = preferences.edit().putBoolean(KEY_LISTENING, value).apply()

    companion object {
        const val DEFAULT_SENSITIVITY = 0.5f
        private const val KEY_PHRASE = "phrase"
        private const val KEY_ACCESS_KEY = "access_key"
        private const val KEY_MODEL_PATH = "model_path"
        private const val KEY_SENSITIVITY = "sensitivity"
        private const val KEY_LISTENING = "listening"
    }
}
