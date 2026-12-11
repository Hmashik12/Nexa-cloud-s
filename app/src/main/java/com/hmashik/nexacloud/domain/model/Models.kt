package com.hmashik.nexacloud.domain.model

enum class ThemeMode { LIGHT, DARK, SYSTEM }

enum class ViewMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
    COMPACT("Compact"),
    DETAILS("Details")
}

enum class SortField(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date"),
    TYPE("Type")
}

enum class SortOrder { ASCENDING, DESCENDING }

enum class FileCategory(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    OTHER("Other")
}

enum class TransferStatus {
    QUEUED,
    WAITING_FOR_NETWORK,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class UploadStage(val label: String) {
    QUEUED("Queued"),
    PREPARING("Preparing"),
    UPLOADING("Uploading"),
    UPLOAD_COMPLETE("Upload Complete"),
    SENDING_TELEGRAM_MESSAGE("Sending Telegram Message"),
    TELEGRAM_CONFIRMED("Telegram Confirmed"),
    METADATA_SYNCING("Syncing Metadata"),
    SUCCESS("Success");

    fun hasCompletedByteTransfer(): Boolean = ordinal >= UPLOAD_COMPLETE.ordinal

    companion object {
        fun fromStored(raw: String?, status: TransferStatus): UploadStage {
            if (!raw.isNullOrBlank()) {
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { return it }
            }
            return when (status) {
                TransferStatus.QUEUED, TransferStatus.WAITING_FOR_NETWORK -> QUEUED
                TransferStatus.RUNNING, TransferStatus.PAUSED -> UPLOADING
                TransferStatus.COMPLETED -> SUCCESS
                TransferStatus.FAILED, TransferStatus.CANCELLED -> UPLOADING
            }
        }

        fun fromStoredOrNull(raw: String?): UploadStage? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }
    }
}

enum class SyncState {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    ERROR
}

data class CloudFile(
    val uuid: String,
    val originalName: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val folderId: String = ROOT_FOLDER_ID,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val telegramFileId: Int = 0,
    val telegramRemoteFileId: String = "",
    val uploadedAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val uploadedDeviceId: String = "",
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val revision: Long = 1L,
    val syncPending: Boolean = false,
    val localCachedPath: String? = null,
    val thumbnailPath: String? = null,
    val tags: List<String> = emptyList(),
    val versionCount: Int = 1,
    val isVaultEncrypted: Boolean = false,
    val vaultEncryptedPath: String? = null,
    val uploadStatus: String = "UPLOADED"
) {
    val category: FileCategory
        get() = categorizeMimeAndName(mimeType, displayName)

    companion object {
        const val ROOT_FOLDER_ID = "root"

        fun categorizeMimeAndName(mimeType: String, name: String): FileCategory {
            val lowerMime = mimeType.lowercase()
            val lowerName = name.lowercase()
            return when {
                lowerMime.startsWith("image/") || lowerName.endsWithAny(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic") -> FileCategory.IMAGES
                lowerMime.startsWith("video/") || lowerName.endsWithAny(".mp4", ".mkv", ".mov", ".webm", ".avi") -> FileCategory.VIDEOS
                lowerMime.startsWith("audio/") || lowerName.endsWithAny(".mp3", ".wav", ".flac", ".ogg", ".m4a", ".aac") -> FileCategory.AUDIO
                lowerMime == "application/vnd.android.package-archive" || lowerName.endsWith(".apk") -> FileCategory.APKS
                lowerMime.contains("zip") || lowerMime.contains("rar") || lowerMime.contains("7z") || lowerMime.contains("tar") ||
                    lowerName.endsWithAny(".zip", ".rar", ".7z", ".tar", ".gz") -> FileCategory.ARCHIVES
                lowerMime.contains("pdf") || lowerMime.startsWith("text/") || lowerMime.contains("document") ||
                    lowerMime.contains("spreadsheet") || lowerMime.contains("presentation") ||
                    lowerName.endsWithAny(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".md", ".csv", ".json") -> FileCategory.DOCUMENTS
                else -> FileCategory.OTHER
            }
        }

        private fun String.endsWithAny(vararg suffixes: String): Boolean = suffixes.any { this.endsWith(it) }
    }

    fun isNexaCloudMapped(): Boolean =
        uuid.isNotBlank() &&
            telegramChatId != 0L &&
            telegramMessageId != 0L &&
            (telegramFileId != 0 || telegramRemoteFileId.isNotBlank())
}

enum class StorageDestinationType(val label: String) {
    SAVED_MESSAGES("Saved Messages"),
    OWN_GROUP("My Group"),
    OWN_CHANNEL("My Channel"),
    PUBLIC_GROUP("Public Group"),
    PUBLIC_CHANNEL("Public Channel");

    companion object {
        fun fromStored(value: String?): StorageDestinationType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SAVED_MESSAGES
        }
    }
}

