package com.hmashik.nexacloud.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.sharp.ArrowBack
import androidx.compose.material.icons.automirrored.sharp.FormatListBulleted
import androidx.compose.material.icons.automirrored.sharp.Send
import androidx.compose.material.icons.automirrored.sharp.Sort
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.automirrored.twotone.FormatListBulleted
import androidx.compose.material.icons.automirrored.twotone.Send
import androidx.compose.material.icons.automirrored.twotone.Sort
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SnippetFolder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.sharp.AddBox
import androidx.compose.material.icons.sharp.Autorenew
import androidx.compose.material.icons.sharp.Badge
import androidx.compose.material.icons.sharp.Bookmark
import androidx.compose.material.icons.sharp.CleaningServices
import androidx.compose.material.icons.sharp.Close
import androidx.compose.material.icons.sharp.Cloud
import androidx.compose.material.icons.sharp.ContentCopy
import androidx.compose.material.icons.sharp.CreateNewFolder
import androidx.compose.material.icons.sharp.DeleteForever
import androidx.compose.material.icons.sharp.DocumentScanner
import androidx.compose.material.icons.sharp.Domain
import androidx.compose.material.icons.sharp.GetApp
import androidx.compose.material.icons.sharp.Grade
import androidx.compose.material.icons.sharp.GridOn
import androidx.compose.material.icons.sharp.GridView
import androidx.compose.material.icons.sharp.Handyman
import androidx.compose.material.icons.sharp.LibraryMusic
import androidx.compose.material.icons.sharp.MoreHoriz
import androidx.compose.material.icons.sharp.OfflinePin
import androidx.compose.material.icons.sharp.Palette
import androidx.compose.material.icons.sharp.PermMedia
import androidx.compose.material.icons.sharp.Publish
import androidx.compose.material.icons.sharp.Refresh
import androidx.compose.material.icons.sharp.RuleFolder
import androidx.compose.material.icons.sharp.SavedSearch
import androidx.compose.material.icons.sharp.Security
import androidx.compose.material.icons.sharp.SelectAll
import androidx.compose.material.icons.sharp.SwapVert
import androidx.compose.material.icons.twotone.AccountCircle
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.Apps
import androidx.compose.material.icons.twotone.Bookmark
import androidx.compose.material.icons.twotone.CleaningServices
import androidx.compose.material.icons.twotone.Close
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.CreateNewFolder
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.DocumentScanner
import androidx.compose.material.icons.twotone.GridView
import androidx.compose.material.icons.twotone.LibraryMusic
import androidx.compose.material.icons.twotone.MoreHoriz
import androidx.compose.material.icons.twotone.OfflinePin
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.PhotoLibrary
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.SelectAll
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.SwapVert
import androidx.compose.material.icons.twotone.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.hmashik.nexacloud.domain.model.AppIconPack

val LocalAppIconPack = compositionLocalOf { AppIconPack.CHISEL_PRO }

enum class AppIconSlot {
    HOME,
    FILES,
    SEARCH,
    TOOLS,
    CLOUD,
    SETTINGS,
    UPLOAD,
    DOWNLOAD,
    TRANSFER,
    SYNC,
    VAULT,
    GALLERY,
    STAR,
    TRASH,
    CREATE_FOLDER,
    BACK,
    MORE,
    GRID_VIEW,
    LIST_VIEW,
    PALETTE,
    SORT,
    MUSIC,
    ADD,
    PROFILE,
    SEND,
    CLOSE,
    BOOKMARK,
    CLEANUP,
    DUPLICATES,
    SCANNER,
    OFFLINE,
    REFRESH,
    SELECT_ALL
}

@Composable
fun appIcon(slot: AppIconSlot, selected: Boolean = false): ImageVector {
    return resolveAppIcon(LocalAppIconPack.current, slot, selected)
}

