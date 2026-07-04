package com.tinto.android

/**
 * Mirrors the iOS `Config` enum. Debug builds point at the local backend
 * (10.0.2.2 = host localhost from the emulator); release builds use Cloud Run.
 */
object Config {
    val baseURL: String = BuildConfig.BASE_URL
    val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID
}