data class StorageDestinationChat(
    val chatId: Long,
    val title: String,
    val type: StorageDestinationType,
    val username: String? = null,
    val photoPath: String? = null,
    val memberCount: Int = 0,
    val isOwnerOrAdmin: Boolean = false,
    val canSendMessages: Boolean = true,
    val isDefaultSavedMessages: Boolean = false
)

enum class AppUiStyle(val id: String, val title: String, val description: String) {
    NEXA_PREMIUM("nexa_premium", "Nexa Premium UI", "Modern dark neo-minimal, compact and glass-inspired. Pill bottom nav and blue accents."),
    MATERIAL_3("material_3", "Full Material Design 3", "Clean, consistent and familiar Android Material 3 visual language."),
    LIQUID_GLASS("liquid_glass", "3D Liquid Glass", "Layered, translucent surfaces with soft depth, highlights and glass reflection."),
    FLAT_NEUMORPHISM("flat_neumorphism", "Flat Modern Neumorphism", "Soft sculpted surfaces with subtle directional highlights, tactile depth and floating capsule nav."),
    FLUTTER_FLAT("flutter_flat", "Flutter Flat UI", "Crisp Flutter-inspired flat layers, whisper-thin 1dp hairlines, vivid accents and ultra-snappy tabs."),
    FULL_GLASSMORPHISM("full_glassmorphism", "Full Glassmorphism UI", "Luminous frosted glass panels, prismatic gradients, translucent pill navigation and vivid specular borders.");

    companion object {
        fun fromId(id: String?): AppUiStyle {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NEXA_PREMIUM
        }
    }
}

enum class AppIconPack(
    val id: String,
    val title: String,
    val subtitle: String
) {
    CHISEL_PRO("chisel_pro", "Chisel Pro", "Architectural beveled geometric strokes"),
    OUTLINED_CRISP("outlined_crisp", "Crisp Outlined", "Minimal thin Material outlines"),
    FILLED_BOLD("filled_bold", "Bold Filled", "High-contrast solid filled icons"),
    ROUNDED_SOFT("rounded_soft", "Soft Rounded", "Smooth curved modern glyphs"),
    SHARP_STUDIO("sharp_studio", "Sharp Studio", "Technical crisp 90-degree edges"),
    TWO_TONE_GLASS("two_tone_glass", "Two-Tone Glass", "Layered dual-density symbols"),
    MINIMAL_LINE("minimal_line", "Minimal Line", "Lightweight clean linework"),
    IOS_MODERN("ios_modern", "Cupertino Clean", "Compact pill-friendly rounded shapes"),
    DUO_ACCENT("duo_accent", "Duo Accent", "Bold rounded primary + outlined secondary"),
    CLASSIC_MATERIAL("classic_material", "Classic Android", "Familiar balanced Material symbols"),
    NEON_GLOW("neon_glow", "Neon Glow", "Dual concentric luminous perimeter rings"),
    PIXEL_RETRO("pixel_retro", "Pixel Retro", "Stepped 8-bit blocky arcade geometry"),
    CAPSULE_PILL("capsule_pill", "Capsule Pill", "Stadium pill-framed compact glyphs"),
    NEUMORPHIC_SOFT("neumorphic_soft", "Soft Bevel", "Sculpted soft-depth beveled strokes"),
    FLUTTER_CUPS("flutter_cups", "Flutter Crisp", "Clean Flutter rounded outlines with pill accent"),
    BRUTAL_STAMP("brutal_stamp", "Brutal Monolith", "Heavy 2.4dp industrial slab frames"),
    HEX_CYBER("hex_cyber", "Hex Cyber", "Hexagonal futuristic HUD perimeter icons"),
    MONO_INK("mono_ink", "Mono Ink", "Dual-weight calligraphic architectural ink"),
    PASTEL_DUO("pastel_duo", "Pastel Duo", "Soft pastel tinted fills with crisp contours"),
    WIRE_CAD("wire_cad", "Wireframe CAD", "Corner-bracketed engineering blueprint icons");

    companion object {
        fun fromId(id: String?): AppIconPack {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CHISEL_PRO
        }
    }
}

