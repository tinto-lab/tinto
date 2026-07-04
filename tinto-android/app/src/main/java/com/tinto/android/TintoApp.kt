package com.tinto.android

import android.app.Application
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.core.Prefs

class TintoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        AuthTokenStore.init(this)
    }
}
