package com.hmashik.nexacloud.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.nexaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexacloud_prefs")

@Singleton
class PreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PRESET_ID = stringPreferencesKey("theme_preset_id")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val USE_DYNAMIC_COLORS = booleanPreferencesKey("use_dynamic_colors")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val DEFAULT_SORT_FIELD = stringPreferencesKey("default_sort_field")
        val DEFAULT_SORT_ORDER = stringPreferencesKey("default_sort_order")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val UPLOAD_NOTIFS = booleanPreferencesKey("upload_notifs")
        val DOWNLOAD_NOTIFS = booleanPreferencesKey("download_notifs")
        val WIFI_ONLY_UPLOADS = booleanPreferencesKey("wifi_only_uploads")
        val FILE_PREVIEW = booleanPreferencesKey("file_preview")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SHOW_FILE_EXTENSIONS = booleanPreferencesKey("show_file_extensions")
        val USE_RECYCLE_BIN = booleanPreferencesKey("use_recycle_bin")
        val CONFIRM_BEFORE_DELETING = booleanPreferencesKey("confirm_before_deleting")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val DEVICE_FAVORITES = stringSetPreferencesKey("device_favorite_paths")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CLOUD_QUOTA_BYTES = longPreferencesKey("cloud_quota_bytes")
        val SYNCED_FOLDER_URI = stringPreferencesKey("synced_folder_uri")
        val SYNCED_FOLDER_LABEL = stringPreferencesKey("synced_folder_label")
        val SYNCED_TARGET_CLOUD_FOLDER_ID = stringPreferencesKey("synced_target_cloud_folder_id")
        val LAST_FOLDER_SYNC_AT = longPreferencesKey("last_folder_sync_at")
        val BACKUP_REMINDERS_ENABLED = booleanPreferencesKey("backup_reminders_enabled")
        val BACKUP_REMINDER_INTERVAL_HOURS = longPreferencesKey("backup_reminder_interval_hours")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val ACTIVE_TG_ACCOUNT_ID = longPreferencesKey("active_tg_account_id")
        val IMGBB_API_KEY = stringPreferencesKey("imgbb_api_key")
        val MAX_CONCURRENT_UPLOADS = intPreferencesKey("max_concurrent_uploads")
        val MAX_CONCURRENT_DOWNLOADS = intPreferencesKey("max_concurrent_downloads")
        val APP_LOCK_TIMEOUT_SECONDS = longPreferencesKey("app_lock_timeout_seconds")
        val STORAGE_DEST_CHAT_ID = longPreferencesKey("storage_dest_chat_id")
        val STORAGE_DEST_TITLE = stringPreferencesKey("storage_dest_title")
        val STORAGE_DEST_TYPE = stringPreferencesKey("storage_dest_type")
        val STORAGE_DEST_USERNAME = stringPreferencesKey("storage_dest_username")
        val APP_UI_STYLE = stringPreferencesKey("app_ui_style")
        val APP_ICON_PACK_ID = stringPreferencesKey("app_icon_pack_id")
        val VAULT_AUTO_LOCK_SECONDS = longPreferencesKey("vault_auto_lock_seconds")
        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val CATALOG_OWNER_ACCOUNT_ID = longPreferencesKey("catalog_owner_account_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.nexaDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            themePresetId = prefs[Keys.THEME_PRESET_ID] ?: "obsidian_cream",
            customAccentColorHex = prefs[Keys.CUSTOM_ACCENT_HEX],
            useDynamicColors = prefs[Keys.USE_DYNAMIC_COLORS] ?: false,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            defaultViewMode = prefs[Keys.DEFAULT_VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() } ?: ViewMode.GRID,
            defaultSortField = prefs[Keys.DEFAULT_SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.DATE,
            defaultSortOrder = prefs[Keys.DEFAULT_SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DESCENDING,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true,
            uploadNotificationsEnabled = prefs[Keys.UPLOAD_NOTIFS] ?: true,
            downloadNotificationsEnabled = prefs[Keys.DOWNLOAD_NOTIFS] ?: true,
            wifiOnlyUploads = prefs[Keys.WIFI_ONLY_UPLOADS] ?: false,
            filePreviewEnabled = prefs[Keys.FILE_PREVIEW] ?: true,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            showFileExtensions = prefs[Keys.SHOW_FILE_EXTENSIONS] ?: true,
            useRecycleBin = prefs[Keys.USE_RECYCLE_BIN] ?: true,
            confirmBeforeDeleting = prefs[Keys.CONFIRM_BEFORE_DELETING] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            vaultPinConfigured = !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank(),
            lastSyncTimestamp = prefs[Keys.LAST_SYNC] ?: 0L,
            cloudStorageQuotaBytes = prefs[Keys.CLOUD_QUOTA_BYTES] ?: UserPreferences.DEFAULT_CLOUD_QUOTA_BYTES,
            syncedFolderUri = prefs[Keys.SYNCED_FOLDER_URI],
            syncedFolderLabel = prefs[Keys.SYNCED_FOLDER_LABEL],
            syncedTargetCloudFolderId = prefs[Keys.SYNCED_TARGET_CLOUD_FOLDER_ID] ?: com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID,
            lastFolderSyncAt = prefs[Keys.LAST_FOLDER_SYNC_AT] ?: 0L,
            backupRemindersEnabled = prefs[Keys.BACKUP_REMINDERS_ENABLED] ?: true,
            backupReminderIntervalHours = prefs[Keys.BACKUP_REMINDER_INTERVAL_HOURS] ?: 12L,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            activeTelegramAccountId = prefs[Keys.ACTIVE_TG_ACCOUNT_ID] ?: 0L,
            imgbbApiKey = prefs[Keys.IMGBB_API_KEY]?.trim().orEmpty(),
            maxConcurrentUploads = (prefs[Keys.MAX_CONCURRENT_UPLOADS] ?: 2).coerceIn(1, 30),
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT_DOWNLOADS] ?: 2).coerceIn(1, 30),
            appLockTimeoutSeconds = prefs[Keys.APP_LOCK_TIMEOUT_SECONDS] ?: 0L,
            storageDestinationChatId = prefs[Keys.STORAGE_DEST_CHAT_ID] ?: 0L,
            storageDestinationTitle = prefs[Keys.STORAGE_DEST_TITLE]?.takeIf { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
            storageDestinationType = prefs[Keys.STORAGE_DEST_TYPE]?.takeIf { it.isNotBlank() }
                ?: com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name,
            storageDestinationUsername = prefs[Keys.STORAGE_DEST_USERNAME]?.takeIf { it.isNotBlank() },
            appUiStyle = prefs[Keys.APP_UI_STYLE]?.takeIf { it.isNotBlank() } ?: com.hmashik.nexacloud.domain.model.AppUiStyle.NEXA_PREMIUM.id,
            appIconPackId = prefs[Keys.APP_ICON_PACK_ID]?.takeIf { it.isNotBlank() } ?: com.hmashik.nexacloud.domain.model.AppIconPack.CHISEL_PRO.id,
            vaultAutoLockSeconds = prefs[Keys.VAULT_AUTO_LOCK_SECONDS] ?: 0L,
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true
        )
    }

    val deviceFavoritePathsFlow: Flow<Set<String>> = context.nexaDataStore.data.map { prefs ->
        prefs[Keys.DEVICE_FAVORITES] ?: emptySet()
    }

    suspend fun toggleDeviceFavorite(path: String): Boolean {
        var added = false
        context.nexaDataStore.edit { prefs ->
            val current = prefs[Keys.DEVICE_FAVORITES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(path)) {
                current.remove(path)
                added = false
            } else {
                current.add(path)
                added = true
            }
            prefs[Keys.DEVICE_FAVORITES] = current
        }
        return added
    }

    suspend fun setVaultPin(pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val hashHex = hashPin(pin, saltHex)
        context.nexaDataStore.edit { prefs ->
            prefs[Keys.VAULT_PIN_SALT] = saltHex
            prefs[Keys.VAULT_PIN_HASH] = hashHex
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val data = context.nexaDataStore.data.first()
        val storedHash = data[Keys.VAULT_PIN_HASH] ?: return false
        val storedSalt = data[Keys.VAULT_PIN_SALT] ?: return false
        return hashPin(pin, storedSalt) == storedHash
    }

    suspend fun clearVaultPin() {
        context.nexaDataStore.edit { prefs ->
            prefs.remove(Keys.VAULT_PIN_HASH)
            prefs.remove(Keys.VAULT_PIN_SALT)
        }
    }

    private fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.nexaDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.nexaDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePreset(presetId: String, customAccentHex: String? = null) {
        context.nexaDataStore.edit {
            it[Keys.THEME_PRESET_ID] = presetId
            if (customAccentHex.isNullOrBlank()) {
                it.remove(Keys.CUSTOM_ACCENT_HEX)
            } else {
                it[Keys.CUSTOM_ACCENT_HEX] = customAccentHex
            }
        }
    }

    suspend fun setUseDynamicColors(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.USE_DYNAMIC_COLORS] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultViewMode(mode: ViewMode) {
        context.nexaDataStore.edit { it[Keys.DEFAULT_VIEW_MODE] = mode.name }
    }

    suspend fun setDefaultSort(field: SortField, order: SortOrder) {
        context.nexaDataStore.edit {
            it[Keys.DEFAULT_SORT_FIELD] = field.name
            it[Keys.DEFAULT_SORT_ORDER] = order.name
        }
    }

    suspend fun setAutoSync(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun setUploadNotifications(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.UPLOAD_NOTIFS] = enabled }
    }

    suspend fun setDownloadNotifications(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.DOWNLOAD_NOTIFS] = enabled }
    }

    suspend fun setWifiOnlyUploads(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.WIFI_ONLY_UPLOADS] = enabled }
    }

    suspend fun setFilePreviewEnabled(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.FILE_PREVIEW] = enabled }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setShowFileExtensions(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.SHOW_FILE_EXTENSIONS] = enabled }
    }

    suspend fun setUseRecycleBin(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.USE_RECYCLE_BIN] = enabled }
    }

    suspend fun setConfirmBeforeDeleting(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.CONFIRM_BEFORE_DELETING] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun updateLastSyncTimestamp(timestamp: Long) {
        context.nexaDataStore.edit { it[Keys.LAST_SYNC] = timestamp }
    }

    suspend fun setCloudStorageQuotaBytes(bytes: Long) {
        context.nexaDataStore.edit { it[Keys.CLOUD_QUOTA_BYTES] = bytes.coerceAtLeast(1024L * 1024L * 1024L) }
    }

    suspend fun setSyncedFolderConfig(uri: String?, label: String?, targetCloudFolderId: String) {
        context.nexaDataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.SYNCED_FOLDER_URI)
                it.remove(Keys.SYNCED_FOLDER_LABEL)
            } else {
                it[Keys.SYNCED_FOLDER_URI] = uri
                it[Keys.SYNCED_FOLDER_LABEL] = label ?: "Synced Folder"
                it[Keys.SYNCED_TARGET_CLOUD_FOLDER_ID] = targetCloudFolderId
            }
        }
    }

    suspend fun updateLastFolderSyncAt(timestamp: Long) {
        context.nexaDataStore.edit { it[Keys.LAST_FOLDER_SYNC_AT] = timestamp }
    }

    suspend fun applyRemotePreferences(prefs: UserPreferences) {
        context.nexaDataStore.edit {
            it[Keys.DEFAULT_VIEW_MODE] = prefs.defaultViewMode.name
            it[Keys.DEFAULT_SORT_FIELD] = prefs.defaultSortField.name
            it[Keys.DEFAULT_SORT_ORDER] = prefs.defaultSortOrder.name
            it[Keys.FILE_PREVIEW] = prefs.filePreviewEnabled
        }
    }

    suspend fun setBackupRemindersEnabled(enabled: Boolean) {
        context.nexaDataStore.edit { it[Keys.BACKUP_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setBackupReminderIntervalHours(hours: Long) {
        context.nexaDataStore.edit { it[Keys.BACKUP_REMINDER_INTERVAL_HOURS] = hours.coerceIn(1L, 168L) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.nexaDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setLanguageCode(code: String) {
        context.nexaDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setActiveTelegramAccountId(accountId: Long) {
        context.nexaDataStore.edit { it[Keys.ACTIVE_TG_ACCOUNT_ID] = accountId }
    }

    suspend fun setImgbbApiKey(apiKey: String) {
        context.nexaDataStore.edit {
            val cleaned = apiKey.trim()
            if (cleaned.isEmpty()) {
                it.remove(Keys.IMGBB_API_KEY)
            } else {
                it[Keys.IMGBB_API_KEY] = cleaned
            }
        }
    }

    suspend fun setMaxConcurrentUploads(limit: Int) {
        context.nexaDataStore.edit { it[Keys.MAX_CONCURRENT_UPLOADS] = limit.coerceIn(1, 30) }
    }

    suspend fun setMaxConcurrentDownloads(limit: Int) {
        context.nexaDataStore.edit { it[Keys.MAX_CONCURRENT_DOWNLOADS] = limit.coerceIn(1, 30) }
    }

    suspend fun setAppLockTimeoutSeconds(seconds: Long) {
        context.nexaDataStore.edit { it[Keys.APP_LOCK_TIMEOUT_SECONDS] = seconds.coerceAtLeast(0L) }
    }

    suspend fun setStorageDestination(
        chatId: Long,
        title: String,
        type: String,
        username: String?
    ) {
        context.nexaDataStore.edit {
            it[Keys.STORAGE_DEST_CHAT_ID] = chatId
            it[Keys.STORAGE_DEST_TITLE] = title.ifBlank { UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE }
            it[Keys.STORAGE_DEST_TYPE] = type.ifBlank {
                com.hmashik.nexacloud.domain.model.StorageDestinationType.SAVED_MESSAGES.name
            }
            val cleanUsername = username?.trim()?.removePrefix("@")?.takeIf { u -> u.isNotEmpty() }
            if (cleanUsername != null) {
                it[Keys.STORAGE_DEST_USERNAME] = cleanUsername
            } else {
                it.remove(Keys.STORAGE_DEST_USERNAME)
            }
        }
    }

    suspend fun resetStorageDestinationToDefault() {
        context.nexaDataStore.edit {
            it[Keys.STORAGE_DEST_CHAT_ID] = 0L
            it[Keys.STORAGE_DEST_TITLE] = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE
            it[Keys.STORAGE_DEST_TYPE] = com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name
            it.remove(Keys.STORAGE_DEST_USERNAME)
        }
    }

    suspend fun setAppUiStyle(styleId: String) {
        context.nexaDataStore.edit {
            it[Keys.APP_UI_STYLE] = styleId
        }
    }

    suspend fun setAppIconPackId(packId: String) {
        context.nexaDataStore.edit {
            it[Keys.APP_ICON_PACK_ID] = packId
        }
    }

    suspend fun setVaultAutoLockSeconds(seconds: Long) {
        context.nexaDataStore.edit {
            it[Keys.VAULT_AUTO_LOCK_SECONDS] = seconds.coerceAtLeast(-1L)
        }
    }

    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        context.nexaDataStore.edit {
            it[Keys.VAULT_BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun getCatalogOwnerAccountId(): Long {
        return context.nexaDataStore.data.first()[Keys.CATALOG_OWNER_ACCOUNT_ID] ?: 0L
    }

    suspend fun setCatalogOwnerAccountId(accountId: Long) {
        context.nexaDataStore.edit {
            it[Keys.CATALOG_OWNER_ACCOUNT_ID] = accountId
        }
    }

    suspend fun getAccountScopedSyncSnapshot(): AccountScopedPrefsSnapshot {
        val data = context.nexaDataStore.data.first()
        return AccountScopedPrefsSnapshot(
            storageDestinationChatId = data[Keys.STORAGE_DEST_CHAT_ID] ?: 0L,
            storageDestinationTitle = data[Keys.STORAGE_DEST_TITLE]?.takeIf { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
            storageDestinationType = data[Keys.STORAGE_DEST_TYPE]?.takeIf { it.isNotBlank() }
                ?: com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name,
            storageDestinationUsername = data[Keys.STORAGE_DEST_USERNAME]?.takeIf { it.isNotBlank() },
            lastSyncTimestamp = data[Keys.LAST_SYNC] ?: 0L,
            syncedFolderUri = data[Keys.SYNCED_FOLDER_URI],
            syncedFolderLabel = data[Keys.SYNCED_FOLDER_LABEL],
            syncedTargetCloudFolderId = data[Keys.SYNCED_TARGET_CLOUD_FOLDER_ID]
                ?: com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID,
            lastFolderSyncAt = data[Keys.LAST_FOLDER_SYNC_AT] ?: 0L
        )
    }

    suspend fun clearAccountScopedPreferences() {
        context.nexaDataStore.edit {
            it[Keys.STORAGE_DEST_CHAT_ID] = 0L
            it[Keys.STORAGE_DEST_TITLE] = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE
            it[Keys.STORAGE_DEST_TYPE] = com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name
            it.remove(Keys.STORAGE_DEST_USERNAME)
            it[Keys.LAST_SYNC] = 0L
            it.remove(Keys.SYNCED_FOLDER_URI)
            it.remove(Keys.SYNCED_FOLDER_LABEL)
            it[Keys.SYNCED_TARGET_CLOUD_FOLDER_ID] = com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID
            it[Keys.LAST_FOLDER_SYNC_AT] = 0L
        }
    }

    suspend fun restoreAccountScopedPreferences(snapshot: AccountScopedPrefsSnapshot) {
        context.nexaDataStore.edit {
            it[Keys.STORAGE_DEST_CHAT_ID] = snapshot.storageDestinationChatId
            it[Keys.STORAGE_DEST_TITLE] = snapshot.storageDestinationTitle.ifBlank {
                UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE
            }
            it[Keys.STORAGE_DEST_TYPE] = snapshot.storageDestinationType.ifBlank {
                com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name
            }
            val cleanUser = snapshot.storageDestinationUsername?.trim()?.takeIf { u -> u.isNotEmpty() }
            if (cleanUser != null) {
                it[Keys.STORAGE_DEST_USERNAME] = cleanUser
            } else {
                it.remove(Keys.STORAGE_DEST_USERNAME)
            }
            it[Keys.LAST_SYNC] = snapshot.lastSyncTimestamp
            if (snapshot.syncedFolderUri.isNullOrBlank()) {
                it.remove(Keys.SYNCED_FOLDER_URI)
                it.remove(Keys.SYNCED_FOLDER_LABEL)
            } else {
                it[Keys.SYNCED_FOLDER_URI] = snapshot.syncedFolderUri
                it[Keys.SYNCED_FOLDER_LABEL] = snapshot.syncedFolderLabel ?: "Synced Folder"
            }
            it[Keys.SYNCED_TARGET_CLOUD_FOLDER_ID] = snapshot.syncedTargetCloudFolderId.ifBlank {
                com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID
            }
            it[Keys.LAST_FOLDER_SYNC_AT] = snapshot.lastFolderSyncAt
        }
    }
}

data class AccountScopedPrefsSnapshot(
    val storageDestinationChatId: Long = 0L,
    val storageDestinationTitle: String = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
    val storageDestinationType: String = com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name,
    val storageDestinationUsername: String? = null,
    val lastSyncTimestamp: Long = 0L,
    val syncedFolderUri: String? = null,
    val syncedFolderLabel: String? = null,
    val syncedTargetCloudFolderId: String = com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID,
    val lastFolderSyncAt: Long = 0L
)

