package com.tinto.android.core

import android.content.Context
import android.content.SharedPreferences

/** UserDefaults analog: a single SharedPreferences file initialized at app start. */
object Prefs {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("tinto", Context.MODE_PRIVATE)
    }

    fun getString(key: String): String? = prefs.getString(key, null)

    fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }

    fun remove(key: String) = prefs.edit().remove(key).apply()
}