data class CloudFolder(
    val id: String,
    val name: String,
    val parentId: String = CloudFile.ROOT_FOLDER_ID,
    val colorHex: String = "#3B82F6",
    val iconName: String = "default",
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val revision: Long = 1L,
    val isDeleted: Boolean = false,
    val syncPending: Boolean = false,
    val telegramChatId: Long = 0L
)

data class DeviceInfo(
    val deviceId: String,
    val deviceName: String,
    val manufacturer: String,
    val osVersion: String,
    val lastActiveAt: Long,
    val syncStatus: String,
    val isRevoked: Boolean = false,
    val isCurrentDevice: Boolean = false
)

data class ActivityEvent(
    val id: String,
    val actionType: String,
    val targetName: String,
    val targetId: String,
    val deviceName: String,
    val timestamp: Long,
    val details: String = ""
)

data class UploadTask(
    val id: String,
    val fileUuid: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val bytesPerSecond: Long,
    val status: TransferStatus,
    val folderId: String,
    val sourceUri: String,
    val localTempPath: String,
    val sha256: String,
    val telegramFileId: Int = 0,
    val telegramRemoteFileId: String = "",
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val uploadStage: UploadStage = UploadStage.fromStored(null, status),
    val failedStage: UploadStage? = null,
    val uploadRequestId: String = "",
    val tdlibErrorCode: Int? = null,
    val tdlibErrorMessage: String? = null,
    val messageSubmissionStarted: Boolean = false,
    val telegramMessageReturned: Boolean = (telegramChatId != 0L && telegramMessageId != 0L),
    val metadataSyncSucceeded: Boolean = (status == TransferStatus.COMPLETED)
) {
    val progress: Float
        get() = if (totalBytes > 0) (uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val isTelegramConfirmed: Boolean
        get() = telegramMessageReturned && telegramChatId != 0L && telegramMessageId != 0L

    val isUploadBytesComplete: Boolean
        get() = when {
            status == TransferStatus.COMPLETED -> true
            uploadStage == UploadStage.UPLOAD_COMPLETE ||
                uploadStage == UploadStage.SENDING_TELEGRAM_MESSAGE ||
                uploadStage == UploadStage.TELEGRAM_CONFIRMED ||
                uploadStage == UploadStage.METADATA_SYNCING ||
                uploadStage == UploadStage.SUCCESS -> true
            failedStage != null && failedStage.ordinal >= UploadStage.SENDING_TELEGRAM_MESSAGE.ordinal -> true
            else -> false
        }

    val isConfirmedSuccess: Boolean
        get() = status == TransferStatus.COMPLETED && isTelegramConfirmed && uploadStage == UploadStage.SUCCESS

    val etaSeconds: Long?
        get() = if (status == TransferStatus.RUNNING && uploadStage == UploadStage.UPLOADING && bytesPerSecond > 0 && totalBytes > uploadedBytes) {
            (totalBytes - uploadedBytes) / bytesPerSecond
        } else null
}

data class DownloadTask(
    val id: String,
    val fileUuid: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val bytesPerSecond: Long,
    val status: TransferStatus,
    val telegramChatId: Long,
    val telegramMessageId: Long,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val destinationUri: String? = null,
    val savedLocalPath: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val etaSeconds: Long?
        get() = if (status == TransferStatus.RUNNING && bytesPerSecond > 0 && totalBytes > downloadedBytes) {
            (totalBytes - downloadedBytes) / bytesPerSecond
        } else null
}

data class CategoryStorageStat(
    val category: FileCategory,
    val fileCount: Int,
    val totalBytes: Long
)

data class StorageAnalytics(
    val totalFiles: Int = 0,
    val totalFolders: Int = 0,
    val totalBytes: Long = 0L,
    val hiddenCount: Int = 0,
    val recycleBinCount: Int = 0,
    val categories: List<CategoryStorageStat> = emptyList()
)

data class CloudSyncStats(
    val foldersSynced: Int = 0,
    val foldersReconstructed: Int = 0,
    val newFilesDiscovered: Int = 0,
    val photosSynced: Int = 0,
    val videosSynced: Int = 0,
    val documentsSynced: Int = 0,
    val audioSynced: Int = 0,
    val otherSynced: Int = 0,
    val duplicatesSkipped: Int = 0,
    val orphanedPlacedInRecovery: Int = 0,
    val inaccessibleFolderNames: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val syncedAt: Long = System.currentTimeMillis()
) {
    val hasWarnings: Boolean
        get() = inaccessibleFolderNames.isNotEmpty() || errors.isNotEmpty()
}

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<CloudFile>
)

