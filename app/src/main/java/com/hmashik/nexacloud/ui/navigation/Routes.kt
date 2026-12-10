package com.hmashik.nexacloud.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    // 5 Primary Floating Tabs
    @Serializable data object Home : AppRoute
    @Serializable data class Files(
        val initialPath: String = ""
    ) : AppRoute
    @Serializable data class Telegram(
        val folderId: String = "root"
    ) : AppRoute
    @Serializable data class Search(
        val initialFilter: String = "ALL",
        val cloudOnly: Boolean = false
    ) : AppRoute
    @Serializable data object ToolsHub : AppRoute

    // Cloud & Vault sub-destinations
    @Serializable data object CloudGallery : AppRoute
    @Serializable data object PrivateVault : AppRoute
    @Serializable data class ImageViewer(
        val filePath: String,
        val title: String,
        val cloudFileUuid: String = ""
    ) : AppRoute
    @Serializable data class InAppFileViewer(
        val filePath: String,
        val title: String,
        val mimeType: String = "",
        val cloudFileUuid: String = ""
    ) : AppRoute
    @Serializable data class MediaUploadBrowser(
        val targetFolderId: String = "root"
    ) : AppRoute

    // Device Media & Library sub-destinations
    @Serializable data class DeviceMediaLibrary(
        val mode: String = "PHOTOS_VIDEOS"
    ) : AppRoute

    @Serializable data object Settings : AppRoute
    @Serializable data object AppUiStyleSettings : AppRoute
    @Serializable data object StorageDestination : AppRoute
    @Serializable data object Transfers : AppRoute

    // Device Storage Tools Hub sub-destinations
    @Serializable data object StorageAnalyzer : AppRoute
    @Serializable data object LargeFiles : AppRoute
    @Serializable data object DuplicateFinder : AppRoute
    @Serializable data object HiddenFiles : AppRoute
    @Serializable data object RecycleBin : AppRoute
    @Serializable data class ZipTools(
        val initialTab: Int = 0
    ) : AppRoute
    @Serializable data object ApkManager : AppRoute
    @Serializable data object RecentFiles : AppRoute

    // Phase 5 Smart Cloud & Security destinations
    @Serializable data object DocumentScanner : AppRoute
    @Serializable data class LinkedChatBrowser(
        val initialChatId: Long = 0L
    ) : AppRoute
    @Serializable data object SmartCategories : AppRoute
    @Serializable data object ActivityTimeline : AppRoute
    @Serializable data object CloudReconciliation : AppRoute
    @Serializable data object AutomationRules : AppRoute
    @Serializable data object SecurityAndBackup : AppRoute
    @Serializable data object PeopleAlbums : AppRoute
    @Serializable data class PeopleAlbumDetail(
        val albumId: String
    ) : AppRoute
    @Serializable data object AppStorageManager : AppRoute

    // Authentication destinations
    @Serializable data object TelegramAuth : AppRoute
    @Serializable data object FirebaseAuth : AppRoute
}