fun resolveAppIcon(
    pack: AppIconPack,
    slot: AppIconSlot,
    selected: Boolean = false
): ImageVector {
    return when (pack) {
        // 1. CHISEL_PRO: Beveled architectural geometric strokes
        AppIconPack.CHISEL_PRO -> when (slot) {
            AppIconSlot.HOME -> if (selected) NexaChiselIcons.HouseFilled else NexaChiselIcons.House
            AppIconSlot.FILES -> if (selected) NexaChiselIcons.FolderFilled else NexaChiselIcons.Folder
            AppIconSlot.SEARCH -> if (selected) NexaChiselIcons.SearchFilled else NexaChiselIcons.Search
            AppIconSlot.TOOLS -> if (selected) NexaChiselIcons.GridToolsFilled else NexaChiselIcons.GridTools
            AppIconSlot.CLOUD -> NexaChiselIcons.Cloud
            AppIconSlot.SETTINGS -> NexaChiselIcons.Settings
            AppIconSlot.UPLOAD -> NexaChiselIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaChiselIcons.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaChiselIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Filled.Star else NexaChiselIcons.Star
            AppIconSlot.TRASH -> NexaChiselIcons.Trash
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> NexaChiselIcons.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> NexaChiselIcons.User
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> NexaChiselIcons.Bookmark
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 2. OUTLINED_CRISP: Ultra-fine 1.15f architectural hairline wireframe
        AppIconPack.OUTLINED_CRISP -> when (slot) {
            AppIconSlot.HOME -> NexaHairlineIcons.Home
            AppIconSlot.FILES -> NexaHairlineIcons.Folder
            AppIconSlot.SEARCH -> NexaHairlineIcons.Search
            AppIconSlot.TOOLS -> NexaHairlineIcons.Tools
            AppIconSlot.CLOUD -> NexaHairlineIcons.Cloud
            AppIconSlot.SETTINGS -> NexaHairlineIcons.Settings
            AppIconSlot.UPLOAD -> NexaHairlineIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaHairlineIcons.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaHairlineIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Outlined.Star else NexaHairlineIcons.Star
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> Icons.Outlined.Person
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> Icons.Outlined.BookmarkBorder
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 3. FILLED_BOLD: High-contrast solid filled geometric icons
        AppIconPack.FILLED_BOLD -> when (slot) {
            AppIconSlot.HOME -> Icons.Filled.Home
            AppIconSlot.FILES -> Icons.Filled.Folder
            AppIconSlot.SEARCH -> Icons.Filled.Search
            AppIconSlot.TOOLS -> Icons.Filled.Dashboard
            AppIconSlot.CLOUD -> Icons.Filled.Cloud
            AppIconSlot.SETTINGS -> Icons.Filled.Settings
            AppIconSlot.UPLOAD -> Icons.Filled.Upload
            AppIconSlot.DOWNLOAD -> Icons.Filled.Download
            AppIconSlot.TRANSFER -> Icons.Filled.SwapVert
            AppIconSlot.SYNC -> Icons.Filled.Sync
            AppIconSlot.VAULT -> Icons.Filled.Lock
            AppIconSlot.GALLERY -> Icons.Filled.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Filled.Star else Icons.Filled.StarOutline
            AppIconSlot.TRASH -> Icons.Filled.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Filled.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Filled.ArrowBack
            AppIconSlot.MORE -> Icons.Filled.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Filled.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Filled.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Filled.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Filled.Sort
            AppIconSlot.MUSIC -> Icons.Filled.LibraryMusic
            AppIconSlot.ADD -> Icons.Filled.Add
            AppIconSlot.PROFILE -> Icons.Filled.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Filled.Send
            AppIconSlot.CLOSE -> Icons.Filled.Close
            AppIconSlot.BOOKMARK -> Icons.Filled.Bookmark
            AppIconSlot.CLEANUP -> Icons.Filled.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Filled.ContentCopy
            AppIconSlot.SCANNER -> Icons.Filled.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Filled.OfflinePin
            AppIconSlot.REFRESH -> Icons.Filled.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Filled.SelectAll
        }

        // 4. ROUNDED_SOFT: Soft curved organic rounded glyphs (Cottage, SnippetFolder, Widgets, etc.)
        AppIconPack.ROUNDED_SOFT -> when (slot) {
            AppIconSlot.HOME -> Icons.Rounded.Cottage
            AppIconSlot.FILES -> Icons.Rounded.SnippetFolder
            AppIconSlot.SEARCH -> Icons.Rounded.ManageSearch
            AppIconSlot.TOOLS -> Icons.Rounded.Widgets
            AppIconSlot.CLOUD -> Icons.Rounded.CloudQueue
            AppIconSlot.SETTINGS -> Icons.Rounded.Tune
            AppIconSlot.UPLOAD -> Icons.Rounded.CloudUpload
            AppIconSlot.DOWNLOAD -> Icons.Rounded.CloudDownload
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> Icons.Rounded.EnhancedEncryption
            AppIconSlot.GALLERY -> Icons.Rounded.Collections
            AppIconSlot.STAR -> if (selected) Icons.Rounded.Stars else Icons.Rounded.Star
            AppIconSlot.TRASH -> Icons.Rounded.DeleteSweep
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Rounded.Sort
            AppIconSlot.MUSIC -> Icons.Rounded.MusicNote
            AppIconSlot.ADD -> Icons.Rounded.AddCircleOutline
            AppIconSlot.PROFILE -> Icons.Rounded.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Rounded.Send
            AppIconSlot.CLOSE -> Icons.Rounded.Close
            AppIconSlot.BOOKMARK -> Icons.Rounded.Bookmark
            AppIconSlot.CLEANUP -> Icons.Rounded.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Rounded.ContentCopy
            AppIconSlot.SCANNER -> Icons.Rounded.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Rounded.OfflinePin
            AppIconSlot.REFRESH -> Icons.Rounded.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Rounded.SelectAll
        }

        // 5. SHARP_STUDIO: Brutalist 90-degree sharp angular studio icons (Domain, RuleFolder, GridOn, Publish, etc.)
        AppIconPack.SHARP_STUDIO -> when (slot) {
            AppIconSlot.HOME -> Icons.Sharp.Domain
            AppIconSlot.FILES -> Icons.Sharp.RuleFolder
            AppIconSlot.SEARCH -> Icons.Sharp.SavedSearch
            AppIconSlot.TOOLS -> Icons.Sharp.GridOn
            AppIconSlot.CLOUD -> Icons.Sharp.Cloud
            AppIconSlot.SETTINGS -> Icons.Sharp.Handyman
            AppIconSlot.UPLOAD -> Icons.Sharp.Publish
            AppIconSlot.DOWNLOAD -> Icons.Sharp.GetApp
            AppIconSlot.TRANSFER -> Icons.Sharp.SwapVert
            AppIconSlot.SYNC -> Icons.Sharp.Autorenew
            AppIconSlot.VAULT -> Icons.Sharp.Security
            AppIconSlot.GALLERY -> Icons.Sharp.PermMedia
            AppIconSlot.STAR -> Icons.Sharp.Grade
            AppIconSlot.TRASH -> Icons.Sharp.DeleteForever
            AppIconSlot.CREATE_FOLDER -> Icons.Sharp.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Sharp.ArrowBack
            AppIconSlot.MORE -> Icons.Sharp.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Sharp.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Sharp.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Sharp.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Sharp.Sort
            AppIconSlot.MUSIC -> Icons.Sharp.LibraryMusic
            AppIconSlot.ADD -> Icons.Sharp.AddBox
            AppIconSlot.PROFILE -> Icons.Sharp.Badge
            AppIconSlot.SEND -> Icons.AutoMirrored.Sharp.Send
            AppIconSlot.CLOSE -> Icons.Sharp.Close
            AppIconSlot.BOOKMARK -> Icons.Sharp.Bookmark
            AppIconSlot.CLEANUP -> Icons.Sharp.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Sharp.ContentCopy
            AppIconSlot.SCANNER -> Icons.Sharp.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Sharp.OfflinePin
            AppIconSlot.REFRESH -> Icons.Sharp.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Sharp.SelectAll
        }

        // 6. TWO_TONE_GLASS: Custom translucent glass fill + crisp outline stroke
        AppIconPack.TWO_TONE_GLASS -> when (slot) {
            AppIconSlot.HOME -> NexaTwoToneGlassIcons.Home
            AppIconSlot.FILES -> NexaTwoToneGlassIcons.Folder
            AppIconSlot.SEARCH -> NexaTwoToneGlassIcons.Search
            AppIconSlot.TOOLS -> NexaTwoToneGlassIcons.Tools
            AppIconSlot.CLOUD -> NexaTwoToneGlassIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.TwoTone.Settings
            AppIconSlot.UPLOAD -> NexaTwoToneGlassIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaTwoToneGlassIcons.Download
            AppIconSlot.TRANSFER -> Icons.TwoTone.SwapVert
            AppIconSlot.SYNC -> Icons.TwoTone.Sync
            AppIconSlot.VAULT -> NexaTwoToneGlassIcons.Lock
            AppIconSlot.GALLERY -> Icons.TwoTone.PhotoLibrary
            AppIconSlot.STAR -> NexaTwoToneGlassIcons.Star
            AppIconSlot.TRASH -> Icons.TwoTone.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.TwoTone.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.TwoTone.ArrowBack
            AppIconSlot.MORE -> Icons.TwoTone.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.TwoTone.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.TwoTone.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.TwoTone.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.TwoTone.Sort
            AppIconSlot.MUSIC -> Icons.TwoTone.LibraryMusic
            AppIconSlot.ADD -> Icons.TwoTone.Add
            AppIconSlot.PROFILE -> Icons.TwoTone.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.TwoTone.Send
            AppIconSlot.CLOSE -> Icons.TwoTone.Close
            AppIconSlot.BOOKMARK -> Icons.TwoTone.Bookmark
            AppIconSlot.CLEANUP -> Icons.TwoTone.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.TwoTone.ContentCopy
            AppIconSlot.SCANNER -> Icons.TwoTone.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.TwoTone.OfflinePin
            AppIconSlot.REFRESH -> Icons.TwoTone.Refresh
            AppIconSlot.SELECT_ALL -> Icons.TwoTone.SelectAll
        }

        // 7. MINIMAL_LINE: Open broken-stroke + floating accent dot system
        AppIconPack.MINIMAL_LINE -> when (slot) {
            AppIconSlot.HOME -> NexaMinimalDotIcons.Home
            AppIconSlot.FILES -> NexaMinimalDotIcons.Folder
            AppIconSlot.SEARCH -> NexaMinimalDotIcons.Search
            AppIconSlot.TOOLS -> NexaMinimalDotIcons.Tools
            AppIconSlot.CLOUD -> NexaMinimalDotIcons.Cloud
            AppIconSlot.SETTINGS -> NexaMinimalDotIcons.Settings
            AppIconSlot.UPLOAD -> NexaMinimalDotIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaMinimalDotIcons.Download
            AppIconSlot.TRANSFER -> NexaMinimalDotIcons.Transfer
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaMinimalDotIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> NexaMinimalDotIcons.Star
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> Icons.Outlined.Person
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> Icons.Outlined.BookmarkBorder
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 8. IOS_MODERN: Cupertino Squircle-Framed icons
        AppIconPack.IOS_MODERN -> when (slot) {
            AppIconSlot.HOME -> NexaCupertinoSquircleIcons.Home
            AppIconSlot.FILES -> NexaCupertinoSquircleIcons.Folder
            AppIconSlot.SEARCH -> NexaCupertinoSquircleIcons.Search
            AppIconSlot.TOOLS -> NexaCupertinoSquircleIcons.Tools
            AppIconSlot.CLOUD -> NexaCupertinoSquircleIcons.Cloud
            AppIconSlot.SETTINGS -> NexaCupertinoSquircleIcons.Settings
            AppIconSlot.UPLOAD -> NexaCupertinoSquircleIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaCupertinoSquircleIcons.Download
            AppIconSlot.TRANSFER -> NexaCupertinoSquircleIcons.Transfer
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> NexaCupertinoSquircleIcons.Lock
            AppIconSlot.GALLERY -> Icons.Rounded.Collections
            AppIconSlot.STAR -> NexaCupertinoSquircleIcons.Star
            AppIconSlot.TRASH -> Icons.Rounded.DeleteSweep
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Rounded.Sort
            AppIconSlot.MUSIC -> Icons.Rounded.MusicNote
            AppIconSlot.ADD -> Icons.Rounded.AddCircleOutline
            AppIconSlot.PROFILE -> Icons.Rounded.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Rounded.Send
            AppIconSlot.CLOSE -> Icons.Rounded.Close
            AppIconSlot.BOOKMARK -> Icons.Rounded.Bookmark
            AppIconSlot.CLEANUP -> Icons.Rounded.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Rounded.ContentCopy
            AppIconSlot.SCANNER -> Icons.Rounded.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Rounded.OfflinePin
            AppIconSlot.REFRESH -> Icons.Rounded.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Rounded.SelectAll
        }

        // 9. DUO_ACCENT: Offset bold accent shadow block + crisp foreground line
        AppIconPack.DUO_ACCENT -> when (slot) {
            AppIconSlot.HOME -> NexaDuoBlockIcons.Home
            AppIconSlot.FILES -> NexaDuoBlockIcons.Folder
            AppIconSlot.SEARCH -> NexaDuoBlockIcons.Search
            AppIconSlot.TOOLS -> NexaDuoBlockIcons.Tools
            AppIconSlot.CLOUD -> NexaDuoBlockIcons.Cloud
            AppIconSlot.SETTINGS -> NexaDuoBlockIcons.Settings
            AppIconSlot.UPLOAD -> NexaDuoBlockIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaDuoBlockIcons.Download
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> NexaDuoBlockIcons.Lock
            AppIconSlot.GALLERY -> Icons.Rounded.Collections
            AppIconSlot.STAR -> NexaDuoBlockIcons.Star
            AppIconSlot.TRASH -> Icons.Rounded.DeleteSweep
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Rounded.Sort
            AppIconSlot.MUSIC -> Icons.Rounded.MusicNote
            AppIconSlot.ADD -> Icons.Rounded.AddCircleOutline
            AppIconSlot.PROFILE -> Icons.Rounded.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Rounded.Send
            AppIconSlot.CLOSE -> Icons.Rounded.Close
            AppIconSlot.BOOKMARK -> Icons.Rounded.Bookmark
            AppIconSlot.CLEANUP -> Icons.Rounded.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Rounded.ContentCopy
            AppIconSlot.SCANNER -> Icons.Rounded.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Rounded.OfflinePin
            AppIconSlot.REFRESH -> Icons.Rounded.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Rounded.SelectAll
        }

        // 10. CLASSIC_MATERIAL: Classic balanced Material Outlined/Filled
        AppIconPack.CLASSIC_MATERIAL -> when (slot) {
            AppIconSlot.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
            AppIconSlot.FILES -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
            AppIconSlot.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
            AppIconSlot.TOOLS -> if (selected) Icons.Filled.Apps else Icons.Outlined.Apps
            AppIconSlot.CLOUD -> Icons.Outlined.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Outlined.Settings
            AppIconSlot.UPLOAD -> Icons.Outlined.Upload
            AppIconSlot.DOWNLOAD -> Icons.Outlined.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> Icons.Outlined.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Outlined.Star else Icons.Outlined.StarOutline
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> Icons.Outlined.Person
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> Icons.Outlined.BookmarkBorder
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 11. NEON_GLOW: Concentric luminous neon ring strokes
        AppIconPack.NEON_GLOW -> when (slot) {
            AppIconSlot.HOME -> NexaNeonGlowIcons.Home
            AppIconSlot.FILES -> NexaNeonGlowIcons.Folder
            AppIconSlot.SEARCH -> NexaNeonGlowIcons.Search
            AppIconSlot.TOOLS -> NexaNeonGlowIcons.Tools
            AppIconSlot.CLOUD -> NexaNeonGlowIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Outlined.Settings
            AppIconSlot.UPLOAD -> NexaNeonGlowIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaNeonGlowIcons.Download
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> NexaNeonGlowIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Filled.Star else Icons.Outlined.StarOutline
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> Icons.Outlined.Person
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> Icons.Outlined.BookmarkBorder
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 12. PIXEL_RETRO: Stepped 8-bit retro arcade blocks
        AppIconPack.PIXEL_RETRO -> when (slot) {
            AppIconSlot.HOME -> NexaPixelRetroIcons.Home
            AppIconSlot.FILES -> NexaPixelRetroIcons.Folder
            AppIconSlot.SEARCH -> NexaPixelRetroIcons.Search
            AppIconSlot.TOOLS -> NexaPixelRetroIcons.Tools
            AppIconSlot.CLOUD -> NexaPixelRetroIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Sharp.Handyman
            AppIconSlot.UPLOAD -> NexaPixelRetroIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaPixelRetroIcons.Download
            AppIconSlot.TRANSFER -> Icons.Sharp.SwapVert
            AppIconSlot.SYNC -> Icons.Sharp.Autorenew
            AppIconSlot.VAULT -> NexaPixelRetroIcons.Lock
            AppIconSlot.GALLERY -> Icons.Sharp.PermMedia
            AppIconSlot.STAR -> Icons.Sharp.Grade
            AppIconSlot.TRASH -> Icons.Sharp.DeleteForever
            AppIconSlot.CREATE_FOLDER -> Icons.Sharp.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Sharp.ArrowBack
            AppIconSlot.MORE -> Icons.Sharp.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Sharp.GridOn
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Sharp.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Sharp.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Sharp.Sort
            AppIconSlot.MUSIC -> Icons.Sharp.LibraryMusic
            AppIconSlot.ADD -> Icons.Sharp.AddBox
            AppIconSlot.PROFILE -> Icons.Sharp.Badge
            AppIconSlot.SEND -> Icons.AutoMirrored.Sharp.Send
            AppIconSlot.CLOSE -> Icons.Sharp.Close
            AppIconSlot.BOOKMARK -> Icons.Sharp.Bookmark
            AppIconSlot.CLEANUP -> Icons.Sharp.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Sharp.ContentCopy
            AppIconSlot.SCANNER -> Icons.Sharp.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Sharp.OfflinePin
            AppIconSlot.REFRESH -> Icons.Sharp.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Sharp.SelectAll
        }

        // 13. CAPSULE_PILL: Stadium pill-framed icons
        AppIconPack.CAPSULE_PILL -> when (slot) {
            AppIconSlot.HOME -> NexaCapsulePillIcons.Home
            AppIconSlot.FILES -> NexaCapsulePillIcons.Folder
            AppIconSlot.SEARCH -> NexaCapsulePillIcons.Search
            AppIconSlot.TOOLS -> NexaCapsulePillIcons.Tools
            AppIconSlot.CLOUD -> NexaCapsulePillIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Rounded.Tune
            AppIconSlot.UPLOAD -> NexaCapsulePillIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaCapsulePillIcons.Download
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> Icons.Rounded.EnhancedEncryption
            AppIconSlot.GALLERY -> Icons.Rounded.Collections
            AppIconSlot.STAR -> if (selected) Icons.Rounded.Stars else Icons.Rounded.Star
            AppIconSlot.TRASH -> Icons.Rounded.DeleteSweep
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Rounded.Sort
            AppIconSlot.MUSIC -> Icons.Rounded.MusicNote
            AppIconSlot.ADD -> Icons.Rounded.AddCircleOutline
            AppIconSlot.PROFILE -> Icons.Rounded.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Rounded.Send
            AppIconSlot.CLOSE -> Icons.Rounded.Close
            AppIconSlot.BOOKMARK -> Icons.Rounded.Bookmark
            AppIconSlot.CLEANUP -> Icons.Rounded.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Rounded.ContentCopy
            AppIconSlot.SCANNER -> Icons.Rounded.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Rounded.OfflinePin
            AppIconSlot.REFRESH -> Icons.Rounded.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Rounded.SelectAll
        }

        // 14. NEUMORPHIC_SOFT: Sculpted soft-bevel rounded strokes
        AppIconPack.NEUMORPHIC_SOFT -> when (slot) {
            AppIconSlot.HOME -> NexaNeumorphicIcons.Home
            AppIconSlot.FILES -> NexaNeumorphicIcons.Folder
            AppIconSlot.SEARCH -> NexaNeumorphicIcons.Search
            AppIconSlot.TOOLS -> NexaNeumorphicIcons.Tools
            AppIconSlot.CLOUD -> NexaNeumorphicIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.TwoTone.Settings
            AppIconSlot.UPLOAD -> Icons.Rounded.CloudUpload
            AppIconSlot.DOWNLOAD -> Icons.Rounded.CloudDownload
            AppIconSlot.TRANSFER -> Icons.TwoTone.SwapVert
            AppIconSlot.SYNC -> Icons.TwoTone.Sync
            AppIconSlot.VAULT -> NexaTwoToneGlassIcons.Lock
            AppIconSlot.GALLERY -> Icons.TwoTone.PhotoLibrary
            AppIconSlot.STAR -> NexaTwoToneGlassIcons.Star
            AppIconSlot.TRASH -> Icons.TwoTone.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.TwoTone.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.TwoTone.ArrowBack
            AppIconSlot.MORE -> Icons.TwoTone.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.TwoTone.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.TwoTone.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.TwoTone.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.TwoTone.Sort
            AppIconSlot.MUSIC -> Icons.TwoTone.LibraryMusic
            AppIconSlot.ADD -> Icons.TwoTone.Add
            AppIconSlot.PROFILE -> Icons.TwoTone.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.TwoTone.Send
            AppIconSlot.CLOSE -> Icons.TwoTone.Close
            AppIconSlot.BOOKMARK -> Icons.TwoTone.Bookmark
            AppIconSlot.CLEANUP -> Icons.TwoTone.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.TwoTone.ContentCopy
            AppIconSlot.SCANNER -> Icons.TwoTone.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.TwoTone.OfflinePin
            AppIconSlot.REFRESH -> Icons.TwoTone.Refresh
            AppIconSlot.SELECT_ALL -> Icons.TwoTone.SelectAll
        }

        // 15. FLUTTER_CUPS: Clean Flutter rounded icons with pill indicator
        AppIconPack.FLUTTER_CUPS -> when (slot) {
            AppIconSlot.HOME -> NexaFlutterCrispIcons.Home
            AppIconSlot.FILES -> NexaFlutterCrispIcons.Folder
            AppIconSlot.SEARCH -> NexaFlutterCrispIcons.Search
            AppIconSlot.TOOLS -> NexaFlutterCrispIcons.Tools
            AppIconSlot.CLOUD -> NexaFlutterCrispIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Rounded.Tune
            AppIconSlot.UPLOAD -> Icons.Rounded.CloudUpload
            AppIconSlot.DOWNLOAD -> Icons.Rounded.CloudDownload
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> Icons.Rounded.EnhancedEncryption
            AppIconSlot.GALLERY -> Icons.Rounded.Collections
            AppIconSlot.STAR -> if (selected) Icons.Rounded.Stars else Icons.Rounded.Star
            AppIconSlot.TRASH -> Icons.Rounded.DeleteSweep
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Rounded.Sort
            AppIconSlot.MUSIC -> Icons.Rounded.MusicNote
            AppIconSlot.ADD -> Icons.Rounded.AddCircleOutline
            AppIconSlot.PROFILE -> Icons.Rounded.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Rounded.Send
            AppIconSlot.CLOSE -> Icons.Rounded.Close
            AppIconSlot.BOOKMARK -> Icons.Rounded.Bookmark
            AppIconSlot.CLEANUP -> Icons.Rounded.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Rounded.ContentCopy
            AppIconSlot.SCANNER -> Icons.Rounded.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Rounded.OfflinePin
            AppIconSlot.REFRESH -> Icons.Rounded.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Rounded.SelectAll
        }

        // 16. BRUTAL_STAMP: Heavy 2.45f slab industrial monolith frames
        AppIconPack.BRUTAL_STAMP -> when (slot) {
            AppIconSlot.HOME -> NexaMonolithBoldIcons.Home
            AppIconSlot.FILES -> NexaMonolithBoldIcons.Folder
            AppIconSlot.SEARCH -> NexaMonolithBoldIcons.Search
            AppIconSlot.TOOLS -> NexaMonolithBoldIcons.Tools
            AppIconSlot.CLOUD -> NexaMonolithBoldIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Filled.Settings
            AppIconSlot.UPLOAD -> Icons.Filled.Upload
            AppIconSlot.DOWNLOAD -> Icons.Filled.Download
            AppIconSlot.TRANSFER -> Icons.Filled.SwapVert
            AppIconSlot.SYNC -> Icons.Filled.Sync
            AppIconSlot.VAULT -> Icons.Filled.Lock
            AppIconSlot.GALLERY -> Icons.Filled.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Filled.Star else Icons.Filled.StarOutline
            AppIconSlot.TRASH -> Icons.Filled.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Filled.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Filled.ArrowBack
            AppIconSlot.MORE -> Icons.Filled.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Filled.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Filled.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Filled.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Filled.Sort
            AppIconSlot.MUSIC -> Icons.Filled.LibraryMusic
            AppIconSlot.ADD -> Icons.Filled.Add
            AppIconSlot.PROFILE -> Icons.Filled.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.Filled.Send
            AppIconSlot.CLOSE -> Icons.Filled.Close
            AppIconSlot.BOOKMARK -> Icons.Filled.Bookmark
            AppIconSlot.CLEANUP -> Icons.Filled.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Filled.ContentCopy
            AppIconSlot.SCANNER -> Icons.Filled.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Filled.OfflinePin
            AppIconSlot.REFRESH -> Icons.Filled.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Filled.SelectAll
        }

        // 17. HEX_CYBER: Hexagonal futuristic HUD perimeter icons
        AppIconPack.HEX_CYBER -> when (slot) {
            AppIconSlot.HOME -> NexaHexCyberIcons.Home
            AppIconSlot.FILES -> NexaHexCyberIcons.Folder
            AppIconSlot.SEARCH -> NexaHexCyberIcons.Search
            AppIconSlot.TOOLS -> NexaHexCyberIcons.Tools
            AppIconSlot.CLOUD -> NexaHexCyberIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.Sharp.Handyman
            AppIconSlot.UPLOAD -> Icons.Sharp.Publish
            AppIconSlot.DOWNLOAD -> Icons.Sharp.GetApp
            AppIconSlot.TRANSFER -> Icons.Sharp.SwapVert
            AppIconSlot.SYNC -> Icons.Sharp.Autorenew
            AppIconSlot.VAULT -> Icons.Sharp.Security
            AppIconSlot.GALLERY -> Icons.Sharp.PermMedia
            AppIconSlot.STAR -> Icons.Sharp.Grade
            AppIconSlot.TRASH -> Icons.Sharp.DeleteForever
            AppIconSlot.CREATE_FOLDER -> Icons.Sharp.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Sharp.ArrowBack
            AppIconSlot.MORE -> Icons.Sharp.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Sharp.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Sharp.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Sharp.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Sharp.Sort
            AppIconSlot.MUSIC -> Icons.Sharp.LibraryMusic
            AppIconSlot.ADD -> Icons.Sharp.AddBox
            AppIconSlot.PROFILE -> Icons.Sharp.Badge
            AppIconSlot.SEND -> Icons.AutoMirrored.Sharp.Send
            AppIconSlot.CLOSE -> Icons.Sharp.Close
            AppIconSlot.BOOKMARK -> Icons.Sharp.Bookmark
            AppIconSlot.CLEANUP -> Icons.Sharp.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Sharp.ContentCopy
            AppIconSlot.SCANNER -> Icons.Sharp.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Sharp.OfflinePin
            AppIconSlot.REFRESH -> Icons.Sharp.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Sharp.SelectAll
        }

        // 18. MONO_INK: Dual-weight calligraphic ink strokes
        AppIconPack.MONO_INK -> when (slot) {
            AppIconSlot.HOME -> NexaMonoInkIcons.Home
            AppIconSlot.FILES -> NexaMonoInkIcons.Folder
            AppIconSlot.SEARCH -> NexaMonoInkIcons.Search
            AppIconSlot.TOOLS -> NexaMonoInkIcons.Tools
            AppIconSlot.CLOUD -> NexaMonoInkIcons.Cloud
            AppIconSlot.SETTINGS -> NexaChiselIcons.Settings
            AppIconSlot.UPLOAD -> NexaChiselIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaChiselIcons.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaChiselIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Filled.Star else NexaChiselIcons.Star
            AppIconSlot.TRASH -> NexaChiselIcons.Trash
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> NexaChiselIcons.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> NexaChiselIcons.User
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> NexaChiselIcons.Bookmark
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }

        // 19. PASTEL_DUO: Soft pastel tinted interior fills with rounded contour
        AppIconPack.PASTEL_DUO -> when (slot) {
            AppIconSlot.HOME -> NexaPastelDuoIcons.Home
            AppIconSlot.FILES -> NexaPastelDuoIcons.Folder
            AppIconSlot.SEARCH -> NexaPastelDuoIcons.Search
            AppIconSlot.TOOLS -> NexaPastelDuoIcons.Tools
            AppIconSlot.CLOUD -> NexaPastelDuoIcons.Cloud
            AppIconSlot.SETTINGS -> Icons.TwoTone.Settings
            AppIconSlot.UPLOAD -> NexaTwoToneGlassIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaTwoToneGlassIcons.Download
            AppIconSlot.TRANSFER -> Icons.TwoTone.SwapVert
            AppIconSlot.SYNC -> Icons.TwoTone.Sync
            AppIconSlot.VAULT -> NexaTwoToneGlassIcons.Lock
            AppIconSlot.GALLERY -> Icons.TwoTone.PhotoLibrary
            AppIconSlot.STAR -> NexaTwoToneGlassIcons.Star
            AppIconSlot.TRASH -> Icons.TwoTone.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.TwoTone.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.TwoTone.ArrowBack
            AppIconSlot.MORE -> Icons.TwoTone.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.TwoTone.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.TwoTone.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.TwoTone.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.TwoTone.Sort
            AppIconSlot.MUSIC -> Icons.TwoTone.LibraryMusic
            AppIconSlot.ADD -> Icons.TwoTone.Add
            AppIconSlot.PROFILE -> Icons.TwoTone.AccountCircle
            AppIconSlot.SEND -> Icons.AutoMirrored.TwoTone.Send
            AppIconSlot.CLOSE -> Icons.TwoTone.Close
            AppIconSlot.BOOKMARK -> Icons.TwoTone.Bookmark
            AppIconSlot.CLEANUP -> Icons.TwoTone.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.TwoTone.ContentCopy
            AppIconSlot.SCANNER -> Icons.TwoTone.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.TwoTone.OfflinePin
            AppIconSlot.REFRESH -> Icons.TwoTone.Refresh
            AppIconSlot.SELECT_ALL -> Icons.TwoTone.SelectAll
        }

        // 20. WIRE_CAD: Corner-bracketed blueprint wireframe glyphs
        AppIconPack.WIRE_CAD -> when (slot) {
            AppIconSlot.HOME -> NexaWireCadIcons.Home
            AppIconSlot.FILES -> NexaWireCadIcons.Folder
            AppIconSlot.SEARCH -> NexaWireCadIcons.Search
            AppIconSlot.TOOLS -> NexaWireCadIcons.Tools
            AppIconSlot.CLOUD -> NexaWireCadIcons.Cloud
            AppIconSlot.SETTINGS -> NexaHairlineIcons.Settings
            AppIconSlot.UPLOAD -> NexaHairlineIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaHairlineIcons.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaHairlineIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> if (selected) Icons.Outlined.Star else NexaHairlineIcons.Star
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
            AppIconSlot.SORT -> Icons.AutoMirrored.Outlined.Sort
            AppIconSlot.MUSIC -> Icons.Outlined.LibraryMusic
            AppIconSlot.ADD -> Icons.Outlined.Add
            AppIconSlot.PROFILE -> Icons.Outlined.Person
            AppIconSlot.SEND -> Icons.AutoMirrored.Outlined.Send
            AppIconSlot.CLOSE -> Icons.Outlined.Close
            AppIconSlot.BOOKMARK -> Icons.Outlined.BookmarkBorder
            AppIconSlot.CLEANUP -> Icons.Outlined.CleaningServices
            AppIconSlot.DUPLICATES -> Icons.Outlined.ContentCopy
            AppIconSlot.SCANNER -> Icons.Outlined.DocumentScanner
            AppIconSlot.OFFLINE -> Icons.Outlined.OfflinePin
            AppIconSlot.REFRESH -> Icons.Outlined.Refresh
            AppIconSlot.SELECT_ALL -> Icons.Outlined.SelectAll
        }
    }
}