data class FileVersionInfo(
    val id: String,
    val fileUuid: String,
    val versionNumber: Int,
    val displayName: String,
    val sizeBytes: Long,
    val sha256: String,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val telegramMessageId: Long,
    val createdAt: Long
)

data class TelegramAccountInfo(
    val accountId: Long,
    val phoneNumber: String,
    val fullName: String,
    val username: String?,
    val dbDirectoryName: String,
    val isActive: Boolean,
    val lastUsedAt: Long
)

data class LinkedChatInfo(
    val chatId: Long,
    val title: String,
    val chatType: String,
    val isProtected: Boolean,
    val memberCount: Int,
    val unreadCount: Int,
    val linkedAt: Long
)

data class AutomationRule(
    val id: String,
    val name: String,
    val ruleType: String,
    val sourceUri: String,
    val targetFolderId: String,
    val wifiOnly: Boolean,
    val enabled: Boolean,
    val lastRunAt: Long
)

data class LoginActivityItem(
    val id: String,
    val provider: String,
    val accountLabel: String,
    val deviceName: String,
    val timestamp: Long,
    val status: String,
    val isSuspicious: Boolean
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePresetId: String = "obsidian_cream",
    val customAccentColorHex: String? = null,
    val useDynamicColors: Boolean = false,
    val animationsEnabled: Boolean = true,
    val defaultViewMode: ViewMode = ViewMode.LIST,
    val defaultSortField: SortField = SortField.DATE,
    val defaultSortOrder: SortOrder = SortOrder.DESCENDING,
    val autoSyncEnabled: Boolean = true,
    val uploadNotificationsEnabled: Boolean = true,
    val downloadNotificationsEnabled: Boolean = true,
    val wifiOnlyUploads: Boolean = false,
    val filePreviewEnabled: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val showFileExtensions: Boolean = true,
    val useRecycleBin: Boolean = true,
    val confirmBeforeDeleting: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val vaultPinConfigured: Boolean = false,
    val lastSyncTimestamp: Long = 0L,
    val cloudStorageQuotaBytes: Long = DEFAULT_CLOUD_QUOTA_BYTES,
    val syncedFolderUri: String? = null,
    val syncedFolderLabel: String? = null,
    val syncedTargetCloudFolderId: String = CloudFile.ROOT_FOLDER_ID,
    val lastFolderSyncAt: Long = 0L,
    val backupRemindersEnabled: Boolean = true,
    val backupReminderIntervalHours: Long = 12L,
    val onboardingCompleted: Boolean = false,
    val languageCode: String = "en",
    val activeTelegramAccountId: Long = 0L,
    val imgbbApiKey: String = "",
    val maxConcurrentUploads: Int = 2,
    val maxConcurrentDownloads: Int = 2,
    val appLockTimeoutSeconds: Long = 0L,
    val storageDestinationChatId: Long = 0L,
    val storageDestinationTitle: String = DEFAULT_STORAGE_DESTINATION_TITLE,
    val storageDestinationType: String = StorageDestinationType.OWN_GROUP.name,
    val storageDestinationUsername: String? = null,
    val appUiStyle: String = AppUiStyle.NEXA_PREMIUM.id,
    val appIconPackId: String = AppIconPack.CHISEL_PRO.id,
    val vaultAutoLockSeconds: Long = 0L,
    val vaultBiometricEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_CLOUD_QUOTA_BYTES = 15L * 1024L * 1024L * 1024L
        const val DEFAULT_STORAGE_DESTINATION_TITLE = "NexaCloud Storage"
    }
}

