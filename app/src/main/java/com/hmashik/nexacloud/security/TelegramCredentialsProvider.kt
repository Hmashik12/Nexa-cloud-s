package com.hmashik.nexacloud.security

import com.hmashik.nexacloud.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides internal Telegram TDLib API credentials injected at build time via BuildConfig.
 * Never exposed to UI or editable in Settings.
 */
@Singleton
class TelegramCredentialsProvider @Inject constructor() {

    val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID.trim().toIntOrNull() ?: 0

    val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH.trim()

    fun areConfigured(): Boolean {
        return apiId > 0 &&
            apiHash.isNotEmpty() &&
            !apiHash.startsWith("YOUR_")
    }
}
